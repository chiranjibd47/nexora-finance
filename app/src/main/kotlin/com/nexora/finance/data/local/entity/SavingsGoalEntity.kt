package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.SyncStatus

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    val name: String,
    @ColumnInfo(name = "target_amount_minor_units")
    val targetAmountMinorUnits: Long,
    @ColumnInfo(name = "current_amount_minor_units")
    val currentAmountMinorUnits: Long = 0L,
    val currency: String = "INR",
    @ColumnInfo(name = "target_date")
    val targetDate: Long? = null,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#4CAF50",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT
)

