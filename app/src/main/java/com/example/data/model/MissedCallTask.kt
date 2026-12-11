package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "missed_call_tasks",
    indices = [
        Index(value = ["callLogId"]),
        Index(value = ["status"]),
    ]
)
data class MissedCallTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val callLogId: Long? = null,
    val phoneNumber: String,
    val callerName: String? = null,
    val callerContext: String = "",
    val missedAtMillis: Long = System.currentTimeMillis(),
    val priority: PriorityLevel = PriorityLevel.NORMAL,
    val status: TaskStatus = TaskStatus.PENDING,
    val snoozeUntilMillis: Long? = null,
    val customSnoozeMinutes: Int = 15,
    val snoozeCount: Int = 0,
    val aiSuggestedPriority: String? = null,
    val aiPriorityReason: String? = null,
    val aiSuggestedMessage: String? = null,
    val aiTalkingPoints: String? = null,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val displayCaller: String
        get() = callerName?.takeIf { it.isNotBlank() } ?: phoneNumber
}
