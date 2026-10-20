package com.nexora.finance.ai.domain

import com.nexora.finance.core.model.Money

sealed class FinancialInsightCard {
    data class MonthlyOverviewCard(
        val totalIncome: Money,
        val totalExpense: Money,
        val netCashFlow: Money,
        val savingsRate: Int,
        val topCategory: String,
        val periodName: String
    ) : FinancialInsightCard()

    data class BudgetStatusCard(
        val items: List<BudgetItemData>
    ) : FinancialInsightCard()

    data class SavingsGoalsCard(
        val items: List<GoalItemData>
    ) : FinancialInsightCard()

    data class RecentTransactionsCard(
        val items: List<RecentTxItemData>
    ) : FinancialInsightCard()

    data class AffordabilityCard(
        val itemName: String,
        val itemCost: Money,
        val totalAvailableBalance: Money,
        val monthlySurplus: Money,
        val isAffordable: Boolean,
        val recommendation: String
    ) : FinancialInsightCard()

    data class TopMerchantsCard(
        val merchants: List<MerchantSpendItem>
    ) : FinancialInsightCard()

    data class ObligationsSummaryCard(
        val upcomingTotal: Money,
        val overdueTotal: Money,
        val overdueCount: Int,
        val upcomingCount: Int,
        val monthlyCommitmentsTotal: Money,
        val items: List<ObligationItemData>
    ) : FinancialInsightCard()

    data class LoanDetailsCard(
        val loanName: String,
        val loanType: String,
        val monthlyEmi: Money,
        val outstandingBalance: Money,
        val remainingMonths: Int,
        val annualRate: Double
    ) : FinancialInsightCard()

    data class CreditCardSummaryCard(
        val cardName: String,
        val statementBalance: Money,
        val creditLimit: Money,
        val utilizationPercent: Int,
        val dueDateFormatted: String,
        val minimumDue: Money
    ) : FinancialInsightCard()
}

data class ObligationItemData(
    val name: String,
    val amount: Money,
    val dueDateFormatted: String,
    val status: String,
    val type: String
)

data class BudgetItemData(
    val categoryName: String,
    val limitAmount: Money,
    val spentAmount: Money,
    val remainingAmount: Money,
    val percentUsed: Int,
    val isOverBudget: Boolean
)

data class GoalItemData(
    val goalName: String,
    val targetAmount: Money,
    val currentAmount: Money,
    val percentComplete: Int,
    val targetDateFormatted: String?
)

data class RecentTxItemData(
    val merchant: String,
    val categoryName: String,
    val amount: Money,
    val isExpense: Boolean,
    val dateFormatted: String
)

data class MerchantSpendItem(
    val rank: Int,
    val merchant: String,
    val totalSpent: Money,
    val transactionCount: Int
)

