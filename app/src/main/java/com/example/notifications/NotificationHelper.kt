package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.receiver.NotificationActionReceiver

object NotificationHelper {

    const val CHANNEL_URGENT = "missed_call_urgent"
    const val CHANNEL_REMINDERS = "missed_call_reminders"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

    const val ACTION_SNOOZE = "com.example.action.SNOOZE_TASK"
    const val ACTION_COMPLETE = "com.example.action.COMPLETE_TASK"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            "Urgent Missed Call Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "High-priority alerts for urgent and overdue missed call reminders."
            enableVibration(true)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Callback Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Scheduled and snoozed callback reminder notifications."
        }

        manager.createNotificationChannel(urgentChannel)
        manager.createNotificationChannel(reminderChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        task: MissedCallTask,
        isImmediateMissedAlert: Boolean = false,
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val channelId = if (task.priority == PriorityLevel.URGENT || task.priority == PriorityLevel.HIGH) {
            CHANNEL_URGENT
        } else {
            CHANNEL_REMINDERS
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, task.id)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            task.id.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeMinutes = task.customSnoozeMinutes.coerceAtLeast(1)
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_TASK_ID, task.id)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 1).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_COMPLETE
            putExtra(EXTRA_TASK_ID, task.id)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            context,
            (task.id * 10 + 2).toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isImmediateMissedAlert) {
            "Missed call: ${task.displayCaller}"
        } else {
            "[${task.priority.label}] Call back ${task.displayCaller}"
        }

        val contentText = buildString {
            append(task.phoneNumber)
            if (task.callerContext.isNotBlank()) {
                append(" • ")
                append(task.callerContext)
            } else if (task.snoozeCount > 0) {
                append(" • Snoozed ${task.snoozeCount}x")
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(
                if (task.priority == PriorityLevel.URGENT || task.priority == PriorityLevel.HIGH) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)

        // Add direct zero-permission dialer action when a valid phone number is present
        val sanitizedNumber = task.phoneNumber.filter { it.isDigit() || it == '+' }
        if (sanitizedNumber.isNotBlank()) {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitizedNumber"))
            val dialPendingIntent = PendingIntent.getActivity(
                context,
                (task.id * 10 + 3).toInt(),
                dialIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Call Back", dialPendingIntent)
        }

        builder
            .addAction(0, "Snooze ${formatSnoozeShort(snoozeMinutes)}", snoozePendingIntent)
            .addAction(0, "Done", completePendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationIdFor(task.id), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun cancelNotification(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(taskId))
    }

    private fun notificationIdFor(taskId: Long): Int = (2000 + (taskId % 100_000)).toInt()

    fun formatSnoozeShort(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}
