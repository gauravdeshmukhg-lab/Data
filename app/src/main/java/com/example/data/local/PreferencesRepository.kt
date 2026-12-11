package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PriorityLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "callback_prefs")

data class ReminderSettings(
    val customSnoozeIntervals: List<Int> = listOf(5, 15, 30, 60, 180),
    val defaultSnoozeMinutes: Int = 15,
    val defaultPriority: PriorityLevel = PriorityLevel.NORMAL,
    val autoDetectMissedCalls: Boolean = true,
    val notifyImmediatelyOnMissedCall: Boolean = true,
    val vibrateOnReminder: Boolean = true,
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SNOOZE_INTERVALS = stringPreferencesKey("snooze_intervals")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val DEFAULT_PRIORITY = stringPreferencesKey("default_priority")
        val AUTO_DETECT_CALLS = booleanPreferencesKey("auto_detect_calls")
        val NOTIFY_IMMEDIATELY = booleanPreferencesKey("notify_immediately")
        val VIBRATE_ON_REMINDER = booleanPreferencesKey("vibrate_on_reminder")
    }

    val settingsFlow: Flow<ReminderSettings> = context.dataStore.data.map { prefs ->
        val rawIntervals = prefs[Keys.SNOOZE_INTERVALS] ?: "5,15,30,60,180"
        val parsedIntervals = rawIntervals
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .distinct()
            .sorted()
            .ifEmpty { listOf(5, 15, 30, 60, 180) }

        ReminderSettings(
            customSnoozeIntervals = parsedIntervals,
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 15,
            defaultPriority = PriorityLevel.fromName(prefs[Keys.DEFAULT_PRIORITY]),
            autoDetectMissedCalls = prefs[Keys.AUTO_DETECT_CALLS] ?: true,
            notifyImmediatelyOnMissedCall = prefs[Keys.NOTIFY_IMMEDIATELY] ?: true,
            vibrateOnReminder = prefs[Keys.VIBRATE_ON_REMINDER] ?: true,
        )
    }

    suspend fun addCustomSnoozeInterval(minutes: Int) {
        if (minutes <= 0 || minutes > 10_080) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.SNOOZE_INTERVALS] ?: "5,15,30,60,180")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it > 0 }
                .toMutableSet()
            current.add(minutes)
            prefs[Keys.SNOOZE_INTERVALS] = current.sorted().joinToString(",")
        }
    }

    suspend fun removeCustomSnoozeInterval(minutes: Int) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.SNOOZE_INTERVALS] ?: "5,15,30,60,180")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it > 0 && it != minutes }
                .distinct()
                .sorted()
            if (current.isNotEmpty()) {
                prefs[Keys.SNOOZE_INTERVALS] = current.joinToString(",")
                if ((prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 15) == minutes) {
                    prefs[Keys.DEFAULT_SNOOZE_MINUTES] = current.first()
                }
            }
        }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        if (minutes <= 0) return
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SNOOZE_MINUTES] = minutes
        }
    }

    suspend fun setDefaultPriority(priority: PriorityLevel) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_PRIORITY] = priority.name
        }
    }

    suspend fun setAutoDetectMissedCalls(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DETECT_CALLS] = enabled
        }
    }

    suspend fun setNotifyImmediatelyOnMissedCall(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFY_IMMEDIATELY] = enabled
        }
    }

    suspend fun setVibrateOnReminder(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VIBRATE_ON_REMINDER] = enabled
        }
    }
}
