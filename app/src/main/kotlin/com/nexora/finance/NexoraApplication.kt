package com.nexora.finance

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.remote.supabase.SupabaseAuthService
import com.nexora.finance.data.remote.supabase.SupabaseRestClient
import com.nexora.finance.data.repository.AccountRepository
import com.nexora.finance.data.repository.BudgetRepository
import com.nexora.finance.data.repository.CategoryRepository
import com.nexora.finance.data.repository.SavingsGoalRepository
import com.nexora.finance.data.repository.SuggestionRepository
import com.nexora.finance.data.repository.TransactionRepository
import com.nexora.finance.data.sync.SyncEngine
import com.nexora.finance.data.sync.SyncWorker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NexoraApplication : Application() {

    lateinit var database: NexoraDatabase
        private set

    lateinit var accountRepository: AccountRepository
        private set

    lateinit var transactionRepository: TransactionRepository
        private set

    lateinit var categoryRepository: CategoryRepository
        private set

    lateinit var budgetRepository: BudgetRepository
        private set

    lateinit var savingsGoalRepository: SavingsGoalRepository
        private set

    lateinit var suggestionRepository: SuggestionRepository
        private set

    lateinit var obligationRepository: com.nexora.finance.data.repository.ObligationRepository
        private set

    lateinit var authService: SupabaseAuthService
        private set

    lateinit var syncEngine: SyncEngine
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = NexoraDatabase.getInstance(this)
        transactionRepository = TransactionRepository(database)
        accountRepository = AccountRepository(database)
        categoryRepository = CategoryRepository(database)
        budgetRepository = BudgetRepository(database)
        savingsGoalRepository = SavingsGoalRepository(database)
        suggestionRepository = SuggestionRepository(database, transactionRepository)
        obligationRepository = com.nexora.finance.data.repository.ObligationRepository(database, transactionRepository)

        com.nexora.finance.service.ObligationReminderWorker.schedulePeriodicReminders(this)

        authService = SupabaseAuthService(this, database.appSettingsDao())
        val restClient = SupabaseRestClient(authService)
        syncEngine = SyncEngine(database, restClient, authService)

        CoroutineScope(Dispatchers.IO).launch {
            val enabled = database.appSettingsDao().getSetting("auto_sync_enabled")?.toBooleanStrictOrNull() ?: true
            val minutes = database.appSettingsDao().getSetting("auto_sync_interval_minutes")?.toLongOrNull() ?: 60L
            schedulePeriodicSync(minutes, enabled)
        }
    }

    fun schedulePeriodicSync(intervalMinutes: Long, isEnabled: Boolean) {
        if (!isEnabled) {
            WorkManager.getInstance(this).cancelUniqueWork("NexoraSyncWork")
            return
        }

        val safeMinutes = intervalMinutes.coerceAtLeast(15L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = PeriodicWorkRequestBuilder<SyncWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "NexoraSyncWork",
            ExistingPeriodicWorkPolicy.UPDATE,
            syncWorkRequest
        )
    }

    fun triggerSyncIfLoggedIn() {
        if (::authService.isInitialized && authService.isLoggedIn()) {
            CoroutineScope(Dispatchers.IO).launch {
                syncEngine.synchronize()
            }
        }
    }

    companion object {
        lateinit var instance: NexoraApplication
            private set
    }
}

