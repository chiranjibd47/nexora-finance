package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.Money
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.data.local.entity.ObligationPaymentEntity
import com.nexora.finance.domain.obligation.calculator.ObligationDateHelper
import com.nexora.finance.domain.obligation.model.AmortizationSummary
import com.nexora.finance.domain.obligation.model.CashFlowWarning
import com.nexora.finance.domain.obligation.model.DueFilterPeriod
import com.nexora.finance.domain.obligation.model.ObligationStatus
import com.nexora.finance.domain.obligation.model.ObligationType
import com.nexora.finance.domain.obligation.model.PaymentStatus
import com.nexora.finance.domain.obligation.model.PrepaymentResult
import com.nexora.finance.domain.obligation.model.RecurringSuggestion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ObligationTab(val label: String) {
    OVERVIEW("Overview"),
    LOANS("Loans / EMIs"),
    CREDIT_CARDS("Credit Cards"),
    BILLS("Bills & Subs"),
    CALENDAR("Calendar")
}

data class ObligationsUiState(
    val obligations: List<ObligationEntity> = emptyList(),
    val payments: List<ObligationPaymentEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val selectedTab: ObligationTab = ObligationTab.OVERVIEW,
    val selectedPeriod: DueFilterPeriod = DueFilterPeriod.DAYS_30,
    val cashFlowWarning: CashFlowWarning? = null,
    val recurringSuggestions: List<RecurringSuggestion> = emptyList(),
    val activeAmortizationSummary: AmortizationSummary? = null,
    val selectedLoanForDetails: ObligationEntity? = null,
    val prepaymentSimulationResult: PrepaymentResult? = null,
    val selectedCalendarDateMillis: Long = System.currentTimeMillis(),
    val isLoading: Boolean = false
) {
    // Computed dashboard metrics
    val overduePayments: List<ObligationPaymentEntity>
        get() = payments.filter { it.status == PaymentStatus.OVERDUE }

    val totalOverdueAmount: Money
        get() = Money.fromPaise(overduePayments.sumOf { it.amountDueMinorUnits })

    val upcomingInSelectedPeriod: List<ObligationPaymentEntity>
        get() {
            val maxDays = selectedPeriod.days
            return payments.filter { payment ->
                val days = ObligationDateHelper.daysUntilDue(payment.dueDate)
                if (maxDays == 0) days == 0L else days in 0..maxDays
            }
        }

    val totalDueInSelectedPeriod: Money
        get() = Money.fromPaise(upcomingInSelectedPeriod.sumOf { it.amountDueMinorUnits })

    val monthlyCommitmentsTotal: Money
        get() {
            val active = obligations.filter { it.status == ObligationStatus.ACTIVE }
            return Money.fromPaise(active.sumOf { it.amountMinorUnits })
        }

    val nextUpcomingPayment: ObligationPaymentEntity?
        get() = payments.filter { it.status != PaymentStatus.PAID && it.status != PaymentStatus.SKIPPED }
            .minByOrNull { it.dueDate }
}

class ObligationsViewModel(
    private val app: NexoraApplication = NexoraApplication.instance
) : ViewModel() {

    private val repository = app.obligationRepository
    private val accountRepository = app.accountRepository
    private val categoryRepository = app.categoryRepository

    private val _selectedTab = MutableStateFlow(ObligationTab.OVERVIEW)
    private val _selectedPeriod = MutableStateFlow(DueFilterPeriod.DAYS_30)
    private val _cashFlowWarning = MutableStateFlow<CashFlowWarning?>(null)
    private val _recurringSuggestions = MutableStateFlow<List<RecurringSuggestion>>(emptyList())
    private val _selectedLoan = MutableStateFlow<ObligationEntity?>(null)
    private val _activeAmortization = MutableStateFlow<AmortizationSummary?>(null)
    private val _prepaymentResult = MutableStateFlow<PrepaymentResult?>(null)
    private val _selectedCalendarDate = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<ObligationsUiState> = combine(
        repository.allObligations,
        repository.pendingPayments,
        categoryRepository.getAllCategoriesFlow(),
        accountRepository.getAllAccountsFlow(),
        _selectedTab,
        _selectedPeriod,
        _cashFlowWarning,
        _recurringSuggestions,
        _selectedLoan,
        _activeAmortization,
        _prepaymentResult,
        _selectedCalendarDate
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val obligations = args[0] as List<ObligationEntity>
        @Suppress("UNCHECKED_CAST")
        val payments = args[1] as List<ObligationPaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = args[2] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val accounts = args[3] as List<AccountEntity>
        val tab = args[4] as ObligationTab
        val period = args[5] as DueFilterPeriod
        val warning = args[6] as? CashFlowWarning
        @Suppress("UNCHECKED_CAST")
        val suggestions = args[7] as List<RecurringSuggestion>
        val selectedLoan = args[8] as? ObligationEntity
        val amortization = args[9] as? AmortizationSummary
        val prepayment = args[10] as? PrepaymentResult
        val calendarDate = args[11] as Long

        ObligationsUiState(
            obligations = obligations,
            payments = payments,
            categories = categories,
            accounts = accounts,
            selectedTab = tab,
            selectedPeriod = period,
            cashFlowWarning = warning,
            recurringSuggestions = suggestions,
            selectedLoanForDetails = selectedLoan,
            activeAmortizationSummary = amortization,
            prepaymentSimulationResult = prepayment,
            selectedCalendarDateMillis = calendarDate,
            isLoading = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ObligationsUiState(isLoading = true)
    )

    init {
        refreshAnalytics()
    }

    fun refreshAnalytics() {
        viewModelScope.launch {
            val warning = repository.calculateCashFlowWarning()
            _cashFlowWarning.value = warning

            val suggestions = repository.detectRecurringSuggestions()
            _recurringSuggestions.value = suggestions
        }
    }

    fun setSelectedTab(tab: ObligationTab) {
        _selectedTab.value = tab
    }

    fun setSelectedPeriod(period: DueFilterPeriod) {
        _selectedPeriod.value = period
    }

    fun setSelectedCalendarDate(dateMillis: Long) {
        _selectedCalendarDate.value = dateMillis
    }

    fun createObligation(obligation: ObligationEntity) {
        viewModelScope.launch {
            repository.createObligation(obligation)
            refreshAnalytics()
        }
    }

    fun updateObligation(obligation: ObligationEntity) {
        viewModelScope.launch {
            repository.updateObligation(obligation)
            refreshAnalytics()
        }
    }

    fun deleteObligation(obligationId: String) {
        viewModelScope.launch {
            repository.deleteObligation(obligationId)
            if (_selectedLoan.value?.id == obligationId) {
                _selectedLoan.value = null
                _activeAmortization.value = null
            }
            refreshAnalytics()
        }
    }

    fun togglePauseResume(obligation: ObligationEntity) {
        viewModelScope.launch {
            val newStatus = if (obligation.status == ObligationStatus.ACTIVE) {
                ObligationStatus.PAUSED
            } else {
                ObligationStatus.ACTIVE
            }
            repository.setObligationStatus(obligation.id, newStatus)
            refreshAnalytics()
        }
    }

    fun markPaymentPaid(
        paymentId: String,
        createExpense: Boolean = true,
        paymentAccountId: String? = null
    ) {
        viewModelScope.launch {
            repository.markPaymentAsPaid(
                paymentId = paymentId,
                paidDateMillis = System.currentTimeMillis(),
                createExpenseTransaction = createExpense,
                paymentAccountId = paymentAccountId
            )
            refreshAnalytics()
        }
    }

    fun skipPayment(paymentId: String) {
        viewModelScope.launch {
            repository.skipPayment(paymentId)
            refreshAnalytics()
        }
    }

    fun acceptRecurringSuggestion(suggestion: RecurringSuggestion, accountId: String? = null) {
        viewModelScope.launch {
            val now = LocalDate.now(ZoneId.systemDefault())
            val targetDate = if (now.dayOfMonth <= suggestion.estimatedDayOfMonth) {
                now.withDayOfMonth(suggestion.estimatedDayOfMonth)
            } else {
                ObligationDateHelper.addMonthSafely(now, suggestion.estimatedDayOfMonth)
            }

            val dueMillis = targetDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

            val obligation = ObligationEntity(
                id = java.util.UUID.randomUUID().toString(),
                name = suggestion.merchant,
                type = ObligationType.SUBSCRIPTION,
                amountMinorUnits = suggestion.estimatedAmount.minorUnits,
                categoryId = suggestion.categoryId,
                accountId = accountId,
                dueDate = dueMillis,
                dayOfMonth = suggestion.estimatedDayOfMonth,
                recurrence = com.nexora.finance.domain.obligation.model.RecurrencePattern.MONTHLY,
                notes = "Auto-detected recurring subscription"
            )
            repository.createObligation(obligation)
            refreshAnalytics()
        }
    }

    fun selectLoanForAmortization(obligation: ObligationEntity?) {
        _selectedLoan.value = obligation
        _prepaymentResult.value = null
        if (obligation != null && obligation.type == ObligationType.LOAN_EMI) {
            viewModelScope.launch {
                val summary = repository.getAmortizationSummary(obligation.id)
                _activeAmortization.value = summary
            }
        } else {
            _activeAmortization.value = null
        }
    }

    fun simulatePrepayment(amountPaise: Long, reduceTenure: Boolean) {
        val loan = _selectedLoan.value ?: return
        viewModelScope.launch {
            val result = repository.simulatePrepayment(loan.id, amountPaise, reduceTenure)
            _prepaymentResult.value = result
        }
    }
}
