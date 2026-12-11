package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.automirrored.outlined.PhoneMissed
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.example.notifications.NotificationHelper
import com.example.ui.CallBackViewModel
import com.example.ui.components.AddMissedCallSheet
import com.example.ui.components.SnoozeIntervalSheet
import com.example.ui.components.TaskDetailAiSheet
import com.example.ui.screens.AiToolsScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsHistoryScreen
import com.example.ui.theme.CallBackTheme

private object Routes {
    const val QUEUE = "queue"
    const val AI_TOOLS = "ai_tools"
    const val SETTINGS = "settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {

    private val launchedTaskIdState = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase operation
        configureAppCheck(this, intent)

        NotificationHelper.ensureChannels(this)
        extractTaskIdFromIntent(intent)

        enableEdgeToEdge()
        setContent {
            CallBackTheme {
                CallBackApp(
                    initialNotificationTaskId = launchedTaskIdState.value,
                    onConsumedNotificationTaskId = { launchedTaskIdState.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTaskIdFromIntent(intent)
    }

    private fun extractTaskIdFromIntent(intent: Intent?) {
        val taskId = intent?.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L) ?: -1L
        if (taskId > 0L) {
            launchedTaskIdState.value = taskId
        }
    }
}

@Composable
private fun CallBackApp(
    initialNotificationTaskId: Long?,
    onConsumedNotificationTaskId: () -> Unit,
    viewModel: CallBackViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTaskId by viewModel.selectedTaskId.collectAsStateWithLifecycle()
    val taskAnalysisState by viewModel.taskAnalysisState.collectAsStateWithLifecycle()
    val replyDraftsState by viewModel.replyDraftsState.collectAsStateWithLifecycle()
    val parsedReminderState by viewModel.parsedReminderState.collectAsStateWithLifecycle()
    val triageState by viewModel.triageState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var showAddSheet by remember { mutableStateOf(false) }
    var snoozeSheetTask by remember { mutableStateOf<MissedCallTask?>(null) }
    var permissionRefreshTrigger by remember { mutableIntStateOf(0) }

    val hasCallLogPermission = remember(permissionRefreshTrigger) { viewModel.hasCallLogPermission() }
    val hasContactsPermission = remember(permissionRefreshTrigger) { viewModel.hasContactsPermission() }
    val hasNotificationPermission = remember(permissionRefreshTrigger) { viewModel.hasNotificationPermission() }

    val permissionsToRequest = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CONTACTS)
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionRefreshTrigger++
        if (grants[Manifest.permission.READ_CALL_LOG] == true) {
            viewModel.syncDeviceCallLog()
        }
    }

    LaunchedEffect(initialNotificationTaskId) {
        if (initialNotificationTaskId != null) {
            viewModel.selectTask(initialNotificationTaskId)
            onConsumedNotificationTaskId()
        }
    }

    LaunchedEffect(Unit) {
        if (viewModel.hasCallLogPermission()) {
            viewModel.syncDeviceCallLog()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(
                route = Routes.QUEUE,
                label = "Queue",
                selectedIcon = Icons.AutoMirrored.Filled.PhoneMissed,
                unselectedIcon = Icons.AutoMirrored.Outlined.PhoneMissed,
            ),
            NavDestinationItem(
                route = Routes.AI_TOOLS,
                label = "AI Tools",
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
            ),
            NavDestinationItem(
                route = Routes.SETTINGS,
                label = "Settings",
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
            ),
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isQueueTab = currentDestination?.hierarchy?.any { it.route == Routes.QUEUE } == true

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail {
                    navItems.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag("nav_rail_${item.route}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            navItems.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag("nav_bar_${item.route}"),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (isQueueTab) {
                        FloatingActionButton(
                            onClick = { showAddSheet = true },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.testTag("fab_add_missed_call"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Log missed call reminder",
                            )
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.QUEUE,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(Routes.QUEUE) {
                        QueueScreen(
                            uiState = uiState,
                            hasCallLogPermission = hasCallLogPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestPermissions = { permissionLauncher.launch(permissionsToRequest) },
                            onSyncCallLog = {
                                if (hasCallLogPermission) {
                                    viewModel.syncDeviceCallLog()
                                } else {
                                    permissionLauncher.launch(permissionsToRequest)
                                }
                            },
                            onSelectFilter = viewModel::setFilter,
                            onTaskClick = { task -> viewModel.selectTask(task.id) },
                            onOpenSnooze = { task -> snoozeSheetTask = task },
                            onQuickPriorityCycle = { task ->
                                val entries = PriorityLevel.entries
                                val nextIndex = (entries.indexOf(task.priority) + 1) % entries.size
                                viewModel.updatePriority(task.id, entries[nextIndex])
                            },
                            onMarkDone = { task -> viewModel.markCompleted(task.id) },
                            onAddClick = { showAddSheet = true },
                            onSendTestAlert = {
                                if (hasNotificationPermission) {
                                    viewModel.sendTestNotification()
                                } else {
                                    permissionLauncher.launch(permissionsToRequest)
                                }
                            },
                        )
                    }

                    composable(Routes.AI_TOOLS) {
                        AiToolsScreen(
                            activeTasks = uiState.allActiveTasks,
                            parsedReminderState = parsedReminderState,
                            replyDraftsState = replyDraftsState,
                            triageState = triageState,
                            onParseSmartReminder = viewModel::parseSmartReminder,
                            onConfirmSmartReminder = viewModel::confirmSmartReminder,
                            onClearParsedReminder = viewModel::clearParsedReminder,
                            onGenerateReplies = viewModel::generateReplyDrafts,
                            onRunBatchTriage = viewModel::runBatchTriage,
                            onApplyAllTriage = viewModel::applyAllTriageRecommendations,
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsHistoryScreen(
                            settings = uiState.settings,
                            historyTasks = uiState.historyTasks,
                            hasNotificationPermission = hasNotificationPermission,
                            hasCallLogPermission = hasCallLogPermission,
                            hasContactsPermission = hasContactsPermission,
                            onRequestPermissions = { permissionLauncher.launch(permissionsToRequest) },
                            onSendTestNotification = {
                                if (hasNotificationPermission) {
                                    viewModel.sendTestNotification()
                                } else {
                                    permissionLauncher.launch(permissionsToRequest)
                                }
                            },
                            onAddCustomSnoozePreset = viewModel::addCustomSnoozePreset,
                            onRemoveCustomSnoozePreset = viewModel::removeCustomSnoozePreset,
                            onSetDefaultSnoozeMinutes = viewModel::setDefaultSnoozeMinutes,
                            onSetDefaultPriority = viewModel::setDefaultPriority,
                            onToggleAutoDetect = viewModel::setAutoDetectMissedCalls,
                            onToggleImmediateAlert = viewModel::setNotifyImmediately,
                            onReopenTask = viewModel::reopenTask,
                            onClearHistory = viewModel::clearHistory,
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddMissedCallSheet(
            defaultPriority = uiState.settings.defaultPriority,
            defaultSnoozeMinutes = uiState.settings.defaultSnoozeMinutes,
            onCreateTask = viewModel::addManualTask,
            onDismiss = { showAddSheet = false },
        )
    }

    snoozeSheetTask?.let { task ->
        SnoozeIntervalSheet(
            task = task,
            presets = uiState.settings.customSnoozeIntervals,
            onSnoozeMinutes = { mins, savePreset ->
                viewModel.snoozeTask(task.id, mins, savePreset)
            },
            onSnoozeTimeOfDay = { hour, minute ->
                viewModel.snoozeUntilTimeOfDay(task.id, hour, minute)
            },
            onDismiss = { snoozeSheetTask = null },
        )
    }

    val selectedTask = selectedTaskId?.let { id ->
        uiState.allActiveTasks.firstOrNull { it.id == id }
            ?: uiState.historyTasks.firstOrNull { it.id == id }
    }

    selectedTask?.let { task ->
        TaskDetailAiSheet(
            task = task,
            aiState = taskAnalysisState,
            onUpdateDetails = { name, contextNote, priority, customSnooze ->
                viewModel.updateTaskDetails(task.id, name, contextNote, priority, customSnooze)
            },
            onRunAiAnalysis = { viewModel.analyzeTaskWithAi(task) },
            onApplyAiRecommendation = { analysis ->
                viewModel.applyAiRecommendationToTask(task.id, analysis)
            },
            onOpenSnoozeSheet = { snoozeSheetTask = task },
            onSendNotificationNow = {
                if (hasNotificationPermission) {
                    viewModel.sendTestNotification(task.id)
                } else {
                    permissionLauncher.launch(permissionsToRequest)
                }
            },
            onMarkDone = { viewModel.markCompleted(task.id) },
            onDismiss = { viewModel.selectTask(null) },
        )
    }
}
