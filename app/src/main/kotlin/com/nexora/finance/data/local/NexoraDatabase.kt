package com.nexora.finance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.converter.Converters
import com.nexora.finance.data.local.dao.AccountDao
import com.nexora.finance.data.local.dao.AppSettingsDao
import com.nexora.finance.data.local.dao.BudgetDao
import com.nexora.finance.data.local.dao.CategoryDao
import com.nexora.finance.data.local.dao.MerchantCategoryRuleDao
import com.nexora.finance.data.local.dao.ObligationDao
import com.nexora.finance.data.local.dao.ObligationPaymentDao
import com.nexora.finance.data.local.dao.SavingsGoalDao
import com.nexora.finance.data.local.dao.SyncOutboxDao
import com.nexora.finance.data.local.dao.TransactionDao
import com.nexora.finance.data.local.dao.TransactionSuggestionDao
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.AppSettingsEntity
import com.nexora.finance.data.local.entity.BudgetEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.MerchantCategoryRuleEntity
import com.nexora.finance.data.local.entity.ObligationEntity
import com.nexora.finance.data.local.entity.ObligationPaymentEntity
import com.nexora.finance.data.local.entity.SavingsGoalEntity
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import androidx.room.migration.Migration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        TransactionSuggestionEntity::class,
        MerchantCategoryRuleEntity::class,
        SyncOutboxEntity::class,
        AppSettingsEntity::class,
        ObligationEntity::class,
        ObligationPaymentEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class NexoraDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun transactionSuggestionDao(): TransactionSuggestionDao
    abstract fun merchantCategoryRuleDao(): MerchantCategoryRuleDao
    abstract fun syncOutboxDao(): SyncOutboxDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun obligationDao(): ObligationDao
    abstract fun obligationPaymentDao(): ObligationPaymentDao

    companion object {
        @Volatile
        private var INSTANCE: NexoraDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `obligations` (
                        `id` TEXT NOT NULL,
                        `user_id` TEXT,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount_minor_units` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `category_id` TEXT,
                        `account_id` TEXT,
                        `due_date` INTEGER NOT NULL,
                        `recurrence` TEXT NOT NULL,
                        `day_of_month` INTEGER,
                        `status` TEXT NOT NULL,
                        `notes` TEXT,
                        `reminder_days_before` TEXT NOT NULL,
                        `auto_mark_paid` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `sync_status` TEXT NOT NULL,
                        `loan_type` TEXT,
                        `original_principal_minor_units` INTEGER,
                        `outstanding_principal_minor_units` INTEGER,
                        `annual_interest_rate` REAL,
                        `total_tenure_months` INTEGER,
                        `remaining_tenure_months` INTEGER,
                        `emi_amount_minor_units` INTEGER,
                        `loan_start_date` INTEGER,
                        `credit_limit_minor_units` INTEGER,
                        `statement_balance_minor_units` INTEGER,
                        `minimum_due_minor_units` INTEGER,
                        `statement_date` INTEGER,
                        `grace_period_days` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_category_id` ON `obligations` (`category_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_account_id` ON `obligations` (`account_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_status` ON `obligations` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligations_due_date` ON `obligations` (`due_date`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `obligation_payments` (
                        `id` TEXT NOT NULL,
                        `obligation_id` TEXT NOT NULL,
                        `due_date` INTEGER NOT NULL,
                        `amount_due_minor_units` INTEGER NOT NULL,
                        `amount_paid_minor_units` INTEGER NOT NULL,
                        `paid_date` INTEGER,
                        `linked_transaction_id` TEXT,
                        `status` TEXT NOT NULL,
                        `installment_number` INTEGER,
                        `notes` TEXT,
                        `created_at` INTEGER NOT NULL,
                        `sync_status` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`obligation_id`) REFERENCES `obligations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`linked_transaction_id`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligation_payments_obligation_id` ON `obligation_payments` (`obligation_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligation_payments_linked_transaction_id` ON `obligation_payments` (`linked_transaction_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligation_payments_status` ON `obligation_payments` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_obligation_payments_due_date` ON `obligation_payments` (`due_date`)")
            }
        }

        fun getInstance(context: Context): NexoraDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NexoraDatabase::class.java,
                    "nexora_finance.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = INSTANCE ?: return@launch
                    seedDefaultCategories(database.categoryDao())
                    seedDefaultAccounts(database.accountDao())
                }
            }

            private suspend fun seedDefaultCategories(categoryDao: CategoryDao) {
                val defaults = listOf(
                    CategoryEntity("aeebb4a7-1d0c-365f-9271-a9af7bbe9c12", null, "Food & Dining", TransactionType.EXPENSE, "restaurant", "#FF6B6B", true),
                    CategoryEntity("32b63ca8-b145-3f0c-8073-131f8d052119", null, "Shopping", TransactionType.EXPENSE, "shopping_bag", "#4D96FF", true),
                    CategoryEntity("5099362e-a573-3301-bd3a-700b924d354e", null, "Transport", TransactionType.EXPENSE, "directions_car", "#FFD93D", true),
                    CategoryEntity("653cedd1-9aa8-3fa5-ad9f-80456f521c71", null, "Entertainment", TransactionType.EXPENSE, "movie", "#6BCB77", true),
                    CategoryEntity("a1f02e10-a47f-3c0e-8f1c-f8591efdb4d7", null, "Utilities & Bills", TransactionType.EXPENSE, "receipt_long", "#9D4EDD", true),
                    CategoryEntity("1c363635-c0a7-31d1-a41d-eaefe02ad7fb", null, "Healthcare", TransactionType.EXPENSE, "medical_services", "#FF577F", true),
                    CategoryEntity("bf1f563d-f36d-3a78-a4af-5fa7d7702834", null, "Housing & Rent", TransactionType.EXPENSE, "home", "#457B9D", true),
                    CategoryEntity("e08a0251-49ce-3094-9246-e826410361b5", null, "Salary", TransactionType.INCOME, "payments", "#10B981", true),
                    CategoryEntity("af15a45d-322d-39d6-bcfd-6f69a377c3d2", null, "Investments", TransactionType.INCOME, "trending_up", "#0EA5E9", true),
                    CategoryEntity("18dc68ae-0cdb-3d18-9ed2-948b7a491b9c", null, "General", TransactionType.EXPENSE, "category", "#94A3B8", true)
                )
                categoryDao.insertCategories(defaults)
            }

            private suspend fun seedDefaultAccounts(accountDao: AccountDao) {
                val primaryCash = AccountEntity(
                    id = "b22b5e24-135f-352a-b495-751b899bed72",
                    name = "Cash Wallet",
                    accountType = AccountType.CASH,
                    openingBalanceMinorUnits = 0L,
                    currentBalanceMinorUnits = 0L,
                    colorHex = "#10B981"
                )
                val primaryBank = AccountEntity(
                    id = "4e9477c3-81e1-32bb-9b3a-5b911bf30346",
                    name = "Primary Bank A/c",
                    accountType = AccountType.BANK,
                    openingBalanceMinorUnits = 0L,
                    currentBalanceMinorUnits = 0L,
                    colorHex = "#1E88E5"
                )
                accountDao.insertAccount(primaryCash)
                accountDao.insertAccount(primaryBank)
            }
        }
    }
}

