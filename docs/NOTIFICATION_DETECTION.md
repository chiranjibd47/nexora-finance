# Nexora Finance — Notification Detection Specification

## 1. Objective & Architecture

Nexora's standout capability is **real-time, zero-friction transaction detection** from Android system notifications posted by supported banking, UPI, and credit card applications.

### Privacy Guarantees
- **No SMS Permissions Required:** Uses official Android `NotificationListenerService`.
- **Zero Raw Text Disk Persistence:** Raw notification strings are strictly ephemeral. They are evaluated in-memory and immediately garbage-collected. No raw text is written to SQLite, logs, or external servers.
- **Confirmation-First:** Detected suggestions are strictly advisory. They never automatically mutate account balances or financial analytics until the user explicitly taps "Confirm".
- **Strict Security Filtering:** Any message containing OTPs, 2FA codes, or account passwords is fundamentally dropped without creating any record.

---

## 2. Notification Processing Pipeline

```
[Android OS Notification]
            │
            ▼
[NexoraNotificationListenerService]
            │
            ├─► 1. Is detection enabled in user settings? (No -> Return)
            ├─► 2. Is sourcePackage in Allowlist? (No -> Return)
            │
            ▼
[Normalization Engine]
            │ - Strip formatting anomalies, zero-width characters, non-breaking spaces
            │ - Standardize currency indicators: "Rs.", "INR", "Rs ", "₹" -> Normalized value
            │ - Extract notification title and body text
            │
            ▼
[Security / Exclusions Filter]
            │ Check against Blacklist Regex:
            │ - OTP / Verification code pattern: `\b(OTP|verification code|one time password|secret code)\b`
            │ - Bill statement notifications: `\b(statement ready|e-statement|account statement)\b`
            │ - Promotional spam: `\b(cashback offer|congratulations you won|pre-approved loan)\b`
            │
            ├─► MATCH: Discard immediately (Exit)
            │
            ▼
[Financial Pattern Matcher]
            │ Run regex matchers in order of specificity:
            │ - UPI Debit / Credit (Google Pay, PhonePe, Paytm, BHIM, Cred)
            │ - Card Transaction (Spent on Credit/Debit card ending XXXX)
            │ - Bank Account Debit / Credit (A/c debited by ..., credited with ...)
            │ - ATM Cash Withdrawal
            │ - Refund Received
            │ - Account-to-Account Transfer
            │
            ├─► NO MATCH: Discard (Exit)
            │
            ▼
[Attribute Extraction]
            │ - Amount: minorUnits (paise)
            │ - Transaction Type: EXPENSE, INCOME, TRANSFER
            │ - Merchant / Counterparty
            │ - Account Number Suffix (e.g., 4 digits)
            │ - Reference ID (UTR / UPI Ref if present)
            │
            ▼
[Category Resolution]
            │ 1. Match merchant against user-learned `MerchantCategoryRule`
            │ 2. Match merchant against built-in merchant dictionary
            │ 3. Fallback: Default/Uncategorized
            │
            ▼
[Confidence Scoring]
            │ - HIGH: Clear amount + verified merchant + matched account suffix
            │ - MEDIUM: Clear amount + merchant extracted, account suffix missing
            │ - LOW: Clear amount, ambiguous merchant or type
            │
            ▼
[Deduplication Check]
            │ Fingerprint = SHA-256(sourcePackage + ":" + amountMinorUnits + ":" + merchant + ":" + timeWindow)
            │ Query `transaction_suggestions` for existing fingerprint
            │
            ├─► FOUND: Discard duplicate (Exit)
            │
            ▼
[Persist Suggestion]
            │ Insert into Room `transaction_suggestions` with status = PENDING_REVIEW
            ▼
[Notify User & Refresh UI]
```

---

## 3. Package Allowlist

Default supported packages for Indian FinTech & Banking:

| Application Name | Package Identifier |
| :--- | :--- |
| Google Pay (Tez) | `com.google.android.apps.nbu.paisa.user` |
| PhonePe | `com.phonepe.app` |
| Paytm | `net.one97.paytm` |
| CRED | `com.cred.android` |
| Amazon Pay | `in.amazon.mShop.android.shopping` |
| BHIM | `in.org.npci.upiapp` |
| SBI YONO / UPI | `com.sbi.lotusintouch`, `com.sbi.upi` |
| HDFC Bank / PayZapp | `com.snapwork.hdfc`, `com.hdfcbank.payzapp` |
| ICICI iMobile | `com.csam.icici.bank.imobile` |
| Axis Mobile | `com.axis.mobile` |
| Kotak 811 | `com.msf.kbank.mobile` |
| PNB ONE | `com.pnb.pnbone` |

Users can add custom package names or toggle individual sources in App Settings.

---

## 4. Extraction Patterns & Regex Specifications

### 4.1 Currency & Amount Pattern
```regex
(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)
```

### 4.2 UPI & Bank Debits (Expenses)
- Pattern A: `(?:debited by|paid|transferred|spent|sent)\s*(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:to|towards|at)\s*([A-Za-z0-9\s&.\-_]+)`
- Pattern B: `Payment of\s*(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)\s*to\s*([A-Za-z0-9\s&.\-_]+)\s*successful`
- Pattern C: `(?:Rs\.?|₹|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:debited from|paid from).*(?:for|to|at)\s*([A-Za-z0-9\s&.\-_]+)`

### 4.3 Bank Credits (Income)
- Pattern A: `(?:credited with|received|deposited)\s*(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:from|by)?\s*([A-Za-z0-9\s&.\-_]*)`
- Pattern B: `(?:INR|Rs\.?|₹)\s*([\d,]+(?:\.\d{1,2})?)\s*credited to your A/c`

### 4.4 Account Number Suffix
```regex
(?:A/c|account|card ending|ending in|acct)\s*(?:no\.?)?\s*(?:[xX*]*(\d{4}))
```

---

## 5. Security & Exclusion Rules

The detector strictly drops any notification that matches any of the following:

```kotlin
val SECURITY_EXCLUSION_REGEX = Regex(
    "(?i)(OTP|one time password|verification code|secret code|do not share|" +
    "statement ready|e-statement|bill generated|bill due on|pre-approved|loan offer)"
)
```

---

## 6. Deduplication Strategy

To prevent spam or repeated notification updates from generating multiple suggestions:
$$\text{TimeBucket} = \lfloor \text{timestampMs} / 60000 \rfloor$$
$$\text{Fingerprint} = \text{SHA-256}(\text{package} \parallel \text{amountMinorUnits} \parallel \text{normalizedMerchant} \parallel \text{TimeBucket})$$

If a suggestion with the same fingerprint exists in `transaction_suggestions` within the last 24 hours, the new notification is silently ignored.

