package com.nexora.finance.domain.obligation.model

import com.nexora.finance.core.model.Money

enum class ObligationType {
    LOAN_EMI,
    CREDIT_CARD,
    BILL,
    SUBSCRIPTION
}

enum class ObligationStatus {
    ACTIVE,
    PAUSED,
    CANCELLED,
    COMPLETED
}

enum class PaymentStatus {
    UPCOMING,
    DUE_TODAY,
    OVERDUE,
    PAID,
    SKIPPED
}

enum class RecurrencePattern {
    DAILY,
    WEEKLY,
    MONTHLY,
    QUARTERLY,
    HALF_YEARLY,
    YEARLY,
    ONE_TIME
}

enum class LoanType {
    PERSONAL,
    HOME,
    VEHICLE,
    EDUCATION,
    OTHER
}

data class AmortizationScheduleItem(
    val monthIndex: Int,
    val dueDate: Long,
    val openingBalance: Money,
    val emi: Money,
    val principal: Money,
    val interest: Money,
    val closingBalance: Money
)

data class AmortizationSummary(
    val originalPrincipal: Money,
    val totalInterest: Money,
    val totalPayment: Money,
    val monthlyEmi: Money,
    val schedule: List<AmortizationScheduleItem>
)

data class PrepaymentResult(
    val originalTenureMonths: Int,
    val newTenureMonths: Int,
    val monthsSaved: Int,
    val originalTotalInterest: Money,
    val newTotalInterest: Money,
    val interestSaved: Money,
    val newEmi: Money
)

data class CashFlowWarning(
    val isWarning: Boolean,
    val availableFunds: Money,
    val upcomingObligations: Money,
    val shortfall: Money,
    val reason: String
)

data class RecurringSuggestion(
    val merchant: String,
    val estimatedAmount: Money,
    val estimatedDayOfMonth: Int,
    val detectedCount: Int,
    val categoryId: String? = null,
    val categoryName: String = "Recurring Bill"
)

enum class DueFilterPeriod(val label: String, val days: Int) {
    TODAY("Today", 0),
    DAYS_7("Next 7 Days", 7),
    DAYS_15("Next 15 Days", 15),
    DAYS_30("Next 30 Days", 30)
}

