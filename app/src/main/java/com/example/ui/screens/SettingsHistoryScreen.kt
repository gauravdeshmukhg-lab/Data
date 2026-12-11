package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ReminderSettings
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.ui.components.PriorityBadge
import com.example.ui.components.formatRelativeOrClockTime
import com.example.ui.formatMinutesLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHistoryScreen(
    settings: ReminderSettings,
    historyTasks: List<MissedCallTask>,
    hasNotificationPermission: Boolean,
    hasCallLogPermission: Boolean,
    hasContactsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSendTestNotification: () -> Unit,
    onAddCustomSnoozePreset: (Int) -> Unit,
    onRemoveCustomSnoozePreset: (Int) -> Unit,
    onSetDefaultSnoozeMinutes: (Int) -> Unit,
    onSetDefaultPriority: (PriorityLevel) -> Unit,
    onToggleAutoDetect: (Boolean) -> Unit,
    onToggleImmediateAlert: (Boolean) -> Unit,
    onReopenTask: (Long) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var newIntervalText by remember { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Settings & History",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            // Permissions & Test Notification
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Permissions & Alerts", style = MaterialTheme.typography.titleMedium)

                        PermissionStatusRow("Notifications", hasNotificationPermission)
                        PermissionStatusRow("Call Log Sync", hasCallLogPermission)
                        PermissionStatusRow("Contact Name Lookup", hasContactsPermission)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!hasNotificationPermission || !hasCallLogPermission || !hasContactsPermission) {
                                OutlinedButton(
                                    onClick = onRequestPermissions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_grant_permissions_button"),
                                ) {
                                    Text("Grant Permissions")
                                }
                            }
                            Button(
                                onClick = onSendTestNotification,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_test_notification_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Test Notification")
                            }
                        }
                    }
                }
            }

            // Custom Snooze Intervals & Defaults
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Custom Snooze Intervals", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tap an interval to make it your default snooze, or add any custom duration in minutes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            settings.customSnoozeIntervals.forEach { mins ->
                                val isDefault = settings.defaultSnoozeMinutes == mins
                                InputChip(
                                    selected = isDefault,
                                    onClick = { onSetDefaultSnoozeMinutes(mins) },
                                    label = {
                                        Text(
                                            if (isDefault) "${formatMinutesLabel(mins)} (Default)" else formatMinutesLabel(mins)
                                        )
                                    },
                                    trailingIcon = if (settings.customSnoozeIntervals.size > 1) {
                                        {
                                            IconButton(
                                                onClick = { onRemoveCustomSnoozePreset(mins) },
                                                modifier = Modifier.size(20.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove ${formatMinutesLabel(mins)} preset",
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newIntervalText,
                                onValueChange = { newIntervalText = it.filter { c -> c.isDigit() }.take(4) },
                                label = { Text("Add custom minutes") },
                                placeholder = { Text("e.g. 45") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_custom_interval_input"),
                            )
                            val parsed = newIntervalText.toIntOrNull()?.coerceIn(1, 10_080)
                            Button(
                                onClick = {
                                    if (parsed != null) {
                                        onAddCustomSnoozePreset(parsed)
                                        newIntervalText = ""
                                    }
                                },
                                enabled = parsed != null,
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("settings_add_interval_button"),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        HorizontalDivider()

                        Text("Default Priority for New Missed Calls", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PriorityLevel.entries.forEach { level ->
                                FilterChip(
                                    selected = settings.defaultPriority == level,
                                    onClick = { onSetDefaultPriority(level) },
                                    label = { Text(level.label) },
                                )
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-detect missed calls", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Log unanswered incoming calls automatically",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.autoDetectMissedCalls,
                                onCheckedChange = onToggleAutoDetect,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Immediate missed-call alert", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Show notification with Snooze & Call Back right away",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.notifyImmediatelyOnMissedCall,
                                onCheckedChange = onToggleImmediateAlert,
                            )
                        }
                    }
                }
            }

            // History header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Completed History (${historyTasks.size})",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (historyTasks.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button"),
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
            }

            if (historyTasks.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Text(
                            text = "Completed and dismissed callbacks will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(historyTasks, key = { it.id }) { task ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(task.displayCaller, style = MaterialTheme.typography.titleSmall)
                                    PriorityBadge(priority = task.priority)
                                }
                                Text(
                                    text = "${task.phoneNumber} • Done ${formatRelativeOrClockTime(task.completedAtMillis ?: task.missedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onReopenTask(task.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("reopen_task_${task.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restore,
                                    contentDescription = "Restore to active queue",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (granted) "Granted" else "Needed",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}
