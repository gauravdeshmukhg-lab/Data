package com.example.data.model

enum class PriorityLevel(
    val label: String,
    val sortWeight: Int,
    val defaultSnoozeMinutes: Int,
) {
    URGENT(label = "Urgent", sortWeight = 4, defaultSnoozeMinutes = 5),
    HIGH(label = "High", sortWeight = 3, defaultSnoozeMinutes = 15),
    NORMAL(label = "Normal", sortWeight = 2, defaultSnoozeMinutes = 30),
    LOW(label = "Low", sortWeight = 1, defaultSnoozeMinutes = 60);

    companion object {
        fun fromName(value: String?): PriorityLevel =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NORMAL
    }
}

enum class TaskStatus {
    PENDING,
    SNOOZED,
    COMPLETED,
    DISMISSED;

    companion object {
        fun fromName(value: String?): TaskStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PENDING
    }
}
