package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["destination_account_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("transaction_date"),
        Index("account_id"),
        Index("destination_account_id"),
        Index("category_id"),
        Index("transaction_type"),
        Index("sync_status"),
        Index("deleted_at")
    ]
)
data class TransactionEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "destination_account_id")
    val destinationAccountId: String? = null,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "amount_minor_units")
    val amountMinorUnits: Long,
    val currency: String = "INR",
    @ColumnInfo(name = "transaction_type")
    val transactionType: TransactionType,
    val merchant: String,
    val description: String = "",
    @ColumnInfo(name = "transaction_date")
    val transactionDate: Long,
    val source: TransactionSource = TransactionSource.MANUAL,
    @ColumnInfo(name = "reference_id")
    val referenceId: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT,
    val version: Int = 1
)

