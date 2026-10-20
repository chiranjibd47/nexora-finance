package com.nexora.finance.domain.obligation

import com.nexora.finance.domain.obligation.calculator.ObligationDateHelper
import com.nexora.finance.domain.obligation.model.PaymentStatus
import com.nexora.finance.domain.obligation.model.RecurrencePattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ObligationDateHelperTest {

    @Test
    fun addMonthSafely_handlesMonthEndFebruary() {
        // Jan 31 -> Feb 28 (or 29)
        val jan31 = LocalDate.of(2025, 1, 31)
        val nextMonth = ObligationDateHelper.addMonthSafely(jan31, 31)

        assertEquals(2, nextMonth.monthValue)
        assertEquals(28, nextMonth.dayOfMonth) // 2025 is not leap year
    }

    @Test
    fun addMonthSafely_handlesLeapYear() {
        // Jan 31, 2024 (leap year) -> Feb 29, 2024
        val jan31 = LocalDate.of(2024, 1, 31)
        val nextMonth = ObligationDateHelper.addMonthSafely(jan31, 31)

        assertEquals(2, nextMonth.monthValue)
        assertEquals(29, nextMonth.dayOfMonth)
    }

    @Test
    fun addMonthSafely_restores31DaysInMarch() {
        // Feb 28 with target day 31 -> March 31
        val feb28 = LocalDate.of(2025, 2, 28)
        val mar31 = ObligationDateHelper.addMonthSafely(feb28, 31)

        assertEquals(3, mar31.monthValue)
        assertEquals(31, mar31.dayOfMonth)
    }

    @Test
    fun calculateNextDueDate_quarterly_advances3Months() {
        val baseDate = LocalDate.of(2025, 3, 15)
        val baseMillis = baseDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val nextDueDateMillis = ObligationDateHelper.calculateNextDueDate(
            currentDueDateMillis = baseMillis,
            recurrence = RecurrencePattern.QUARTERLY,
            dayOfMonth = 15
        )

        val nextDate = java.time.Instant.ofEpochMilli(nextDueDateMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        assertEquals(6, nextDate.monthValue) // June
        assertEquals(15, nextDate.dayOfMonth)
    }

    @Test
    fun resolveStatus_distinguishesPastTodayAndFuture() {
        val today = LocalDate.now(ZoneId.systemDefault())
        val todayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val yesterdayMillis = today.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val tomorrowMillis = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        assertEquals(PaymentStatus.DUE_TODAY, ObligationDateHelper.resolveStatus(todayMillis))
        assertEquals(PaymentStatus.OVERDUE, ObligationDateHelper.resolveStatus(yesterdayMillis))
        assertEquals(PaymentStatus.UPCOMING, ObligationDateHelper.resolveStatus(tomorrowMillis))
        assertEquals(PaymentStatus.PAID, ObligationDateHelper.resolveStatus(yesterdayMillis, isPaid = true))
    }
}

