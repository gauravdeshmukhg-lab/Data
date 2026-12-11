package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.model.TaskStatus
import com.example.data.repository.MissedCallRepository
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repository = MissedCallRepository(appContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val task = repository.getTaskById(taskId)
                if (task != null && (task.status == TaskStatus.PENDING || task.status == TaskStatus.SNOOZED)) {
                    NotificationHelper.showReminderNotification(appContext, task, isImmediateMissedAlert = false)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
