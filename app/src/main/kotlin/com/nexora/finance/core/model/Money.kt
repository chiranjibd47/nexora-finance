package com.nexora.finance.core.model

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Exact monetary value representation in integer minor units (e.g. paise for INR: 100 paise = ₹1.00).
 * Prevents binary floating-point drift and rounding errors.
 */
data class Money(
    val minorUnits: Long,
    val currencyCode: String = "INR"
) : Comparable<Money> {

    operator fun plus(other: Money): Money {
        require(currencyCode == other.currencyCode) { "Cannot add different currencies: $currencyCode and ${other.currencyCode}" }
        return Money(minorUnits + other.minorUnits, currencyCode)
    }

    operator fun minus(other: Money): Money {
        require(currencyCode == other.currencyCode) { "Cannot subtract different currencies: $currencyCode and ${other.currencyCode}" }
        return Money(minorUnits - other.minorUnits, currencyCode)
    }

    operator fun unaryMinus(): Money = Money(-minorUnits, currencyCode)

    operator fun times(multiplier: Long): Money = Money(minorUnits * multiplier, currencyCode)

    fun toMajorUnitsDouble(): Double = minorUnits / 100.0

    fun format(locale: Locale = Locale("en", "IN")): String {
        return try {
            val format = NumberFormat.getCurrencyInstance(locale).apply {
                currency = Currency.getInstance(currencyCode)
                minimumFractionDigits = if (minorUnits % 100 == 0L) 0 else 2
                maximumFractionDigits = 2
            }
            format.format(toMajorUnitsDouble())
        } catch (_: Exception) {
            val symbol = if (currencyCode == "INR") "₹" else "$currencyCode "
            val majors = minorUnits / 100
            val minors = kotlin.math.abs(minorUnits % 100)
            if (minors == 0L) {
                "$symbol$majors"
            } else {
                "$symbol$majors.${minors.toString().padStart(2, '0')}"
            }
        }
    }

    override fun compareTo(other: Money): Int {
        require(currencyCode == other.currencyCode) { "Cannot compare different currencies" }
        return minorUnits.compareTo(other.minorUnits)
    }

    companion object {
        fun zero(currencyCode: String = "INR"): Money = Money(0L, currencyCode)

        fun fromPaise(paise: Long): Money = Money(paise, "INR")

        fun fromMajorUnits(amount: Double, currencyCode: String = "INR"): Money {
            val roundedMinor = kotlin.math.round(amount * 100.0).toLong()
            return Money(roundedMinor, currencyCode)
        }

        fun fromString(amountStr: String, currencyCode: String = "INR"): Money {
            val cleanStr = amountStr.replace(",", "").trim()
            val parsedDouble = cleanStr.toDoubleOrNull() ?: 0.0
            return fromMajorUnits(parsedDouble, currencyCode)
        }
    }
}

