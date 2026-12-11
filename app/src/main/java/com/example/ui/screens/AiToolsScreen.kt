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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.DraftReplyOption
import com.example.ai.ParsedReminderDraft
import com.example.ai.TriageItemRecommendation
import com.example.data.model.MissedCallTask
import com.example.ui.AiTaskState
import com.example.ui.components.PriorityBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.launchSmsComposer
import com.example.ui.formatMinutesLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiToolsScreen(
    activeTasks: List<MissedCallTask>,
    parsedReminderState: AiTaskState<ParsedReminderDraft>,
    replyDraftsState: AiTaskState<List<DraftReplyOption>>,
    triageState: AiTaskState<List<TriageItemRecommendation>>,
    onParseSmartReminder: (String) -> Unit,
    onConfirmSmartReminder: (ParsedReminderDraft) -> Unit,
    onClearParsedReminder: () -> Unit,
    onGenerateReplies: (callerLabel: String, contextNote: String, tone: String) -> Unit,
    onRunBatchTriage: () -> Unit,
    onApplyAllTriage: (List<TriageItemRecommendation>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var nlInput by remember { mutableStateOf("") }
    var callerInput by remember { mutableStateOf("") }
    var topicInput by remember { mutableStateOf("") }
    var selectedPhoneForSms by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf("Quick & Polite") }

    val tones = listOf("Quick & Polite", "Professional", "Warm & Personal", "Reschedule Later")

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AI Callback Tools",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                    }
                    Text(
                        text = "Built-in Gemini tools to parse voice-style reminders, prioritize missed calls, and draft instant replies.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Tool 1: Natural Language Reminder Parser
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "1. Smart Natural-Language Reminder",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "Type a quick note with caller, urgency, and snooze delay—AI extracts the fields and schedules your notification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = nlInput,
                            onValueChange = { nlInput = it },
                            label = { Text("Describe callback reminder") },
                            placeholder = { Text("e.g., Call Dr. Patel back in 45 mins urgent about lab results") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_nl_reminder_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onParseSmartReminder(nlInput) },
                                enabled = nlInput.isNotBlank() && parsedReminderState !is AiTaskState.Loading,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_parse_reminder_button"),
                            ) {
                                if (parsedReminderState is AiTaskState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Parse & Preview")
                            }
                            if (parsedReminderState is AiTaskState.Success) {
                                OutlinedButton(
                                    onClick = onClearParsedReminder,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Clear")
                                }
                            }
                        }

                        when (parsedReminderState) {
                            is AiTaskState.Error -> {
                                Text(
                                    text = parsedReminderState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            is AiTaskState.Success -> {
                                val draft = parsedReminderState.data
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = draft.callerName.ifBlank { "Callback Reminder" },
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            PriorityBadge(priority = draft.priority)
                                        }
                                        if (draft.phoneNumber.isNotBlank()) {
                                            Text("Phone: ${draft.phoneNumber}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text("Note: ${draft.callerContext}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "Reminder in: ${formatMinutesLabel(draft.snoozeMinutes)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Button(
                                            onClick = {
                                                onConfirmSmartReminder(draft)
                                                nlInput = ""
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_confirm_parsed_reminder_button"),
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Schedule Reminder")
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }

            // Tool 2: Batch Queue Priority Triage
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "2. Smart Queue Priority Triage",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "Analyze all ${activeTasks.size} pending missed calls together to rank who to call back first and adjust priority levels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Button(
                            onClick = onRunBatchTriage,
                            enabled = triageState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ai_run_triage_button"),
                        ) {
                            if (triageState is AiTaskState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Prioritize My Missed Calls")
                        }

                        when (triageState) {
                            is AiTaskState.Error -> {
                                Text(
                                    text = triageState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            is AiTaskState.Success -> {
                                val items = triageState.data
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items.forEachIndexed { idx, rec ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}. ${rec.callerLabel}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                    )
                                                    PriorityBadge(priority = rec.suggestedPriority)
                                                }
                                                Text(rec.rationale, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { onApplyAllTriage(items) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_apply_triage_button"),
                                    ) {
                                        Text("Apply Suggested Priorities to Queue")
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }

            // Tool 3: Callback SMS Reply Drafter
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "3. AI Callback Text Drafter",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Text(
                            text = "Generate 3 ready-to-send SMS texts when you can't take a call immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (activeTasks.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeTasks.take(4).forEach { task ->
                                    FilterChip(
                                        selected = callerInput == task.displayCaller && selectedPhoneForSms == task.phoneNumber,
                                        onClick = {
                                            callerInput = task.displayCaller
                                            topicInput = task.callerContext
                                            selectedPhoneForSms = task.phoneNumber
                                        },
                                        label = { Text(task.displayCaller) },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = callerInput,
                            onValueChange = { callerInput = it },
                            label = { Text("Caller name or number") },
                            placeholder = { Text("e.g., Jordan Lee") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_reply_caller_input"),
                        )

                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            label = { Text("Reason / context (optional)") },
                            placeholder = { Text("e.g., Stuck in a client meeting until 3 PM") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_reply_context_input"),
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            tones.forEach { tone ->
                                FilterChip(
                                    selected = selectedTone == tone,
                                    onClick = { selectedTone = tone },
                                    label = { Text(tone) },
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onGenerateReplies(
                                    callerInput.ifBlank { "Caller" },
                                    topicInput,
                                    selectedTone,
                                )
                            },
                            enabled = replyDraftsState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ai_generate_replies_button"),
                        ) {
                            if (replyDraftsState is AiTaskState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Generate 3 Reply Drafts")
                        }

                        when (replyDraftsState) {
                            is AiTaskState.Error -> {
                                Text(
                                    text = replyDraftsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            is AiTaskState.Success -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    replyDraftsState.data.forEach { draft ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = draft.styleLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = draft.message,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            copyToClipboard(context, draft.styleLabel, draft.message)
                                                        }
                                                    ) {
                                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy draft")
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            launchSmsComposer(context, selectedPhoneForSms, draft.message)
                                                        }
                                                    ) {
                                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send via SMS")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
