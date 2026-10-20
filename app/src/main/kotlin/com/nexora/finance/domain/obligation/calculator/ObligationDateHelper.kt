package com.nexora.finance.domain.obligation.calculator

import com.nexora.finance.domain.obligation.model.PaymentStatus
import com.nexora.finance.domain.obligation.model.RecurrencePattern
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object ObligationDateHelper {

    /**
     * Safely advances a date by 1 month, clamping day-of-month to the target month's maximum days.
     * E.g., Jan 31 -> Feb 28 (or 29) -> Mar 31 -> Apr 30.
     */
    fun addMonthSafely(date: LocalDate, targetDayOfMonth: Int? = null): LocalDate {
        val nextMonth = date.plusMonths(1)
        val day = targetDayOfMonth ?: date.dayOfMonth
        val maxDays = nextMonth.lengthOfMonth()
        val clampedDay = day.coerceAtMost(maxDays)
        return nextMonth.withDayOfMonth(clampedDay)
    }

    /**
     * Calculates the next due date based on recurrence pattern and target day of month.
     */
    fun calculateNextDueDate(
        currentDueDateMillis: Long,
        recurrence: RecurrencePattern,
        dayOfMonth: Int? = null
    ): Long {
        val currentLocalDate = Instant.ofEpochMilli(currentDueDateMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        val nextLocalDate = when (recurrence) {
            RecurrencePattern.DAILY -> currentLocalDate.plusDays(1)
            RecurrencePattern.WEEKLY -> currentLocalDate.plusWeeks(1)
            RecurrencePattern.MONTHLY -> addMonthSafely(currentLocalDate, dayOfMonth)
            RecurrencePattern.QUARTERLY -> {
                val in3Months = currentLocalDate.plusMonths(3)
                val day = dayOfMonth ?: currentLocalDate.dayOfMonth
                in3Months.withDayOfMonth(day.coerceAtMost(in3Months.lengthOfMonth()))
            }
            RecurrencePattern.HALF_YEARLY -> {
                val in6Months = currentLocalDate.plusMonths(6)
                val day = dayOfMonth ?: currentLocalDate.dayOfMonth
                in6Months.withDayOfMonth(day.coerceAtMost(in6Months.lengthOfMonth()))
            }
            RecurrencePattern.YEARLY -> {
                val inYear = currentLocalDate.plusYears(1)
                val day = dayOfMonth ?: currentLocalDate.dayOfMonth
                inYear.withDayOfMonth(day.coerceAtMost(inYear.lengthOfMonth()))
            }
            RecurrencePattern.ONE_TIME -> currentLocalDate
        }

        return nextLocalDate
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    /**
     * Resolves the PaymentStatus relative to today (ignoring hours/minutes).
     */
    fun resolveStatus(dueDateMillis: Long, isPaid: Boolean = false, isSkipped: Boolean = false): PaymentStatus {
        if (isPaid) return PaymentStatus.PAID
        if (isSkipped) return PaymentStatus.SKIPPED

        val today = LocalDate.now(ZoneId.systemDefault())
        val dueDate = Instant.ofEpochMilli(dueDateMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        return when {
            dueDate.isBefore(today) -> PaymentStatus.OVERDUE
            dueDate.isEqual(today) -> PaymentStatus.DUE_TODAY
            else -> PaymentStatus.UPCOMING
        }
    }

    /**
     * Returns days between today and the due date.
     * Negative value = days overdue.
     * Zero = due today.
     * Positive value = days remaining.
     */
    fun daysUntilDue(dueDateMillis: Long): Long {
        val today = LocalDate.now(ZoneId.systemDefault())
        val dueDate = Instant.ofEpochMilli(dueDateMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return ChronoUnit.DAYS.between(today, dueDate)
    }
}

