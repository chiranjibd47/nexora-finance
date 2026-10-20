# Nexora Finance — Cloud Synchronization Protocol

## 1. Synchronization Philosophy

1. **Local-First Authoritative Store:** SQLite remains the immediate source of truth. All user actions execute instantaneously offline.
2. **Outbox Pattern:** Local mutations (inserts, updates, soft-deletes) write to a local `sync_outbox` table within the same SQLite database transaction as the entity mutation.
3. **Incremental Push & Pull:** The sync engine transmits only pending changes and fetches only records updated since the last sync watermark (`last_synced_at`).
4. **Zero Continuous Polling:** Cloud requests occur strictly on trigger events:
   - App foregrounding / resume.
   - User pull-to-refresh / manual sync tap.
   - WorkManager periodic task (constrained to connected network and unmetered connection where available).
5. **Deterministic Conflict Resolution:** Last-Write-Wins (LWW) utilizing monotonic timestamps (`updated_at`) and integer `version` numbers.

---

## 2. Synchronization Protocol Lifecycle

```
[Trigger: Foreground / Manual / WorkManager]
                   │
                   ▼
     [Check Cloud Auth Session]
       ├── Not Logged In ──► Exit (Local-Only Mode)
       └── Valid Token   ──► Continue
                   │
                   ▼
     [Phase 1: Push Local Outbox]
  ┌─────────────────────────────────┐
  │ For each pending Outbox Item:   │
  │ - Read payload snapshot         │
  │ - HTTP POST /rest/v1/{table}    │
  │   with 'Prefer: resolution=merge'│
  │ - If Success (200/201/204):     │
  │     Mark outbox as COMPLETED    │
  │ - If Failure (Network/5xx):     │
  │     Increment retry_count       │
  │     Schedule backoff delay      │
  └────────────────┬────────────────┘
                   │
                   ▼
     [Phase 2: Pull Remote Changes]
  ┌─────────────────────────────────┐
  │ 1. Read last_synced_at watermark│
  │ 2. GET /rest/v1/{table}?        │
  │    updated_at=gt.{last_synced_at│
  │ 3. For each incoming record:    │
  │    - If deleted_at != null:     │
  │        Soft-delete local record │
  │    - Else if remote.updated_at  │
  │      > local.updated_at:        │
  │        Upsert into Room DB      │
  │    - Update account balance     │
  │ 4. Update last_synced_at        │
  └─────────────────────────────────┘
```

---

## 3. Tombstone & Deletion Handling

To prevent deleted records from reappearing when syncing across multiple devices:
- Physical deletions (`DELETE FROM transactions WHERE id = ...`) are replaced with **Soft Deletions**.
- When a user deletes a transaction:
  - `deleted_at = System.currentTimeMillis()`
  - `sync_status = PENDING_UPDATE`
  - A sync outbox entry is generated.
- The remote Supabase table stores `deleted_at`.
- Other devices pulling changes receive the row with `deleted_at IS NOT NULL` and update their local Room database accordingly.
- UI queries filter `WHERE deleted_at IS NULL`.

---

## 4. Conflict Resolution Strategy

When concurrent edits occur on multiple offline devices:
1. **Version & Timestamp Check:** Each entity has `updated_at` (Epoch ms) and `version` (integer).
2. **Incoming Remote vs Local:**
   - If local state has no pending unpushed outbox item for that entity: remote record wins unconditionally.
   - If local state has a pending outbox item:
     - Compare `remote.updated_at` vs `local.updated_at`.
     - The record with the later timestamp wins.
     - If timestamps are identical, the lexicographically higher UUID wins.
3. Balance reconciliation recalculates affected account balances atomically to prevent mathematical drift.

