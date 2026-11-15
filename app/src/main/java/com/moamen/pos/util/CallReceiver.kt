package com.moamen.pos.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == TelephonyManager.ACTION_PHONE_STATE_CHANGED ||
            intent.action == "android.intent.action.PHONE_STATE"
        ) {
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)

            @Suppress("DEPRECATION") // Android لا يوفّر بديلاً عاماً لرقم المكالمة الواردة في هذا receiver
            var incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

            if (state == TelephonyManager.EXTRA_STATE_RINGING) {
                if (incomingNumber.isNullOrBlank()) {
                    // احتياطي: مكالمة واردة/فائتة حديثة جداً فقط. لا نعرض أبداً رقم مكالمة قديمة.
                    incomingNumber = getRecentIncomingCallNumber(context)
                }

                if (!incomingNumber.isNullOrBlank() && !isDuplicate(incomingNumber)) {
                    onIncomingCallListener?.invoke(incomingNumber)
                }
            }
        }
    }

    /** نظام أندرويد يرسل بث RINGING أكثر من مرة لنفس المكالمة (لكل شريحة/مرحلة). */
    private fun isDuplicate(number: String): Boolean {
        val now = System.currentTimeMillis()
        val duplicate = number == lastNumber && now - lastNotifiedAt < DUPLICATE_WINDOW_MS
        if (!duplicate) {
            lastNumber = number
            lastNotifiedAt = now
        }
        return duplicate
    }

    private fun getRecentIncomingCallNumber(context: Context): String? {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return try {
            val since = System.currentTimeMillis() - RECENT_CALL_WINDOW_MS
            val cursor =
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE),
                    "${CallLog.Calls.DATE} >= ? AND ${CallLog.Calls.TYPE} IN (?, ?)",
                    arrayOf(
                        since.toString(),
                        CallLog.Calls.INCOMING_TYPE.toString(),
                        CallLog.Calls.MISSED_TYPE.toString(),
                    ),
                    "${CallLog.Calls.DATE} DESC",
                )
            cursor?.use {
                if (it.moveToFirst()) {
                    val numberIndex = it.getColumnIndex(CallLog.Calls.NUMBER)
                    if (numberIndex != -1) {
                        it.getString(numberIndex)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    companion object {
        private const val RECENT_CALL_WINDOW_MS = 15_000L
        private const val DUPLICATE_WINDOW_MS = 3_000L

        @Volatile private var lastNumber: String? = null

        @Volatile private var lastNotifiedAt: Long = 0L

        var onIncomingCallListener: ((String) -> Unit)? = null
    }
}
