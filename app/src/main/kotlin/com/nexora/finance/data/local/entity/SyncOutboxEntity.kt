package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index("status"),
        Index("created_at")
    ]
)
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "entity_type")
    val entityType: String, // "ACCOUNT", "TRANSACTION", "CATEGORY", "BUDGET", "SAVINGS_GOAL"
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    val operation: String, // "INSERT", "UPDATE", "DELETE"
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "last_attempt_at")
    val lastAttemptAt: Long? = null,
    val status: String = "PENDING" // "PENDING", "IN_PROGRESS", "FAILED", "COMPLETED"
)

