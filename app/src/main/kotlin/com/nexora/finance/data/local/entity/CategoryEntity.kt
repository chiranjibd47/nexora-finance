package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.TransactionType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    val name: String,
    @ColumnInfo(name = "category_type")
    val categoryType: TransactionType = TransactionType.EXPENSE,
    @ColumnInfo(name = "icon_name")
    val iconName: String = "category",
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#757575",
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

