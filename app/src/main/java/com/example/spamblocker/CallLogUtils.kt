package com.example.spamblocker

import android.content.Context
import android.provider.CallLog
import java.util.Date

data class CallLogEntry(
    val number: String,
    val date: Long,
    val type: Int,
    val cachedName: String?
)

fun getCallLog(context: Context): List<CallLogEntry> {
    val callLogs = mutableListOf<CallLogEntry>()
    val cursor = context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        null,
        null,
        null,
        "${CallLog.Calls.DATE} DESC"
    )

    cursor?.use {
        val numberIndex = it.getColumnIndex(CallLog.Calls.NUMBER)
        val dateIndex = it.getColumnIndex(CallLog.Calls.DATE)
        val typeIndex = it.getColumnIndex(CallLog.Calls.TYPE)
        val nameIndex = it.getColumnIndex(CallLog.Calls.CACHED_NAME)

        while (it.moveToNext()) {
            val number = it.getString(numberIndex)
            val date = it.getLong(dateIndex)
            val type = it.getInt(typeIndex)
            val name = it.getString(nameIndex)

            callLogs.add(CallLogEntry(number, date, type, name))
        }
    }
    return callLogs
}
