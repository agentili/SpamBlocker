package com.example.spamblocker

import com.example.spamblocker.data.BlacklistRule

fun blacklistToCsv(rules: List<BlacklistRule>): String {
    val sb = StringBuilder()
    sb.append("number,matchType,action\n")
    for (rule in rules) {
        sb.append("${rule.number},${rule.matchType},${rule.action}\n")
    }
    return sb.toString()
}

fun csvToBlacklist(csvData: String): List<BlacklistRule> {
    val rules = mutableListOf<BlacklistRule>()
    val lines = csvData.lines()
    if (lines.isEmpty()) return rules
    
    val startIdx = if (lines[0].contains("number", ignoreCase = true)) 1 else 0
    
    for (i in startIdx until lines.size) {
        val line = lines[i].trim()
        if (line.isEmpty()) continue
        val parts = line.split(",")
        if (parts.size >= 1) {
            val number = parts[0].trim()
            if (number.isEmpty()) continue
            
            val matchType = if (parts.size >= 2) parts[1].trim().uppercase() else "EXACT"
            val action = if (parts.size >= 3) parts[2].trim().uppercase() else "BLOCK"
            
            rules.add(BlacklistRule(
                number = number, 
                matchType = if (matchType == "PREFIX") "PREFIX" else "EXACT", 
                action = if (action == "SILENCE") "SILENCE" else "BLOCK"
            ))
        }
    }
    return rules
}
