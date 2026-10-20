package com.nexora.finance.data.repository

import androidx.room.withTransaction
import com.nexora.finance.core.model.SuggestionStatus
import com.nexora.finance.core.model.TransactionSource
import com.nexora.finance.core.model.TransactionType
import com.nexora.finance.data.local.NexoraDatabase
import com.nexora.finance.data.local.entity.MerchantCategoryRuleEntity
import com.nexora.finance.data.local.entity.TransactionEntity
import com.nexora.finance.data.local.entity.TransactionSuggestionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SuggestionRepository(
    private val database: NexoraDatabase,
    private val transactionRepository: TransactionRepository
) {

    private val suggestionDao = database.transactionSuggestionDao()
    private val merchantRuleDao = database.merchantCategoryRuleDao()

    fun getPendingSuggestionsFlow(): Flow<List<TransactionSuggestionEntity>> =
        suggestionDao.getPendingSuggestionsFlow()

    fun getPendingCountFlow(): Flow<Int> =
        suggestionDao.getPendingCountFlow()

    suspend fun insertSuggestion(suggestion: TransactionSuggestionEntity): Long =
        suggestionDao.insertSuggestion(suggestion)

    suspend fun confirmSuggestion(
        suggestion: TransactionSuggestionEntity,
        finalAccountId: String,
        finalCategoryId: String,
        finalAmountMinorUnits: Long,
        finalMerchant: String,
        finalType: TransactionType,
        finalDate: Long = System.currentTimeMillis()
    ): TransactionEntity {
        return database.withTransaction {
            val transactionId = UUID.randomUUID().toString()

            val confirmedTransaction = TransactionEntity(
                id = transactionId,
                accountId = finalAccountId,
                categoryId = finalCategoryId,
                amountMinorUnits = finalAmountMinorUnits,
                currency = suggestion.currency,
                transactionType = finalType,
                merchant = finalMerchant.trim(),
                description = "Detected from ${suggestion.sourcePackage.substringAfterLast('.')}",
                transactionDate = finalDate,
                source = TransactionSource.NOTIFICATION_SUGGESTION
            )

            // 1. Create the confirmed transaction (updates balance and sync outbox atomically)
            transactionRepository.createTransaction(confirmedTransaction)

            // 2. Mark suggestion as CONFIRMED
            suggestionDao.updateStatus(
                id = suggestion.id,
                status = SuggestionStatus.CONFIRMED,
                relatedTransactionId = transactionId
            )

            // 3. Learn merchant-to-category rule for future suggestions
            if (finalMerchant.isNotBlank()) {
                val normalizedPattern = finalMerchant.trim().uppercase()
                merchantRuleDao.upsertRule(
                    MerchantCategoryRuleEntity(
                        id = UUID.randomUUID().toString(),
                        merchantPattern = normalizedPattern,
                        categoryId = finalCategoryId
                    )
                )
            }

            confirmedTransaction
        }
    }

    suspend fun dismissSuggestion(suggestionId: String) {
        suggestionDao.updateStatus(suggestionId, SuggestionStatus.DISMISSED)
    }

    suspend fun dismissAllPending() {
        suggestionDao.dismissAllPending()
    }
}

