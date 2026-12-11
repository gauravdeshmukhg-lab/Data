package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.MissedCallRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repository = MissedCallRepository(appContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.rescheduleAllPendingReminders()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
