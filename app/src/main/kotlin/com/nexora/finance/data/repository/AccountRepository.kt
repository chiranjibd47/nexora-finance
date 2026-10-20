package com.nexora.finance.data.repository

import androidx.room.withTransaction
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.AccountEntity
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

class AccountRepository(private val database: NexoraDatabase) {

    private val accountDao = database.accountDao()
    private val syncOutboxDao = database.syncOutboxDao()

    fun getAllAccountsFlow(): Flow<List<AccountEntity>> =
        accountDao.getAllAccountsFlow()

    suspend fun getAccountById(id: String): AccountEntity? =
        accountDao.getAccountById(id)

    suspend fun createAccount(account: AccountEntity) {
        database.withTransaction {
            accountDao.insertAccount(account)
            syncOutboxDao.insertOutboxItem(
                SyncOutboxEntity(
                    entityType = "ACCOUNT",
                    entityId = account.id,
                    operation = "INSERT",
                    payloadJson = """{"id":"${account.id}","name":"${account.name.replace("\"", "\\\"")}","account_type":"${account.accountType.name}","currency":"${account.currency}","opening_balance_minor_units":${account.openingBalanceMinorUnits},"current_balance_minor_units":${account.currentBalanceMinorUnits},"account_number_suffix":${if (account.accountNumberSuffix != null) "\"${account.accountNumberSuffix}\"" else "null"},"color_hex":"${account.colorHex}","is_archived":${account.isArchived},"created_at":${account.createdAt},"updated_at":${account.updatedAt},"version":${account.version}}"""
                )
            )
        }
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    suspend fun updateAccount(account: AccountEntity) {
        database.withTransaction {
            accountDao.updateAccount(account)
            syncOutboxDao.insertOutboxItem(
                SyncOutboxEntity(
                    entityType = "ACCOUNT",
                    entityId = account.id,
                    operation = "UPDATE",
                    payloadJson = """{"id":"${account.id}","name":"${account.name.replace("\"", "\\\"")}","account_type":"${account.accountType.name}","currency":"${account.currency}","current_balance_minor_units":${account.currentBalanceMinorUnits},"account_number_suffix":${if (account.accountNumberSuffix != null) "\"${account.accountNumberSuffix}\"" else "null"},"color_hex":"${account.colorHex}","is_archived":${account.isArchived},"updated_at":${account.updatedAt},"version":${account.version}}"""
                )
            )
        }
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }
}

