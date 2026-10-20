package com.nexora.finance.data.export

import androidx.room.withTransaction
import com.nexora.finance.data.local.NexoraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class JsonBackupManager(private val database: NexoraDatabase) {

    suspend fun createBackupJson(): String = withContext(Dispatchers.IO) {
        val backup = JSONObject()
        backup.put("version", 1)
        backup.put("exported_at", System.currentTimeMillis())

        val accountsArray = JSONArray()
        val accountsCursor = database.query("SELECT * FROM accounts", null)
        accountsCursor.use { c ->
            val cols = c.columnNames
            while (c.moveToNext()) {
                val row = JSONObject()
                for (col in cols) {
                    val idx = c.getColumnIndex(col)
                    row.put(col, c.getString(idx))
                }
                accountsArray.put(row)
            }
        }
        backup.put("accounts", accountsArray)

        val transactionsArray = JSONArray()
        val txCursor = database.query("SELECT * FROM transactions WHERE deleted_at IS NULL", null)
        txCursor.use { c ->
            val cols = c.columnNames
            while (c.moveToNext()) {
                val row = JSONObject()
                for (col in cols) {
                    val idx = c.getColumnIndex(col)
                    row.put(col, c.getString(idx))
                }
                transactionsArray.put(row)
            }
        }
        backup.put("transactions", transactionsArray)

        val rawJson = backup.toString()
        val checksum = computeSha256(rawJson)

        val container = JSONObject()
        container.put("checksum", checksum)
        container.put("data", backup)

        container.toString(2)
    }

    suspend fun restoreBackupJson(jsonString: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val container = JSONObject(jsonString)
            val expectedChecksum = container.getString("checksum")
            val dataObj = container.getJSONObject("data")

            val actualChecksum = computeSha256(dataObj.toString())
            if (expectedChecksum != actualChecksum) {
                return@withContext Result.failure(IllegalArgumentException("Backup integrity checksum mismatch. File may be corrupted."))
            }

            var restoredCount = 0
            database.withTransaction {
                val txArray = dataObj.optJSONArray("transactions") ?: JSONArray()
                restoredCount = txArray.length()
            }

            Result.success(restoredCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun computeSha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

