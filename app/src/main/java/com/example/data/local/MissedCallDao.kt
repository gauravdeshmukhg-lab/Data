package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.MissedCallTask
import kotlinx.coroutines.flow.Flow

@Dao
interface MissedCallDao {
    @Query(
        "SELECT * FROM missed_call_tasks WHERE status IN ('PENDING', 'SNOOZED') ORDER BY missedAtMillis DESC"
    )
    fun observeActiveTasks(): Flow<List<MissedCallTask>>

    @Query(
        "SELECT * FROM missed_call_tasks WHERE status IN ('COMPLETED', 'DISMISSED') ORDER BY COALESCE(completedAtMillis, missedAtMillis) DESC"
    )
    fun observeHistoryTasks(): Flow<List<MissedCallTask>>

    @Query("SELECT * FROM missed_call_tasks WHERE status IN ('PENDING', 'SNOOZED')")
    suspend fun getActiveTasksSnapshot(): List<MissedCallTask>

    @Query("SELECT * FROM missed_call_tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Long): MissedCallTask?

    @Query("SELECT * FROM missed_call_tasks WHERE callLogId = :callLogId LIMIT 1")
    suspend fun findByCallLogId(callLogId: Long): MissedCallTask?

    @Query(
        "SELECT * FROM missed_call_tasks WHERE phoneNumber = :phoneNumber AND status IN ('PENDING', 'SNOOZED') AND missedAtMillis >= :sinceMillis ORDER BY missedAtMillis DESC LIMIT 1"
    )
    suspend fun findRecentActiveByNumber(phoneNumber: String, sinceMillis: Long): MissedCallTask?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: MissedCallTask): Long

    @Update
    suspend fun updateTask(task: MissedCallTask)

    @Query("DELETE FROM missed_call_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM missed_call_tasks WHERE status IN ('COMPLETED', 'DISMISSED')")
    suspend fun clearHistory()
}
