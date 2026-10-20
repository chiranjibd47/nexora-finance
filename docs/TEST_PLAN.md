# Nexora Finance — Comprehensive Test Plan

## 1. Testing Strategy & Scope

The testing architecture validates financial calculations, notification parsing precision, zero-leak privacy, and reliable synchronization across local and cloud environments.

```
       ┌───────────────────────────────┐
       │   Instrumented & UI Tests     │  Compose UI & End-to-End Acceptance
       ├───────────────────────────────┤
       │   Integration & DB Tests      │  Room In-Memory Tests, Sync Scenarios
       ├───────────────────────────────┤
       │   Domain & Parser Unit Tests  │  Regex Parsers, Money Math, Categories
       └───────────────────────────────┘
```

---

## 2. Notification Parser Unit Tests (`NotificationParserTest`)

| Test Case | Sample Input Text | Expected Outcome |
| :--- | :--- | :--- |
| **UPI Debit (Swiggy)** | `Rs. 450.00 debited from your account for UPI payment to Swiggy.` | Amount: 45000 paise, Type: EXPENSE, Merchant: "Swiggy", Category: "Food & Dining", Confidence: HIGH |
| **UPI Debit (Zomato)** | `Paid ₹320.50 to Zomato UPI ref 3456781290` | Amount: 32050 paise, Type: EXPENSE, Merchant: "Zomato", Category: "Food & Dining" |
| **Card Debit (Amazon)** | `INR 1,499.00 spent on your Credit Card ending 9876 at Amazon India` | Amount: 149900 paise, Type: EXPENSE, Merchant: "Amazon India", Suffix: "9876" |
| **Bank Credit (Salary)** | `Your A/c *4012 is credited with INR 75,000.00 on 31-Oct by SALARY` | Amount: 7500000 paise, Type: INCOME, Merchant: "SALARY", Suffix: "4012" |
| **UPI Credit (Friend)** | `Received ₹1,500.00 from Rahul Sharma via Google Pay` | Amount: 150000 paise, Type: INCOME, Merchant: "Rahul Sharma" |
| **ATM Withdrawal** | `Cash withdrawal of INR 2000 from ATM A/c *5521` | Amount: 200000 paise, Type: EXPENSE, Merchant: "ATM Cash Withdrawal" |
| **Refund Received** | `Refund of ₹699.00 received from Flipkart for order #8812` | Amount: 69900 paise, Type: INCOME, Merchant: "Flipkart", Category: "Shopping" |
| **Security OTP** | `Your OTP for transaction of Rs. 500 at Merchant is 849201. Do not share.` | **DROP (No suggestion created, no storage, no log)** |
| **Bill Reminder** | `Your credit card bill of ₹12,450 is due on 05 Nov.` | **DROP / Ignored (Not an actual transaction yet)** |
| **Bank Statement** | `Your monthly e-statement for account ending 4012 is ready.` | **DROP** |
| **Duplicate Alert** | Same notification received twice within 60 seconds | **Second instance ignored by SHA-256 fingerprint** |
| **Ambiguous Format** | `Transaction alert on your account` (no amount) | **DROP (Cannot construct valid candidate)** |

---

## 3. Financial Exactness & Math Tests (`MoneyTest`)

- Validate zero floating-point drift: `Money.fromPaise(10) + Money.fromPaise(20) == Money.fromPaise(30)`.
- Large balance addition and subtraction without overflow.
- Currency formatting for INR locale (e.g. `₹1,50,000.00`).
- Strict rejection of negative inputs where positive amounts are required.

---

## 4. Database & Relational Integrity Tests (`RoomDatabaseTest`)

- **Account Balance Recalculation:** Adding, editing, and deleting an expense correctly updates `account.current_balance_minor_units`.
- **Atomic Transfers:** Creating a transfer atomically decrements the source account and increments the destination account.
- **Suggestion Confirmation:** Confirming a suggestion marks it as `CONFIRMED` and inserts the corresponding transaction.
- **Category Deletion Restriction:** Attempting to delete a category actively used by transactions respects foreign key rules.

---

## 5. Cloud Synchronization Tests (`SyncEngineTest`)

- **Offline Creation & Queueing:** Transactions created while offline generate valid `sync_outbox` entries.
- **Push & Acknowledgement:** Sync worker successfully pushes outbox entries to remote endpoint and marks them completed.
- **Pull & Merge:** Incoming remote modifications are integrated without duplicating local records.
- **Tombstone Sync:** Soft-deleted transactions propagate deletions correctly to other clients.

