package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {

    @Query("SELECT * FROM savings_goals ORDER BY created_at DESC")
    fun getAllGoalsFlow(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: String): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity)

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET current_amount_minor_units = :amount, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateProgress(id: String, amount: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM savings_goals WHERE sync_status != 'SYNCED'")
    suspend fun getPendingSyncGoals(): List<SavingsGoalEntity>

    @Query("UPDATE savings_goals SET sync_status = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)
}

