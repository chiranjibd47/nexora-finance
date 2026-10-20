package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nexora.finance.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts WHERE is_archived = 0 ORDER BY name ASC")
    fun getAllAccountsFlow(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE account_number_suffix = :suffix AND is_archived = 0 LIMIT 1")
    suspend fun getAccountBySuffix(suffix: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    @Query("UPDATE accounts SET current_balance_minor_units = :newBalance, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateBalance(id: String, newBalance: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM accounts WHERE sync_status != 'SYNCED'")
    suspend fun getPendingSyncAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsList(): List<AccountEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE account_id = :accountId OR destination_account_id = :accountId")
    suspend fun getTransactionCountForAccount(accountId: String): Int

    @Query("UPDATE accounts SET sync_status = 'SYNCED' WHERE id = :id")
    suspend fun markSynced(id: String)
}

