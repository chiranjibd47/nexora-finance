package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchant_category_rules",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["merchant_pattern"], unique = true),
        Index("category_id")
    ]
)
data class MerchantCategoryRuleEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "merchant_pattern")
    val merchantPattern: String, // Normalized uppercase merchant name
    @ColumnInfo(name = "category_id")
    val categoryId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

