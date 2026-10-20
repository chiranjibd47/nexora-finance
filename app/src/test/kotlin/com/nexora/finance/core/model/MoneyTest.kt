package com.nexora.finance.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MoneyTest {

    @Test
    fun testAddition_ExactMinorUnits() {
        val m1 = Money.fromPaise(10) // 10 paise
        val m2 = Money.fromPaise(20) // 20 paise
        val sum = m1 + m2
        assertEquals(30L, sum.minorUnits)
    }

    @Test
    fun testSubtraction_ExactMinorUnits() {
        val m1 = Money.fromPaise(10000) // ₹100.00
        val m2 = Money.fromPaise(3550)  // ₹35.50
        val diff = m1 - m2
        assertEquals(6450L, diff.minorUnits) // ₹64.50
    }

    @Test
    fun testFromMajorUnits_ZeroFloatingPointDrift() {
        val m1 = Money.fromMajorUnits(0.1)
        val m2 = Money.fromMajorUnits(0.2)
        val sum = m1 + m2
        assertEquals(30L, sum.minorUnits) // 30 paise
    }

    @Test
    fun testFromStringParsing() {
        val money = Money.fromString("1,499.75", "INR")
        assertEquals(149975L, money.minorUnits)
    }

    @Test
    fun testComparison() {
        val smaller = Money.fromPaise(500)
        val larger = Money.fromPaise(1000)
        assertTrue(smaller < larger)
    }

    @Test
    fun testFormat_INR() {
        val m = Money.fromPaise(45000) // ₹450
        val formatted = m.format(Locale("en", "IN"))
        assertTrue("Formatted string should contain ₹ symbol or 450", formatted.contains("450"))
    }
}

