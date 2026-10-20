package com.nexora.finance.domain.parser

import com.nexora.finance.data.local.dao.CategoryDao
import com.nexora.finance.data.local.dao.MerchantCategoryRuleDao

class CategoryRuleEngine(
    private val merchantRuleDao: MerchantCategoryRuleDao,
    private val categoryDao: CategoryDao
) {

    // Built-in heuristic dictionary for Indian FinTech & consumer ecosystem
    private val defaultMerchantCategoryMap = mapOf(
        // Food & Dining
        "SWIGGY" to "Food & Dining",
        "ZOMATO" to "Food & Dining",
        "DOMINOS" to "Food & Dining",
        "MCDONALDS" to "Food & Dining",
        "STARBUCKS" to "Food & Dining",
        "BLINKIT" to "Food & Dining",
        "ZEPTO" to "Food & Dining",
        "INSTAMART" to "Food & Dining",
        "BIGBASKET" to "Food & Dining",

        // Transport
        "UBER" to "Transport",
        "OLA" to "Transport",
        "RAPIDO" to "Transport",
        "IRCTC" to "Transport",
        "MAKEMYTRIP" to "Transport",
        "REDbus" to "Transport",
        "PETROL" to "Transport",
        "INDIAN OIL" to "Transport",
        "HPCL" to "Transport",
        "BPCL" to "Transport",

        // Shopping
        "AMAZON" to "Shopping",
        "FLIPKART" to "Shopping",
        "MYNTRA" to "Shopping",
        "AJIO" to "Shopping",
        "MEESHO" to "Shopping",
        "NYKAA" to "Shopping",
        "TATA CLiQ" to "Shopping",
        "CROMA" to "Shopping",
        "RELIANCE" to "Shopping",

        // Entertainment
        "NETFLIX" to "Entertainment",
        "SPOTIFY" to "Entertainment",
        "BOOKMYSHOW" to "Entertainment",
        "HOTSTAR" to "Entertainment",
        "PRIME VIDEO" to "Entertainment",
        "PVR" to "Entertainment",
        "INOX" to "Entertainment",
        "YOUTUBE" to "Entertainment",

        // Utilities
        "AIRTEL" to "Utilities & Bills",
        "JIO" to "Utilities & Bills",
        "VI" to "Utilities & Bills",
        "BESCOM" to "Utilities & Bills",
        "TATA POWER" to "Utilities & Bills",
        "ADANI ELECTRICITY" to "Utilities & Bills",
        "ELECTRICITY" to "Utilities & Bills",
        "BROADBAND" to "Utilities & Bills",

        // Healthcare
        "APOLLO" to "Healthcare",
        "PHARMEASY" to "Healthcare",
        "NETMEDS" to "Healthcare",
        "1MG" to "Healthcare",
        "MEDPLUS" to "Healthcare",
        "PRACTO" to "Healthcare",

        // Income
        "SALARY" to "Salary",
        "DIVIDEND" to "Investments",
        "INTEREST" to "Investments"
    )

    suspend fun resolveCategoryId(merchant: String): String? {
        val cleanMerchant = merchant.trim().uppercase()
        if (cleanMerchant.isBlank()) return null

        // 1. Check user-learned persistent rules
        val learnedRule = merchantRuleDao.getRuleForMerchant(cleanMerchant)
        if (learnedRule != null) {
            return learnedRule.categoryId
        }

        // 2. Check built-in merchant dictionary
        for ((pattern, categoryName) in defaultMerchantCategoryMap) {
            if (cleanMerchant.contains(pattern)) {
                val category = categoryDao.getCategoryByName(categoryName)
                if (category != null) return category.id
            }
        }

        // 3. Fallback: Default General Category
        return categoryDao.getCategoryByName("General")?.id
    }
}

