package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.data.model.TaskStatus
import com.example.ui.QueueFilter
import com.example.ui.QueueUiState
import com.example.ui.components.PriorityBadge
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatRelativeOrClockTime
import com.example.ui.components.launchDialer
import com.example.ui.components.priorityAccentColor
import com.example.ui.formatMinutesLabel

@Composable
fun QueueScreen(
    uiState: QueueUiState,
    hasCallLogPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSyncCallLog: () -> Unit,
    onSelectFilter: (QueueFilter) -> Unit,
    onTaskClick: (MissedCallTask) -> Unit,
    onOpenSnooze: (MissedCallTask) -> Unit,
    onQuickPriorityCycle: (MissedCallTask) -> Unit,
    onMarkDone: (MissedCallTask) -> Unit,
    onAddClick: () -> Unit,
    onSendTestAlert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero summary card
            item {
                HeroSummaryBanner(
                    dueNowCount = uiState.dueNowCount,
                    urgentCount = uiState.urgentCount,
                    snoozedCount = uiState.snoozedCount,
                    onSyncCallLog = onSyncCallLog,
                    onSendTestAlert = onSendTestAlert,
                )
            }

            // Permission callout if missing Notifications or Call Log
            if (!hasNotificationPermission || !hasCallLogPermission) {
                item {
                    PermissionPromptCard(
                        hasNotificationPermission = hasNotificationPermission,
                        hasCallLogPermission = hasCallLogPermission,
                        onGrantClick = onRequestPermissions,
                    )
                }
            }

            // Filter Chips Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QueueFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (uiState.filteredTasks.isEmpty()) {
                item {
                    EmptyQueueCard(
                        hasAnyTasks = uiState.allActiveTasks.isNotEmpty(),
                        onAddClick = onAddClick,
                        onSyncClick = onSyncCallLog,
                    )
                }
            } else {
                items(uiState.filteredTasks, key = { it.id }) { task ->
                    MissedCallTaskCard(
                        task = task,
                        onClick = { onTaskClick(task) },
                        onCallBack = { launchDialer(context, task.phoneNumber) },
                        onSnoozeClick = { onOpenSnooze(task) },
                        onCyclePriority = { onQuickPriorityCycle(task) },
                        onMarkDone = { onMarkDone(task) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSummaryBanner(
    dueNowCount: Int,
    urgentCount: Int,
    snoozedCount: Int,
    onSyncCallLog: () -> Unit,
    onSendTestAlert: () -> Unit,
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.84f),
        )
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Callback Queue",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            text = if (dueNowCount == 0 && snoozedCount == 0) {
                                "No pending missed calls"
                            } else {
                                "$dueNowCount due now • $snoozedCount snoozed"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onSyncCallLog,
                            modifier = Modifier.testTag("hero_sync_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = "Sync device call log",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        IconButton(
                            onClick = onSendTestAlert,
                            modifier = Modifier.testTag("hero_test_alert_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Send test reminder notification",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryStatPill(
                        label = "Due Now",
                        value = dueNowCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryStatPill(
                        label = "Urgent",
                        value = urgentCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryStatPill(
                        label = "Snoozed",
                        value = snoozedCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun PermissionPromptCard(
    hasNotificationPermission: Boolean,
    hasCallLogPermission: Boolean,
    onGrantClick: () -> Unit,
) {
    val missingItems = buildList {
        if (!hasNotificationPermission) add("Notifications")
        if (!hasCallLogPermission) add("Call Log")
    }.joinToString(" & ")

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable $missingItems",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = "Required for automatic missed call detection and reminder alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
            }
            TextButton(
                onClick = onGrantClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("grant_permissions_button"),
            ) {
                Text("Allow")
            }
        }
    }
}

@Composable
private fun MissedCallTaskCard(
    task: MissedCallTask,
    onClick: () -> Unit,
    onCallBack: () -> Unit,
    onSnoozeClick: () -> Unit,
    onCyclePriority: () -> Unit,
    onMarkDone: () -> Unit,
) {
    val priorityColor = priorityAccentColor(task.priority)
    val now = System.currentTimeMillis()
    val isSnoozedFuture = task.status == TaskStatus.SNOOZED && (task.snoozeUntilMillis ?: 0L) > now

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (task.priority == PriorityLevel.URGENT) {
                priorityColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Priority vertical color bar
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .heightIn(min = 148.dp)
                    .background(priorityColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(priorityColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PhoneMissed,
                                contentDescription = null,
                                tint = priorityColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.displayCaller,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${task.phoneNumber} • ${formatRelativeOrClockTime(task.missedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        onClick = onCyclePriority,
                        shape = RoundedCornerShape(8.dp),
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        modifier = Modifier.testTag("cycle_priority_${task.id}"),
                    ) {
                        PriorityBadge(priority = task.priority)
                    }
                }

                if (task.callerContext.isNotBlank()) {
                    Text(
                        text = task.callerContext,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                AnimatedVisibility(visible = isSnoozedFuture, enter = fadeIn(), exit = fadeOut()) {
                    val wakeMillis = task.snoozeUntilMillis ?: now
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Snooze,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Reminder ${formatRelativeOrClockTime(wakeMillis)} (${formatClockTime(wakeMillis)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (!task.aiSuggestedMessage.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "AI draft ready — tap card to view",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Action row with 48dp touch targets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onCallBack,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("call_back_${task.id}"),
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onSnoozeClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("snooze_task_${task.id}"),
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(formatMinutesLabel(task.customSnoozeMinutes), maxLines = 1)
                    }

                    IconButton(
                        onClick = onMarkDone,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mark_done_${task.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Mark callback completed",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyQueueCard(
    hasAnyTasks: Boolean,
    onAddClick: () -> Unit,
    onSyncClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_calls_1797017248040),
                contentDescription = "Calm desk illustration representing no pending missed calls",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(MaterialTheme.shapes.medium),
            )
            Text(
                text = if (hasAnyTasks) "No calls match this filter" else "All caught up",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = if (hasAnyTasks) {
                    "Switch filters above or log a new callback reminder."
                } else {
                    "Missed calls appear here when detected or synced. Log a call reminder anytime or sync your device Call Log."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onAddClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("empty_add_call_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log Call")
                }
                OutlinedButton(
                    onClick = onSyncClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("empty_sync_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Log")
                }
            }
        }
    }
}
