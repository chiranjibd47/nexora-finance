package com.nexora.finance.data.repository

import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.BudgetEntity
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

class BudgetRepository(private val database: NexoraDatabase) {

    private val budgetDao = database.budgetDao()
    private val syncOutboxDao = database.syncOutboxDao()

    fun getAllBudgetsFlow(): Flow<List<BudgetEntity>> =
        budgetDao.getAllBudgetsFlow()

    suspend fun saveBudget(budget: BudgetEntity) {
        budgetDao.insertBudget(budget)
        syncOutboxDao.insertOutboxItem(
            SyncOutboxEntity(
                entityType = "BUDGET",
                entityId = budget.id,
                operation = "INSERT",
                payloadJson = """{"id":"${budget.id}","category_id":"${budget.categoryId}","amount_minor_units":${budget.amountMinorUnits},"currency":"${budget.currency}","period":"${budget.period.name}","start_date":${budget.startDate},"created_at":${budget.createdAt},"updated_at":${budget.updatedAt}}"""
            )
        )
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    suspend fun deleteBudget(budget: BudgetEntity) {
        budgetDao.deleteBudget(budget)
        syncOutboxDao.insertOutboxItem(
            SyncOutboxEntity(
                entityType = "BUDGET",
                entityId = budget.id,
                operation = "DELETE",
                payloadJson = """{"id":"${budget.id}"}"""
            )
        )
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }
}

