package com.nexora.finance.data.repository

import androidx.room.withTransaction
import com.nexora.finance.core.model.SyncStatus
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.SyncOutboxEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class TransactionRepository(private val database: NexoraDatabase) {

    private val transactionDao = database.transactionDao()
    private val accountDao = database.accountDao()
    private val syncOutboxDao = database.syncOutboxDao()

    fun getAllTransactionsFlow(): Flow<List<TransactionEntity>> =
        transactionDao.getAllTransactionsFlow()

    fun getRecentTransactionsFlow(limit: Int = 10): Flow<List<TransactionEntity>> =
        transactionDao.getRecentTransactionsFlow(limit)

    fun getTransactionsBetweenFlow(startDate: Long, endDate: Long): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsBetween(startDate, endDate)

    suspend fun createTransaction(transaction: TransactionEntity) {
        database.withTransaction {
            // 1. Insert transaction
            transactionDao.insertTransaction(transaction)

            // 2. Adjust account balances
            val sourceAccount = accountDao.getAccountById(transaction.accountId)
                ?: throw IllegalArgumentException("Source account not found: ${transaction.accountId}")

            when (transaction.transactionType) {
                TransactionType.EXPENSE -> {
                    val newBalance = sourceAccount.currentBalanceMinorUnits - transaction.amountMinorUnits
                    accountDao.updateBalance(sourceAccount.id, newBalance)
                }
                TransactionType.INCOME -> {
                    val newBalance = sourceAccount.currentBalanceMinorUnits + transaction.amountMinorUnits
                    accountDao.updateBalance(sourceAccount.id, newBalance)
                }
                TransactionType.TRANSFER -> {
                    val destId = transaction.destinationAccountId
                        ?: throw IllegalArgumentException("Destination account required for transfer")
                    val destAccount = accountDao.getAccountById(destId)
                        ?: throw IllegalArgumentException("Destination account not found: $destId")

                    val newSourceBalance = sourceAccount.currentBalanceMinorUnits - transaction.amountMinorUnits
                    val newDestBalance = destAccount.currentBalanceMinorUnits + transaction.amountMinorUnits

                    accountDao.updateBalance(sourceAccount.id, newSourceBalance)
                    accountDao.updateBalance(destAccount.id, newDestBalance)
                }
            }

            // 3. Stage in Sync Outbox
            syncOutboxDao.insertOutboxItem(
                SyncOutboxEntity(
                    entityType = "TRANSACTION",
                    entityId = transaction.id,
                    operation = "INSERT",
                    payloadJson = serializeTransaction(transaction)
                )
            )
        }
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        database.withTransaction {
            // 1. Soft-delete transaction
            transactionDao.softDeleteTransaction(transaction.id)

            // 2. Revert account balances
            val sourceAccount = accountDao.getAccountById(transaction.accountId)
            if (sourceAccount != null) {
                when (transaction.transactionType) {
                    TransactionType.EXPENSE -> {
                        val revertedBalance = sourceAccount.currentBalanceMinorUnits + transaction.amountMinorUnits
                        accountDao.updateBalance(sourceAccount.id, revertedBalance)
                    }
                    TransactionType.INCOME -> {
                        val revertedBalance = sourceAccount.currentBalanceMinorUnits - transaction.amountMinorUnits
                        accountDao.updateBalance(sourceAccount.id, revertedBalance)
                    }
                    TransactionType.TRANSFER -> {
                        val destId = transaction.destinationAccountId
                        val destAccount = if (destId != null) accountDao.getAccountById(destId) else null
                        val revertedSource = sourceAccount.currentBalanceMinorUnits + transaction.amountMinorUnits
                        accountDao.updateBalance(sourceAccount.id, revertedSource)
                        if (destAccount != null) {
                            val revertedDest = destAccount.currentBalanceMinorUnits - transaction.amountMinorUnits
                            accountDao.updateBalance(destAccount.id, revertedDest)
                        }
                    }
                }
            }

            // 3. Stage in Sync Outbox
            syncOutboxDao.insertOutboxItem(
                SyncOutboxEntity(
                    entityType = "TRANSACTION",
                    entityId = transaction.id,
                    operation = "DELETE",
                    payloadJson = """{"id":"${transaction.id}","deleted_at":${System.currentTimeMillis()}}"""
                )
            )
        }
        com.nexora.finance.NexoraApplication.instance.triggerSyncIfLoggedIn()
    }

    private fun serializeTransaction(t: TransactionEntity): String {
        return """{"id":"${t.id}","account_id":"${t.accountId}","destination_account_id":${if (t.destinationAccountId != null) "\"${t.destinationAccountId}\"" else "null"},"category_id":"${t.categoryId}","amount_minor_units":${t.amountMinorUnits},"currency":"${t.currency}","transaction_type":"${t.transactionType.name}","merchant":"${t.merchant.replace("\"", "\\\"")}","description":"${t.description.replace("\"", "\\\"")}","transaction_date":${t.transactionDate},"source":"${t.source.name}","reference_id":${if (t.referenceId != null) "\"${t.referenceId}\"" else "null"},"created_at":${t.createdAt},"updated_at":${t.updatedAt},"version":${t.version}}"""
    }
}

