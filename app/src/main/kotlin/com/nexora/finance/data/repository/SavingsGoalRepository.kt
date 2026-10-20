package com.nexora.finance.data.repository

import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.SavingsGoalEntity
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

class SavingsGoalRepository(private val database: NexoraDatabase) {

    private val savingsGoalDao = database.savingsGoalDao()
    private val syncOutboxDao = database.syncOutboxDao()

    fun getAllGoalsFlow(): Flow<List<SavingsGoalEntity>> =
        savingsGoalDao.getAllGoalsFlow()

    suspend fun saveGoal(goal: SavingsGoalEntity) {
        savingsGoalDao.insertGoal(goal)
        syncOutboxDao.insertOutboxItem(
            SyncOutboxEntity(
                entityType = "SAVINGS_GOAL",
                entityId = goal.id,
                operation = "INSERT",
                payloadJson = """{"id":"${goal.id}","name":"${goal.name.replace("\"", "\\\"")}","target_amount_minor_units":${goal.targetAmountMinorUnits},"current_amount_minor_units":${goal.currentAmountMinorUnits},"currency":"${goal.currency}","target_date":${if (goal.targetDate != null) "${goal.targetDate}" else "null"},"color_hex":"${goal.colorHex}","created_at":${goal.createdAt},"updated_at":${goal.updatedAt}}"""
            )
        )
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    suspend fun contributeToGoal(goalId: String, additionalAmount: Long) {
        val currentGoal = savingsGoalDao.getGoalById(goalId) ?: return
        val newAmount = currentGoal.currentAmountMinorUnits + additionalAmount
        savingsGoalDao.updateProgress(goalId, newAmount)
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    suspend fun deleteGoal(goal: SavingsGoalEntity) {
        savingsGoalDao.deleteGoal(goal)
        syncOutboxDao.insertOutboxItem(
            SyncOutboxEntity(
                entityType = "SAVINGS_GOAL",
                entityId = goal.id,
                operation = "DELETE",
                payloadJson = """{"id":"${goal.id}"}"""
            )
        )
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }
}

