package com.nexora.finance.ai.domain

import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.NexoraDatabase
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class GroundedFinancialContext(
    val factualSummary: String,
    val card: FinancialInsightCard?,
    val intent: FinancialIntent
)

class FinancialDataRetriever(
    private val database: NexoraDatabase,
    private val classifier: FinancialIntentClassifier = FinancialIntentClassifier()
) {

    suspend fun retrieveContext(userQuery: String): GroundedFinancialContext {
        val intent = classifier.classify(userQuery)

        val accounts = database.accountDao().getAllAccountsList().filter { !it.isArchived }
        val categories = database.categoryDao().getAllCategoriesList()
        val categoryMap = categories.associateBy { it.id }
        val allTransactions = database.transactionDao().getAllTransactionsList()
            .filter { it.deletedAt == null }

        val budgets = try {
            database.budgetDao().getAllBudgetsFlow().first()
        } catch (_: Exception) {
            emptyList()
        }

        val goals = try {
            database.savingsGoalDao().getAllGoalsFlow().first()
        } catch (_: Exception) {
            emptyList()
        }

        val totalBalancePaise = accounts.sumOf { it.currentBalanceMinorUnits }
        val totalBalance = Money.fromPaise(totalBalancePaise)

        val (thisMonthStart, thisMonthEnd) = getMonthBounds(0)
        val (lastMonthStart, lastMonthEnd) = getMonthBounds(-1)

        val thisMonthTxs = allTransactions.filter { it.transactionDate in thisMonthStart..thisMonthEnd }
        val lastMonthTxs = allTransactions.filter { it.transactionDate in lastMonthStart..lastMonthEnd }

        val thisMonthIncomePaise = thisMonthTxs.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amountMinorUnits }
        val thisMonthExpensePaise = thisMonthTxs.filter { it.transactionType == TransactionType.EXPENSE }.sumOf { it.amountMinorUnits }
        val thisMonthSurplusPaise = thisMonthIncomePaise - thisMonthExpensePaise
        val thisMonthSavingsRate = if (thisMonthIncomePaise > 0) {
            ((thisMonthSurplusPaise.toDouble() / thisMonthIncomePaise.toDouble()) * 100).toInt().coerceIn(-100, 100)
        } else 0

        val dateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())

        return when (intent) {
            is FinancialIntent.MonthlySpending -> {
                val isLastMonth = intent.period == IntentPeriod.LAST_MONTH
                val targetTxs = if (isLastMonth) lastMonthTxs else thisMonthTxs
                val periodName = if (isLastMonth) "Last Month" else "This Month"

                val incomePaise = targetTxs.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amountMinorUnits }
                val expensePaise = targetTxs.filter { it.transactionType == TransactionType.EXPENSE }.sumOf { it.amountMinorUnits }
                val surplusPaise = incomePaise - expensePaise
                val rate = if (incomePaise > 0) (((surplusPaise.toDouble() / incomePaise.toDouble()) * 100).toInt()).coerceIn(-100, 100) else 0

                val topCat = targetTxs.filter { it.transactionType == TransactionType.EXPENSE }
                    .groupBy { it.categoryId }
                    .maxByOrNull { it.value.sumOf { tx -> tx.amountMinorUnits } }
                    ?.let { categoryMap[it.key]?.name } ?: "None"

                val card = FinancialInsightCard.MonthlyOverviewCard(
                    totalIncome = Money.fromPaise(incomePaise),
                    totalExpense = Money.fromPaise(expensePaise),
                    netCashFlow = Money.fromPaise(surplusPaise),
                    savingsRate = rate,
                    topCategory = topCat,
                    periodName = periodName
                )

                val summary = """
                    FACTS ($periodName):
                    - Total Income: ${Money.fromPaise(incomePaise).format()}
                    - Total Expenses: ${Money.fromPaise(expensePaise).format()}
                    - Net Cash Flow: ${Money.fromPaise(surplusPaise).format()}
                    - Savings Rate: $rate%
                    - Largest Expense Category: $topCat
                    - Current Account Balance: ${totalBalance.format()}
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.CategorySpending -> {
                val isLastMonth = intent.period == IntentPeriod.LAST_MONTH
                val targetTxs = if (isLastMonth) lastMonthTxs else thisMonthTxs
                val periodName = if (isLastMonth) "Last Month" else "This Month"
                val expenses = targetTxs.filter { it.transactionType == TransactionType.EXPENSE }
                val totalExpensePaise = expenses.sumOf { it.amountMinorUnits }

                val breakdown = expenses.groupBy { it.categoryId }
                    .map { (catId, txList) ->
                        val name = categoryMap[catId]?.name ?: "General"
                        val spent = txList.sumOf { it.amountMinorUnits }
                        val pct = if (totalExpensePaise > 0) (spent * 100 / totalExpensePaise).toInt() else 0
                        Triple(name, Money.fromPaise(spent), pct)
                    }.sortedByDescending { it.second.minorUnits }

                val filteredBreakdown = if (intent.categoryQuery != null) {
                    breakdown.filter { it.first.contains(intent.categoryQuery, ignoreCase = true) }
                } else {
                    breakdown
                }

                val breakdownText = if (filteredBreakdown.isEmpty()) {
                    "No expenses recorded in category '${intent.categoryQuery ?: "Any"}' for $periodName."
                } else {
                    filteredBreakdown.joinToString("\n") { (name, amt, pct) ->
                        "- $name: ${amt.format()} ($pct% of total spending)"
                    }
                }

                val summary = """
                    FACTS ($periodName Category Breakdown):
                    - Total Expenses: ${Money.fromPaise(totalExpensePaise).format()}
                    $breakdownText
                """.trimIndent()

                val card = FinancialInsightCard.MonthlyOverviewCard(
                    totalIncome = Money.fromPaise(if (isLastMonth) lastMonthTxs.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amountMinorUnits } else thisMonthIncomePaise),
                    totalExpense = Money.fromPaise(totalExpensePaise),
                    netCashFlow = Money.fromPaise((if (isLastMonth) lastMonthTxs.filter { it.transactionType == TransactionType.INCOME }.sumOf { it.amountMinorUnits } else thisMonthIncomePaise) - totalExpensePaise),
                    savingsRate = if (isLastMonth) 0 else thisMonthSavingsRate,
                    topCategory = breakdown.firstOrNull()?.first ?: "None",
                    periodName = periodName
                )

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.BudgetStatus -> {
                val budgetItems = budgets.map { b ->
                    val catName = categoryMap[b.categoryId]?.name ?: "Category"
                    val spentPaise = thisMonthTxs
                        .filter { it.categoryId == b.categoryId && it.transactionType == TransactionType.EXPENSE }
                        .sumOf { it.amountMinorUnits }
                    val remainingPaise = b.amountMinorUnits - spentPaise
                    val pct = if (b.amountMinorUnits > 0) ((spentPaise * 100) / b.amountMinorUnits).toInt() else 0
                    BudgetItemData(
                        categoryName = catName,
                        limitAmount = Money.fromPaise(b.amountMinorUnits),
                        spentAmount = Money.fromPaise(spentPaise),
                        remainingAmount = Money.fromPaise(remainingPaise),
                        percentUsed = pct,
                        isOverBudget = spentPaise > b.amountMinorUnits
                    )
                }

                val card = FinancialInsightCard.BudgetStatusCard(budgetItems)
                val budgetText = if (budgetItems.isEmpty()) {
                    "No budgets currently configured."
                } else {
                    budgetItems.joinToString("\n") { b ->
                        "- ${b.categoryName}: Spent ${b.spentAmount.format()} of ${b.limitAmount.format()} (${b.percentUsed}% used, remaining: ${b.remainingAmount.format()})${if (b.isOverBudget) " [OVER BUDGET!]" else ""}"
                    }
                }

                val summary = """
                    FACTS (Budget Status for This Month):
                    $budgetText
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.SavingsGoals -> {
                val goalItems = goals.map { g ->
                    val pct = if (g.targetAmountMinorUnits > 0) {
                        ((g.currentAmountMinorUnits * 100) / g.targetAmountMinorUnits).toInt().coerceIn(0, 100)
                    } else 0
                    val targetDateStr = g.targetDate?.let { SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(it)) }
                    GoalItemData(
                        goalName = g.name,
                        targetAmount = Money.fromPaise(g.targetAmountMinorUnits),
                        currentAmount = Money.fromPaise(g.currentAmountMinorUnits),
                        percentComplete = pct,
                        targetDateFormatted = targetDateStr
                    )
                }

                val card = FinancialInsightCard.SavingsGoalsCard(goalItems)
                val goalsText = if (goalItems.isEmpty()) {
                    "No savings goals set yet."
                } else {
                    goalItems.joinToString("\n") { g ->
                        "- ${g.goalName}: ${g.currentAmount.format()} saved towards ${g.targetAmount.format()} (${g.percentComplete}% complete)${if (g.targetDateFormatted != null) ", Target: ${g.targetDateFormatted}" else ""}"
                    }
                }

                val summary = """
                    FACTS (Active Savings Goals):
                    $goalsText
                    - Total Current Account Balance: ${totalBalance.format()}
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.TopMerchants -> {
                val expenseTxs = thisMonthTxs.filter { it.transactionType == TransactionType.EXPENSE && it.merchant.isNotBlank() }
                val merchantMap = expenseTxs.groupBy { it.merchant.trim() }
                    .map { (name, list) ->
                        val total = list.sumOf { it.amountMinorUnits }
                        Pair(name, Pair(total, list.size))
                    }
                    .sortedByDescending { it.second.first }
                    .take(5)

                val items = merchantMap.mapIndexed { index, pair ->
                    MerchantSpendItem(
                        rank = index + 1,
                        merchant = pair.first,
                        totalSpent = Money.fromPaise(pair.second.first),
                        transactionCount = pair.second.second
                    )
                }

                val card = FinancialInsightCard.TopMerchantsCard(items)
                val merchantsText = if (items.isEmpty()) {
                    "No merchant spending data recorded this month."
                } else {
                    items.joinToString("\n") { m ->
                        "#${m.rank} ${m.merchant}: ${m.totalSpent.format()} (${m.transactionCount} transactions)"
                    }
                }

                val summary = """
                    FACTS (Top Expense Merchants This Month):
                    $merchantsText
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.RecentTransactions -> {
                val recent = allTransactions.take(8).map { tx ->
                    val catName = categoryMap[tx.categoryId]?.name ?: "General"
                    val isExp = tx.transactionType == TransactionType.EXPENSE
                    RecentTxItemData(
                        merchant = tx.merchant.ifBlank { tx.description.ifBlank { "Transaction" } },
                        categoryName = catName,
                        amount = Money.fromPaise(tx.amountMinorUnits),
                        isExpense = isExp,
                        dateFormatted = dateFormat.format(Date(tx.transactionDate))
                    )
                }

                val card = FinancialInsightCard.RecentTransactionsCard(recent)
                val txsText = if (recent.isEmpty()) {
                    "No transactions recorded yet."
                } else {
                    recent.joinToString("\n") { tx ->
                        "- ${tx.dateFormatted}: ${tx.merchant} (${tx.categoryName}) -> ${if (tx.isExpense) "-" else "+"}${tx.amount.format()}"
                    }
                }

                val summary = """
                    FACTS (Recent Transactions):
                    $txsText
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.AffordabilityCheck -> {
                val itemCost = Money.fromPaise(intent.amountPaise)
                val availableBalance = totalBalance
                val surplus = Money.fromPaise(thisMonthSurplusPaise)

                // Retrieve upcoming obligations for the next 30 days
                val pendingPayments = try {
                    database.obligationPaymentDao().getAllPendingPaymentsSync()
                } catch (_: Exception) {
                    emptyList()
                }
                val in30Days = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)
                val upcomingIn30Days = pendingPayments.filter { it.dueDate <= in30Days }
                val upcomingCommitmentsPaise = upcomingIn30Days.sumOf { it.amountDueMinorUnits }
                val upcomingCommitments = Money.fromPaise(upcomingCommitmentsPaise)

                val emergencyBufferPaise = 500000L // ₹5,000 reserve
                val netFreeCashPaise = availableBalance.minorUnits - upcomingCommitmentsPaise - emergencyBufferPaise
                val canAfford = netFreeCashPaise >= intent.amountPaise

                val remainingBalance = availableBalance.minorUnits - intent.amountPaise - upcomingCommitmentsPaise

                val recommendation = when {
                    canAfford -> {
                        "Yes! You can comfortably afford this ${intent.itemName} for ${itemCost.format()}. Even after paying upcoming bills (${upcomingCommitments.format()}) and holding a ₹5,000 buffer, you still have ${Money.fromPaise(remainingBalance).format()} remaining."
                    }
                    availableBalance.minorUnits >= intent.amountPaise -> {
                        "Caution: You have enough cash right now (${availableBalance.format()}), but you have ${upcomingCommitments.format()} in upcoming bills due soon. Buying this could create a cash crunch."
                    }
                    else -> {
                        "Not recommended right now. Your available balance is ${availableBalance.format()}, which is less than the item cost of ${itemCost.format()}."
                    }
                }

                val card = FinancialInsightCard.AffordabilityCard(
                    itemName = intent.itemName,
                    itemCost = itemCost,
                    totalAvailableBalance = availableBalance,
                    monthlySurplus = surplus,
                    isAffordable = canAfford,
                    recommendation = recommendation
                )

                val summary = """
                    FACTS (Affordability Check for '${intent.itemName}'):
                    - Requested Item Cost: ${itemCost.format()}
                    - Total Current Balance: ${availableBalance.format()}
                    - Upcoming 30-Day Commitments: ${upcomingCommitments.format()}
                    - Emergency Buffer: ₹5,000
                    - Net Discretionary Cash: ${Money.fromPaise(netFreeCashPaise.coerceAtLeast(0L)).format()}
                    - Safe to buy: $canAfford
                    - Analysis: $recommendation
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.UpcomingBills -> {
                val pendingPayments = try {
                    database.obligationPaymentDao().getAllPendingPaymentsSync()
                } catch (_: Exception) {
                    emptyList()
                }
                val obligations = try {
                    database.obligationDao().getActiveObligations().first()
                } catch (_: Exception) {
                    emptyList()
                }
                val obligationMap = obligations.associateBy { it.id }

                val in7Days = System.currentTimeMillis() + (7L * 24 * 60 * 60 * 1000)
                val upcoming7d = pendingPayments.filter { it.dueDate <= in7Days }

                val items = upcoming7d.map { p ->
                    val obl = obligationMap[p.obligationId]
                    ObligationItemData(
                        name = obl?.name ?: "Bill",
                        amount = Money.fromPaise(p.amountDueMinorUnits),
                        dueDateFormatted = dateFormat.format(Date(p.dueDate)),
                        status = p.status.name,
                        type = obl?.type?.name ?: "BILL"
                    )
                }

                val totalDue = Money.fromPaise(upcoming7d.sumOf { it.amountDueMinorUnits })
                val overdue = pendingPayments.filter { it.status == com.nexora.finance.domain.obligation.model.PaymentStatus.OVERDUE }
                val overdueTotal = Money.fromPaise(overdue.sumOf { it.amountDueMinorUnits })

                val card = FinancialInsightCard.ObligationsSummaryCard(
                    upcomingTotal = totalDue,
                    overdueTotal = overdueTotal,
                    overdueCount = overdue.size,
                    upcomingCount = upcoming7d.size,
                    monthlyCommitmentsTotal = Money.fromPaise(obligations.sumOf { it.amountMinorUnits }),
                    items = items
                )

                val summary = """
                    FACTS (Upcoming Bills & Obligations):
                    - Bills due in next 7 days: ${upcoming7d.size} items, total: ${totalDue.format()}
                    - Overdue payments: ${overdue.size} items, total: ${overdueTotal.format()}
                    - Next upcoming items:
                    ${items.joinToString("\n") { "  * ${it.name}: ${it.amount.format()} due on ${it.dueDateFormatted} (${it.status})" }}
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.NextLoanEmi -> {
                val obligations = try {
                    database.obligationDao().getActiveObligations().first()
                } catch (_: Exception) {
                    emptyList()
                }
                val loans = obligations.filter { it.type == com.nexora.finance.domain.obligation.model.ObligationType.LOAN_EMI }

                if (loans.isNotEmpty()) {
                    val loan = loans.first()
                    val emi = Money.fromPaise(loan.emiAmountMinorUnits ?: loan.amountMinorUnits)
                    val outstanding = Money.fromPaise(loan.outstandingPrincipalMinorUnits ?: loan.amountMinorUnits)
                    val card = FinancialInsightCard.LoanDetailsCard(
                        loanName = loan.name,
                        loanType = loan.loanType?.name ?: "PERSONAL",
                        monthlyEmi = emi,
                        outstandingBalance = outstanding,
                        remainingMonths = loan.remainingTenureMonths ?: loan.totalTenureMonths ?: 12,
                        annualRate = loan.annualInterestRate ?: 0.0
                    )
                    val summary = """
                        FACTS (Loan & EMI Details):
                        - Active Loans Tracked: ${loans.size}
                        - Primary Loan: ${loan.name} (${loan.loanType})
                        - Monthly EMI: ${emi.format()}
                        - Outstanding Principal: ${outstanding.format()}
                        - Remaining Tenure: ${loan.remainingTenureMonths ?: 12} months
                        - Annual Interest Rate: ${loan.annualInterestRate ?: 0.0}%
                        - Next Due Date: ${dateFormat.format(Date(loan.dueDate))}
                    """.trimIndent()
                    GroundedFinancialContext(summary, card, intent)
                } else {
                    val summary = "FACTS: You currently have no active loans or EMIs recorded in Nexora Finance."
                    GroundedFinancialContext(summary, null, intent)
                }
            }

            is FinancialIntent.CreditCardBalances -> {
                val obligations = try {
                    database.obligationDao().getActiveObligations().first()
                } catch (_: Exception) {
                    emptyList()
                }
                val cards = obligations.filter { it.type == com.nexora.finance.domain.obligation.model.ObligationType.CREDIT_CARD }

                if (cards.isNotEmpty()) {
                    val cardItem = cards.first()
                    val balPaise = cardItem.statementBalanceMinorUnits ?: cardItem.amountMinorUnits
                    val limitPaise = cardItem.creditLimitMinorUnits ?: (balPaise * 2)
                    val util = if (limitPaise > 0) ((balPaise.toDouble() / limitPaise.toDouble()) * 100).toInt() else 0

                    val card = FinancialInsightCard.CreditCardSummaryCard(
                        cardName = cardItem.name,
                        statementBalance = Money.fromPaise(balPaise),
                        creditLimit = Money.fromPaise(limitPaise),
                        utilizationPercent = util,
                        dueDateFormatted = dateFormat.format(Date(cardItem.dueDate)),
                        minimumDue = Money.fromPaise(cardItem.minimumDueMinorUnits ?: (balPaise / 20))
                    )
                    val summary = """
                        FACTS (Credit Card Obligations):
                        - Card: ${cardItem.name}
                        - Statement Balance Due: ${Money.fromPaise(balPaise).format()}
                        - Credit Limit: ${Money.fromPaise(limitPaise).format()}
                        - Credit Utilization Ratio: $util% (${if (util > 30) "Warning: high utilization" else "Healthy"})
                        - Payment Due Date: ${dateFormat.format(Date(cardItem.dueDate))}
                        - Minimum Amount Due: ${Money.fromPaise(cardItem.minimumDueMinorUnits ?: (balPaise / 20)).format()}
                    """.trimIndent()
                    GroundedFinancialContext(summary, card, intent)
                } else {
                    val summary = "FACTS: You have no credit card statements tracked in Nexora Finance."
                    GroundedFinancialContext(summary, null, intent)
                }
            }

            is FinancialIntent.SubscriptionsList, is FinancialIntent.ObligationsSummary -> {
                val obligations = try {
                    database.obligationDao().getActiveObligations().first()
                } catch (_: Exception) {
                    emptyList()
                }
                val totalMonthly = Money.fromPaise(obligations.sumOf { it.amountMinorUnits })
                val items = obligations.map { obl ->
                    ObligationItemData(
                        name = obl.name,
                        amount = Money.fromPaise(obl.amountMinorUnits),
                        dueDateFormatted = dateFormat.format(Date(obl.dueDate)),
                        status = obl.status.name,
                        type = obl.type.name
                    )
                }
                val card = FinancialInsightCard.ObligationsSummaryCard(
                    upcomingTotal = totalMonthly,
                    overdueTotal = Money.zero(),
                    overdueCount = 0,
                    upcomingCount = obligations.size,
                    monthlyCommitmentsTotal = totalMonthly,
                    items = items
                )
                val summary = """
                    FACTS (Active Commitments & Subscriptions):
                    - Total Monthly Commitments: ${totalMonthly.format()}
                    - Active Commitments (${obligations.size}):
                    ${items.joinToString("\n") { "  * ${it.name} (${it.type}): ${it.amount.format()} / month" }}
                """.trimIndent()
                GroundedFinancialContext(summary, card, intent)
            }

            is FinancialIntent.AccountBalances -> {
                val accountsText = accounts.joinToString("\n") { acc ->
                    "- ${acc.name} (${acc.accountType}): ${Money.fromPaise(acc.currentBalanceMinorUnits).format()}"
                }
                val summary = """
                    FACTS (Account Balances):
                    - Total Net Balance: ${totalBalance.format()}
                    $accountsText
                """.trimIndent()

                GroundedFinancialContext(summary, null, intent)
            }

            is FinancialIntent.GeneralFinancialSummary, is FinancialIntent.Unknown -> {
                val topCat = thisMonthTxs.filter { it.transactionType == TransactionType.EXPENSE }
                    .groupBy { it.categoryId }
                    .maxByOrNull { it.value.sumOf { tx -> tx.amountMinorUnits } }
                    ?.let { categoryMap[it.key]?.name } ?: "None"

                val card = FinancialInsightCard.MonthlyOverviewCard(
                    totalIncome = Money.fromPaise(thisMonthIncomePaise),
                    totalExpense = Money.fromPaise(thisMonthExpensePaise),
                    netCashFlow = Money.fromPaise(thisMonthSurplusPaise),
                    savingsRate = thisMonthSavingsRate,
                    topCategory = topCat,
                    periodName = "This Month"
                )

                val summary = """
                    FACTS (General Financial Snapshot):
                    - Total Tracked Balance: ${totalBalance.format()} across ${accounts.size} account(s)
                    - This Month Income: ${Money.fromPaise(thisMonthIncomePaise).format()}
                    - This Month Expenses: ${Money.fromPaise(thisMonthExpensePaise).format()}
                    - Net Cash Flow: ${Money.fromPaise(thisMonthSurplusPaise).format()}
                    - Savings Rate: $thisMonthSavingsRate%
                    - Largest Spending Category: $topCat
                    - Active Budgets: ${budgets.size} configured
                    - Savings Goals: ${goals.size} active
                """.trimIndent()

                GroundedFinancialContext(summary, card, intent)
            }
        }
    }

    private fun getMonthBounds(monthOffset: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis

        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        return Pair(start, end)
    }
}

