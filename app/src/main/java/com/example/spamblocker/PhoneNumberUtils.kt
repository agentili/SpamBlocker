package com.example.spamblocker

object PhoneNumberUtils {
    /**
     * Normalizza un numero di telefono per il confronto.
     * Rimuove simboli non numerici e i prefissi internazionali comuni (00, +, 39).
     */
    fun normalize(number: String): String {
        // Rimuovi tutto ciò che non è un numero
        var normalized = number.replace(Regex("[^0-9]"), "")
        
        // Rimuovi 00 iniziale se presente
        if (normalized.startsWith("00")) {
            normalized = normalized.substring(2)
        }
        
        // Se inizia con 39 (Italia) e ha una lunghezza tipica di un numero con prefisso (>= 10 cifre)
        // lo rimuoviamo per confrontare solo la parte nazionale.
        if (normalized.startsWith("39") && normalized.length >= 10) {
            normalized = normalized.substring(2)
        }
        
        return normalized
    }
}
