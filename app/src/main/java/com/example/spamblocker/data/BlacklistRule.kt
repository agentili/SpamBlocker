package com.example.spamblocker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MatchType {
    const val EXACT = "EXACT"
    const val PREFIX = "PREFIX"
}

object BlockAction {
    const val BLOCK = "BLOCK"
    const val SILENCE = "SILENCE"
    const val ALLOW = "ALLOW"
}

@Entity(
    tableName = "blacklist_rules",
    indices = [Index(value = ["number"], unique = true)]
)
data class BlacklistRule(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val number: String,
    val matchType: String = MatchType.EXACT,
    val action: String = BlockAction.BLOCK
)
