package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.domain.obligation.model.ObligationStatus
import com.nexora.finance.domain.obligation.model.ObligationType
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationDao {

    @Query("SELECT * FROM obligations ORDER BY due_date ASC")
    fun getAllObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE status = 'ACTIVE' ORDER BY due_date ASC")
    fun getActiveObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE type = :type AND status = 'ACTIVE' ORDER BY due_date ASC")
    fun getActiveObligationsByType(type: ObligationType): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE id = :id")
    suspend fun getObligationById(id: String): ObligationEntity?

    @Query("SELECT * FROM obligations WHERE id = :id")
    fun getObligationByIdFlow(id: String): Flow<ObligationEntity?>

    @Query("SELECT SUM(amount_minor_units) FROM obligations WHERE status = 'ACTIVE'")
    fun getTotalActiveMonthlyCommitments(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObligation(obligation: ObligationEntity): Long

    @Update
    suspend fun updateObligation(obligation: ObligationEntity)

    @Delete
    suspend fun deleteObligation(obligation: ObligationEntity)

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun deleteObligationById(id: String)
}

