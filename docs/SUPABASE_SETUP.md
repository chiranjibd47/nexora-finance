# Nexora Finance — Supabase Cloud Backend Setup

## 1. Overview
Nexora Finance uses **Supabase** (PostgreSQL + PostgREST + GoTrue Auth) for optional multi-device synchronization.

### Security Guarantees:
- **No Service-Role Key:** Never put the `service_role` key in the mobile application.
- **Row Level Security (RLS):** Enabled on 100% of tables. Each query is scoped strictly to `auth.uid() = user_id`.
- **Zero Raw Notification Sync:** Detected notification text stays strictly on the client device; only user-confirmed transactions sync to Supabase.

---

## 2. Supabase SQL Migration Script

Run this SQL in the **Supabase SQL Editor** to initialize the database:

```sql
-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 1. ACCOUNTS TABLE
CREATE TABLE IF NOT EXISTS public.accounts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    account_type TEXT NOT NULL CHECK (account_type IN ('BANK', 'CASH', 'CREDIT_CARD', 'WALLET', 'INVESTMENT')),
    currency TEXT NOT NULL DEFAULT 'INR',
    opening_balance_minor_units BIGINT NOT NULL DEFAULT 0,
    current_balance_minor_units BIGINT NOT NULL DEFAULT 0,
    account_number_suffix TEXT,
    color_hex TEXT NOT NULL DEFAULT '#1E88E5',
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version INT NOT NULL DEFAULT 1
);

-- 2. CATEGORIES TABLE
CREATE TABLE IF NOT EXISTS public.categories (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID REFERENCES auth.users(id) ON DELETE CASCADE, -- NULL for system global defaults
    name TEXT NOT NULL,
    category_type TEXT NOT NULL CHECK (category_type IN ('EXPENSE', 'INCOME', 'BOTH')),
    icon_name TEXT NOT NULL DEFAULT 'category',
    color_hex TEXT NOT NULL DEFAULT '#757575',
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. TRANSACTIONS TABLE
CREATE TABLE IF NOT EXISTS public.transactions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES public.accounts(id) ON DELETE RESTRICT,
    destination_account_id UUID REFERENCES public.accounts(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL REFERENCES public.categories(id) ON DELETE RESTRICT,
    amount_minor_units BIGINT NOT NULL CHECK (amount_minor_units > 0),
    currency TEXT NOT NULL DEFAULT 'INR',
    transaction_type TEXT NOT NULL CHECK (transaction_type IN ('EXPENSE', 'INCOME', 'TRANSFER')),
    merchant TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    transaction_date TIMESTAMPTZ NOT NULL,
    source TEXT NOT NULL DEFAULT 'MANUAL',
    reference_id TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ, -- Tombstone for multi-device sync
    version INT NOT NULL DEFAULT 1
);

-- 4. BUDGETS TABLE
CREATE TABLE IF NOT EXISTS public.budgets (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES public.categories(id) ON DELETE CASCADE,
    amount_minor_units BIGINT NOT NULL,
    currency TEXT NOT NULL DEFAULT 'INR',
    period TEXT NOT NULL DEFAULT 'MONTHLY',
    start_date TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. SAVINGS GOALS TABLE
CREATE TABLE IF NOT EXISTS public.savings_goals (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    target_amount_minor_units BIGINT NOT NULL,
    current_amount_minor_units BIGINT NOT NULL DEFAULT 0,
    currency TEXT NOT NULL DEFAULT 'INR',
    target_date TIMESTAMPTZ,
    color_hex TEXT NOT NULL DEFAULT '#4CAF50',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- INDEXES FOR FAST SYNC QUERIES
CREATE INDEX IF NOT EXISTS idx_supabase_accounts_sync ON public.accounts (user_id, updated_at);
CREATE INDEX IF NOT EXISTS idx_supabase_transactions_sync ON public.transactions (user_id, updated_at);
CREATE INDEX IF NOT EXISTS idx_supabase_categories_sync ON public.categories (user_id, updated_at);
CREATE INDEX IF NOT EXISTS idx_supabase_budgets_sync ON public.budgets (user_id, updated_at);
CREATE INDEX IF NOT EXISTS idx_supabase_goals_sync ON public.savings_goals (user_id, updated_at);

-- ROW LEVEL SECURITY (RLS) POLICIES
ALTER TABLE public.accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.budgets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.savings_goals ENABLE ROW LEVEL SECURITY;

-- Accounts RLS
CREATE POLICY "Users can manage own accounts" ON public.accounts
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Categories RLS (Allow reading global defaults or own categories)
CREATE POLICY "Users can read defaults and own categories" ON public.categories
    FOR SELECT USING (user_id IS NULL OR auth.uid() = user_id);

CREATE POLICY "Users can manage own categories" ON public.categories
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Transactions RLS
CREATE POLICY "Users can manage own transactions" ON public.transactions
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Budgets RLS
CREATE POLICY "Users can manage own budgets" ON public.budgets
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Savings Goals RLS
CREATE POLICY "Users can manage own goals" ON public.savings_goals
    FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
```

---

## 3. Client Configuration

Configure the project in `local.properties` or environment variables:

```properties
SUPABASE_URL=https://your-project-id.supabase.co
SUPABASE_ANON_KEY=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

The application checks if these values are configured. If absent or invalid, the app operates gracefully in **100% Offline / Local-Only Mode**.

