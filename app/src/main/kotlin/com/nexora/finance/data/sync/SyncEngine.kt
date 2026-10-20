package com.nexora.finance.data.sync

import android.util.Log
import com.nexora.finance.core.model.AccountType
import com.nexora.finance.core.model.BudgetPeriod
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.AppSettingsEntity
import com.nexora.finance.data.local.entity.BudgetEntity
import com.nexora.finance.data.local.entity.CategoryEntity
import com.nexora.finance.data.local.entity.SavingsGoalEntity
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import com.nexora.finance.data.remote.supabase.SupabaseAuthService
import com.nexora.finance.data.remote.supabase.SupabaseRestClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class SyncEngine(
    private val database: NexoraDatabase,
    private val restClient: SupabaseRestClient,
    private val authService: SupabaseAuthService
) {

    companion object {
        const val FALLBACK_CATEGORY_ID = "18dc68ae-0cdb-3d18-9ed2-948b7a491b9c" // General
        const val FALLBACK_ACCOUNT_ID = "f8c19ab5-0c2c-487b-920a-f4015392ef62" // Primary Bank A/c
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedAt = MutableStateFlow(0L)
    val lastSyncedAt: StateFlow<Long> = _lastSyncedAt.asStateFlow()

    private val outboxDao = database.syncOutboxDao()
    private val appSettingsDao = database.appSettingsDao()

    suspend fun synchronize(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!authService.isLoggedIn()) {
            return@withContext Result.success(Unit) // Local-only mode, nothing to sync
        }

        if (_isSyncing.value) return@withContext Result.success(Unit)
        _isSyncing.value = true

        try {
            // Phase 1: Pull remote updates FIRST so we have the latest remote accounts, categories, transactions
            pullRemoteChanges()

            // Phase 2: Stage any offline-created local records into outbox if not already staged
            stageUnsyncedLocalRecords()

            // Phase 3: Push pending local outbox mutations to Supabase with self-healing foreign keys
            pushPendingOutbox()

            val now = System.currentTimeMillis()
            _lastSyncedAt.value = now
            appSettingsDao.setSetting(AppSettingsEntity("last_synced_at", now.toString()))

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("SyncEngine", "Synchronization failed", e)
            Result.failure(e)
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun stageUnsyncedLocalRecords() {
        val existingOutboxIds = outboxDao.getPendingOutboxItems().map { it.entityId }.toSet()

        // 1. Stage Custom Categories
        val categories = database.categoryDao().getAllCategoriesList()
        for (cat in categories) {
            if (!cat.isDefault && !existingOutboxIds.contains(cat.id)) {
                outboxDao.insertOutboxItem(
                    SyncOutboxEntity(
                        entityType = "CATEGORY",
                        entityId = cat.id,
                        operation = "INSERT",
                        payloadJson = """{"id":"${cat.id}","name":"${cat.name.replace("\"", "\\\"")}","category_type":"${cat.categoryType.name}","icon_name":"${cat.iconName}","color_hex":"${cat.colorHex}","is_default":${cat.isDefault},"created_at":${cat.createdAt},"updated_at":${cat.updatedAt}}"""
                    )
                )
            }
        }

        // 2. Stage Accounts
        val accounts = database.accountDao().getPendingSyncAccounts()
        for (acc in accounts) {
            if (!existingOutboxIds.contains(acc.id)) {
                outboxDao.insertOutboxItem(
                    SyncOutboxEntity(
                        entityType = "ACCOUNT",
                        entityId = acc.id,
                        operation = "INSERT",
                        payloadJson = """{"id":"${acc.id}","name":"${acc.name.replace("\"", "\\\"")}","account_type":"${acc.accountType.name}","currency":"${acc.currency}","opening_balance_minor_units":${acc.openingBalanceMinorUnits},"current_balance_minor_units":${acc.currentBalanceMinorUnits},"account_number_suffix":${if (acc.accountNumberSuffix != null) "\"${acc.accountNumberSuffix}\"" else "null"},"color_hex":"${acc.colorHex}","is_archived":${acc.isArchived},"created_at":${acc.createdAt},"updated_at":${acc.updatedAt},"version":${acc.version}}"""
                    )
                )
            }
        }

        // 3. Stage Transactions
        val transactions = database.transactionDao().getPendingSyncTransactions()
        for (tx in transactions) {
            if (!existingOutboxIds.contains(tx.id)) {
                outboxDao.insertOutboxItem(
                    SyncOutboxEntity(
                        entityType = "TRANSACTION",
                        entityId = tx.id,
                        operation = "INSERT",
                        payloadJson = """{"id":"${tx.id}","account_id":"${tx.accountId}","destination_account_id":${if (tx.destinationAccountId != null) "\"${tx.destinationAccountId}\"" else "null"},"category_id":"${tx.categoryId}","amount_minor_units":${tx.amountMinorUnits},"currency":"${tx.currency}","transaction_type":"${tx.transactionType.name}","merchant":"${tx.merchant.replace("\"", "\\\"")}","description":"${tx.description.replace("\"", "\\\"")}","transaction_date":${tx.transactionDate},"source":"${tx.source.name}","reference_id":${if (tx.referenceId != null) "\"${tx.referenceId}\"" else "null"},"created_at":${tx.createdAt},"updated_at":${tx.updatedAt},"version":${tx.version}}"""
                    )
                )
            }
        }

        // 4. Stage Budgets
        val budgets = database.budgetDao().getPendingSyncBudgets()
        for (b in budgets) {
            if (!existingOutboxIds.contains(b.id)) {
                outboxDao.insertOutboxItem(
                    SyncOutboxEntity(
                        entityType = "BUDGET",
                        entityId = b.id,
                        operation = "INSERT",
                        payloadJson = """{"id":"${b.id}","category_id":"${b.categoryId}","amount_minor_units":${b.amountMinorUnits},"currency":"${b.currency}","period":"${b.period.name}","start_date":${b.startDate},"created_at":${b.createdAt},"updated_at":${b.updatedAt}}"""
                    )
                )
            }
        }

        // 5. Stage Savings Goals
        val goals = database.savingsGoalDao().getPendingSyncGoals()
        for (g in goals) {
            if (!existingOutboxIds.contains(g.id)) {
                outboxDao.insertOutboxItem(
                    SyncOutboxEntity(
                        entityType = "SAVINGS_GOAL",
                        entityId = g.id,
                        operation = "INSERT",
                        payloadJson = """{"id":"${g.id}","name":"${g.name.replace("\"", "\\\"")}","target_amount_minor_units":${g.targetAmountMinorUnits},"current_amount_minor_units":${g.currentAmountMinorUnits},"currency":"${g.currency}","target_date":${if (g.targetDate != null) "${g.targetDate}" else "null"},"color_hex":"${g.colorHex}","created_at":${g.createdAt},"updated_at":${g.updatedAt}}"""
                    )
                )
            }
        }
    }

    private suspend fun pushPendingOutbox() {
        val userId = authService.getUserId() ?: return
        val pendingItems = outboxDao.getPendingOutboxItems()
        if (pendingItems.isEmpty()) return

        // Sort items in strict dependency order: CATEGORY -> ACCOUNT -> TRANSACTION -> BUDGET -> SAVINGS_GOAL
        val typePriority = mapOf("CATEGORY" to 1, "ACCOUNT" to 2, "TRANSACTION" to 3, "BUDGET" to 4, "SAVINGS_GOAL" to 5)
        val sortedItems = pendingItems.sortedBy { typePriority[it.entityType] ?: 99 }

        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        for (item in sortedItems) {
            val tableName = when (item.entityType) {
                "ACCOUNT" -> "accounts"
                "TRANSACTION" -> "transactions"
                "CATEGORY" -> "categories"
                "BUDGET" -> "budgets"
                "SAVINGS_GOAL" -> "savings_goals"
                else -> continue
            }

            try {
                val json = JSONObject(item.payloadJson)
                // Attach authenticated user_id
                if (!json.has("user_id") && item.entityType != "CATEGORY") {
                    json.put("user_id", userId)
                }

                // Format epoch timestamps to ISO-8601 for PostgreSQL TIMESTAMPTZ columns
                for (timeKey in listOf("transaction_date", "created_at", "updated_at", "start_date", "target_date", "deleted_at")) {
                    if (json.has(timeKey)) {
                        val epoch = json.optLong(timeKey, -1L)
                        if (epoch > 0L) {
                            json.put(timeKey, isoFormat.format(Date(epoch)))
                        }
                    }
                }

                // If pushing a TRANSACTION, ensure parent account and category exist in Supabase
                if (item.entityType == "TRANSACTION") {
                    val accId = json.optString("account_id")
                    val catId = json.optString("category_id")

                    // Push local account first if present
                    val localAcc = database.accountDao().getAccountById(accId)
                    if (localAcc != null) {
                        val accPayload = JSONObject().apply {
                            put("id", localAcc.id)
                            put("user_id", userId)
                            put("name", localAcc.name)
                            put("account_type", localAcc.accountType.name)
                            put("currency", localAcc.currency)
                            put("opening_balance_minor_units", localAcc.openingBalanceMinorUnits)
                            put("current_balance_minor_units", localAcc.currentBalanceMinorUnits)
                            put("color_hex", localAcc.colorHex)
                            put("is_archived", localAcc.isArchived)
                            put("created_at", isoFormat.format(Date(localAcc.createdAt)))
                            put("updated_at", isoFormat.format(Date(localAcc.updatedAt)))
                        }.toString()
                        restClient.upsert("accounts", accPayload)
                    }

                    // Push local category if present and custom
                    val localCat = database.categoryDao().getCategoryById(catId)
                    if (localCat != null && !localCat.isDefault) {
                        val catPayload = JSONObject().apply {
                            put("id", localCat.id)
                            put("user_id", userId)
                            put("name", localCat.name)
                            put("category_type", localCat.categoryType.name)
                            put("icon_name", localCat.iconName)
                            put("color_hex", localCat.colorHex)
                            put("is_default", false)
                            put("created_at", isoFormat.format(Date(localCat.createdAt)))
                            put("updated_at", isoFormat.format(Date(localCat.updatedAt)))
                        }.toString()
                        restClient.upsert("categories", catPayload)
                    }
                }

                var result = restClient.upsert(tableName, json.toString())

                // Self-healing: If foreign key error occurs on transaction, heal using fallback account/category and retry
                if (result.isFailure && item.entityType == "TRANSACTION") {
                    val err = result.exceptionOrNull()?.message ?: ""
                    if (err.contains("foreign key", ignoreCase = true) || err.contains("fkey", ignoreCase = true)) {
                        if (err.contains("category", ignoreCase = true)) {
                            Log.w("SyncEngine", "Healing category foreign key for transaction ${item.entityId}")
                            json.put("category_id", FALLBACK_CATEGORY_ID)
                            result = restClient.upsert(tableName, json.toString())
                        } else if (err.contains("account", ignoreCase = true)) {
                            Log.w("SyncEngine", "Healing account foreign key for transaction ${item.entityId}")
                            json.put("account_id", FALLBACK_ACCOUNT_ID)
                            result = restClient.upsert(tableName, json.toString())
                        }
                    }
                }

                if (result.isSuccess) {
                    outboxDao.deleteOutboxItem(item.id)
                    // Mark entity SYNCED locally
                    when (item.entityType) {
                        "ACCOUNT" -> database.accountDao().markSynced(item.entityId)
                        "TRANSACTION" -> database.transactionDao().markSynced(item.entityId)
                        "BUDGET" -> database.budgetDao().markSynced(item.entityId)
                        "SAVINGS_GOAL" -> database.savingsGoalDao().markSynced(item.entityId)
                    }
                } else {
                    Log.e("SyncEngine", "Failed to push ${item.entityType} ${item.entityId}: ${result.exceptionOrNull()?.message}")
                    outboxDao.markAttempt(item.id, "FAILED")
                }
            } catch (e: Exception) {
                Log.e("SyncEngine", "Error pushing item ${item.id}", e)
                outboxDao.markAttempt(item.id, "FAILED")
            }
        }
    }

    private suspend fun pullRemoteChanges() {
        val userId = authService.getUserId() ?: return

        // 1. Pull Categories
        val catResult = restClient.fetchAll("categories")
        if (catResult.isSuccess) {
            val jsonStr = catResult.getOrNull().orEmpty()
            if (jsonStr.startsWith("[")) {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.getJSONObject(i)
                        val id = obj.getString("id")
                        val catUserId = if (obj.isNull("user_id")) null else obj.optString("user_id")
                        val name = obj.getString("name")
                        val catTypeStr = obj.optString("category_type", "EXPENSE")
                        val catType = try { TransactionType.valueOf(catTypeStr) } catch (_: Exception) { TransactionType.EXPENSE }
                        val iconName = obj.optString("icon_name", "category")
                        val colorHex = obj.optString("color_hex", "#757575")
                        val isDefault = obj.optBoolean("is_default", false)
                        val createdAt = parseIsoToEpoch(obj.optString("created_at"))
                        val updatedAt = parseIsoToEpoch(obj.optString("updated_at"))

                        database.categoryDao().insertCategory(
                            CategoryEntity(
                                id = id,
                                userId = catUserId,
                                name = name,
                                categoryType = catType,
                                iconName = iconName,
                                colorHex = colorHex,
                                isDefault = isDefault,
                                createdAt = createdAt,
                                updatedAt = updatedAt
                            )
                        )
                    } catch (e: Exception) {
                        Log.e("SyncEngine", "Error inserting pulled category", e)
                    }
                }
            }
        }

        // 2. Pull Accounts
        val accResult = restClient.fetchAll("accounts")
        if (accResult.isSuccess) {
            val jsonStr = accResult.getOrNull().orEmpty()
            if (jsonStr.startsWith("[")) {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.getJSONObject(i)
                        val id = obj.getString("id")
                        val accUserId = if (obj.isNull("user_id")) null else obj.optString("user_id")
                        val name = obj.getString("name")
                        val accTypeStr = obj.optString("account_type", "BANK")
                        val accType = try { AccountType.valueOf(accTypeStr) } catch (_: Exception) { AccountType.BANK }
                        val currency = obj.optString("currency", "INR")
                        val openBal = obj.optLong("opening_balance_minor_units", 0L)
                        val currBal = obj.optLong("current_balance_minor_units", 0L)
                        val suffix = if (obj.isNull("account_number_suffix")) null else obj.optString("account_number_suffix")
                        val colorHex = obj.optString("color_hex", "#1E88E5")
                        val isArchived = obj.optBoolean("is_archived", false)
                        val createdAt = parseIsoToEpoch(obj.optString("created_at"))
                        val updatedAt = parseIsoToEpoch(obj.optString("updated_at"))
                        val version = obj.optInt("version", 1)

                        database.accountDao().insertAccount(
                            AccountEntity(
                                id = id,
                                userId = accUserId,
                                name = name,
                                accountType = accType,
                                currency = currency,
                                openingBalanceMinorUnits = openBal,
                                currentBalanceMinorUnits = currBal,
                                accountNumberSuffix = suffix,
                                colorHex = colorHex,
                                isArchived = isArchived,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                syncStatus = SyncStatus.SYNCED,
                                version = version
                            )
                        )
                    } catch (e: Exception) {
                        Log.e("SyncEngine", "Error inserting pulled account", e)
                    }
                }
            }
        }

        // 3. Pull Transactions
        val txResult = restClient.fetchAll("transactions")
        if (txResult.isSuccess) {
            val jsonStr = txResult.getOrNull().orEmpty()
            if (jsonStr.startsWith("[")) {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.getJSONObject(i)
                        val id = obj.getString("id")
                        val txUserId = if (obj.isNull("user_id")) null else obj.optString("user_id")
                        val accountId = obj.getString("account_id")
                        val destId = if (obj.isNull("destination_account_id")) null else obj.optString("destination_account_id")
                        val categoryId = obj.getString("category_id")
                        val amount = obj.getLong("amount_minor_units")
                        val currency = obj.optString("currency", "INR")
                        val txTypeStr = obj.optString("transaction_type", "EXPENSE")
                        val txType = try { TransactionType.valueOf(txTypeStr) } catch (_: Exception) { TransactionType.EXPENSE }
                        val merchant = obj.getString("merchant")
                        val description = obj.optString("description", "")
                        val txDate = parseIsoToEpoch(obj.getString("transaction_date"))
                        val sourceStr = obj.optString("source", "MANUAL")
                        val source = try { TransactionSource.valueOf(sourceStr) } catch (_: Exception) { TransactionSource.MANUAL }
                        val refId = if (obj.isNull("reference_id")) null else obj.optString("reference_id")
                        val createdAt = parseIsoToEpoch(obj.optString("created_at"))
                        val updatedAt = parseIsoToEpoch(obj.optString("updated_at"))
                        val deletedAt = if (obj.isNull("deleted_at") || obj.optString("deleted_at").isBlank()) null else parseIsoToEpoch(obj.optString("deleted_at"))
                        val version = obj.optInt("version", 1)

                        // Guarantee foreign key parent AccountEntity exists locally
                        if (database.accountDao().getAccountById(accountId) == null) {
                            database.accountDao().insertAccount(
                                AccountEntity(
                                    id = accountId,
                                    userId = txUserId,
                                    name = "Account",
                                    accountType = AccountType.BANK,
                                    currency = currency,
                                    openingBalanceMinorUnits = 0L,
                                    currentBalanceMinorUnits = 0L
                                )
                            )
                        }
                        if (destId != null && database.accountDao().getAccountById(destId) == null) {
                            database.accountDao().insertAccount(
                                AccountEntity(
                                    id = destId,
                                    userId = txUserId,
                                    name = "Destination Account",
                                    accountType = AccountType.BANK,
                                    currency = currency,
                                    openingBalanceMinorUnits = 0L,
                                    currentBalanceMinorUnits = 0L
                                )
                            )
                        }
                        // Guarantee foreign key parent CategoryEntity exists locally
                        if (database.categoryDao().getCategoryById(categoryId) == null) {
                            database.categoryDao().insertCategory(
                                CategoryEntity(
                                    id = categoryId,
                                    userId = txUserId,
                                    name = "General",
                                    categoryType = txType,
                                    isDefault = false
                                )
                            )
                        }

                        database.transactionDao().insertTransaction(
                            TransactionEntity(
                                id = id,
                                userId = txUserId,
                                accountId = accountId,
                                destinationAccountId = destId,
                                categoryId = categoryId,
                                amountMinorUnits = amount,
                                currency = currency,
                                transactionType = txType,
                                merchant = merchant,
                                description = description,
                                transactionDate = txDate,
                                source = source,
                                referenceId = refId,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                deletedAt = deletedAt,
                                syncStatus = SyncStatus.SYNCED,
                                version = version
                            )
                        )
                    } catch (e: Exception) {
                        Log.e("SyncEngine", "Error inserting pulled transaction", e)
                    }
                }
            }
        }

        // 4. Pull Budgets
        val budgetResult = restClient.fetchAll("budgets")
        if (budgetResult.isSuccess) {
            val jsonStr = budgetResult.getOrNull().orEmpty()
            if (jsonStr.startsWith("[")) {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.getJSONObject(i)
                        val id = obj.getString("id")
                        val bUserId = if (obj.isNull("user_id")) null else obj.optString("user_id")
                        val catId = obj.getString("category_id")
                        val amount = obj.getLong("amount_minor_units")
                        val currency = obj.optString("currency", "INR")
                        val periodStr = obj.optString("period", "MONTHLY")
                        val period = try { BudgetPeriod.valueOf(periodStr) } catch (_: Exception) { BudgetPeriod.MONTHLY }
                        val startDate = parseIsoToEpoch(obj.optString("start_date"))
                        val createdAt = parseIsoToEpoch(obj.optString("created_at"))
                        val updatedAt = parseIsoToEpoch(obj.optString("updated_at"))

                        // Guarantee foreign key category exists locally
                        if (database.categoryDao().getCategoryById(catId) == null) {
                            database.categoryDao().insertCategory(
                                CategoryEntity(
                                    id = catId,
                                    userId = bUserId,
                                    name = "Category",
                                    categoryType = TransactionType.EXPENSE,
                                    isDefault = false
                                )
                            )
                        }

                        database.budgetDao().insertBudget(
                            BudgetEntity(
                                id = id,
                                userId = bUserId,
                                categoryId = catId,
                                amountMinorUnits = amount,
                                currency = currency,
                                period = period,
                                startDate = startDate,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                    } catch (e: Exception) {
                        Log.e("SyncEngine", "Error inserting pulled budget", e)
                    }
                }
            }
        }

        // 5. Pull Savings Goals
        val goalResult = restClient.fetchAll("savings_goals")
        if (goalResult.isSuccess) {
            val jsonStr = goalResult.getOrNull().orEmpty()
            if (jsonStr.startsWith("[")) {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.getJSONObject(i)
                        val id = obj.getString("id")
                        val gUserId = if (obj.isNull("user_id")) null else obj.optString("user_id")
                        val name = obj.getString("name")
                        val target = obj.getLong("target_amount_minor_units")
                        val current = obj.optLong("current_amount_minor_units", 0L)
                        val currency = obj.optString("currency", "INR")
                        val targetDate = if (obj.isNull("target_date") || obj.optString("target_date").isBlank()) null else parseIsoToEpoch(obj.optString("target_date"))
                        val colorHex = obj.optString("color_hex", "#4CAF50")
                        val createdAt = parseIsoToEpoch(obj.optString("created_at"))
                        val updatedAt = parseIsoToEpoch(obj.optString("updated_at"))

                        database.savingsGoalDao().insertGoal(
                            SavingsGoalEntity(
                                id = id,
                                userId = gUserId,
                                name = name,
                                targetAmountMinorUnits = target,
                                currentAmountMinorUnits = current,
                                currency = currency,
                                targetDate = targetDate,
                                colorHex = colorHex,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                    } catch (e: Exception) {
                        Log.e("SyncEngine", "Error inserting pulled savings goal", e)
                    }
                }
            }
        }
    }

    private fun parseIsoToEpoch(isoStr: String?): Long {
        if (isoStr.isNullOrBlank()) return System.currentTimeMillis()
        return try {
            java.time.Instant.parse(isoStr).toEpochMilli()
        } catch (_: Exception) {
            try {
                val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                format.parse(isoStr.take(19))?.time ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
    }
}
