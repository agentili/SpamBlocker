package com.example.spamblocker.service

import android.net.Uri
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import com.example.spamblocker.PhoneNumberUtils
import com.example.spamblocker.data.AppDatabase
import com.example.spamblocker.data.BlockAction
import com.example.spamblocker.data.MatchType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallBlockerService : CallScreeningService() {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            return
        }

        val handle: Uri? = callDetails.handle
        val rawNumber = handle?.schemeSpecificPart ?: ""
        
        if (rawNumber.isEmpty()) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val normalizedIncoming = PhoneNumberUtils.normalize(rawNumber)
        Log.d("CallBlockerService", "Chiamata in arrivo: $rawNumber (Normalizzato: $normalizedIncoming)")

        scope.launch {
            try {
                val dao = AppDatabase.getDatabase(applicationContext).blacklistDao()
                val allRules = dao.getAllRulesSync()
                
                val matchingRule = allRules.find { rule ->
                    val normalizedRule = PhoneNumberUtils.normalize(rule.number)
                    if (rule.matchType == MatchType.PREFIX) {
                        normalizedIncoming.startsWith(normalizedRule)
                    } else {
                        normalizedIncoming == normalizedRule
                    }
                }
                
                val responseBuilder = CallResponse.Builder()

                if (matchingRule != null) {
                    Log.d("CallBlockerService", "Blocco confermato per: $rawNumber (Regola: ${matchingRule.number}, Tipo: ${matchingRule.matchType})")
                    when (matchingRule.action) {
                        BlockAction.BLOCK -> {
                            responseBuilder.setDisallowCall(true)
                            responseBuilder.setRejectCall(true)
                            responseBuilder.setSkipCallLog(false)
                            responseBuilder.setSkipNotification(true)
                        }
                        BlockAction.SILENCE -> {
                            responseBuilder.setSilenceCall(true)
                        }
                    }
                } else {
                    Log.d("CallBlockerService", "Nessuna regola trovata per: $rawNumber (Normalizzato: $normalizedIncoming)")
                }

                respondToCall(callDetails, responseBuilder.build())
            } catch (e: Exception) {
                Log.e("CallBlockerService", "Errore durante lo screening della chiamata", e)
                respondToCall(callDetails, CallResponse.Builder().build())
            }
        }
    }
}



