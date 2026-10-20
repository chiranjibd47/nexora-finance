# Nexora Finance — Database Design Specification

## 1. Overview
Nexora Finance uses **SQLite** through Android's **Room Persistence Library** as the primary local data store. All schemas adhere to strict relational integrity, indexed queries, foreign keys with appropriate cascade/restrict behaviors, and non-nullable primary keys (UUID strings).

---

## 2. Relational Schema & Tables

### 2.1 `accounts`
Represents user financial accounts (Cash, Bank, Credit Card, Wallets).
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `user_id` (TEXT, NULLABLE): Supabase Auth UID (null if local-only).
- `name` (TEXT, NOT NULL): Account name (e.g., "HDFC Salary A/c", "Cash Wallet").
- `account_type` (TEXT, NOT NULL): `BANK`, `CASH`, `CREDIT_CARD`, `WALLET`, `INVESTMENT`.
- `currency` (TEXT, NOT NULL): 3-letter ISO-4217 code (default: `"INR"`).
- `opening_balance_minor_units` (INTEGER, NOT NULL): Starting balance in minor units.
- `current_balance_minor_units` (INTEGER, NOT NULL): Cached running balance.
- `account_number_suffix` (TEXT, NULLABLE): Last 4 digits (e.g. `"4012"`).
- `color_hex` (TEXT, NOT NULL): Accent color for UI representation.
- `created_at` (INTEGER, NOT NULL): Epoch milliseconds.
- `updated_at` (INTEGER, NOT NULL): Epoch milliseconds.
- `is_archived` (INTEGER, NOT NULL, DEFAULT 0): 1 if hidden/archived.
- `sync_status` (TEXT, NOT NULL): `SYNCED`, `PENDING_INSERT`, `PENDING_UPDATE`, `PENDING_DELETE`.
- `version` (INTEGER, NOT NULL, DEFAULT 1): Monotonic version counter.

*Indexes:*
- `idx_accounts_sync_status` on (`sync_status`)
- `idx_accounts_user_id` on (`user_id`)

---

### 2.2 `categories`
Hierarchical category system with semantic colors and icons.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `name` (TEXT, NOT NULL): Category name (e.g. "Food & Dining", "Salary").
- `category_type` (TEXT, NOT NULL): `EXPENSE`, `INCOME`, `BOTH`.
- `icon_name` (TEXT, NOT NULL): Material vector identifier (e.g. `"restaurant"`).
- `color_hex` (TEXT, NOT NULL): Hex color string (e.g. `"#FF6B6B"`).
- `is_default` (INTEGER, NOT NULL, DEFAULT 0): 1 if system-seeded.
- `created_at` (INTEGER, NOT NULL): Epoch ms.
- `updated_at` (INTEGER, NOT NULL): Epoch ms.

---

### 2.3 `transactions`
The core ledger table tracking all financial inflows, outflows, and transfers.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `user_id` (TEXT, NULLABLE): Supabase UID.
- `account_id` (TEXT, NOT NULL, FK -> `accounts.id` ON DELETE RESTRICT).
- `destination_account_id` (TEXT, NULLABLE, FK -> `accounts.id` ON DELETE RESTRICT): Non-null only for `TRANSFER`.
- `category_id` (TEXT, NOT NULL, FK -> `categories.id` ON DELETE RESTRICT).
- `amount_minor_units` (INTEGER, NOT NULL): Positive integer in minor units.
- `currency` (TEXT, NOT NULL): Currency code.
- `transaction_type` (TEXT, NOT NULL): `EXPENSE`, `INCOME`, `TRANSFER`.
- `merchant` (TEXT, NOT NULL): Merchant or counterparty name (e.g. "Swiggy", "Amazon").
- `description` (TEXT, NOT NULL, DEFAULT ''): Optional notes.
- `transaction_date` (INTEGER, NOT NULL): Timestamp when transaction took place.
- `source` (TEXT, NOT NULL): `MANUAL`, `NOTIFICATION_SUGGESTION`, `CSV_IMPORT`.
- `reference_id` (TEXT, NULLABLE): Bank UTR, UPI reference, or external transaction ID.
- `created_at` (INTEGER, NOT NULL): Record creation time.
- `updated_at` (INTEGER, NOT NULL): Record last update time.
- `deleted_at` (INTEGER, NULLABLE): Soft delete timestamp for sync tombstones.
- `sync_status` (TEXT, NOT NULL): `SYNCED`, `PENDING_INSERT`, `PENDING_UPDATE`, `PENDING_DELETE`.
- `version` (INTEGER, NOT NULL, DEFAULT 1).

*Indexes:*
- `idx_transactions_date` on (`transaction_date`)
- `idx_transactions_account` on (`account_id`)
- `idx_transactions_category` on (`category_id`)
- `idx_transactions_type` on (`transaction_type`)
- `idx_transactions_sync_status` on (`sync_status`)
- `idx_transactions_deleted_at` on (`deleted_at`)

---

### 2.4 `budgets`
Monthly spending targets per category.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `category_id` (TEXT, NOT NULL, FK -> `categories.id` ON DELETE CASCADE).
- `amount_minor_units` (INTEGER, NOT NULL): Monthly budget limit.
- `currency` (TEXT, NOT NULL): Currency code.
- `period` (TEXT, NOT NULL): `MONTHLY`, `WEEKLY`, `CUSTOM`.
- `start_date` (INTEGER, NOT NULL): Epoch ms start of current cycle.
- `created_at` (INTEGER, NOT NULL).
- `updated_at` (INTEGER, NOT NULL).
- `sync_status` (TEXT, NOT NULL).

---

### 2.5 `savings_goals`
Financial savings goals and target tracking.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `name` (TEXT, NOT NULL): e.g. "Emergency Fund", "New Laptop".
- `target_amount_minor_units` (INTEGER, NOT NULL).
- `current_amount_minor_units` (INTEGER, NOT NULL, DEFAULT 0).
- `currency` (TEXT, NOT NULL).
- `target_date` (INTEGER, NULLABLE): Target completion epoch ms.
- `color_hex` (TEXT, NOT NULL).
- `created_at` (INTEGER, NOT NULL).
- `updated_at` (INTEGER, NOT NULL).
- `sync_status` (TEXT, NOT NULL).

---

### 2.6 `transaction_suggestions`
Pending suggestions detected from Android notifications.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `source_package` (TEXT, NOT NULL): e.g. `"com.google.android.apps.nbu.paisa.user"`.
- `candidate_amount_minor_units` (INTEGER, NOT NULL): Extracted amount.
- `currency` (TEXT, NOT NULL): Extracted currency (default `"INR"`).
- `candidate_merchant` (TEXT, NOT NULL): Extracted merchant/counterparty.
- `candidate_type` (TEXT, NOT NULL): `EXPENSE`, `INCOME`, `TRANSFER`.
- `candidate_category_id` (TEXT, NULLABLE, FK -> `categories.id` ON DELETE SET NULL).
- `candidate_account_id` (TEXT, NULLABLE, FK -> `accounts.id` ON DELETE SET NULL).
- `account_suffix` (TEXT, NULLABLE): Account number last 4 digits (e.g. `"4012"`).
- `notification_timestamp` (INTEGER, NOT NULL): Notification post time.
- `detected_at` (INTEGER, NOT NULL): Detection capture timestamp.
- `confidence_level` (TEXT, NOT NULL): `HIGH`, `MEDIUM`, `LOW`.
- `status` (TEXT, NOT NULL): `PENDING_REVIEW`, `CONFIRMED`, `DISMISSED`.
- `deduplication_fingerprint` (TEXT, NOT NULL, UNIQUE): SHA-256 hash.
- `related_transaction_id` (TEXT, NULLABLE, FK -> `transactions.id` ON DELETE SET NULL).

*Indexes:*
- `idx_suggestions_status` on (`status`)
- `idx_suggestions_fingerprint` on (`deduplication_fingerprint`)
- `idx_suggestions_detected_at` on (`detected_at`)

---

### 2.7 `merchant_category_rules`
Learned rules mapping merchants to user-preferred categories.
- `id` (TEXT, PRIMARY KEY): UUID v4.
- `merchant_pattern` (TEXT, NOT NULL, UNIQUE): Normalized uppercase merchant string.
- `category_id` (TEXT, NOT NULL, FK -> `categories.id` ON DELETE CASCADE).
- `created_at` (INTEGER, NOT NULL).
- `updated_at` (INTEGER, NOT NULL).

---

### 2.8 `sync_outbox`
Queue of local operations waiting to be synchronized to Supabase.
- `id` (INTEGER, PRIMARY KEY AUTOINCREMENT).
- `entity_type` (TEXT, NOT NULL): `ACCOUNT`, `TRANSACTION`, `CATEGORY`, `BUDGET`, `SAVINGS_GOAL`.
- `entity_id` (TEXT, NOT NULL): Target entity UUID.
- `operation` (TEXT, NOT NULL): `INSERT`, `UPDATE`, `DELETE`.
- `payload_json` (TEXT, NOT NULL): Serialized JSON snapshot of the mutation.
- `created_at` (INTEGER, NOT NULL): Epoch ms.
- `retry_count` (INTEGER, NOT NULL, DEFAULT 0).
- `last_attempt_at` (INTEGER, NULLABLE).
- `status` (TEXT, NOT NULL): `PENDING`, `IN_PROGRESS`, `FAILED`, `COMPLETED`.

*Indexes:*
- `idx_sync_outbox_status` on (`status`)
- `idx_sync_outbox_created_at` on (`created_at`)

---

### 2.9 `app_settings`
Key-value storage for app configurations and sync timestamps.
- `key` (TEXT, PRIMARY KEY).
- `value` (TEXT, NOT NULL).
- `updated_at` (INTEGER, NOT NULL).

---

## 3. Database Integrity & Atomic Operations

1. **Balance Maintenance:**
   Balance updates occur inside an atomic `@androidx.room.Transaction`:
   - Adding an `EXPENSE` deducts `amount_minor_units` from `account.current_balance_minor_units`.
   - Adding an `INCOME` adds `amount_minor_units` to `account.current_balance_minor_units`.
   - Adding a `TRANSFER` deducts from source `account` and credits `destination_account`.
   - Deleting or editing reverts the prior amount before applying the new amount.

2. **Suggestion Confirmation:**
   Confirming a suggestion:
   - Updates `transaction_suggestions.status` to `CONFIRMED`.
   - Creates a new `TransactionEntity`.
   - Sets `related_transaction_id` on the suggestion.
   - Enqueues an outbox entry.
   - All inside one SQLite transaction.

