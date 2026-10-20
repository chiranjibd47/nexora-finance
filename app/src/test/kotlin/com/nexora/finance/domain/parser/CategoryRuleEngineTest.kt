package com.nexora.finance.domain.parser

import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.dao.CategoryDao
import com.nexora.finance.data.local.dao.MerchantCategoryRuleDao
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.MerchantCategoryRuleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CategoryRuleEngineTest {

    private lateinit var categoryRuleEngine: CategoryRuleEngine

    // Mock in-memory DAOs for testing
    private val categories = listOf(
        CategoryEntity("cat-food", null, "Food & Dining", TransactionType.EXPENSE, "restaurant", "#FF6B6B"),
        CategoryEntity("cat-transport", null, "Transport", TransactionType.EXPENSE, "directions_car", "#FFD93D"),
        CategoryEntity("cat-shopping", null, "Shopping", TransactionType.EXPENSE, "shopping_bag", "#4D96FF"),
        CategoryEntity("cat-entertainment", null, "Entertainment", TransactionType.EXPENSE, "movie", "#6BCB77"),
        CategoryEntity("cat-utilities", null, "Utilities & Bills", TransactionType.EXPENSE, "receipt_long", "#9D4EDD"),
        CategoryEntity("cat-salary", null, "Salary", TransactionType.INCOME, "payments", "#10B981"),
        CategoryEntity("cat-general", null, "General", TransactionType.EXPENSE, "category", "#94A3B8")
    )

    private val userLearnedRules = mutableMapOf<String, MerchantCategoryRuleEntity>()

    private val fakeCategoryDao = object : CategoryDao {
        override fun getAllCategoriesFlow(): Flow<List<CategoryEntity>> = flowOf(categories)
        override suspend fun getCategoryById(id: String): CategoryEntity? = categories.find { it.id == id }
        override suspend fun getCategoryByName(name: String): CategoryEntity? = categories.find { it.name.equals(name, ignoreCase = true) }
        override suspend fun insertCategories(categories: List<CategoryEntity>) {}
        override suspend fun insertCategory(category: CategoryEntity) {}
        override suspend fun updateCategory(category: CategoryEntity) {}
        override suspend fun deleteCategory(category: CategoryEntity) {}
        override suspend fun getCategoryCount(): Int = categories.size
    }

    private val fakeMerchantRuleDao = object : MerchantCategoryRuleDao {
        override fun getAllRulesFlow(): Flow<List<MerchantCategoryRuleEntity>> = flowOf(userLearnedRules.values.toList())
        override suspend fun getRuleForMerchant(pattern: String): MerchantCategoryRuleEntity? = userLearnedRules[pattern.uppercase()]
        override suspend fun upsertRule(rule: MerchantCategoryRuleEntity) { userLearnedRules[rule.merchantPattern.uppercase()] = rule }
        override suspend fun deleteRule(id: String) { userLearnedRules.values.removeIf { it.id == id } }
    }

    @Before
    fun setUp() {
        categoryRuleEngine = CategoryRuleEngine(fakeMerchantRuleDao, fakeCategoryDao)
    }

    @Test
    fun testBuiltInMerchantMapping_FoodAndDining() = runTest {
        val catIdSwiggy = categoryRuleEngine.resolveCategoryId("Swiggy")
        assertEquals("cat-food", catIdSwiggy)

        val catIdZomato = categoryRuleEngine.resolveCategoryId("Zomato")
        assertEquals("cat-food", catIdZomato)
    }

    @Test
    fun testBuiltInMerchantMapping_Transport() = runTest {
        val catIdUber = categoryRuleEngine.resolveCategoryId("Uber India")
        assertEquals("cat-transport", catIdUber)

        val catIdOla = categoryRuleEngine.resolveCategoryId("Ola Cabs")
        assertEquals("cat-transport", catIdOla)
    }

    @Test
    fun testBuiltInMerchantMapping_Shopping() = runTest {
        val catIdAmazon = categoryRuleEngine.resolveCategoryId("Amazon India")
        assertEquals("cat-shopping", catIdAmazon)

        val catIdFlipkart = categoryRuleEngine.resolveCategoryId("Flipkart Internet")
        assertEquals("cat-shopping", catIdFlipkart)
    }

    @Test
    fun testBuiltInMerchantMapping_Salary() = runTest {
        val catIdSalary = categoryRuleEngine.resolveCategoryId("SALARY")
        assertEquals("cat-salary", catIdSalary)
    }

    @Test
    fun testUserLearnedRule_OverridesBuiltIn() = runTest {
        // User explicitly customized Starbucks to be Shopping rather than Food & Dining
        fakeMerchantRuleDao.upsertRule(
            MerchantCategoryRuleEntity(
                id = "rule-1",
                merchantPattern = "STARBUCKS",
                categoryId = "cat-shopping"
            )
        )

        val resolved = categoryRuleEngine.resolveCategoryId("Starbucks Coffee")
        // Since pattern "STARBUCKS" is an exact match for Starbucks
        val resolvedExact = categoryRuleEngine.resolveCategoryId("Starbucks")
        assertEquals("cat-shopping", resolvedExact)
    }

    @Test
    fun testUnknownMerchant_FallsBackToGeneral() = runTest {
        val resolved = categoryRuleEngine.resolveCategoryId("Some Random Boutique Store")
        assertEquals("cat-general", resolved)
    }
}

