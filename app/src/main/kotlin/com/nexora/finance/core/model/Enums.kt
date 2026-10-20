package com.nexora.finance.core.model

enum class AccountType {
    BANK,
    CASH,
    CREDIT_CARD,
    WALLET,
    INVESTMENT
}

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

enum class TransactionSource {
    MANUAL,
    NOTIFICATION_SUGGESTION,
    CSV_IMPORT
}

enum class SyncStatus {
    SYNCED,
    PENDING_INSERT,
    PENDING_UPDATE,
    PENDING_DELETE
}

enum class ConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}

enum class SuggestionStatus {
    PENDING_REVIEW,
    CONFIRMED,
    DISMISSED
}

enum class BudgetPeriod {
    MONTHLY,
    WEEKLY,
    CUSTOM
}

