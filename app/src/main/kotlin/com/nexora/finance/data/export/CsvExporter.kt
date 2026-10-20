package com.nexora.finance.data.export

import com.nexora.finance.data.local.NexoraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CsvExporter(private val database: NexoraDatabase) {

    suspend fun exportTransactionsToCsv(): String = withContext(Dispatchers.IO) {
        val transactions = database.transactionDao().getPendingSyncTransactions().let {
            // Fetch all non-deleted transactions
            database.transactionDao().getRecentTransactionsFlow(10000)
        }
        val accounts = database.accountDao().getPendingSyncAccounts().associateBy { it.id }
        val categories = database.categoryDao().getAllCategoriesFlow().let {
            // Simple map
            mutableMapOf<String, String>()
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.append("Transaction ID,Date,Type,Merchant,Category,Account,Amount,Currency,Description\n")

        // Read directly from DB via query
        val cursor = database.query(
            "SELECT t.id, t.transaction_date, t.transaction_type, t.merchant, c.name, a.name, t.amount_minor_units, t.currency, t.description " +
                    "FROM transactions t " +
                    "LEFT JOIN categories c ON t.category_id = c.id " +
                    "LEFT JOIN accounts a ON t.account_id = a.id " +
                    "WHERE t.deleted_at IS NULL ORDER BY t.transaction_date DESC",
            null
        )

        cursor.use { c ->
            val idIdx = c.getColumnIndex("id")
            val dateIdx = c.getColumnIndex("transaction_date")
            val typeIdx = c.getColumnIndex("transaction_type")
            val merchantIdx = c.getColumnIndex("merchant")
            val catIdx = c.getColumnIndex("name")
            val accIdx = 5
            val amountIdx = c.getColumnIndex("amount_minor_units")
            val currIdx = c.getColumnIndex("currency")
            val descIdx = c.getColumnIndex("description")

            while (c.moveToNext()) {
                val id = c.getString(idIdx)
                val date = dateFormat.format(Date(c.getLong(dateIdx)))
                val type = c.getString(typeIdx)
                val merchant = escapeCsv(c.getString(merchantIdx))
                val category = escapeCsv(c.getString(catIdx) ?: "Uncategorized")
                val account = escapeCsv(c.getString(accIdx) ?: "Default Account")
                val amount = "%.2f".format(c.getLong(amountIdx) / 100.0)
                val currency = c.getString(currIdx)
                val desc = escapeCsv(c.getString(descIdx) ?: "")

                sb.append("$id,$date,$type,$merchant,$category,$account,$amount,$currency,$desc\n")
            }
        }

        sb.toString()
    }

    private fun escapeCsv(text: String): String {
        return if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
    }
}

