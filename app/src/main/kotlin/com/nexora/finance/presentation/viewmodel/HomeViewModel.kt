package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class HomeUiState(
    val totalBalance: Money = Money.zero(),
    val monthlyIncome: Money = Money.zero(),
    val monthlyExpense: Money = Money.zero(),
    val netSavings: Money = Money.zero(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val pendingSuggestions: List<TransactionSuggestionEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val upcomingObligationsCount: Int = 0,
    val upcomingObligationsTotal: Money = Money.zero(),
    val hasOverdueObligations: Boolean = false,
    val isLoading: Boolean = true
)

class HomeViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val transactionRepo = app.transactionRepository
    private val accountRepo = app.accountRepository
    private val categoryRepo = app.categoryRepository
    private val suggestionRepo = app.suggestionRepository

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadDashboardData()
    }

    private fun loadDashboardData() {
        viewModelScope.launch {
            combine(
                accountRepo.getAllAccountsFlow(),
                transactionRepo.getAllTransactionsFlow(),
                suggestionRepo.getPendingSuggestionsFlow(),
                categoryRepo.getAllCategoriesFlow(),
                app.obligationRepository.pendingPayments
            ) { accounts, transactions, suggestions, categories, pendingPayments ->
                // 1. Total Balance across all accounts
                val totalBalancePaise = accounts.sumOf { it.currentBalanceMinorUnits }

                // 2. Compute current month's start timestamp
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val monthStart = cal.timeInMillis

                val monthTransactions = transactions.filter { it.transactionDate >= monthStart }
                val monthIncomePaise = monthTransactions
                    .filter { it.transactionType == TransactionType.INCOME }
                    .sumOf { it.amountMinorUnits }

                val monthExpensePaise = monthTransactions
                    .filter { it.transactionType == TransactionType.EXPENSE }
                    .sumOf { it.amountMinorUnits }

                val netSavingsPaise = monthIncomePaise - monthExpensePaise

                val upcoming7d = pendingPayments.filter {
                    val days = com.nexora.finance.domain.obligation.calculator.ObligationDateHelper.daysUntilDue(it.dueDate)
                    days in 0..7
                }
                val hasOverdue = pendingPayments.any { it.status == com.nexora.finance.domain.obligation.model.PaymentStatus.OVERDUE }

                HomeUiState(
                    totalBalance = Money.fromPaise(totalBalancePaise),
                    monthlyIncome = Money.fromPaise(monthIncomePaise),
                    monthlyExpense = Money.fromPaise(monthExpensePaise),
                    netSavings = Money.fromPaise(netSavingsPaise),
                    recentTransactions = transactions.take(8),
                    pendingSuggestions = suggestions,
                    accounts = accounts,
                    categories = categories,
                    upcomingObligationsCount = upcoming7d.size,
                    upcomingObligationsTotal = Money.fromPaise(upcoming7d.sumOf { it.amountDueMinorUnits }),
                    hasOverdueObligations = hasOverdue,
                    isLoading = false
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun confirmSuggestion(
        suggestion: TransactionSuggestionEntity,
        accountId: String,
        categoryId: String,
        amountMinorUnits: Long,
        merchant: String,
        type: TransactionType,
        date: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            suggestionRepo.confirmSuggestion(
                suggestion = suggestion,
                finalAccountId = accountId,
                finalCategoryId = categoryId,
                finalAmountMinorUnits = amountMinorUnits,
                finalMerchant = merchant,
                finalType = type,
                finalDate = date
            )
        }
    }

    fun dismissSuggestion(suggestionId: String) {
        viewModelScope.launch {
            suggestionRepo.dismissSuggestion(suggestionId)
        }
    }

    fun dismissAllSuggestions() {
        viewModelScope.launch {
            suggestionRepo.dismissAllPending()
        }
    }

    fun createQuickTransaction(
        accountId: String,
        categoryId: String,
        amountPaise: Long,
        merchant: String,
        type: TransactionType,
        description: String = "",
        destinationAccountId: String? = null
    ) {
        viewModelScope.launch {
            val transaction = TransactionEntity(
                id = UUID.randomUUID().toString(),
                accountId = accountId,
                destinationAccountId = destinationAccountId,
                categoryId = categoryId,
                amountMinorUnits = amountPaise,
                transactionType = type,
                merchant = merchant,
                description = description,
                transactionDate = System.currentTimeMillis()
            )
            transactionRepo.createTransaction(transaction)
        }
    }
}

