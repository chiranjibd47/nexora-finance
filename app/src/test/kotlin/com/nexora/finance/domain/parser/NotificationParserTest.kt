package com.nexora.finance.domain.parser

import com.nexora.finance.core.model.ConfidenceLevel
import com.nexora.finance.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class NotificationParserTest {

    private lateinit var parser: NotificationParser

    @Before
    fun setUp() {
        parser = NotificationParser()
    }

    @Test
    fun testUpiDebitNotification_Swiggy() {
        val candidate = parser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "Rs. 450.00 debited from your account for UPI payment to Swiggy.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(45000L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, candidate.type)
        assertEquals("Swiggy", candidate.merchant)
        assertEquals(ConfidenceLevel.HIGH, candidate.confidence)
    }

    @Test
    fun testUpiDebitNotification_Zomato() {
        val candidate = parser.parse(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Payment of ₹320.50 to Zomato successful.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(32050L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, candidate.type)
        assertEquals("Zomato", candidate.merchant)
    }

    @Test
    fun testCreditCardSpentNotification_Amazon() {
        val candidate = parser.parse(
            packageName = "com.cred.android",
            title = "CRED",
            text = "INR 1,499.00 spent at Amazon India on your Credit Card ending 9876.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(149900L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, candidate.type)
        assertEquals("Amazon India", candidate.merchant)
        assertEquals("9876", candidate.accountSuffix)
        assertEquals(ConfidenceLevel.HIGH, candidate.confidence)
    }

    @Test
    fun testBankCreditNotification_Salary() {
        val candidate = parser.parse(
            packageName = "com.sbi.lotusintouch",
            title = "SBI",
            text = "Your A/c *4012 is credited with INR 75,000.00 by SALARY.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(7500000L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.INCOME, candidate.type)
        assertEquals("SALARY", candidate.merchant)
        assertEquals("4012", candidate.accountSuffix)
    }

    @Test
    fun testRefundNotification_Flipkart() {
        val candidate = parser.parse(
            packageName = "net.one97.paytm",
            title = "Paytm",
            text = "Refund of ₹699.00 received from Flipkart for cancelled order.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(69900L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.INCOME, candidate.type)
        assertEquals("Flipkart", candidate.merchant)
    }

    @Test
    fun testAtmCashWithdrawal() {
        val candidate = parser.parse(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank",
            text = "Cash withdrawal of INR 2,000 from ATM A/c *5521.",
            timestamp = 1700000000000L
        )

        assertNotNull(candidate)
        assertEquals(200000L, candidate!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, candidate.type)
        assertEquals("ATM Cash Withdrawal", candidate.merchant)
        assertEquals("5521", candidate.accountSuffix)
    }

    @Test
    fun testSecurityOtpNotification_MustBeDropped() {
        val candidate = parser.parse(
            packageName = "com.sbi.upi",
            title = "SBI",
            text = "Your OTP for payment of Rs. 500 at Swiggy is 849201. Do not share with anyone.",
            timestamp = 1700000000000L
        )

        assertNull("OTP notifications must be dropped immediately", candidate)
    }

    @Test
    fun testStatementNotification_MustBeDropped() {
        val candidate = parser.parse(
            packageName = "com.axis.mobile",
            title = "Axis Bank",
            text = "Your monthly account statement for card ending 1234 is ready.",
            timestamp = 1700000000000L
        )

        assertNull("Statement notifications must be dropped", candidate)
    }

    @Test
    fun testBillReminder_MustBeDropped() {
        val candidate = parser.parse(
            packageName = "com.cred.android",
            title = "CRED",
            text = "Your credit card bill of ₹12,450 is due on 05 Nov.",
            timestamp = 1700000000000L
        )

        assertNull("Bill reminders must not create transactions", candidate)
    }

    @Test
    fun testMissingAmount_ReturnsNull() {
        val candidate = parser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Google Pay",
            text = "Transaction completed with merchant.",
            timestamp = 1700000000000L
        )

        assertNull("Notifications without amounts must be rejected", candidate)
    }

    @Test
    fun testDeduplicationFingerprint_IdenticalWithinSameMinute() {
        val baseMinute = 1700000000000L - (1700000000000L % 60000L)
        val candidate1 = parser.parse(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid ₹450 to Swiggy",
            timestamp = baseMinute + 10000L // 10s into minute
        )

        val candidate2 = parser.parse(
            packageName = "com.phonepe.app",
            title = "PhonePe",
            text = "Paid ₹450 to Swiggy",
            timestamp = baseMinute + 35000L // 35s into same minute
        )

        assertNotNull(candidate1)
        assertNotNull(candidate2)
        assertEquals(candidate1!!.deduplicationFingerprint, candidate2!!.deduplicationFingerprint)
    }
}

