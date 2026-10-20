package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TransactionsUiState(
    val transactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedType: TransactionType? = null,
    val selectedAccountId: String? = null,
    val selectedCategoryId: String? = null,
    val isLoading: Boolean = true
)

class TransactionsViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val transactionRepo = app.transactionRepository
    private val accountRepo = app.accountRepository
    private val categoryRepo = app.categoryRepository

    private val _uiState = MutableStateFlow(TransactionsUiState())
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    init {
        loadTransactions()
    }

    private fun loadTransactions() {
        viewModelScope.launch {
            combine(
                transactionRepo.getAllTransactionsFlow(),
                accountRepo.getAllAccountsFlow(),
                categoryRepo.getAllCategoriesFlow()
            ) { txs, accounts, categories ->
                Triple(txs, accounts, categories)
            }.collect { (txs, accounts, categories) ->
                _uiState.value = _uiState.value.copy(
                    transactions = txs,
                    accounts = accounts,
                    categories = categories,
                    filteredTransactions = filterList(txs, _uiState.value),
                    isLoading = false
                )
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        val updated = _uiState.value.copy(searchQuery = query)
        _uiState.value = updated.copy(filteredTransactions = filterList(updated.transactions, updated))
    }

    fun onTypeFilterChange(type: TransactionType?) {
        val updated = _uiState.value.copy(selectedType = type)
        _uiState.value = updated.copy(filteredTransactions = filterList(updated.transactions, updated))
    }

    fun onAccountFilterChange(accountId: String?) {
        val updated = _uiState.value.copy(selectedAccountId = accountId)
        _uiState.value = updated.copy(filteredTransactions = filterList(updated.transactions, updated))
    }

    fun onCategoryFilterChange(categoryId: String?) {
        val updated = _uiState.value.copy(selectedCategoryId = categoryId)
        _uiState.value = updated.copy(filteredTransactions = filterList(updated.transactions, updated))
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            transactionRepo.deleteTransaction(transaction)
        }
    }

    fun createTransaction(
        accountId: String,
        categoryId: String,
        amountPaise: Long,
        merchant: String,
        type: TransactionType,
        description: String
    ) {
        viewModelScope.launch {
            val tx = TransactionEntity(
                id = java.util.UUID.randomUUID().toString(),
                accountId = accountId,
                categoryId = categoryId,
                amountMinorUnits = amountPaise,
                transactionType = type,
                merchant = merchant,
                description = description,
                transactionDate = System.currentTimeMillis()
            )
            transactionRepo.createTransaction(tx)
        }
    }

    private fun filterList(list: List<TransactionEntity>, state: TransactionsUiState): List<TransactionEntity> {
        return list.filter { tx ->
            val matchesQuery = state.searchQuery.isBlank() ||
                    tx.merchant.contains(state.searchQuery, ignoreCase = true) ||
                    tx.description.contains(state.searchQuery, ignoreCase = true)

            val matchesType = state.selectedType == null || tx.transactionType == state.selectedType
            val matchesAccount = state.selectedAccountId == null || tx.accountId == state.selectedAccountId
            val matchesCategory = state.selectedCategoryId == null || tx.categoryId == state.selectedCategoryId

            matchesQuery && matchesType && matchesAccount && matchesCategory
        }
    }
}

