package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.SyncStatus

@Entity(
    tableName = "accounts",
    indices = [
        Index("sync_status"),
        Index("user_id")
    ]
)
data class AccountEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    val name: String,
    @ColumnInfo(name = "account_type")
    val accountType: AccountType,
    val currency: String = "INR",
    @ColumnInfo(name = "opening_balance_minor_units")
    val openingBalanceMinorUnits: Long,
    @ColumnInfo(name = "current_balance_minor_units")
    val currentBalanceMinorUnits: Long,
    @ColumnInfo(name = "account_number_suffix")
    val accountNumberSuffix: String? = null,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#1E88E5",
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT,
    val version: Int = 1
)

