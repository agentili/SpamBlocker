package com.example.spamblocker

import com.example.spamblocker.data.BlacklistRule
import com.example.spamblocker.data.BlockAction
import com.example.spamblocker.data.MatchType

object CallFilterEngine {
    
    /**
     * Determina se una chiamata deve essere bloccata o silenziata in base alle regole della blacklist.
     * @param incomingNumber Il numero in arrivo (già normalizzato o meno).
     * @param rules La lista di tutte le regole caricate dal database.
     * @return La regola corrispondente se trovata, null altrimenti.
     */
    fun findMatchingRule(incomingNumber: String, rules: List<BlacklistRule>): BlacklistRule? {
        val normalizedIncoming = PhoneNumberUtils.normalize(incomingNumber)
        
        // Se il numero normalizzato è vuoto, non blocchiamo nulla per sicurezza (potrebbe essere un errore di sistema)
        if (normalizedIncoming.isEmpty()) return null
        
        return rules.find { rule ->
            val normalizedRule = PhoneNumberUtils.normalize(rule.number)
            
            // FONDAMENTALE: Se la regola normalizzata è vuota (es. regola corrotta o vuota), 
            // NON deve mai corrispondere, altrimenti bloccherebbe TUTTE le chiamate.
            if (normalizedRule.isEmpty()) return@find false
            
            if (rule.matchType == MatchType.PREFIX) {
                normalizedIncoming.startsWith(normalizedRule)
            } else {
                normalizedIncoming == normalizedRule
            }
        }
    }
}
