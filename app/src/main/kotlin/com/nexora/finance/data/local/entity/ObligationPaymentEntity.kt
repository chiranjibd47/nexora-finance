package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.domain.obligation.model.PaymentStatus

@Entity(
    tableName = "obligation_payments",
    foreignKeys = [
        ForeignKey(
            entity = ObligationEntity::class,
            parentColumns = ["id"],
            childColumns = ["obligation_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("obligation_id"),
        Index("linked_transaction_id"),
        Index("status"),
        Index("due_date")
    ]
)
data class ObligationPaymentEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "obligation_id")
    val obligationId: String,
    @ColumnInfo(name = "due_date")
    val dueDate: Long,
    @ColumnInfo(name = "amount_due_minor_units")
    val amountDueMinorUnits: Long,
    @ColumnInfo(name = "amount_paid_minor_units")
    val amountPaidMinorUnits: Long = 0L,
    @ColumnInfo(name = "paid_date")
    val paidDate: Long? = null,
    @ColumnInfo(name = "linked_transaction_id")
    val linkedTransactionId: String? = null,
    val status: PaymentStatus = PaymentStatus.UPCOMING,
    @ColumnInfo(name = "installment_number")
    val installmentNumber: Int? = null,
    val notes: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT
)

