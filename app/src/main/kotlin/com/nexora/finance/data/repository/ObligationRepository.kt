package com.nexora.finance.data.repository

import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.data.local.entity.ObligationPaymentEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import com.nexora.finance.domain.obligation.calculator.LoanCalculator
import com.nexora.finance.domain.obligation.calculator.ObligationDateHelper
import com.nexora.finance.domain.obligation.model.AmortizationSummary
import com.nexora.finance.domain.obligation.model.CashFlowWarning
import com.nexora.finance.domain.obligation.model.ObligationStatus
import com.nexora.finance.domain.obligation.model.ObligationType
import com.nexora.finance.domain.obligation.model.PaymentStatus
import com.nexora.finance.domain.obligation.model.PrepaymentResult
import com.nexora.finance.domain.obligation.model.RecurringSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class ObligationRepository(
    private val database: NexoraDatabase,
    private val transactionRepository: TransactionRepository
) {
    private val obligationDao = database.obligationDao()
    private val paymentDao = database.obligationPaymentDao()
    private val accountDao = database.accountDao()
    private val categoryDao = database.categoryDao()

    val allObligations: Flow<List<ObligationEntity>> = obligationDao.getAllObligations()
    val activeObligations: Flow<List<ObligationEntity>> = obligationDao.getActiveObligations()
    val pendingPayments: Flow<List<ObligationPaymentEntity>> = paymentDao.getAllPendingPayments()
    val overduePayments: Flow<List<ObligationPaymentEntity>> = paymentDao.getOverduePayments()

    fun getObligationByIdFlow(id: String): Flow<ObligationEntity?> = obligationDao.getObligationByIdFlow(id)

    fun getPaymentsForObligation(obligationId: String): Flow<List<ObligationPaymentEntity>> =
        paymentDao.getPaymentsForObligation(obligationId)

    fun getPaymentsBetween(startMillis: Long, endMillis: Long): Flow<List<ObligationPaymentEntity>> =
        paymentDao.getPaymentsBetween(startMillis, endMillis)

    suspend fun createObligation(
        obligation: ObligationEntity,
        generateSchedule: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val obligationId = if (obligation.id.isBlank()) UUID.randomUUID().toString() else obligation.id
        val finalObligation = obligation.copy(id = obligationId)
        obligationDao.insertObligation(finalObligation)

        if (generateSchedule) {
            when (finalObligation.type) {
                ObligationType.LOAN_EMI -> {
                    // Generate full loan amortization installments
                    val principal = finalObligation.originalPrincipalMinorUnits ?: finalObligation.amountMinorUnits
                    val rate = finalObligation.annualInterestRate ?: 0.0
                    val tenure = finalObligation.totalTenureMonths ?: 12
                    val startDate = finalObligation.loanStartDate ?: finalObligation.dueDate

                    val summary = LoanCalculator.generateAmortizationSchedule(
                        principalPaise = principal,
                        annualInterestRatePercent = rate,
                        tenureMonths = tenure,
                        startDateMillis = startDate
                    )

                    val payments = summary.schedule.map { item ->
                        val initialStatus = ObligationDateHelper.resolveStatus(item.dueDate)
                        ObligationPaymentEntity(
                            id = UUID.randomUUID().toString(),
                            obligationId = obligationId,
                            dueDate = item.dueDate,
                            amountDueMinorUnits = item.emi.minorUnits,
                            status = initialStatus,
                            installmentNumber = item.monthIndex,
                            notes = "Installment ${item.monthIndex}/$tenure (Principal: ${item.principal.format()}, Interest: ${item.interest.format()})"
                        )
                    }
                    paymentDao.insertPayments(payments)
                }
                else -> {
                    // For Bills, Credit Cards, Subscriptions: generate current upcoming installment
                    val status = ObligationDateHelper.resolveStatus(finalObligation.dueDate)
                    val payment = ObligationPaymentEntity(
                        id = UUID.randomUUID().toString(),
                        obligationId = obligationId,
                        dueDate = finalObligation.dueDate,
                        amountDueMinorUnits = finalObligation.amountMinorUnits,
                        status = status,
                        installmentNumber = 1,
                        notes = "${finalObligation.name} payment"
                    )
                    paymentDao.insertPayment(payment)
                }
            }
        }
        obligationId
    }

    suspend fun updateObligation(obligation: ObligationEntity) = withContext(Dispatchers.IO) {
        obligationDao.updateObligation(obligation.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteObligation(obligationId: String) = withContext(Dispatchers.IO) {
        paymentDao.deletePaymentsForObligation(obligationId)
        obligationDao.deleteObligationById(obligationId)
    }

    suspend fun setObligationStatus(obligationId: String, status: ObligationStatus) = withContext(Dispatchers.IO) {
        val obligation = obligationDao.getObligationById(obligationId) ?: return@withContext
        obligationDao.updateObligation(obligation.copy(status = status, updatedAt = System.currentTimeMillis()))
    }

    suspend fun markPaymentAsPaid(
        paymentId: String,
        paidDateMillis: Long = System.currentTimeMillis(),
        createExpenseTransaction: Boolean = false,
        paymentAccountId: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val payment = paymentDao.getPaymentById(paymentId) ?: return@withContext false
        val obligation = obligationDao.getObligationById(payment.obligationId) ?: return@withContext false

        var transactionId: String? = null

        if (createExpenseTransaction) {
            val accountIdToUse = paymentAccountId
                ?: obligation.accountId
                ?: accountDao.getAllAccountsList().firstOrNull()?.id

            if (accountIdToUse != null) {
                val catId = obligation.categoryId
                    ?: categoryDao.getAllCategoriesList().firstOrNull()?.id
                    ?: "aeebb4a7-1d0c-365f-9271-a9af7bbe9c12"

                val tx = TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    accountId = accountIdToUse,
                    categoryId = catId,
                    amountMinorUnits = payment.amountDueMinorUnits,
                    transactionType = TransactionType.EXPENSE,
                    transactionDate = paidDateMillis,
                    merchant = obligation.name,
                    description = "Payment for ${obligation.name}",
                    source = TransactionSource.MANUAL
                )
                transactionRepository.createTransaction(tx)
                transactionId = tx.id
            }
        }

        // Update payment record to PAID
        paymentDao.updatePayment(
            payment.copy(
                status = PaymentStatus.PAID,
                amountPaidMinorUnits = payment.amountDueMinorUnits,
                paidDate = paidDateMillis,
                linkedTransactionId = transactionId ?: payment.linkedTransactionId
            )
        )

        // Handle obligation updates
        if (obligation.type == ObligationType.LOAN_EMI) {
            val remainingMonths = ((obligation.remainingTenureMonths ?: obligation.totalTenureMonths ?: 1) - 1).coerceAtLeast(0)
            val newOutstanding = ((obligation.outstandingPrincipalMinorUnits ?: obligation.amountMinorUnits) - payment.amountDueMinorUnits).coerceAtLeast(0L)
            val newStatus = if (remainingMonths == 0 || newOutstanding == 0L) ObligationStatus.COMPLETED else obligation.status

            obligationDao.updateObligation(
                obligation.copy(
                    remainingTenureMonths = remainingMonths,
                    outstandingPrincipalMinorUnits = newOutstanding,
                    status = newStatus,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else if (obligation.recurrence != com.nexora.finance.domain.obligation.model.RecurrencePattern.ONE_TIME) {
            // For recurring bills/credit cards/subscriptions: advance next due date and schedule next installment
            val nextDueDate = ObligationDateHelper.calculateNextDueDate(
                currentDueDateMillis = payment.dueDate,
                recurrence = obligation.recurrence,
                dayOfMonth = obligation.dayOfMonth
            )

            obligationDao.updateObligation(
                obligation.copy(
                    dueDate = nextDueDate,
                    updatedAt = System.currentTimeMillis()
                )
            )

            // Insert next pending payment
            val nextStatus = ObligationDateHelper.resolveStatus(nextDueDate)
            val nextPayment = ObligationPaymentEntity(
                id = UUID.randomUUID().toString(),
                obligationId = obligation.id,
                dueDate = nextDueDate,
                amountDueMinorUnits = obligation.amountMinorUnits,
                status = nextStatus,
                installmentNumber = (payment.installmentNumber ?: 1) + 1,
                notes = "${obligation.name} upcoming payment"
            )
            paymentDao.insertPayment(nextPayment)
        }

        true
    }

    suspend fun skipPayment(paymentId: String) = withContext(Dispatchers.IO) {
        val payment = paymentDao.getPaymentById(paymentId) ?: return@withContext
        val obligation = obligationDao.getObligationById(payment.obligationId) ?: return@withContext

        paymentDao.updatePayment(payment.copy(status = PaymentStatus.SKIPPED))

        if (obligation.recurrence != com.nexora.finance.domain.obligation.model.RecurrencePattern.ONE_TIME) {
            val nextDueDate = ObligationDateHelper.calculateNextDueDate(
                currentDueDateMillis = payment.dueDate,
                recurrence = obligation.recurrence,
                dayOfMonth = obligation.dayOfMonth
            )
            obligationDao.updateObligation(obligation.copy(dueDate = nextDueDate, updatedAt = System.currentTimeMillis()))

            val nextPayment = ObligationPaymentEntity(
                id = UUID.randomUUID().toString(),
                obligationId = obligation.id,
                dueDate = nextDueDate,
                amountDueMinorUnits = obligation.amountMinorUnits,
                status = ObligationDateHelper.resolveStatus(nextDueDate),
                installmentNumber = (payment.installmentNumber ?: 1) + 1,
                notes = "${obligation.name} upcoming payment"
            )
            paymentDao.insertPayment(nextPayment)
        }
    }

    /**
     * Calculates Cash Flow Warning.
     */
    suspend fun calculateCashFlowWarning(minimumBufferPaise: Long = 500000L): CashFlowWarning = withContext(Dispatchers.IO) {
        val accounts = accountDao.getAllAccountsList()
        // Spendable cash accounts: Bank, Cash, Wallet (exclude Credit Cards & Investments)
        val spendablePaise = accounts
            .filter { it.accountType == AccountType.BANK || it.accountType == AccountType.CASH || it.accountType == AccountType.WALLET }
            .sumOf { it.currentBalanceMinorUnits }

        val now = System.currentTimeMillis()
        val in30Days = now + (30L * 24 * 60 * 60 * 1000)

        val upcomingPayments = paymentDao.getAllPendingPaymentsSync()
            .filter { it.dueDate <= in30Days }
        val upcomingPaise = upcomingPayments.sumOf { it.amountDueMinorUnits }

        val netAvailablePaise = spendablePaise - minimumBufferPaise
        val isShortfall = upcomingPaise > netAvailablePaise
        val shortfallPaise = if (isShortfall) (upcomingPaise - netAvailablePaise).coerceAtLeast(0L) else 0L

        val reason = if (isShortfall) {
            "Upcoming commitments (${Money.fromPaise(upcomingPaise).format()}) exceed your spendable balance (${Money.fromPaise(spendablePaise).format()}) after reserving a ${Money.fromPaise(minimumBufferPaise).format()} emergency buffer."
        } else {
            "Your cash flow is healthy. Available spendable balance covers all upcoming 30-day obligations."
        }

        CashFlowWarning(
            isWarning = isShortfall,
            availableFunds = Money.fromPaise(spendablePaise),
            upcomingObligations = Money.fromPaise(upcomingPaise),
            shortfall = Money.fromPaise(shortfallPaise),
            reason = reason
        )
    }

    /**
     * Inspects historical confirmed transactions to detect repeated monthly charges (e.g. Netflix, Rent, Broadband).
     */
    suspend fun detectRecurringSuggestions(): List<RecurringSuggestion> = withContext(Dispatchers.IO) {
        val activeObligationsList = obligationDao.getActiveObligations().first()
        val existingNames = activeObligationsList.map { it.name.lowercase().trim() }.toSet()

        val allTx = transactionRepository.getAllTransactionsFlow().first()
        val expenses = allTx.filter { it.transactionType == TransactionType.EXPENSE && it.merchant.isNotBlank() }

        val grouped = expenses.groupBy { it.merchant.trim().lowercase() }
        val suggestions = mutableListOf<RecurringSuggestion>()

        for ((merchantLower, txList) in grouped) {
            if (existingNames.any { it.contains(merchantLower) || merchantLower.contains(it) }) continue
            if (txList.size < 2) continue

            // Check if spread over different months
            val dates = txList.map {
                Instant.ofEpochMilli(it.transactionDate).atZone(ZoneId.systemDefault()).toLocalDate()
            }.sorted()

            val distinctYearMonths = dates.map { "${it.year}-${it.monthValue}" }.distinct()
            if (distinctYearMonths.size < 2) continue

            // Check day of month consistency (+/- 4 days)
            val days = dates.map { it.dayOfMonth }
            val avgDay = days.average().toInt().coerceIn(1, 28)
            val isConsistentDay = days.all { kotlin.math.abs(it - avgDay) <= 4 }

            if (isConsistentDay) {
                val avgPaise = (txList.map { it.amountMinorUnits }.average()).toLong()
                val originalMerchantName = txList.first().merchant ?: merchantLower.replaceFirstChar { it.uppercase() }
                suggestions.add(
                    RecurringSuggestion(
                        merchant = originalMerchantName,
                        estimatedAmount = Money.fromPaise(avgPaise),
                        estimatedDayOfMonth = avgDay,
                        detectedCount = txList.size,
                        categoryId = txList.first().categoryId,
                        categoryName = "Detected Subscription"
                    )
                )
            }
        }

        suggestions.take(5)
    }

    suspend fun getAmortizationSummary(obligationId: String): AmortizationSummary? = withContext(Dispatchers.IO) {
        val obligation = obligationDao.getObligationById(obligationId) ?: return@withContext null
        if (obligation.type != ObligationType.LOAN_EMI) return@withContext null

        val principal = obligation.originalPrincipalMinorUnits ?: obligation.amountMinorUnits
        val rate = obligation.annualInterestRate ?: 0.0
        val tenure = obligation.totalTenureMonths ?: 12
        val startDate = obligation.loanStartDate ?: obligation.dueDate

        LoanCalculator.generateAmortizationSchedule(
            principalPaise = principal,
            annualInterestRatePercent = rate,
            tenureMonths = tenure,
            startDateMillis = startDate
        )
    }

    suspend fun simulatePrepayment(
        obligationId: String,
        prepaymentPaise: Long,
        reduceTenure: Boolean
    ): PrepaymentResult? = withContext(Dispatchers.IO) {
        val obligation = obligationDao.getObligationById(obligationId) ?: return@withContext null
        val outstanding = obligation.outstandingPrincipalMinorUnits ?: obligation.amountMinorUnits
        val rate = obligation.annualInterestRate ?: 0.0
        val remainingTenure = obligation.remainingTenureMonths ?: obligation.totalTenureMonths ?: 12

        LoanCalculator.calculatePrepaymentImpact(
            currentOutstandingPaise = outstanding,
            annualInterestRatePercent = rate,
            remainingTenureMonths = remainingTenure,
            prepaymentAmountPaise = prepaymentPaise,
            reduceTenure = reduceTenure
        )
    }
}
