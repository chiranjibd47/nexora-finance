# Nexora Finance — Smart Personal Finance & Expense Tracker

Nexora Finance is a modern, production-oriented Android personal finance application engineered from scratch using **Kotlin**, **Jetpack Compose**, **Room (SQLite)**, **NotificationListenerService**, and optional **Supabase** cloud synchronization.

Built strictly under a **local-first**, **privacy-first**, and **confirmation-first** philosophy, Nexora allows users to seamlessly track expenses, manage budgets, monitor cash flow, and intelligently detect financial transactions from bank/UPI/card notifications.

---

## 🌟 Key Features

- **Intelligent Notification Detection:** Automatically identifies candidate financial transactions from supported bank, UPI (Google Pay, PhonePe, Paytm), and credit/debit card notifications.
- **Confirmation-First Principle:** Detected notifications are staged as *Pending Suggestions*. They never mutate account balances or financial analytics until explicitly reviewed and confirmed by the user.
- **Zero-Drift Monetary Math:** 100% of calculations are conducted in integer minor units (paise/cents) through a dedicated `Money` value type. Floating-point errors are mathematically impossible.
- **Local-First & Offline-Ready:** Authoritative data is stored locally in SQLite via Room. Works 100% offline without mandatory account creation or internet connectivity.
- **Optional Cloud Synchronization:** Syncs across multiple Android devices using Supabase PostgreSQL, protected by Row Level Security (RLS) where each user can only ever access their own data.
- **Outbox Synchronization Pattern:** Local mutations are staged in a SQLite `sync_outbox` queue and synced incrementally with exponential backoff and conflict resolution.
- **Category Suggestion Engine:** Automatically categorizes merchants (e.g. Swiggy → Food & Dining, Uber → Transport) and learns from user corrections over time.
- **Budgets & Savings Goals:** Real-time monthly category spending limits and target savings trackers with progress indicators.
- **Data Export & Portability:** Standard CSV transaction export and complete JSON backup/restore with SHA-256 integrity validation.
- **Biometric Security:** Optional biometric (fingerprint/face) and device credential lock.

---

## 🛠 Tech Stack

- **Platform:** Android (Min SDK: 26, Target/Compile SDK: 35)
- **Language:** Kotlin 2.0.21
- **UI Toolkit:** Jetpack Compose with Material 3 & Navigation Compose
- **Architecture:** Clean Architecture + Unidirectional Data Flow (UDF)
- **Local Persistence:** Room (SQLite) with KSP and Flow-based queries
- **Background Processing:** AndroidX WorkManager & NotificationListenerService
- **Cloud Backend:** Supabase (PostgreSQL, GoTrue Auth, PostgREST)
- **Serialization:** Kotlinx Serialization JSON
- **Build System:** Gradle 8.14.3 with Android Gradle Plugin

---

## 📂 Project Structure

```
nexora-finance/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   └── kotlin/com/nexora/finance/
│   │   │       ├── data/             # Room DB, DAOs, Entities, Outbox, Supabase Sync
│   │   │       ├── domain/           # Entities, Money, Repositories, NotificationParser
│   │   │       ├── presentation/     # Compose Screens, ViewModels, Design System
│   │   │       └── service/          # NexoraNotificationListenerService
│   │   └── test/                     # Unit Tests (Parsers, Money, Repositories)
│   └── build.gradle.kts
├── docs/                             # Full architectural & technical specs
│   ├── PRODUCT_REQUIREMENTS.md
│   ├── ARCHITECTURE.md
│   ├── DATABASE_DESIGN.md
│   ├── NOTIFICATION_DETECTION.md
│   ├── SYNC_PROTOCOL.md
│   ├── SECURITY_AND_PRIVACY.md
│   ├── TEST_PLAN.md
│   ├── IMPLEMENTATION_PLAN.md
│   └── SUPABASE_SETUP.md
├── supabase/
│   └── migrations/                   # PostgreSQL schema & RLS policies
└── build.gradle.kts
```

---

## 🚀 Getting Started & Build Instructions

### Prerequisites
1. **JDK 21** installed and configured (`JAVA_HOME`).
2. **Android SDK** with Platform 35 and Build-Tools 35.0.0.

### Setup `local.properties`
Create a `local.properties` file in the root directory:
```properties
sdk.dir=/path/to/your/android/sdk
# Optional: Supabase configuration for cloud sync
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-anon-key-here
```

### Running Tests
Execute all unit tests (Notification Parser, Money Math, Category Engine):
```bash
./gradlew test
```

### Building the APK
Build the debug APK:
```bash
./gradlew assembleDebug
```
The resulting APK will be located at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🔒 Security & Privacy Commitments

- **No SMS Permission:** We do not read SMS messages. Notification access is granted explicitly via Android settings.
- **Zero Raw Notification Disk Storage:** Raw notifications are evaluated in memory and discarded immediately.
- **OTP Protection:** Messages containing OTPs, verification codes, or PINs are dropped instantly.
- **Row Level Security:** Even if another user intercepts network requests, Supabase database rules prevent cross-user access.

