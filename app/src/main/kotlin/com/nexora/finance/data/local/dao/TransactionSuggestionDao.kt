package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.core.model.SuggestionStatus
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionSuggestionDao {

    @Query("SELECT * FROM transaction_suggestions WHERE status = 'PENDING_REVIEW' ORDER BY notification_timestamp DESC")
    fun getPendingSuggestionsFlow(): Flow<List<TransactionSuggestionEntity>>

    @Query("SELECT * FROM transaction_suggestions WHERE id = :id LIMIT 1")
    suspend fun getSuggestionById(id: String): TransactionSuggestionEntity?

    @Query("SELECT * FROM transaction_suggestions WHERE deduplication_fingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): TransactionSuggestionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSuggestion(suggestion: TransactionSuggestionEntity): Long

    @Update
    suspend fun updateSuggestion(suggestion: TransactionSuggestionEntity)

    @Query("UPDATE transaction_suggestions SET status = :status, related_transaction_id = :relatedTransactionId WHERE id = :id")
    suspend fun updateStatus(id: String, status: SuggestionStatus, relatedTransactionId: String? = null)

    @Query("UPDATE transaction_suggestions SET status = 'DISMISSED' WHERE status = 'PENDING_REVIEW'")
    suspend fun dismissAllPending()

    @Query("SELECT COUNT(*) FROM transaction_suggestions WHERE status = 'PENDING_REVIEW'")
    fun getPendingCountFlow(): Flow<Int>
}

