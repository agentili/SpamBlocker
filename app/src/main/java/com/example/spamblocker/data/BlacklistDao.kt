package com.example.spamblocker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlacklistDao {
    @Query("SELECT * FROM blacklist_rules")
    fun getAllRules(): Flow<List<BlacklistRule>>

    @Query("SELECT * FROM blacklist_rules")
    fun getAllRulesSync(): List<BlacklistRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertRule(rule: BlacklistRule)

    @androidx.room.Transaction
    fun insertAllRules(rules: List<BlacklistRule>) {
        rules.forEach { insertRule(it) }
    }

    @Delete
    fun deleteRule(rule: BlacklistRule)

    @Query("""
        SELECT * FROM blacklist_rules 
        WHERE 
            (matchType = 'EXACT' AND number = :incomingNumber)
            OR 
            (matchType = 'PREFIX' AND :incomingNumber LIKE number || '%')
        LIMIT 1
    """)
    fun findMatchingRule(incomingNumber: String): BlacklistRule?
}
