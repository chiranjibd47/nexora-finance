package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.BudgetPeriod
import com.nexora.finance.core.model.SyncStatus

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("category_id")
    ]
)
data class BudgetEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "amount_minor_units")
    val amountMinorUnits: Long,
    val currency: String = "INR",
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    @ColumnInfo(name = "start_date")
    val startDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT
)

