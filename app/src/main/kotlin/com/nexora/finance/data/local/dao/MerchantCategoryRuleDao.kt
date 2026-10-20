package com.nexora.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nexora.finance.data.local.entity.MerchantCategoryRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantCategoryRuleDao {

    @Query("SELECT * FROM merchant_category_rules ORDER BY merchant_pattern ASC")
    fun getAllRulesFlow(): Flow<List<MerchantCategoryRuleEntity>>

    @Query("SELECT * FROM merchant_category_rules WHERE merchant_pattern = :pattern LIMIT 1")
    suspend fun getRuleForMerchant(pattern: String): MerchantCategoryRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: MerchantCategoryRuleEntity)

    @Query("DELETE FROM merchant_category_rules WHERE id = :id")
    suspend fun deleteRule(id: String)
}

