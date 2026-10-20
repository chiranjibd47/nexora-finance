package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncOutboxDao {

    @Query("SELECT * FROM sync_outbox WHERE status = 'PENDING' OR status = 'FAILED' ORDER BY created_at ASC")
    suspend fun getPendingOutboxItems(): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING' OR status = 'FAILED'")
    fun getPendingCountFlow(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutboxItem(item: SyncOutboxEntity): Long

    @Update
    suspend fun updateOutboxItem(item: SyncOutboxEntity)

    @Query("UPDATE sync_outbox SET status = :status, last_attempt_at = :attemptAt, retry_count = retry_count + 1 WHERE id = :id")
    suspend fun markAttempt(id: Long, status: String, attemptAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteOutboxItem(id: Long)

    @Query("DELETE FROM sync_outbox WHERE status = 'COMPLETED'")
    suspend fun clearCompleted()
}

