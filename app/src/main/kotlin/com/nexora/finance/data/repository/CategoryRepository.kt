package com.nexora.finance.data.repository

import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

class CategoryRepository(private val database: NexoraDatabase) {

    private val categoryDao = database.categoryDao()

    fun getAllCategoriesFlow(): Flow<List<CategoryEntity>> =
        categoryDao.getAllCategoriesFlow()

    suspend fun getCategoryById(id: String): CategoryEntity? =
        categoryDao.getCategoryById(id)

    suspend fun createCategory(category: CategoryEntity) =
        categoryDao.insertCategory(category)
}

