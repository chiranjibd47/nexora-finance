package com.nexora.finance.ai.domain

enum class IntentPeriod {
    THIS_MONTH,
    LAST_MONTH,
    ALL_TIME
}

sealed class FinancialIntent {
    data class MonthlySpending(val period: IntentPeriod = IntentPeriod.THIS_MONTH) : FinancialIntent()
    data class CategorySpending(val categoryQuery: String? = null, val period: IntentPeriod = IntentPeriod.THIS_MONTH) : FinancialIntent()
    object BudgetStatus : FinancialIntent()
    object SavingsGoals : FinancialIntent()
    object TopMerchants : FinancialIntent()
    object RecentTransactions : FinancialIntent()
    data class AffordabilityCheck(val amountPaise: Long, val itemName: String) : FinancialIntent()
    object AccountBalances : FinancialIntent()
    object GeneralFinancialSummary : FinancialIntent()
    object UpcomingBills : FinancialIntent()
    object NextLoanEmi : FinancialIntent()
    object CreditCardBalances : FinancialIntent()
    object SubscriptionsList : FinancialIntent()
    object ObligationsSummary : FinancialIntent()
    data class Unknown(val rawQuery: String) : FinancialIntent()
}

class FinancialIntentClassifier {

    private val amountRegex = Regex("""(?:₹|rs\.?|inr)?\s*([0-9,]+(?:\.[0-9]+)?)\s*(?:rs|rupees)?""")

    fun classify(query: String): FinancialIntent {
        val q = query.trim().lowercase()

        // 1. Check affordability
        val affordKeywords = listOf("can i afford", "should i buy", "can i buy", "afford to buy", "afford")
        val matchKeyword = affordKeywords.find { q.contains(it) }
        if (matchKeyword != null) {
            val after = q.substringAfter(matchKeyword).trim().removePrefix("to buy").removePrefix("to").trim()
            val amtMatch = amountRegex.find(after)
            if (amtMatch != null) {
                val amtStr = amtMatch.groupValues[1].replace(",", "")
                val amtDouble = amtStr.toDoubleOrNull() ?: 0.0
                val paise = (amtDouble * 100).toLong()
                if (paise > 0) {
                    var item = after.removeRange(amtMatch.range).trim()
                    item = item.replace(Regex("""^(?:a|an|the|for|buy)\s+"""), "")
                        .replace(Regex("""^(?:a|an|the|for|buy)\s+"""), "")
                        .replace(Regex("""\s+(?:for|a|an|the)$"""), "")
                        .trim(' ', '?', '!', '.', ',')
                    if (item.isBlank()) item = "item"
                    return FinancialIntent.AffordabilityCheck(paise, item)
                }
            }
        }

        // 2. Budget status
        if (q.contains("budget") || q.contains("within budget") || q.contains("over budget") || q.contains("spending limit")) {
            return FinancialIntent.BudgetStatus
        }

        // 3. Savings goals
        if (q.contains("goal") || q.contains("savings target") || q.contains("emergency fund") || q.contains("target")) {
            return FinancialIntent.SavingsGoals
        }

        // 4. Top merchants / where does money go
        if (q.contains("where does most of my money go") || q.contains("top merchant") || q.contains("top spend") ||
            q.contains("where do i spend") || q.contains("highest expense") || q.contains("most money go")) {
            return FinancialIntent.TopMerchants
        }

        // 5. Recent transactions
        if (q.contains("recent transaction") || q.contains("last transaction") || q.contains("recent expense") ||
            q.contains("latest transaction") || q.contains("recent purchases") || q.contains("transaction history")) {
            return FinancialIntent.RecentTransactions
        }

        // 6. Account balance / Net worth
        if (q.contains("account balance") || q.contains("how much balance") || q.contains("net worth") ||
            q.contains("total balance") || q.contains("how much money do i have") || q.contains("bank balance")) {
            return FinancialIntent.AccountBalances
        }

        // 6b. Loan / EMI queries
        if (q.contains("emi") || q.contains("loan") || q.contains("installment") || q.contains("home loan") || q.contains("car loan")) {
            return FinancialIntent.NextLoanEmi
        }

        // 6c. Credit card queries
        if (q.contains("credit card") || q.contains("card bill") || q.contains("card balance") || q.contains("credit limit") || q.contains("minimum due")) {
            return FinancialIntent.CreditCardBalances
        }

        // 6d. Subscriptions
        if (q.contains("subscription") || q.contains("netflix") || q.contains("spotify") || q.contains("ott") || q.contains("active subs")) {
            return FinancialIntent.SubscriptionsList
        }

        // 6e. Upcoming bills / obligations
        if (q.contains("upcoming bill") || q.contains("due this week") || q.contains("bills due") || q.contains("what bills") ||
            q.contains("when is my next bill") || q.contains("upcoming payment") || q.contains("pending payment") || q.contains("overdue")) {
            return FinancialIntent.UpcomingBills
        }

        if (q.contains("obligation") || q.contains("commitments") || q.contains("monthly commitment")) {
            return FinancialIntent.ObligationsSummary
        }

        // 7. Last month spending
        if (q.contains("last month") || q.contains("previous month")) {
            if (q.contains("food") || q.contains("dining") || q.contains("shopping") || q.contains("travel") || q.contains("category")) {
                val cat = extractCategoryKeyword(q)
                return FinancialIntent.CategorySpending(cat, IntentPeriod.LAST_MONTH)
            }
            return FinancialIntent.MonthlySpending(IntentPeriod.LAST_MONTH)
        }

        // 8. Category spending
        val categoryKeywords = listOf("food", "dining", "groceries", "shopping", "bills", "utilities", "entertainment", "transport", "health", "travel")
        val foundCategory = categoryKeywords.find { q.contains(it) }
        if (foundCategory != null || q.contains("category") || q.contains("categories")) {
            return FinancialIntent.CategorySpending(foundCategory, IntentPeriod.THIS_MONTH)
        }

        // 9. Monthly spending / How much did I spend
        if (q.contains("how much did i spend") || q.contains("monthly spend") || q.contains("this month") ||
            q.contains("total expense") || q.contains("total income") || q.contains("how much spent")) {
            return FinancialIntent.MonthlySpending(IntentPeriod.THIS_MONTH)
        }

        // 10. General Financial Health
        if (q.contains("how am i doing") || q.contains("financial health") || q.contains("how are my finances") ||
            q.contains("financial summary") || q.contains("overview")) {
            return FinancialIntent.GeneralFinancialSummary
        }

        return FinancialIntent.Unknown(query)
    }

    private fun extractCategoryKeyword(query: String): String? {
        val keywords = listOf("food", "dining", "groceries", "shopping", "bills", "utilities", "entertainment", "transport", "health", "travel")
        return keywords.find { query.contains(it) }
    }
}

