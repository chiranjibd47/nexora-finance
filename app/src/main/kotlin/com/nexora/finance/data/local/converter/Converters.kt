package com.nexora.finance.data.local.converter

import androidx.room.TypeConverter
import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.BudgetPeriod
import com.nexora.finance.core.model.ConfidenceLevel
import com.nexora.finance.core.model.SuggestionStatus
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType

class Converters {

    @TypeConverter
    fun fromAccountType(value: AccountType?): String? = value?.name

    @TypeConverter
    fun toAccountType(value: String?): AccountType? = value?.let { AccountType.valueOf(it) }

    @TypeConverter
    fun fromTransactionType(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun toTransactionType(value: String?): TransactionType? = value?.let { TransactionType.valueOf(it) }

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource?): String? = value?.name

    @TypeConverter
    fun toTransactionSource(value: String?): TransactionSource? = value?.let { TransactionSource.valueOf(it) }

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus?): String? = value?.name

    @TypeConverter
    fun toSyncStatus(value: String?): SyncStatus? = value?.let { SyncStatus.valueOf(it) }

    @TypeConverter
    fun fromConfidenceLevel(value: ConfidenceLevel?): String? = value?.name

    @TypeConverter
    fun toConfidenceLevel(value: String?): ConfidenceLevel? = value?.let { ConfidenceLevel.valueOf(it) }

    @TypeConverter
    fun fromSuggestionStatus(value: SuggestionStatus?): String? = value?.name

    @TypeConverter
    fun toSuggestionStatus(value: String?): SuggestionStatus? = value?.let { SuggestionStatus.valueOf(it) }

    @TypeConverter
    fun fromBudgetPeriod(value: BudgetPeriod?): String? = value?.name

    @TypeConverter
    fun toBudgetPeriod(value: String?): BudgetPeriod? = value?.let { BudgetPeriod.valueOf(it) }

    @TypeConverter
    fun fromObligationType(value: com.nexora.finance.domain.obligation.model.ObligationType?): String? = value?.name

    @TypeConverter
    fun toObligationType(value: String?): com.nexora.finance.domain.obligation.model.ObligationType? =
        value?.let { com.nexora.finance.domain.obligation.model.ObligationType.valueOf(it) }

    @TypeConverter
    fun fromObligationStatus(value: com.nexora.finance.domain.obligation.model.ObligationStatus?): String? = value?.name

    @TypeConverter
    fun toObligationStatus(value: String?): com.nexora.finance.domain.obligation.model.ObligationStatus? =
        value?.let { com.nexora.finance.domain.obligation.model.ObligationStatus.valueOf(it) }

    @TypeConverter
    fun fromPaymentStatus(value: com.nexora.finance.domain.obligation.model.PaymentStatus?): String? = value?.name

    @TypeConverter
    fun toPaymentStatus(value: String?): com.nexora.finance.domain.obligation.model.PaymentStatus? =
        value?.let { com.nexora.finance.domain.obligation.model.PaymentStatus.valueOf(it) }

    @TypeConverter
    fun fromRecurrencePattern(value: com.nexora.finance.domain.obligation.model.RecurrencePattern?): String? = value?.name

    @TypeConverter
    fun toRecurrencePattern(value: String?): com.nexora.finance.domain.obligation.model.RecurrencePattern? =
        value?.let { com.nexora.finance.domain.obligation.model.RecurrencePattern.valueOf(it) }

    @TypeConverter
    fun fromLoanType(value: com.nexora.finance.domain.obligation.model.LoanType?): String? = value?.name

    @TypeConverter
    fun toLoanType(value: String?): com.nexora.finance.domain.obligation.model.LoanType? =
        value?.let { com.nexora.finance.domain.obligation.model.LoanType.valueOf(it) }
}

