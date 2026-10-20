# Nexora Finance — Product Requirements Document (PRD)

## 1. Executive Summary
**Product Name:** Nexora Finance  
**Platform:** Android (API Level 26+ / Android 8.0 to Android 15/16)  
**Core Purpose:** A smart, privacy-centric, local-first personal finance and expense tracker engineered for high reliability, zero recurring infrastructure costs for essential features, and intelligent, permission-based notification parsing to automate transaction entry without sacrificing user confirmation.

---

## 2. Core Pillars & Principles

1. **Local-First Reliability:** Full functionality without network access or cloud registration. The authoritative source of truth on the device is SQLite via Room.
2. **Confirmation-First Notification Ingestion:** Smart transaction detection from bank, UPI, and card notifications suggests prefilled entries. No suggestion automatically alters account balances or financial analytics until explicitly confirmed by the user.
3. **Strict Local Privacy:** Raw notification text is processed purely in-memory on the device, never saved to permanent disk in raw form, never logged, and never transmitted to external AI APIs.
4. **Exact Monetary Representation:** Zero floating-point arithmetic. Monetary amounts are represented strictly in integer minor units (e.g., paise for INR: 100 paise = ₹1.00; cents for USD: 100 cents = $1.00) using custom `Money` value types.
5. **Optional Cloud Synchronization:** Device-to-device synchronization powered by Supabase PostgreSQL with Row Level Security (RLS), incremental change tracking via a local outbox, and idempotent sync endpoints.
6. **Premium Minimalist Fintech UX:** Material 3 customized into an elegant, restrained design system with semantic color tokens, clear typography, dark/light theme support, and compact financial information density.

---

## 3. User Personas & Use Cases

- **Everyday Indian FinTech Consumer:** Frequently transacts via Google Pay, PhonePe, Paytm, and credit/debit cards. Wants automated expense tracking without giving SMS permissions to third-party ad-tracking apps.
- **Privacy-Conscious Professional:** Demands complete offline capability, transparent permission models, local data storage, and biometric application locking.
- **Budget-Minded Saver:** Needs category budgets, real-time spending progress bars, savings goals tracking, and clear cash-flow analytics.
- **Multi-Device User:** Wants to sync expenses between a primary smartphone and a secondary device or tablet using a private Supabase account.

---

## 4. Functional Requirements

### 4.1 Account Management
- Support Cash, Bank Accounts, Credit Cards, Digital Wallets, and Investment Accounts.
- Track opening balances, current computed balances, currency codes (default: INR), and synchronization status.
- Support transfers between accounts with atomic database transactions, ensuring transfers are not counted as income or expenses.

### 4.2 Transaction Tracking
- Support 3 core transaction types: `EXPENSE`, `INCOME`, `TRANSFER`.
- Strict fields: ID (UUID), Account ID, Destination Account ID (for transfers), Amount (in minor units), Currency, Category ID, Merchant/Counterparty, Description, Transaction Date (Epoch ms), Created At, Updated At, Deleted At (soft delete), Source (`MANUAL`, `NOTIFICATION_SUGGESTION`, `IMPORT`), Sync Status, Version.
- Search, filter by date range, account, category, and type; sort by date and amount.

### 4.3 Notification-Based Transaction Detection
- Subscribed to Android's `NotificationListenerService`.
- Configurable package allowlist (Google Pay, PhonePe, Paytm, SBI, HDFC, ICICI, Axis, CRED, etc.).
- Regex-based deterministic pattern parsing for UPI, ATM debits, card transactions, incoming credits, and salary alerts.
- Dedicated filters to detect and discard OTPs, verification codes, bank statements, promotional messages, and bill reminders.
- Deduplication using SHA-256 fingerprint of package + amount + normalized merchant + time-window.
- Pending suggestions queue: user reviews, edits, confirms, or dismisses each candidate.

### 4.4 Category Suggestion Engine
- Default category library with icons and semantic colors (Food & Dining, Transport, Shopping, Entertainment, Utilities, Healthcare, Housing, Salary, Investment, Education, Personal Care, General).
- Deterministic merchant mapping dictionary (e.g., Swiggy -> Food & Dining, Uber -> Transport).
- User correction learning: whenever a user confirms a transaction with an altered category for a merchant, a persistent `MerchantCategoryRule` is recorded locally.

### 4.5 Budgets & Savings Goals
- Category-level monthly spending limits.
- Calculated utilization against confirmed expenses.
- Savings goals with target amounts, target completion dates, and contributed balances.

### 4.6 Analytics & Reports
- Net cash flow (Total Balance, Income, Expenses, Savings Rate).
- Category spending breakdown with percentage and trend comparisons.
- Daily, weekly, monthly, and yearly historical spending charts.

### 4.7 Backup, Restore & Export
- CSV export for transactions conforming to standard financial formats.
- Complete JSON application backup with schema versioning and SHA-256 verification hash.
- Data restoration with duplicate collision handling and user confirmation.
- Full local data wipe / account reset capability.

### 4.8 Cloud Synchronization (Optional)
- Supabase Auth (Email / Password).
- Local Outbox queue tracking pending inserts, updates, and deletes.
- Incremental sync with server checkpoints (`last_synced_at`).
- Deterministic conflict resolution (last-write-wins using monotonic update timestamps and versions).
- Works with standard WorkManager background sync constraints (e.g. Unmetered/Connected network, Battery not low).

---

## 5. Non-Functional Requirements
- **Target SDK:** 35 / Min SDK: 26.
- **Language & Runtime:** Kotlin 2.0.21, Java 21 toolchain compatibility.
- **UI Framework:** Jetpack Compose with Material 3.
- **Zero Floating-Point Drift:** 100% fixed minor units.
- **Cold Startup Time:** < 500ms on modern Android devices.
- **Battery Efficiency:** Notification listener processes strings in-memory in < 5ms without CPU wake locks.

