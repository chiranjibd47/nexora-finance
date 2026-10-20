package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.ConfidenceLevel
import com.nexora.finance.core.model.SuggestionStatus
import com.nexora.finance.core.model.TransactionType

@Entity(
    tableName = "transaction_suggestions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidate_category_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["candidate_account_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["related_transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("candidate_category_id"),
        Index("candidate_account_id"),
        Index("related_transaction_id"),
        Index("status"),
        Index(value = ["deduplication_fingerprint"], unique = true),
        Index("detected_at")
    ]
)
data class TransactionSuggestionEntity(
    @PrimaryKey
    val id: String, // UUID
    @ColumnInfo(name = "source_package")
    val sourcePackage: String,
    @ColumnInfo(name = "candidate_amount_minor_units")
    val candidateAmountMinorUnits: Long,
    val currency: String = "INR",
    @ColumnInfo(name = "candidate_merchant")
    val candidateMerchant: String,
    @ColumnInfo(name = "candidate_type")
    val candidateType: TransactionType = TransactionType.EXPENSE,
    @ColumnInfo(name = "candidate_category_id")
    val candidateCategoryId: String? = null,
    @ColumnInfo(name = "candidate_account_id")
    val candidateAccountId: String? = null,
    @ColumnInfo(name = "account_suffix")
    val accountSuffix: String? = null,
    @ColumnInfo(name = "notification_timestamp")
    val notificationTimestamp: Long,
    @ColumnInfo(name = "detected_at")
    val detectedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "confidence_level")
    val confidenceLevel: ConfidenceLevel = ConfidenceLevel.MEDIUM,
    val status: SuggestionStatus = SuggestionStatus.PENDING_REVIEW,
    @ColumnInfo(name = "deduplication_fingerprint")
    val deduplicationFingerprint: String,
    @ColumnInfo(name = "related_transaction_id")
    val relatedTransactionId: String? = null
)

