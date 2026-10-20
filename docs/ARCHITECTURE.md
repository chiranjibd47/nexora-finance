# Nexora Finance — Architecture Specification

## 1. Architectural Overview

Nexora Finance is designed following **Clean Architecture** principles and **Unidirectional Data Flow (UDF)**, optimized for modern Android development with Kotlin Coroutines, Flow, Jetpack Compose, and Room.

```
                    ┌─────────────────────────┐
                    │    Jetpack Compose UI   │
                    │   (Screens & Composable)│
                    └────────────┬────────────┘
                                 │ Observes UI State (StateFlow)
                                 │ Dispatches User Actions / Intents
                    ┌────────────▼────────────┐
                    │       ViewModels        │
                    │   (State Holders & UDF) │
                    └────────────┬────────────┘
                                 │ Interacts via Domain UseCases / Repositories
                    ┌────────────▼────────────┐
                    │      Domain Layer       │
                    │  (Entities, Money,      │
                    │   UseCases, Parsers)    │
                    └────────────┬────────────┘
                                 │ Interfaces implemented by Data Layer
                    ┌────────────▼────────────┐
                    │       Data Layer        │
                    ├────────────┬────────────┤
                    │ Local Data │ Remote Data│
                    │ (Room DB,  │ (Supabase  │
                    │  PrefStore)│  REST API) │
                    └────────────┴────────────┘
```

---

## 2. Layer Responsibilities

### 2.1 Presentation Layer (`com.nexora.finance.presentation`)
- **Jetpack Compose UI:** 100% declarative UI components styled using Nexora Design System tokens.
- **ViewModels (`androidx.lifecycle.ViewModel`):**
  - Hold immutable UI State (`StateFlow<UiState>`).
  - Emit one-time UI events (Snackbars, Navigation) via `SharedFlow` or `Channel`.
  - Handle user intents cleanly without leaky lifecycle references.
  - Implement preview-friendly state interfaces for Compose Previews.

### 2.2 Domain Layer (`com.nexora.finance.domain`)
- **Core Models:**
  - `Money`: Value object representing exact currency and integer minor units (paise/cents).
  - `Account`, `Transaction`, `Category`, `Budget`, `SavingsGoal`, `TransactionSuggestion`.
- **Parsing Engine (`parser`):**
  - `NotificationParser`: Pure Kotlin domain logic for text normalization, regex matching, counterparty extraction, and candidate scoring.
  - `CategoryRuleEngine`: Deterministic merchant-to-category resolution with local feedback learning.
- **Repository Contracts:** Clean interfaces decoupled from SQLite, Room, or HTTP libraries.
- **Use Cases:**
  - `CreateTransactionUseCase`, `ConfirmSuggestionUseCase`, `TransferFundsUseCase`, `GetDashboardSummaryUseCase`, `SyncDataUseCase`.

### 2.3 Data Layer (`com.nexora.finance.data`)
- **Local Persistence (`local`):**
  - Room Database (`NexoraDatabase`) with SQLite backend.
  - Relational DAOs returning reactive `Flow<T>` for observing data changes.
  - Transactions executed atomically via `@androidx.room.Transaction`.
- **Remote Synchronization (`remote`):**
  - Supabase client utilizing lightweight REST requests and Auth tokens.
  - Secure credential management via BuildConfig and secure storage.
- **Repositories (`repository`):**
  - Concrete implementations orchestrating local DB, outbox event generation, and remote sync dispatch.
- **Background Work (`worker`):**
  - `SyncWorker` managed by WorkManager with constraints (`NetworkType.CONNECTED`).

---

## 3. Monetary Architecture (`Money`)

To eliminate floating-point precision hazards (e.g., `0.1 + 0.2 != 0.3`), all monetary computations are performed in integer minor units (`Long`).

```kotlin
@Immutable
data class Money(
    val minorUnits: Long, // e.g. 150000L for ₹1500.00
    val currency: String = "INR"
) : Comparable<Money> {
    operator fun plus(other: Money): Money
    operator fun minus(other: Money): Money
    fun formatDisplay(locale: Locale = Locale("en", "IN")): String
    companion object {
        fun fromMajorUnits(amount: Double, currency: String = "INR"): Money
        fun fromPaise(paise: Long): Money = Money(paise, "INR")
        val ZERO = Money(0L, "INR")
    }
}
```

---

## 4. Notification Ingestion Pipeline

```
[System Notification Received]
             │
             ▼
[NexoraNotificationListenerService]
             │ 1. Check if detection is enabled in settings
             │ 2. Check if packageName is in Allowlist
             ▼
[In-Memory Normalization]
             │ Non-breaking space cleanup, currency normalization
             ▼
[Security / Spam Filter]
             │ Matches OTP, 2FA, statement, or promotional patterns?
             ├─► YES: Immediately discard & drop (never log, never persist)
             ▼ NO
[Transaction Pattern Matcher]
             │ Extracts: Amount, Type, Merchant, Account Last 4, Timestamp
             ▼
[Category Suggestion Engine]
             │ 1. Check user-learned merchant rules in DB
             │ 2. Check built-in merchant dictionary
             │ 3. Fallback to Uncategorized
             ▼
[Deduplication Engine]
             │ Computes SHA-256(pkg + amount + merchant + roundedTimestamp)
             │ Checks existing suggestions / transactions
             ▼
[Persist to Room: TransactionSuggestions]
             │ Status: PENDING_REVIEW
             ▼
[Notification / UI State Emission]
             │ Real-time Flow updates Home Dashboard & Pending Sheet
             ▼
[User Review & Explicit Confirmation]
             │ User taps "Confirm" or edits fields
             ▼
[Atomic DB Transaction]
             ├── Status -> CONFIRMED
             └── Insert new TransactionEntity -> Updates Account Balance
```

---

## 5. Synchronization Architecture (Outbox Pattern)

1. Any local mutation (Insert, Update, Soft-delete) writes to both the target entity table and the `sync_outbox` table in a single local database transaction.
2. The `SyncEngine` reads pending items from `sync_outbox` and posts them to Supabase via idempotent upsert operations.
3. Upon successful remote acknowledgement, the outbox entries are marked completed or cleared.
4. Remote changes newer than the local `last_synced_at` watermark are fetched and merged using last-write-wins based on `updated_at` and `version`.

