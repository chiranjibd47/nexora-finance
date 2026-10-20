package com.nexora.finance.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialIntentClassifierTest {

    private val classifier = FinancialIntentClassifier()

    @Test
    fun testClassifyAffordability_WithRupeeSymbol() {
        val intent = classifier.classify("Hey Nexi, can I afford to buy a ₹15,000 monitor?")
        assertTrue(intent is FinancialIntent.AffordabilityCheck)
        val check = intent as FinancialIntent.AffordabilityCheck
        assertEquals(1500000L, check.amountPaise)
        assertEquals("monitor", check.itemName)
    }

    @Test
    fun testClassifyAffordability_AmountFirst() {
        val intent = classifier.classify("Can I afford 5000 rs for a new keyboard?")
        assertTrue(intent is FinancialIntent.AffordabilityCheck)
        val check = intent as FinancialIntent.AffordabilityCheck
        assertEquals(500000L, check.amountPaise)
        assertEquals("new keyboard", check.itemName)
    }

    @Test
    fun testClassifyMonthlySpending() {
        val intent1 = classifier.classify("How much did I spend this month?")
        assertTrue(intent1 is FinancialIntent.MonthlySpending)
        assertEquals(IntentPeriod.THIS_MONTH, (intent1 as FinancialIntent.MonthlySpending).period)

        val intent2 = classifier.classify("What was my spending last month?")
        assertTrue(intent2 is FinancialIntent.MonthlySpending)
        assertEquals(IntentPeriod.LAST_MONTH, (intent2 as FinancialIntent.MonthlySpending).period)
    }

    @Test
    fun testClassifyCategorySpending() {
        val intent = classifier.classify("How much did I spend on food this month?")
        assertTrue(intent is FinancialIntent.CategorySpending)
        val cat = intent as FinancialIntent.CategorySpending
        assertEquals("food", cat.categoryQuery)
        assertEquals(IntentPeriod.THIS_MONTH, cat.period)
    }

    @Test
    fun testClassifyBudgetStatus() {
        val intent = classifier.classify("Am I within my budgets?")
        assertTrue(intent is FinancialIntent.BudgetStatus)
    }

    @Test
    fun testClassifySavingsGoals() {
        val intent = classifier.classify("How are my savings goals progressing?")
        assertTrue(intent is FinancialIntent.SavingsGoals)
    }

    @Test
    fun testClassifyTopMerchants() {
        val intent = classifier.classify("Where does most of my money go?")
        assertTrue(intent is FinancialIntent.TopMerchants)
    }

    @Test
    fun testClassifyRecentTransactions() {
        val intent = classifier.classify("Show my recent transactions")
        assertTrue(intent is FinancialIntent.RecentTransactions)
    }

    @Test
    fun testClassifyAccountBalances() {
        val intent = classifier.classify("What is my total account balance?")
        assertTrue(intent is FinancialIntent.AccountBalances)
    }

    @Test
    fun testClassifyLoanEmi() {
        val intent = classifier.classify("When is my next EMI due?")
        assertTrue(intent is FinancialIntent.NextLoanEmi)
    }

    @Test
    fun testClassifyCreditCard() {
        val intent = classifier.classify("What is my credit card balance?")
        assertTrue(intent is FinancialIntent.CreditCardBalances)
    }

    @Test
    fun testClassifyUpcomingBills() {
        val intent = classifier.classify("What bills are due this week?")
        assertTrue(intent is FinancialIntent.UpcomingBills)
    }

    @Test
    fun testClassifySubscriptions() {
        val intent = classifier.classify("List all my active subscriptions")
        assertTrue(intent is FinancialIntent.SubscriptionsList)
    }
}

