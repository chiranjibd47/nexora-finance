# Nexora Finance — Implementation Plan & Roadmap

## Phase 1: Architecture & Specifications (Complete)
- [x] Environment inspection: Java 21, Gradle 8.14.3, Android SDK 35/36 at `/mnt/c/Users/Chiranjib/AppData/Local/Android/Sdk`.
- [x] Create Product Requirements Document (`PRODUCT_REQUIREMENTS.md`).
- [x] Create Clean Architecture Document (`ARCHITECTURE.md`).
- [x] Create Database Design Specification (`DATABASE_DESIGN.md`).
- [x] Create Notification Detection Specification (`NOTIFICATION_DETECTION.md`).
- [x] Create Cloud Synchronization Protocol (`SYNC_PROTOCOL.md`).
- [x] Create Security and Privacy Specification (`SECURITY_AND_PRIVACY.md`).
- [x] Create Automated Test Plan (`TEST_PLAN.md`).
- [x] Create Supabase Backend Migration & Setup (`SUPABASE_SETUP.md` & `supabase/migrations/20261019000000_init_schema.sql`).

---

## Phase 2: Android Project Foundation
- [ ] Setup Gradle project with Android Gradle Plugin (AGP), Kotlin 2.0.21, Compose Compiler Plugin.
- [ ] Configure `local.properties` with `sdk.dir=/mnt/c/Users/Chiranjib/AppData/Local/Android/Sdk`.
- [ ] Setup dependencies: Jetpack Compose, Material 3, Navigation Compose, Room KSP, Coroutines, Serialization, WorkManager, JUnit.
- [ ] Implement Nexora Design System: Semantic color tokens (Light/Dark/System), Typography, Shapes, Elevation.
- [ ] Implement Root Navigation with 5 bottom destinations (Home, Transactions, Analytics, Budgets, Settings) + Floating Action Button for Quick Add.

---

## Phase 3: Local Finance Domain & Room Database
- [ ] Implement `Money` value object (integer minor units, zero floating-point drift, formatting, arithmetic).
- [ ] Implement Room Entities: `AccountEntity`, `TransactionEntity`, `CategoryEntity`, `BudgetEntity`, `SavingsGoalEntity`, `TransactionSuggestionEntity`, `MerchantCategoryRuleEntity`, `SyncOutboxEntity`, `AppSettingsEntity`.
- [ ] Implement DAOs: `AccountDao`, `TransactionDao`, `CategoryDao`, `BudgetDao`, `SavingsGoalDao`, `TransactionSuggestionDao`, `MerchantCategoryRuleDao`, `SyncOutboxDao`, `AppSettingsDao`.
- [ ] Implement `NexoraDatabase` with prepopulated default categories.
- [ ] Implement Repositories and Use Cases with atomic balance updates.
- [ ] Implement ViewModels & Compose Screens:
  - Home Dashboard (Balance summary, Income vs Expense, Recent Transactions, Pending Suggestions bar).
  - Transactions Screen (Search, Filter by Category/Account/Type, Date grouping).
  - Add/Edit Transaction Sheet (Amount in minor units, type toggle, category selector, account selector).
  - Budgets & Goals Screen (Monthly budget progress, progress bars, warning indicators).
  - Analytics Screen (Spending breakdown, charts, net cash flow).

---

## Phase 4: Smart Notification Detection Engine
- [ ] Implement `NotificationParser` domain service with regex patterns for UPI, cards, bank debits/credits, ATMs, refunds.
- [ ] Implement security filter to drop OTPs, 2FA, bank statements, and spam without logging.
- [ ] Implement `MerchantCategoryRuleEngine` for category inference and learning from user corrections.
- [ ] Implement SHA-256 deduplication fingerprinting.
- [ ] Implement `NexoraNotificationListenerService` responding to OS notifications.
- [ ] Implement Notification Permission Onboarding Screen with clear privacy explanations.
- [ ] Implement Suggestion Review Bottom Sheet (Review, Edit, Confirm, Dismiss).
- [ ] Write unit tests for notification parser, duplicate detection, and security filters.

---

## Phase 5: Cloud Authentication & Supabase Client
- [ ] Implement `SupabaseAuthService` & `SupabaseRestClient` with lightweight HTTPS requests.
- [ ] Implement Auth State management (Logged in vs Local-Only mode).
- [ ] Implement Sign In / Register / Password Reset screen in Settings.
- [ ] Ensure local-first architecture works seamlessly when offline or when unauthenticated.

---

## Phase 6: Incremental Synchronization & WorkManager
- [ ] Implement `SyncEngine`: Read `sync_outbox`, push mutations to Supabase REST with merge headers.
- [ ] Implement remote change pulling using `last_synced_at` watermark.
- [ ] Implement soft-delete tombstones propagation.
- [ ] Implement `SyncWorker` with WorkManager for background sync.
- [ ] Implement manual pull-to-refresh sync and sync status indicators in UI.

---

## Phase 7: Backup, Export, Data Safety & App Lock
- [ ] Implement CSV transaction export.
- [ ] Implement JSON full database backup and restore with SHA-256 checksum verification.
- [ ] Implement local data reset / account clear.
- [ ] Implement Biometric / PIN App Lock toggle.

---

## Phase 8: Verification, Testing & Build
- [ ] Run all unit tests (`./gradlew test`).
- [ ] Verify test results for notification parsing, money calculations, and database transactions.
- [ ] Build release APK (`./gradlew assembleRelease` or `assembleDebug`).
- [ ] Verify release artifacts and update documentation.

