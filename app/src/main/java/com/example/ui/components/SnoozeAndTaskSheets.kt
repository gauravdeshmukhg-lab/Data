package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.CallbackAiAnalysis
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.ui.AiTaskState
import com.example.ui.formatMinutesLabel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SnoozeIntervalSheet(
    task: MissedCallTask,
    presets: List<Int>,
    onSnoozeMinutes: (minutes: Int, savePreset: Boolean) -> Unit,
    onSnoozeTimeOfDay: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customMinutesText by remember { mutableStateOf(task.customSnoozeMinutes.toString()) }
    var saveAsPreset by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Snooze,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Snooze Reminder",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Call back ${task.displayCaller}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "Quick Intervals",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { mins ->
                    OutlinedButton(
                        onClick = {
                            onSnoozeMinutes(mins, false)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("snooze_preset_$mins"),
                    ) {
                        Text(formatMinutesLabel(mins))
                    }
                }
            }

            Text(
                text = "Smart Time Slots",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onSnoozeTimeOfDay(17, 0)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("snooze_eod_button"),
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("5:00 PM")
                }
                OutlinedButton(
                    onClick = {
                        onSnoozeTimeOfDay(9, 0)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("snooze_morning_button"),
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("9:00 AM")
                }
            }

            HorizontalDivider()

            Text(
                text = "Custom Snooze Interval",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        customMinutesText = input.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("Minutes (1 - 1440)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_snooze_minutes_input"),
                )
                val parsedMins = customMinutesText.toIntOrNull()?.coerceIn(1, 1440)
                Button(
                    onClick = {
                        if (parsedMins != null) {
                            onSnoozeMinutes(parsedMins, saveAsPreset)
                            onDismiss()
                        }
                    },
                    enabled = parsedMins != null,
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("apply_custom_snooze_button"),
                ) {
                    Text("Set")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = saveAsPreset,
                    onCheckedChange = { saveAsPreset = it },
                    modifier = Modifier.testTag("save_snooze_preset_checkbox"),
                )
                Text(
                    text = "Save as a quick snooze preset",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddMissedCallSheet(
    defaultPriority: PriorityLevel,
    defaultSnoozeMinutes: Int,
    onCreateTask: (
        phoneNumber: String,
        callerName: String,
        callerContext: String,
        priority: PriorityLevel,
        customSnoozeMinutes: Int,
        delayReminderMinutes: Int?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phoneNumber by remember { mutableStateOf("") }
    var callerName by remember { mutableStateOf("") }
    var contextNote by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf(defaultPriority) }
    var snoozeMinutesText by remember { mutableStateOf(defaultSnoozeMinutes.toString()) }
    var remindImmediately by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Log Missed Call Reminder",
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = callerName,
                onValueChange = { callerName = it },
                label = { Text("Caller name (optional)") },
                placeholder = { Text("e.g., Dr. Patel, Client Support") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_caller_name_input"),
            )

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it },
                label = { Text("Phone number") },
                placeholder = { Text("+1 555 019 2834") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_phone_number_input"),
            )

            OutlinedTextField(
                value = contextNote,
                onValueChange = { contextNote = it },
                label = { Text("Reason or callback note") },
                placeholder = { Text("e.g., Confirm appointment time") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_context_note_input"),
            )

            Text(
                text = "Priority Level",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PriorityLevel.entries.forEach { level ->
                    val selected = selectedPriority == level
                    val accent = priorityAccentColor(level)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedPriority = level
                            snoozeMinutesText = level.defaultSnoozeMinutes.toString()
                        },
                        label = { Text(level.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier.testTag("add_priority_${level.name.lowercase()}"),
                    )
                }
            }

            OutlinedTextField(
                value = snoozeMinutesText,
                onValueChange = { snoozeMinutesText = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Custom reminder / snooze interval (minutes)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = !remindImmediately,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_snooze_minutes_input"),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = remindImmediately,
                    onCheckedChange = { remindImmediately = it },
                    modifier = Modifier.testTag("add_notify_now_checkbox"),
                )
                Text(
                    text = "Send immediate notification alert right now",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            val canSubmit = phoneNumber.isNotBlank() || callerName.isNotBlank()
            val mins = snoozeMinutesText.toIntOrNull()?.coerceIn(1, 10_080) ?: defaultSnoozeMinutes

            Button(
                onClick = {
                    onCreateTask(
                        phoneNumber.ifBlank { "No number" },
                        callerName,
                        contextNote,
                        selectedPriority,
                        mins,
                        if (remindImmediately) null else mins,
                    )
                    onDismiss()
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("save_missed_call_button"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (remindImmediately) "Save & Notify Now" else "Schedule Callback Reminder")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailAiSheet(
    task: MissedCallTask,
    aiState: AiTaskState<CallbackAiAnalysis>,
    onUpdateDetails: (name: String?, context: String, priority: PriorityLevel, customSnooze: Int) -> Unit,
    onRunAiAnalysis: () -> Unit,
    onApplyAiRecommendation: (CallbackAiAnalysis) -> Unit,
    onOpenSnoozeSheet: () -> Unit,
    onSendNotificationNow: () -> Unit,
    onMarkDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editName by remember(task.id) { mutableStateOf(task.callerName.orEmpty()) }
    var editContext by remember(task.id) { mutableStateOf(task.callerContext) }
    var editPriority by remember(task.id) { mutableStateOf(task.priority) }
    var editSnooze by remember(task.id) { mutableStateOf(task.customSnoozeMinutes.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.displayCaller,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = task.phoneNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PriorityBadge(priority = editPriority)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { launchDialer(context, task.phoneNumber) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_call_back_button"),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call Back")
                }
                OutlinedButton(
                    onClick = onOpenSnoozeSheet,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_snooze_button"),
                ) {
                    Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Snooze")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSendNotificationNow,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_test_notify_button"),
                ) {
                    Text("Ping Alert")
                }
                Button(
                    onClick = onMarkDone,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_done_button"),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Done")
                }
            }

            HorizontalDivider()

            Text("Priority & Custom Snooze", style = MaterialTheme.typography.titleSmall)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PriorityLevel.entries.forEach { level ->
                    val accent = priorityAccentColor(level)
                    FilterChip(
                        selected = editPriority == level,
                        onClick = { editPriority = level },
                        label = { Text(level.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier.testTag("detail_priority_${level.name.lowercase()}"),
                    )
                }
            }

            OutlinedTextField(
                value = editName,
                onValueChange = { editName = it },
                label = { Text("Caller Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = editContext,
                onValueChange = { editContext = it },
                label = { Text("Callback Notes / Context") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = editSnooze,
                    onValueChange = { editSnooze = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Default snooze (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onUpdateDetails(
                            editName,
                            editContext,
                            editPriority,
                            editSnooze.toIntOrNull() ?: task.customSnoozeMinutes,
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("detail_save_changes_button"),
                ) {
                    Text("Save")
                }
            }

            HorizontalDivider()

            // AI Callback Assistant section
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "AI Callback Assistant",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        TextButton(
                            onClick = onRunAiAnalysis,
                            enabled = aiState !is AiTaskState.Loading,
                            modifier = Modifier.testTag("detail_run_ai_button"),
                        ) {
                            Text(if (aiState is AiTaskState.Success || task.aiSuggestedMessage != null) "Refresh" else "Analyze")
                        }
                    }

                    when (aiState) {
                        is AiTaskState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Analyzing urgency, drafting SMS, and prepping talking points...",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }

                        is AiTaskState.Error -> {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        is AiTaskState.Success -> {
                            val analysis = aiState.data
                            Text(
                                text = "Suggested: ${analysis.recommendedPriority.label} • Snooze ${formatMinutesLabel(analysis.recommendedSnoozeMinutes)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = analysis.reason,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = {
                                    editPriority = analysis.recommendedPriority
                                    editSnooze = analysis.recommendedSnoozeMinutes.toString()
                                    onApplyAiRecommendation(analysis)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("detail_apply_ai_button"),
                            ) {
                                Text("Apply Suggested Priority & Snooze")
                            }

                            if (analysis.talkingPoints.isNotEmpty()) {
                                Text("Call Prep Points", style = MaterialTheme.typography.labelLarge)
                                analysis.talkingPoints.forEach { point ->
                                    Text("• $point", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (analysis.smsDraft.isNotBlank()) {
                                Text("Quick SMS Draft", style = MaterialTheme.typography.labelLarge)
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(analysis.smsDraft, style = MaterialTheme.typography.bodyMedium)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            IconButton(
                                                onClick = { copyToClipboard(context, "SMS Draft", analysis.smsDraft) }
                                            ) {
                                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy SMS draft")
                                            }
                                            IconButton(
                                                onClick = { launchSmsComposer(context, task.phoneNumber, analysis.smsDraft) }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send SMS draft")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is AiTaskState.Idle -> {
                            val cachedMsg = task.aiSuggestedMessage
                            val cachedPoints = task.aiTalkingPoints
                            if (!cachedMsg.isNullOrBlank() || !cachedPoints.isNullOrBlank()) {
                                if (!task.aiPriorityReason.isNullOrBlank()) {
                                    Text(task.aiPriorityReason, style = MaterialTheme.typography.bodySmall)
                                }
                                if (!cachedPoints.isNullOrBlank()) {
                                    Text(cachedPoints, style = MaterialTheme.typography.bodySmall)
                                }
                                if (!cachedMsg.isNullOrBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = cachedMsg,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { launchSmsComposer(context, task.phoneNumber, cachedMsg) }
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send cached SMS")
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "Tap Analyze to get Gemini priority scoring, a custom snooze window, callback talking points, and a ready-to-send SMS.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = false) { Spacer(Modifier.height(1.dp)) }
        }
    }
}
