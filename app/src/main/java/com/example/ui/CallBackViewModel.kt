package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiCallbackRepository
import com.example.ai.CallbackAiAnalysis
import com.example.ai.DraftReplyOption
import com.example.ai.ParsedReminderDraft
import com.example.ai.TriageItemRecommendation
import com.example.data.local.ReminderSettings
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.data.model.TaskStatus
import com.example.data.repository.MissedCallRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "CallBackViewModel"

enum class QueueFilter(val label: String) {
    ALL("All"),
    URGENT("Urgent"),
    HIGH("High"),
    SNOOZED("Snoozed"),
    PENDING("Due Now"),
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class QueueUiState(
    val allActiveTasks: List<MissedCallTask> = emptyList(),
    val filteredTasks: List<MissedCallTask> = emptyList(),
    val historyTasks: List<MissedCallTask> = emptyList(),
    val selectedFilter: QueueFilter = QueueFilter.ALL,
    val settings: ReminderSettings = ReminderSettings(),
    val urgentCount: Int = 0,
    val snoozedCount: Int = 0,
    val dueNowCount: Int = 0,
)

class CallBackViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MissedCallRepository(application.applicationContext)
    private val aiRepository = AiCallbackRepository()

    private val _selectedFilter = MutableStateFlow(QueueFilter.ALL)
    private val _selectedTaskId = MutableStateFlow<Long?>(null)
    val selectedTaskId: StateFlow<Long?> = _selectedTaskId.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _taskAnalysisState = MutableStateFlow<AiTaskState<CallbackAiAnalysis>>(AiTaskState.Idle)
    val taskAnalysisState: StateFlow<AiTaskState<CallbackAiAnalysis>> = _taskAnalysisState.asStateFlow()

    private val _replyDraftsState = MutableStateFlow<AiTaskState<List<DraftReplyOption>>>(AiTaskState.Idle)
    val replyDraftsState: StateFlow<AiTaskState<List<DraftReplyOption>>> = _replyDraftsState.asStateFlow()

    private val _parsedReminderState = MutableStateFlow<AiTaskState<ParsedReminderDraft>>(AiTaskState.Idle)
    val parsedReminderState: StateFlow<AiTaskState<ParsedReminderDraft>> = _parsedReminderState.asStateFlow()

    private val _triageState = MutableStateFlow<AiTaskState<List<TriageItemRecommendation>>>(AiTaskState.Idle)
    val triageState: StateFlow<AiTaskState<List<TriageItemRecommendation>>> = _triageState.asStateFlow()

    val uiState: StateFlow<QueueUiState> = combine(
        repository.activeTasksFlow,
        repository.historyTasksFlow,
        repository.settingsFlow,
        _selectedFilter,
    ) { active, history, settings, filter ->
        val now = System.currentTimeMillis()
        val filtered = when (filter) {
            QueueFilter.ALL -> active
            QueueFilter.URGENT -> active.filter { it.priority == PriorityLevel.URGENT }
            QueueFilter.HIGH -> active.filter { it.priority == PriorityLevel.HIGH }
            QueueFilter.SNOOZED -> active.filter { it.status == TaskStatus.SNOOZED && (it.snoozeUntilMillis ?: 0L) > now }
            QueueFilter.PENDING -> active.filter {
                it.status == TaskStatus.PENDING || (it.status == TaskStatus.SNOOZED && (it.snoozeUntilMillis ?: 0L) <= now)
            }
        }
        QueueUiState(
            allActiveTasks = active,
            filteredTasks = filtered,
            historyTasks = history,
            selectedFilter = filter,
            settings = settings,
            urgentCount = active.count { it.priority == PriorityLevel.URGENT },
            snoozedCount = active.count { it.status == TaskStatus.SNOOZED && (it.snoozeUntilMillis ?: 0L) > now },
            dueNowCount = active.count {
                it.status == TaskStatus.PENDING || (it.status == TaskStatus.SNOOZED && (it.snoozeUntilMillis ?: 0L) <= now)
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QueueUiState(),
    )

    fun hasCallLogPermission(): Boolean = repository.hasCallLogPermission()
    fun hasContactsPermission(): Boolean = repository.hasContactsPermission()
    fun hasNotificationPermission(): Boolean = repository.hasNotificationPermission()

    fun setFilter(filter: QueueFilter) {
        _selectedFilter.value = filter
    }

    fun selectTask(taskId: Long?) {
        _selectedTaskId.value = taskId
        _taskAnalysisState.value = AiTaskState.Idle
    }

    fun syncDeviceCallLog() {
        viewModelScope.launch {
            if (!repository.hasCallLogPermission()) {
                _snackbarMessages.tryEmit("Grant Call Log permission to import missed calls.")
                return@launch
            }
            val added = repository.syncFromDeviceCallLog()
            val msg = if (added > 0) {
                "Imported $added missed ${if (added == 1) "call" else "calls"} from Call Log."
            } else {
                "Call Log is already up to date."
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun addManualTask(
        phoneNumber: String,
        callerName: String,
        callerContext: String,
        priority: PriorityLevel,
        customSnoozeMinutes: Int,
        delayReminderMinutes: Int?,
    ) {
        viewModelScope.launch {
            val id = repository.createMissedCallTask(
                phoneNumber = phoneNumber.ifBlank { "Unknown" },
                callerName = callerName.takeIf { it.isNotBlank() },
                callerContext = callerContext,
                priority = priority,
                customSnoozeMinutes = customSnoozeMinutes,
                scheduleReminderNow = delayReminderMinutes == null,
                initialSnoozeMinutes = delayReminderMinutes,
            )
            _snackbarMessages.tryEmit(
                if (delayReminderMinutes != null) {
                    "Scheduled callback reminder in ${formatMinutesLabel(delayReminderMinutes)}."
                } else {
                    "Added callback task (#$id) and triggered alert."
                }
            )
        }
    }

    fun updateTaskDetails(
        taskId: Long,
        callerName: String?,
        callerContext: String,
        priority: PriorityLevel,
        customSnoozeMinutes: Int,
    ) {
        viewModelScope.launch {
            repository.updateTaskDetails(
                taskId = taskId,
                callerName = callerName,
                callerContext = callerContext,
                priority = priority,
                customSnoozeMinutes = customSnoozeMinutes,
            )
            _snackbarMessages.tryEmit("Updated callback task.")
        }
    }

    fun updatePriority(taskId: Long, priority: PriorityLevel) {
        viewModelScope.launch {
            repository.updatePriority(taskId, priority)
            _snackbarMessages.tryEmit("Priority set to ${priority.label}.")
        }
    }

    fun snoozeTask(taskId: Long, minutes: Int, saveAsPreset: Boolean = false) {
        viewModelScope.launch {
            if (saveAsPreset) {
                repository.addCustomSnoozeInterval(minutes)
            }
            repository.snoozeTask(taskId, minutes)
            _snackbarMessages.tryEmit("Snoozed for ${formatMinutesLabel(minutes)}.")
        }
    }

    fun snoozeUntilTimeOfDay(taskId: Long, hourOfDay: Int, minute: Int, nextDayIfPassed: Boolean = true) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (nextDayIfPassed && timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            repository.snoozeAtEpochMillis(taskId, cal.timeInMillis)
            val label = String.format("%02d:%02d", hourOfDay, minute)
            _snackbarMessages.tryEmit("Reminder set for $label.")
        }
    }

    fun markCompleted(taskId: Long) {
        viewModelScope.launch {
            repository.markCompleted(taskId)
            if (_selectedTaskId.value == taskId) {
                _selectedTaskId.value = null
            }
            _snackbarMessages.tryEmit("Marked callback as done.")
        }
    }

    fun dismissTask(taskId: Long) {
        viewModelScope.launch {
            repository.dismissTask(taskId)
            if (_selectedTaskId.value == taskId) {
                _selectedTaskId.value = null
            }
            _snackbarMessages.tryEmit("Dismissed missed call.")
        }
    }

    fun reopenTask(taskId: Long) {
        viewModelScope.launch {
            repository.reopenTask(taskId)
            _snackbarMessages.tryEmit("Moved back to active queue.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _snackbarMessages.tryEmit("Cleared callback history.")
        }
    }

    fun sendTestNotification(taskId: Long? = null) {
        viewModelScope.launch {
            if (!repository.hasNotificationPermission()) {
                _snackbarMessages.tryEmit("Enable Notification permission first to receive alerts.")
                return@launch
            }
            repository.sendTestReminderNotification(taskId)
            _snackbarMessages.tryEmit("Sent callback reminder notification.")
        }
    }

    // Settings mutations
    fun addCustomSnoozePreset(minutes: Int) {
        viewModelScope.launch {
            repository.addCustomSnoozeInterval(minutes)
            _snackbarMessages.tryEmit("Added ${formatMinutesLabel(minutes)} snooze preset.")
        }
    }

    fun removeCustomSnoozePreset(minutes: Int) {
        viewModelScope.launch {
            repository.removeCustomSnoozeInterval(minutes)
        }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDefaultSnoozeMinutes(minutes) }
    }

    fun setDefaultPriority(priority: PriorityLevel) {
        viewModelScope.launch { repository.setDefaultPriority(priority) }
    }

    fun setAutoDetectMissedCalls(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoDetectMissedCalls(enabled) }
    }

    fun setNotifyImmediately(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyImmediatelyOnMissedCall(enabled) }
    }

    fun setVibrateOnReminder(enabled: Boolean) {
        viewModelScope.launch { repository.setVibrateOnReminder(enabled) }
    }

    // AI Tools
    fun analyzeTaskWithAi(task: MissedCallTask) {
        viewModelScope.launch {
            _taskAnalysisState.value = AiTaskState.Loading
            try {
                val result = aiRepository.analyzeMissedCall(task)
                repository.saveAiInsights(
                    taskId = task.id,
                    suggestedPriority = result.recommendedPriority.name,
                    priorityReason = result.reason,
                    suggestedMessage = result.smsDraft,
                    talkingPoints = result.talkingPoints.joinToString("\n• ", prefix = "• "),
                )
                _taskAnalysisState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                _taskAnalysisState.value = AiTaskState.Error("AI analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _taskAnalysisState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to analyze missed call.")
            }
        }
    }

    fun applyAiRecommendationToTask(taskId: Long, analysis: CallbackAiAnalysis) {
        viewModelScope.launch {
            repository.updatePriority(taskId, analysis.recommendedPriority)
            repository.snoozeTask(taskId, analysis.recommendedSnoozeMinutes)
            _snackbarMessages.tryEmit(
                "Applied ${analysis.recommendedPriority.label} priority & ${formatMinutesLabel(analysis.recommendedSnoozeMinutes)} snooze."
            )
        }
    }

    fun generateReplyDrafts(callerLabel: String, contextNote: String, tone: String) {
        viewModelScope.launch {
            _replyDraftsState.value = AiTaskState.Loading
            try {
                val drafts = aiRepository.draftCallbackReplies(callerLabel, contextNote, tone)
                _replyDraftsState.value = AiTaskState.Success(drafts)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Reply draft generation timed out", e)
                _replyDraftsState.value = AiTaskState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reply draft generation failed", e)
                _replyDraftsState.value = AiTaskState.Error(e.localizedMessage ?: "Could not generate SMS drafts.")
            }
        }
    }

    fun parseSmartReminder(naturalInput: String) {
        if (naturalInput.isBlank()) return
        viewModelScope.launch {
            _parsedReminderState.value = AiTaskState.Loading
            try {
                val parsed = aiRepository.parseNaturalLanguageReminder(naturalInput)
                _parsedReminderState.value = AiTaskState.Success(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart reminder parsing timed out", e)
                _parsedReminderState.value = AiTaskState.Error("Parsing timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart reminder parsing failed", e)
                _parsedReminderState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to parse reminder.")
            }
        }
    }

    fun confirmSmartReminder(draft: ParsedReminderDraft) {
        viewModelScope.launch {
            repository.createMissedCallTask(
                phoneNumber = draft.phoneNumber.ifBlank { "No number" },
                callerName = draft.callerName.takeIf { it.isNotBlank() },
                callerContext = draft.callerContext,
                priority = draft.priority,
                customSnoozeMinutes = draft.snoozeMinutes,
                scheduleReminderNow = false,
                initialSnoozeMinutes = draft.snoozeMinutes,
            )
            _parsedReminderState.value = AiTaskState.Idle
            _snackbarMessages.tryEmit(
                "Created ${draft.priority.label} reminder in ${formatMinutesLabel(draft.snoozeMinutes)}."
            )
        }
    }

    fun clearParsedReminder() {
        _parsedReminderState.value = AiTaskState.Idle
    }

    fun runBatchTriage() {
        viewModelScope.launch {
            val active = repository.getActiveTasksSnapshot()
            if (active.isEmpty()) {
                _triageState.value = AiTaskState.Error("No active missed calls in your queue to triage.")
                return@launch
            }
            _triageState.value = AiTaskState.Loading
            try {
                val recommendations = aiRepository.batchTriageQueue(active)
                _triageState.value = AiTaskState.Success(recommendations)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Batch triage timed out", e)
                _triageState.value = AiTaskState.Error("Queue triage timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Batch triage failed", e)
                _triageState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to triage queue.")
            }
        }
    }

    fun applyAllTriageRecommendations(recommendations: List<TriageItemRecommendation>) {
        viewModelScope.launch {
            var count = 0
            for (rec in recommendations) {
                if (repository.getTaskById(rec.taskId) != null) {
                    repository.updatePriority(rec.taskId, rec.suggestedPriority)
                    repository.saveAiInsights(
                        taskId = rec.taskId,
                        suggestedPriority = rec.suggestedPriority.name,
                        priorityReason = rec.rationale,
                    )
                    count++
                }
            }
            _snackbarMessages.tryEmit("Updated priorities for $count callback tasks.")
        }
    }
}

fun formatMinutesLabel(minutes: Int): String {
    return when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> {
            val hrs = minutes / 60
            if (hrs == 1) "1 hr" else "$hrs hrs"
        }
        else -> {
            val hrs = minutes / 60
            val mins = minutes % 60
            "${hrs}h ${mins}m"
        }
    }
}
