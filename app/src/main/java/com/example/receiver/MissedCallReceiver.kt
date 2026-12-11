package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.example.data.repository.MissedCallRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MissedCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wasRinging = prefs.getBoolean(KEY_WAS_RINGING, false)
        val wasAnswered = prefs.getBoolean(KEY_WAS_ANSWERED, false)
        val savedNumber = prefs.getString(KEY_LAST_NUMBER, null)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                prefs.edit()
                    .putBoolean(KEY_WAS_RINGING, true)
                    .putBoolean(KEY_WAS_ANSWERED, false)
                    .apply {
                        if (!incomingNumber.isNullOrBlank()) {
                            putString(KEY_LAST_NUMBER, incomingNumber)
                        }
                    }
                    .commit()
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                prefs.edit()
                    .putBoolean(KEY_WAS_ANSWERED, true)
                    .commit()
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                prefs.edit()
                    .putBoolean(KEY_WAS_RINGING, false)
                    .putBoolean(KEY_WAS_ANSWERED, false)
                    .remove(KEY_LAST_NUMBER)
                    .commit()

                if (wasRinging && !wasAnswered) {
                    val numberToSave = incomingNumber?.takeIf { it.isNotBlank() }
                        ?: savedNumber
                        ?: "Private / Unknown"
                    val pendingResult = goAsync()
                    val repo = MissedCallRepository(context.applicationContext)
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            repo.handleIncomingMissedCall(numberToSave)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "missed_call_state_prefs"
        const val KEY_WAS_RINGING = "was_ringing"
        const val KEY_WAS_ANSWERED = "was_answered"
        const val KEY_LAST_NUMBER = "last_number"
    }
}
