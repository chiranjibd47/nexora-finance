package com.nexora.finance.domain.obligation.calculator

import com.nexora.finance.core.model.Money
import com.nexora.finance.domain.obligation.model.AmortizationScheduleItem
import com.nexora.finance.domain.obligation.model.AmortizationSummary
import com.nexora.finance.domain.obligation.model.PrepaymentResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.roundToLong

object LoanCalculator {

    /**
     * Calculates the monthly EMI using the standard reducing-balance formula:
     * EMI = [P x r x (1+r)^n] / [(1+r)^n - 1]
     * where:
     * P = principal in paise
     * r = monthly interest rate (annualRate / 12 / 100)
     * n = tenure in months
     */
    fun calculateMonthlyEmi(
        principalPaise: Long,
        annualInterestRatePercent: Double,
        tenureMonths: Int
    ): Money {
        if (principalPaise <= 0 || tenureMonths <= 0) return Money.zero()
        if (annualInterestRatePercent <= 0.0) {
            val emi = (principalPaise + tenureMonths - 1) / tenureMonths
            return Money.fromPaise(emi)
        }

        val monthlyRate = annualInterestRatePercent / (12.0 * 100.0)
        val factor = (1.0 + monthlyRate).pow(tenureMonths.toDouble())
        val emiPaise = (principalPaise * monthlyRate * factor) / (factor - 1.0)
        return Money.fromPaise(emiPaise.roundToLong())
    }

    /**
     * Generates a complete deterministic amortization schedule.
     */
    fun generateAmortizationSchedule(
        principalPaise: Long,
        annualInterestRatePercent: Double,
        tenureMonths: Int,
        startDateMillis: Long = System.currentTimeMillis()
    ): AmortizationSummary {
        val emi = calculateMonthlyEmi(principalPaise, annualInterestRatePercent, tenureMonths)
        val monthlyRate = annualInterestRatePercent / (12.0 * 100.0)

        val schedule = mutableListOf<AmortizationScheduleItem>()
        var balancePaise = principalPaise
        var totalInterestPaise = 0L

        var currentDate = Instant.ofEpochMilli(startDateMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        for (month in 1..tenureMonths) {
            val openingBalance = balancePaise
            val dueDateMillis = currentDate
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val interestPaise = if (annualInterestRatePercent > 0.0) {
                (balancePaise * monthlyRate).roundToLong().coerceAtLeast(0L)
            } else 0L

            val principalPaymentPaise = if (month == tenureMonths || (balancePaise + interestPaise <= emi.minorUnits)) {
                // Final month adjustment
                balancePaise
            } else {
                (emi.minorUnits - interestPaise).coerceAtLeast(0L)
            }

            val actualEmiPaise = principalPaymentPaise + interestPaise
            val closingBalance = (openingBalance - principalPaymentPaise).coerceAtLeast(0L)

            totalInterestPaise += interestPaise
            balancePaise = closingBalance

            schedule.add(
                AmortizationScheduleItem(
                    monthIndex = month,
                    dueDate = dueDateMillis,
                    openingBalance = Money.fromPaise(openingBalance),
                    emi = Money.fromPaise(actualEmiPaise),
                    principal = Money.fromPaise(principalPaymentPaise),
                    interest = Money.fromPaise(interestPaise),
                    closingBalance = Money.fromPaise(closingBalance)
                )
            )

            currentDate = ObligationDateHelper.addMonthSafely(currentDate)
            if (balancePaise <= 0L) break
        }

        val totalPaymentPaise = principalPaise + totalInterestPaise

        return AmortizationSummary(
            originalPrincipal = Money.fromPaise(principalPaise),
            totalInterest = Money.fromPaise(totalInterestPaise),
            totalPayment = Money.fromPaise(totalPaymentPaise),
            monthlyEmi = emi,
            schedule = schedule
        )
    }

    /**
     * Calculates impact of a lump-sum prepayment:
     * - Reduce Tenure (keep EMI same)
     * - Reduce EMI (keep tenure same)
     */
    fun calculatePrepaymentImpact(
        currentOutstandingPaise: Long,
        annualInterestRatePercent: Double,
        remainingTenureMonths: Int,
        prepaymentAmountPaise: Long,
        reduceTenure: Boolean = true
    ): PrepaymentResult {
        val originalSummary = generateAmortizationSchedule(
            principalPaise = currentOutstandingPaise,
            annualInterestRatePercent = annualInterestRatePercent,
            tenureMonths = remainingTenureMonths
        )

        val newOutstandingPaise = (currentOutstandingPaise - prepaymentAmountPaise).coerceAtLeast(0L)
        if (newOutstandingPaise == 0L) {
            return PrepaymentResult(
                originalTenureMonths = remainingTenureMonths,
                newTenureMonths = 0,
                monthsSaved = remainingTenureMonths,
                originalTotalInterest = originalSummary.totalInterest,
                newTotalInterest = Money.zero(),
                interestSaved = originalSummary.totalInterest,
                newEmi = Money.zero()
            )
        }

        if (reduceTenure) {
            // Keep same EMI, calculate how many months needed
            val originalEmi = originalSummary.monthlyEmi
            val monthlyRate = annualInterestRatePercent / (12.0 * 100.0)

            var balance = newOutstandingPaise
            var monthCount = 0
            var newInterest = 0L

            while (balance > 0 && monthCount < remainingTenureMonths) {
                monthCount++
                val interest = if (annualInterestRatePercent > 0.0) {
                    (balance * monthlyRate).roundToLong()
                } else 0L

                val principal = if (balance + interest <= originalEmi.minorUnits) {
                    balance
                } else {
                    originalEmi.minorUnits - interest
                }

                newInterest += interest
                balance -= principal
            }

            val savedInterest = (originalSummary.totalInterest.minorUnits - newInterest).coerceAtLeast(0L)
            val savedMonths = (remainingTenureMonths - monthCount).coerceAtLeast(0)

            return PrepaymentResult(
                originalTenureMonths = remainingTenureMonths,
                newTenureMonths = monthCount,
                monthsSaved = savedMonths,
                originalTotalInterest = originalSummary.totalInterest,
                newTotalInterest = Money.fromPaise(newInterest),
                interestSaved = Money.fromPaise(savedInterest),
                newEmi = originalEmi
            )
        } else {
            // Keep same tenure, recalculate lower EMI
            val newSummary = generateAmortizationSchedule(
                principalPaise = newOutstandingPaise,
                annualInterestRatePercent = annualInterestRatePercent,
                tenureMonths = remainingTenureMonths
            )
            val savedInterest = (originalSummary.totalInterest.minorUnits - newSummary.totalInterest.minorUnits).coerceAtLeast(0L)

            return PrepaymentResult(
                originalTenureMonths = remainingTenureMonths,
                newTenureMonths = remainingTenureMonths,
                monthsSaved = 0,
                originalTotalInterest = originalSummary.totalInterest,
                newTotalInterest = newSummary.totalInterest,
                interestSaved = Money.fromPaise(savedInterest),
                newEmi = newSummary.monthlyEmi
            )
        }
    }
}

