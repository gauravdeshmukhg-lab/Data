package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.PriorityLevel
import com.example.data.model.TaskStatus

class Converters {
    @TypeConverter
    fun fromPriority(value: PriorityLevel): String = value.name

    @TypeConverter
    fun toPriority(value: String): PriorityLevel = PriorityLevel.fromName(value)

    @TypeConverter
    fun fromStatus(value: TaskStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): TaskStatus = TaskStatus.fromName(value)
}
