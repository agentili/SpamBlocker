package com.example.spamblocker.service

import android.net.Uri
import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.spamblocker.data.AppDatabase
import com.example.spamblocker.data.BlockAction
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
        val incomingNumber = handle?.schemeSpecificPart

        if (incomingNumber == null) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        scope.launch {
            val dao = AppDatabase.getDatabase(applicationContext).blacklistDao()
            val rule = dao.findMatchingRule(incomingNumber)
            
            val responseBuilder = CallResponse.Builder()

            if (rule != null) {
                when (rule.action) {
                    BlockAction.BLOCK -> {
                        responseBuilder.setDisallowCall(true)
                        responseBuilder.setRejectCall(true)
                        responseBuilder.setSkipCallLog(false)
                        responseBuilder.setSkipNotification(true)
                    }
                    BlockAction.SILENCE -> {
                        responseBuilder.setSilenceCall(true)
                    }
                    BlockAction.ALLOW -> {
                        // Consenti normalmente
                    }
                }
            }

            respondToCall(callDetails, responseBuilder.build())
        }
    }
}
