package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.CallLogSyncHelper
import com.example.data.local.PreferencesRepository
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.data.model.TaskStatus
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MissedCallRepository(private val context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val dao = database.missedCallDao()
    private val preferences = PreferencesRepository(context)
    private val callLogSyncHelper = CallLogSyncHelper(context)
    private val scheduler = ReminderAlarmScheduler(context)

    val settingsFlow = preferences.settingsFlow

    val activeTasksFlow: Flow<List<MissedCallTask>> = dao.observeActiveTasks().map { tasks ->
        tasks.sortedWith(
            compareByDescending<MissedCallTask> {
                val now = System.currentTimeMillis()
                // Due snoozed reminders and pending tasks sort ahead of future snoozed tasks
                val isFutureSnooze = it.status == TaskStatus.SNOOZED && (it.snoozeUntilMillis ?: 0L) > now
                if (isFutureSnooze) 0 else 1
            }
                .thenByDescending { it.priority.sortWeight }
                .thenByDescending { it.missedAtMillis }
        )
    }

    val historyTasksFlow: Flow<List<MissedCallTask>> = dao.observeHistoryTasks()

    fun hasCallLogPermission(): Boolean = callLogSyncHelper.hasCallLogPermission()
    fun hasContactsPermission(): Boolean = callLogSyncHelper.hasContactsPermission()
    fun hasNotificationPermission(): Boolean = NotificationHelper.hasNotificationPermission(context)

    suspend fun getTaskById(id: Long): MissedCallTask? = dao.getTaskById(id)

    suspend fun getActiveTasksSnapshot(): List<MissedCallTask> = dao.getActiveTasksSnapshot()

    suspend fun createMissedCallTask(
        phoneNumber: String,
        callerName: String?,
        callerContext: String,
        priority: PriorityLevel,
        customSnoozeMinutes: Int,
        scheduleReminderNow: Boolean = false,
        initialSnoozeMinutes: Int? = null,
        callLogId: Long? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val resolvedName = callerName?.takeIf { it.isNotBlank() }
            ?: callLogSyncHelper.lookupContactName(phoneNumber)

        val snoozeMins = (initialSnoozeMinutes ?: customSnoozeMinutes).coerceAtLeast(1)
        val snoozeUntil = if (initialSnoozeMinutes != null) {
            now + initialSnoozeMinutes * 60_000L
        } else {
            null
        }

        val task = MissedCallTask(
            callLogId = callLogId,
            phoneNumber = phoneNumber.trim(),
            callerName = resolvedName,
            callerContext = callerContext.trim(),
            missedAtMillis = now,
            priority = priority,
            status = if (snoozeUntil != null) TaskStatus.SNOOZED else TaskStatus.PENDING,
            snoozeUntilMillis = snoozeUntil,
            customSnoozeMinutes = snoozeMins,
        )

        val newId = dao.insertTask(task)
        val savedTask = task.copy(id = newId)

        if (snoozeUntil != null) {
            scheduler.scheduleReminder(newId, snoozeUntil)
        } else if (scheduleReminderNow) {
            NotificationHelper.showReminderNotification(context, savedTask, isImmediateMissedAlert = true)
        }
        return newId
    }

    suspend fun snoozeTask(taskId: Long, minutes: Int) {
        val existing = dao.getTaskById(taskId) ?: return
        val safeMinutes = minutes.coerceAtLeast(1)
        val triggerAt = System.currentTimeMillis() + safeMinutes * 60_000L
        val updated = existing.copy(
            status = TaskStatus.SNOOZED,
            snoozeUntilMillis = triggerAt,
            customSnoozeMinutes = safeMinutes,
            snoozeCount = existing.snoozeCount + 1,
        )
        dao.updateTask(updated)
        NotificationHelper.cancelNotification(context, taskId)
        scheduler.scheduleReminder(taskId, triggerAt)
    }

    suspend fun snoozeAtEpochMillis(taskId: Long, triggerAtMillis: Long) {
        val existing = dao.getTaskById(taskId) ?: return
        val diffMinutes = ((triggerAtMillis - System.currentTimeMillis()) / 60_000L)
            .toInt()
            .coerceAtLeast(1)
        val updated = existing.copy(
            status = TaskStatus.SNOOZED,
            snoozeUntilMillis = triggerAtMillis,
            customSnoozeMinutes = diffMinutes,
            snoozeCount = existing.snoozeCount + 1,
        )
        dao.updateTask(updated)
        NotificationHelper.cancelNotification(context, taskId)
        scheduler.scheduleReminder(taskId, triggerAtMillis)
    }

    suspend fun updatePriority(taskId: Long, priority: PriorityLevel) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(existing.copy(priority = priority))
    }

    suspend fun updateTaskDetails(
        taskId: Long,
        callerName: String?,
        callerContext: String,
        priority: PriorityLevel,
        customSnoozeMinutes: Int,
    ) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            existing.copy(
                callerName = callerName?.takeIf { it.isNotBlank() },
                callerContext = callerContext.trim(),
                priority = priority,
                customSnoozeMinutes = customSnoozeMinutes.coerceAtLeast(1),
            )
        )
    }

    suspend fun saveAiInsights(
        taskId: Long,
        suggestedPriority: String? = null,
        priorityReason: String? = null,
        suggestedMessage: String? = null,
        talkingPoints: String? = null,
    ) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            existing.copy(
                aiSuggestedPriority = suggestedPriority ?: existing.aiSuggestedPriority,
                aiPriorityReason = priorityReason ?: existing.aiPriorityReason,
                aiSuggestedMessage = suggestedMessage ?: existing.aiSuggestedMessage,
                aiTalkingPoints = talkingPoints ?: existing.aiTalkingPoints,
            )
        )
    }

    suspend fun markCompleted(taskId: Long) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            existing.copy(
                status = TaskStatus.COMPLETED,
                completedAtMillis = System.currentTimeMillis(),
                snoozeUntilMillis = null,
            )
        )
        scheduler.cancelReminder(taskId)
        NotificationHelper.cancelNotification(context, taskId)
    }

    suspend fun dismissTask(taskId: Long) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            existing.copy(
                status = TaskStatus.DISMISSED,
                completedAtMillis = System.currentTimeMillis(),
                snoozeUntilMillis = null,
            )
        )
        scheduler.cancelReminder(taskId)
        NotificationHelper.cancelNotification(context, taskId)
    }

    suspend fun reopenTask(taskId: Long) {
        val existing = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            existing.copy(
                status = TaskStatus.PENDING,
                completedAtMillis = null,
                snoozeUntilMillis = null,
            )
        )
    }

    suspend fun deleteTask(taskId: Long) {
        scheduler.cancelReminder(taskId)
        NotificationHelper.cancelNotification(context, taskId)
        dao.deleteTaskById(taskId)
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun syncFromDeviceCallLog(): Int {
        if (!hasCallLogPermission()) return 0
        val settings = preferences.settingsFlow.first()
        val recentMissed = callLogSyncHelper.fetchRecentMissedCalls(limit = 25)
        var addedCount = 0

        for (call in recentMissed) {
            if (dao.findByCallLogId(call.callLogId) != null) continue
            val task = MissedCallTask(
                callLogId = call.callLogId,
                phoneNumber = call.phoneNumber,
                callerName = call.callerName,
                missedAtMillis = call.missedAtMillis,
                priority = settings.defaultPriority,
                status = TaskStatus.PENDING,
                customSnoozeMinutes = settings.defaultSnoozeMinutes,
            )
            dao.insertTask(task)
            addedCount++
        }
        return addedCount
    }

    suspend fun handleIncomingMissedCall(phoneNumber: String) {
        val settings = preferences.settingsFlow.first()
        if (!settings.autoDetectMissedCalls) return

        val cleanNumber = phoneNumber.ifBlank { "Private / Unknown" }
        val now = System.currentTimeMillis()
        // Avoid duplicate notifications if CallLog sync and BroadcastReceiver fire together
        val recent = dao.findRecentActiveByNumber(cleanNumber, now - 60_000L)
        if (recent != null) return

        val resolvedName = callLogSyncHelper.lookupContactName(cleanNumber)
        val task = MissedCallTask(
            phoneNumber = cleanNumber,
            callerName = resolvedName,
            missedAtMillis = now,
            priority = settings.defaultPriority,
            status = TaskStatus.PENDING,
            customSnoozeMinutes = settings.defaultSnoozeMinutes,
        )
        val newId = dao.insertTask(task)
        if (settings.notifyImmediatelyOnMissedCall) {
            NotificationHelper.showReminderNotification(
                context,
                task.copy(id = newId),
                isImmediateMissedAlert = true
            )
        }
    }

    suspend fun sendTestReminderNotification(taskId: Long? = null) {
        val target = if (taskId != null) {
            dao.getTaskById(taskId)
        } else {
            dao.getActiveTasksSnapshot().firstOrNull()
        }
        val taskToNotify = target ?: run {
            val id = createMissedCallTask(
                phoneNumber = "+1 (555) 234-8910",
                callerName = "Alex Rivera (Sample)",
                callerContext = "Quarterly budget review callback",
                priority = PriorityLevel.HIGH,
                customSnoozeMinutes = 15,
                scheduleReminderNow = false,
            )
            dao.getTaskById(id)
        }
        if (taskToNotify != null) {
            NotificationHelper.showReminderNotification(
                context = context,
                task = taskToNotify,
                isImmediateMissedAlert = false
            )
        }
    }

    suspend fun rescheduleAllPendingReminders() {
        val now = System.currentTimeMillis()
        val tasks = dao.getActiveTasksSnapshot()
        for (task in tasks) {
            if (task.status == TaskStatus.SNOOZED && task.snoozeUntilMillis != null) {
                if (task.snoozeUntilMillis > now) {
                    scheduler.scheduleReminder(task.id, task.snoozeUntilMillis)
                } else {
                    NotificationHelper.showReminderNotification(context, task)
                }
            }
        }
    }

    suspend fun addCustomSnoozeInterval(minutes: Int) =
        preferences.addCustomSnoozeInterval(minutes)

    suspend fun removeCustomSnoozeInterval(minutes: Int) =
        preferences.removeCustomSnoozeInterval(minutes)

    suspend fun setDefaultSnoozeMinutes(minutes: Int) =
        preferences.setDefaultSnoozeMinutes(minutes)

    suspend fun setDefaultPriority(priority: PriorityLevel) =
        preferences.setDefaultPriority(priority)

    suspend fun setAutoDetectMissedCalls(enabled: Boolean) =
        preferences.setAutoDetectMissedCalls(enabled)

    suspend fun setNotifyImmediatelyOnMissedCall(enabled: Boolean) =
        preferences.setNotifyImmediatelyOnMissedCall(enabled)

    suspend fun setVibrateOnReminder(enabled: Boolean) =
        preferences.setVibrateOnReminder(enabled)
}
