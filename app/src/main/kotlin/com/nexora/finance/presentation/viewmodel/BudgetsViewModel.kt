package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.entity.BudgetEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class BudgetWithProgress(
    val budget: BudgetEntity,
    val categoryName: String,
    val categoryColor: String,
    val spent: Money,
    val limit: Money,
    val progressPercentage: Float // 0.0 to 1.0+
)

data class BudgetsUiState(
    val budgets: List<BudgetWithProgress> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val isLoading: Boolean = true
)

class BudgetsViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val budgetRepo = app.budgetRepository
    private val goalRepo = app.savingsGoalRepository
    private val categoryRepo = app.categoryRepository
    private val transactionRepo = app.transactionRepository

    private val _uiState = MutableStateFlow(BudgetsUiState())
    val uiState: StateFlow<BudgetsUiState> = _uiState.asStateFlow()

    init {
        loadBudgetsAndGoals()
    }

    private fun loadBudgetsAndGoals() {
        viewModelScope.launch {
            combine(
                budgetRepo.getAllBudgetsFlow(),
                goalRepo.getAllGoalsFlow(),
                categoryRepo.getAllCategoriesFlow(),
                transactionRepo.getAllTransactionsFlow()
            ) { budgets, goals, categories, transactions ->
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val monthStart = cal.timeInMillis

                val currentMonthExpenses = transactions.filter {
                    it.transactionDate >= monthStart && it.transactionType == TransactionType.EXPENSE
                }

                val budgetsWithProgress = budgets.map { b ->
                    val cat = categories.find { it.id == b.categoryId }
                    val catExpenses = currentMonthExpenses.filter { it.categoryId == b.categoryId }
                        .sumOf { it.amountMinorUnits }

                    val progress = if (b.amountMinorUnits > 0) {
                        (catExpenses.toFloat() / b.amountMinorUnits.toFloat()).coerceAtLeast(0f)
                    } else 0f

                    BudgetWithProgress(
                        budget = b,
                        categoryName = cat?.name ?: "General",
                        categoryColor = cat?.colorHex ?: "#757575",
                        spent = Money.fromPaise(catExpenses),
                        limit = Money.fromPaise(b.amountMinorUnits),
                        progressPercentage = progress
                    )
                }

                BudgetsUiState(
                    budgets = budgetsWithProgress,
                    goals = goals,
                    categories = categories,
                    isLoading = false
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun addOrUpdateBudget(categoryId: String, limitPaise: Long) {
        viewModelScope.launch {
            val budget = BudgetEntity(
                id = UUID.randomUUID().toString(),
                categoryId = categoryId,
                amountMinorUnits = limitPaise
            )
            budgetRepo.saveBudget(budget)
        }
    }

    fun addSavingsGoal(name: String, targetAmountPaise: Long, targetDate: Long? = null) {
        viewModelScope.launch {
            val goal = SavingsGoalEntity(
                id = UUID.randomUUID().toString(),
                name = name,
                targetAmountMinorUnits = targetAmountPaise,
                targetDate = targetDate
            )
            goalRepo.saveGoal(goal)
        }
    }

    fun contributeToGoal(goalId: String, amountPaise: Long) {
        viewModelScope.launch {
            goalRepo.contributeToGoal(goalId, amountPaise)
        }
    }
}

