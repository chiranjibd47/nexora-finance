package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.data.local.entity.ObligationPaymentEntity
import com.nexora.finance.domain.obligation.model.PaymentStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationPaymentDao {

    @Query("SELECT * FROM obligation_payments WHERE obligation_id = :obligationId ORDER BY due_date ASC")
    fun getPaymentsForObligation(obligationId: String): Flow<List<ObligationPaymentEntity>>

    @Query("SELECT * FROM obligation_payments WHERE obligation_id = :obligationId ORDER BY due_date ASC")
    suspend fun getPaymentsForObligationSync(obligationId: String): List<ObligationPaymentEntity>

    @Query("SELECT * FROM obligation_payments WHERE status IN ('UPCOMING', 'DUE_TODAY', 'OVERDUE') ORDER BY due_date ASC")
    fun getAllPendingPayments(): Flow<List<ObligationPaymentEntity>>

    @Query("SELECT * FROM obligation_payments WHERE status IN ('UPCOMING', 'DUE_TODAY', 'OVERDUE') ORDER BY due_date ASC")
    suspend fun getAllPendingPaymentsSync(): List<ObligationPaymentEntity>

    @Query("SELECT * FROM obligation_payments WHERE due_date BETWEEN :startMillis AND :endMillis AND status != 'CANCELLED' ORDER BY due_date ASC")
    fun getPaymentsBetween(startMillis: Long, endMillis: Long): Flow<List<ObligationPaymentEntity>>

    @Query("SELECT * FROM obligation_payments WHERE id = :id")
    suspend fun getPaymentById(id: String): ObligationPaymentEntity?

    @Query("SELECT * FROM obligation_payments WHERE status = 'OVERDUE' ORDER BY due_date ASC")
    fun getOverduePayments(): Flow<List<ObligationPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: ObligationPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<ObligationPaymentEntity>)

    @Update
    suspend fun updatePayment(payment: ObligationPaymentEntity)

    @Delete
    suspend fun deletePayment(payment: ObligationPaymentEntity)

    @Query("DELETE FROM obligation_payments WHERE obligation_id = :obligationId")
    suspend fun deletePaymentsForObligation(obligationId: String)
}

