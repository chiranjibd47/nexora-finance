package com.nexora.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.finance.NexoraApplication
import com.nexora.finance.core.model.Money
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AnalyticsPeriod(val displayName: String) {
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    ALL_TIME("All Time")
}

data class CategorySpending(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val totalSpent: Money,
    val percentage: Float
)

data class DailySpending(
    val dayLabel: String,
    val amountMinorUnits: Long,
    val percentageOfMax: Float
)

data class MerchantSpending(
    val merchant: String,
    val totalSpent: Money,
    val transactionCount: Int,
    val percentageOfExpenses: Float
)

data class AnalyticsUiState(
    val totalExpense: Money = Money.zero(),
    val totalIncome: Money = Money.zero(),
    val netCashFlow: Money = Money.zero(),
    val savingsRate: Int = 0,
    val categorySpending: List<CategorySpending> = emptyList(),
    val dailySpending: List<DailySpending> = emptyList(),
    val topMerchants: List<MerchantSpending> = emptyList(),
    val selectedPeriod: AnalyticsPeriod = AnalyticsPeriod.THIS_MONTH,
    val isLoading: Boolean = true
)

class AnalyticsViewModel : ViewModel() {

    private val app = NexoraApplication.instance
    private val transactionRepo = app.transactionRepository
    private val categoryRepo = app.categoryRepository

    private val _selectedPeriod = MutableStateFlow(AnalyticsPeriod.THIS_MONTH)
    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        loadAnalytics()
    }

    fun setPeriod(period: AnalyticsPeriod) {
        _selectedPeriod.value = period
    }

    private fun loadAnalytics() {
        viewModelScope.launch {
            combine(
                transactionRepo.getAllTransactionsFlow(),
                categoryRepo.getAllCategoriesFlow(),
                _selectedPeriod
            ) { transactions, categories, period ->
                calculateAnalytics(transactions, categories, period)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun calculateAnalytics(
        allTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        period: AnalyticsPeriod
    ): AnalyticsUiState {
        val (startTime, endTime) = computeDateRange(period)

        val filteredTxs = allTransactions.filter { tx ->
            tx.transactionDate in startTime..endTime
        }

        val incomePaise = filteredTxs
            .filter { it.transactionType == TransactionType.INCOME }
            .sumOf { it.amountMinorUnits }

        val expenseTxs = filteredTxs.filter { it.transactionType == TransactionType.EXPENSE }
        val expensePaise = expenseTxs.sumOf { it.amountMinorUnits }

        val netCashFlowPaise = incomePaise - expensePaise

        val savingsRate = if (incomePaise > 0) {
            (((incomePaise - expensePaise).toDouble() / incomePaise.toDouble()) * 100)
                .toInt()
                .coerceIn(-100, 100)
        } else {
            0
        }

        val categoryMap = categories.associateBy { it.id }

        // Category breakdown
        val categoryBreakdown = expenseTxs.groupBy { it.categoryId }
            .map { (catId, txList) ->
                val catTotal = txList.sumOf { it.amountMinorUnits }
                val catObj = categoryMap[catId]
                val pct = if (expensePaise > 0) (catTotal.toFloat() / expensePaise.toFloat()) * 100f else 0f

                CategorySpending(
                    categoryId = catId,
                    categoryName = catObj?.name ?: "Other",
                    colorHex = catObj?.colorHex ?: "#757575",
                    totalSpent = Money.fromPaise(catTotal),
                    percentage = pct
                )
            }.sortedByDescending { it.totalSpent.minorUnits }

        // Daily spending (last 7 days or current week)
        val dailyList = computeDailySpending(expenseTxs)

        // Top merchants
        val topMerchantsList = expenseTxs
            .filter { it.merchant.isNotBlank() }
            .groupBy { it.merchant.trim() }
            .map { (merchant, txList) ->
                val spent = txList.sumOf { it.amountMinorUnits }
                val pct = if (expensePaise > 0) (spent.toFloat() / expensePaise.toFloat()) * 100f else 0f
                MerchantSpending(
                    merchant = merchant,
                    totalSpent = Money.fromPaise(spent),
                    transactionCount = txList.size,
                    percentageOfExpenses = pct
                )
            }
            .sortedByDescending { it.totalSpent.minorUnits }
            .take(5)

        return AnalyticsUiState(
            totalExpense = Money.fromPaise(expensePaise),
            totalIncome = Money.fromPaise(incomePaise),
            netCashFlow = Money.fromPaise(netCashFlowPaise),
            savingsRate = savingsRate,
            categorySpending = categoryBreakdown,
            dailySpending = dailyList,
            topMerchants = topMerchantsList,
            selectedPeriod = period,
            isLoading = false
        )
    }

    private fun computeDateRange(period: AnalyticsPeriod): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        return when (period) {
            AnalyticsPeriod.THIS_WEEK -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            AnalyticsPeriod.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            AnalyticsPeriod.LAST_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val thisMonthStart = cal.timeInMillis

                cal.add(Calendar.MONTH, -1)
                val lastMonthStart = cal.timeInMillis
                Pair(lastMonthStart, thisMonthStart - 1)
            }
            AnalyticsPeriod.ALL_TIME -> {
                Pair(0L, Long.MAX_VALUE)
            }
        }
    }

    private fun computeDailySpending(expenseTxs: List<TransactionEntity>): List<DailySpending> {
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val cal = Calendar.getInstance()

        // Generate past 7 days (including today)
        val days = mutableListOf<Pair<String, Long>>()
        for (i in 6 downTo 0) {
            val c = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -i)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfDay = c.timeInMillis
            val endOfDay = startOfDay + 24 * 60 * 60 * 1000 - 1
            val label = dayFormat.format(Date(startOfDay))
            val spent = expenseTxs
                .filter { it.transactionDate in startOfDay..endOfDay }
                .sumOf { it.amountMinorUnits }
            days.add(Pair(label, spent))
        }

        val maxSpent = days.maxOfOrNull { it.second }?.takeIf { it > 0L } ?: 1L

        return days.map { (label, spent) ->
            DailySpending(
                dayLabel = label,
                amountMinorUnits = spent,
                percentageOfMax = (spent.toFloat() / maxSpent.toFloat()).coerceIn(0f, 1f)
            )
        }
    }
}
