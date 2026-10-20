# Nexora Finance — Security and Privacy Architecture

## 1. Security Principles

1. **Principle of Least Privilege:**
   - Only standard, minimal Android permissions are requested.
   - `BIND_NOTIFICATION_LISTENER_SERVICE` is granted explicitly by the user via system settings after clear in-app disclosures.
   - SMS reading permissions (`READ_SMS`, `RECEIVE_SMS`) are **strictly prohibited** and never declared in the manifest.
   - Accessibility services (`AccessibilityService`) are **never used** to scrape notification text.

2. **Zero Knowledge of Sensitive Data:**
   - OTPs, two-factor authentication tokens, ATM PINs, passwords, and CVVs are discarded immediately upon memory normalization and never stored anywhere.
   - In-app logging (`android.util.Log`) masks or excludes account numbers, financial balances, and notification payloads in release builds.

---

## 2. Android Permissions Rationale

| Permission | Usage | Required / Optional |
| :--- | :--- | :--- |
| `android.permission.INTERNET` | Supabase Cloud Synchronization & Auth | Optional (Local-first operates offline) |
| `android.permission.ACCESS_NETWORK_STATE` | WorkManager network constraint monitoring | Optional |
| `android.permission.POST_NOTIFICATIONS` | Local reminder notifications & suggestion alerts (Android 13+) | Optional |
| `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` | Listening to financial notification broadcasts | Optional (App operates fully with manual entry) |
| `android.permission.USE_BIOMETRIC` | Application lock (Fingerprint / Face Unlock) | Optional |

---

## 3. Cloud Security & Supabase Integration

### 3.1 Public vs Service Role Keys
- **Service-Role Key:** NEVER packaged into the Android binary or committed to version control.
- **Anon Public Key:** The only key bundled with the application.
- All database operations through the REST API require valid user Bearer tokens issued upon Supabase Auth sign-in.

### 3.2 Row Level Security (RLS)
Every table on the Supabase PostgreSQL instance has Row Level Security strictly enabled:

```sql
ALTER TABLE accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE budgets ENABLE ROW LEVEL SECURITY;
ALTER TABLE savings_goals ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Users can only access their own accounts"
ON accounts FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);

CREATE POLICY "Users can only access their own transactions"
ON transactions FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);
```

Cross-tenant or unauthorized data access returns HTTP 403 / empty result sets at the database engine level.

---

## 4. Local Data Protection & Application Lock

- **Biometric / Device PIN Lock:** Integrates AndroidX `BiometricPrompt` to guard application entry.
- **Storage Access Framework (SAF):** Backups (CSV / JSON) are exported strictly to user-chosen directories via SAF intents, requiring no broad filesystem permissions (`MANAGE_EXTERNAL_STORAGE` is NOT requested).
- **Data Erasure:**
  - One-tap "Clear Local Data" resets SQLite tables and SharedPreferences.
  - One-tap "Delete Cloud Account" dispatches cascade deletion for the user's Supabase records.

