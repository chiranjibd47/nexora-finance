package com.nexora.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.domain.obligation.model.LoanType
import com.nexora.finance.domain.obligation.model.ObligationStatus
import com.nexora.finance.domain.obligation.model.ObligationType
import com.nexora.finance.domain.obligation.model.RecurrencePattern

@Entity(
    tableName = "obligations",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("category_id"),
        Index("account_id"),
        Index("status"),
        Index("due_date")
    ]
)
data class ObligationEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    val name: String,
    val type: ObligationType,
    @ColumnInfo(name = "amount_minor_units")
    val amountMinorUnits: Long,
    val currency: String = "INR",
    @ColumnInfo(name = "category_id")
    val categoryId: String? = null,
    @ColumnInfo(name = "account_id")
    val accountId: String? = null,
    @ColumnInfo(name = "due_date")
    val dueDate: Long,
    val recurrence: RecurrencePattern = RecurrencePattern.MONTHLY,
    @ColumnInfo(name = "day_of_month")
    val dayOfMonth: Int? = null,
    val status: ObligationStatus = ObligationStatus.ACTIVE,
    val notes: String? = null,
    @ColumnInfo(name = "reminder_days_before")
    val reminderDaysBefore: String = "7,3,1,0",
    @ColumnInfo(name = "auto_mark_paid")
    val autoMarkPaid: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_INSERT,

    // Loan-specific fields
    @ColumnInfo(name = "loan_type")
    val loanType: LoanType? = null,
    @ColumnInfo(name = "original_principal_minor_units")
    val originalPrincipalMinorUnits: Long? = null,
    @ColumnInfo(name = "outstanding_principal_minor_units")
    val outstandingPrincipalMinorUnits: Long? = null,
    @ColumnInfo(name = "annual_interest_rate")
    val annualInterestRate: Double? = null,
    @ColumnInfo(name = "total_tenure_months")
    val totalTenureMonths: Int? = null,
    @ColumnInfo(name = "remaining_tenure_months")
    val remainingTenureMonths: Int? = null,
    @ColumnInfo(name = "emi_amount_minor_units")
    val emiAmountMinorUnits: Long? = null,
    @ColumnInfo(name = "loan_start_date")
    val loanStartDate: Long? = null,

    // Credit card-specific fields
    @ColumnInfo(name = "credit_limit_minor_units")
    val creditLimitMinorUnits: Long? = null,
    @ColumnInfo(name = "statement_balance_minor_units")
    val statementBalanceMinorUnits: Long? = null,
    @ColumnInfo(name = "minimum_due_minor_units")
    val minimumDueMinorUnits: Long? = null,
    @ColumnInfo(name = "statement_date")
    val statementDate: Long? = null,
    @ColumnInfo(name = "grace_period_days")
    val gracePeriodDays: Int? = null
)

