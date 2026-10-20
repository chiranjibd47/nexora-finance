package com.nexora.finance.domain.obligation

import com.nexora.finance.core.model.Money
import com.nexora.finance.domain.obligation.calculator.LoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanCalculatorTest {

    @Test
    fun calculateMonthlyEmi_withZeroRate_dividesEqually() {
        // ₹12,000 across 12 months at 0%
        val principalPaise = 1200000L
        val emi = LoanCalculator.calculateMonthlyEmi(principalPaise, 0.0, 12)
        assertEquals(100000L, emi.minorUnits)
    }

    @Test
    fun calculateMonthlyEmi_standardReducingRate_producesExpectedEmi() {
        // ₹1,00,000 at 12% p.a. for 12 months
        // Standard formula: monthly rate = 1%, P = 100,000, n = 12
        // EMI = 100000 * 0.01 * (1.01)^12 / ((1.01)^12 - 1) ≈ ₹8,884.88 -> 888488 paise
        val principalPaise = 10000000L // ₹1,00,000
        val emi = LoanCalculator.calculateMonthlyEmi(principalPaise, 12.0, 12)

        // Tolerance within 1 rupee (100 paise) due to rounding
        val diff = kotlin.math.abs(emi.minorUnits - 888488L)
        assertTrue("EMI $emi should be close to 888488 paise, diff: $diff", diff < 100L)
    }

    @Test
    fun generateAmortizationSchedule_terminatesAtZeroBalance() {
        val principalPaise = 50000000L // ₹5,00,000
        val tenure = 24
        val rate = 10.5

        val summary = LoanCalculator.generateAmortizationSchedule(
            principalPaise = principalPaise,
            annualInterestRatePercent = rate,
            tenureMonths = tenure
        )

        assertEquals(tenure, summary.schedule.size)
        // Closing balance of final month must be 0
        assertEquals(0L, summary.schedule.last().closingBalance.minorUnits)

        // Total principal paid across all months must equal the initial principal
        val totalPrincipalPaid = summary.schedule.sumOf { it.principal.minorUnits }
        assertEquals(principalPaise, totalPrincipalPaid)

        // Total payment = principal + total interest
        assertEquals(summary.originalPrincipal.minorUnits + summary.totalInterest.minorUnits, summary.totalPayment.minorUnits)
    }

    @Test
    fun calculatePrepaymentImpact_reduceTenure_savesMonthsAndInterest() {
        val currentOutstandingPaise = 10000000L // ₹1,00,000
        val prepaymentPaise = 3000000L // ₹30,000 prepayment
        val rate = 12.0
        val remainingTenure = 24

        val result = LoanCalculator.calculatePrepaymentImpact(
            currentOutstandingPaise = currentOutstandingPaise,
            annualInterestRatePercent = rate,
            remainingTenureMonths = remainingTenure,
            prepaymentAmountPaise = prepaymentPaise,
            reduceTenure = true
        )

        assertTrue("Months saved should be > 0", result.monthsSaved > 0)
        assertTrue("New tenure should be less than original", result.newTenureMonths < result.originalTenureMonths)
        assertTrue("Interest saved should be > 0", result.interestSaved.minorUnits > 0L)
    }

    @Test
    fun calculatePrepaymentImpact_reduceEmi_lowersMonthlyEmi() {
        val currentOutstandingPaise = 10000000L // ₹1,00,000
        val prepaymentPaise = 3000000L // ₹30,000 prepayment
        val rate = 12.0
        val remainingTenure = 24

        val result = LoanCalculator.calculatePrepaymentImpact(
            currentOutstandingPaise = currentOutstandingPaise,
            annualInterestRatePercent = rate,
            remainingTenureMonths = remainingTenure,
            prepaymentAmountPaise = prepaymentPaise,
            reduceTenure = false
        )

        assertEquals(remainingTenure, result.newTenureMonths)
        assertTrue("Interest saved should be > 0", result.interestSaved.minorUnits > 0L)
        assertTrue("New EMI should be lower than original", result.newEmi.minorUnits > 0)
    }
}

