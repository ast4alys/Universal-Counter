package com.ast4alys.universalcounter

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import com.ast4alys.universalcounter.ui.BottomTab
import com.ast4alys.universalcounter.ui.CounterBottomBar
import com.ast4alys.universalcounter.ui.DayEntriesScreen
import com.ast4alys.universalcounter.ui.DeleteEntryDialog
import com.ast4alys.universalcounter.ui.HistoryScreen
import com.ast4alys.universalcounter.ui.NewCounterScreen
import com.ast4alys.universalcounter.ui.RemoveCounterDialog
import com.ast4alys.universalcounter.ui.SettingsScreen
import com.ast4alys.universalcounter.ui.TodayScreen
import com.ast4alys.universalcounter.ui.theme.CounterTheme
import com.ast4alys.universalcounter.ui.theme.UniversalCounterTheme

private enum class AppRoute {
    TODAY,
    HISTORY,
    SETTINGS,
    NEW_COUNTER,
    DAY_ENTRIES,
}

class MainActivity : ComponentActivity() {
    private val model: CounterModel by viewModels()
    private val requestedRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedRoute.value = intent?.getStringExtra(Controls.EXTRA_ROUTE)
        enableEdgeToEdge()
        setContent {
            UniversalCounterTheme {
                CounterAppHost(
                    model = model,
                    requestedRouteFlow = requestedRoute,
                    onConsumeRequestedRoute = { requestedRoute.value = null },
                    onOpenAppNotificationSettings = {
                        startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                        )
                    },
                    onOpenChannelSettings = {
                        Controls.ensureChannel(this)
                        startActivity(
                            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                .putExtra(Settings.EXTRA_CHANNEL_ID, Controls.CHANNEL_ID),
                        )
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(Controls.EXTRA_ROUTE)?.let { requestedRoute.value = it }
    }
}

@Composable
private fun CounterAppHost(
    model: CounterModel,
    requestedRouteFlow: MutableStateFlow<String?>,
    onConsumeRequestedRoute: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit,
    onOpenChannelSettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = CounterTheme.palette

    val uiState by model.uiState.collectAsStateWithLifecycle()
    val notificationsPref by model.notificationPreference.collectAsStateWithLifecycle()
    val pendingRoute by requestedRouteFlow.collectAsStateWithLifecycle()

    var route by rememberSaveable { mutableStateOf(AppRoute.TODAY) }
    var notificationStatus by remember { mutableStateOf(Controls.notificationStatus(context)) }
    var pendingRemoveCounter by remember { mutableStateOf<Counter?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<TapEntry?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingRoute) {
        when (pendingRoute) {
            Controls.ROUTE_TODAY -> {
                route = AppRoute.TODAY
                onConsumeRequestedRoute()
            }
            Controls.ROUTE_NEW_COUNTER -> {
                model.clearAddCounterError()
                route = AppRoute.NEW_COUNTER
                onConsumeRequestedRoute()
            }
        }
    }

    // Recheck permission and channel status whenever the user returns from system Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationStatus = Controls.notificationStatus(context)
                model.refreshExternalControls()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(notificationsPref) {
        notificationStatus = Controls.notificationStatus(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        model.setNotificationsEnabled(true)
        notificationStatus = Controls.notificationStatus(context)
    }

    // One-shot events: navigation on add, snackbar Undo for minus/delete/archive.
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is UiEvent.CounterAdded -> {
                    route = AppRoute.TODAY
                }

                is UiEvent.TapRemoved -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Removed 1 ${event.tap.counterName}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        model.undoDeleteTap(event.tap.id)
                    }
                }

                is UiEvent.EntryDeleted -> {
                    pendingDeleteEntry = null
                    val result = snackbarHostState.showSnackbar(
                        message = "Deleted ${event.tap.counterName} · ${money(event.tap.cost)}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        model.undoDeleteTap(event.tap.id)
                    }
                }

                is UiEvent.CounterArchived -> {
                    pendingRemoveCounter = null
                    val result = snackbarHostState.showSnackbar(
                        message = "Removed ${event.counter.name}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        model.undoArchiveCounter(event.counter.id)
                    }
                }

                is UiEvent.Message -> {
                    pendingDeleteEntry = null
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    BackHandler(enabled = route == AppRoute.NEW_COUNTER || route == AppRoute.DAY_ENTRIES) {
        route = when (route) {
            AppRoute.NEW_COUNTER -> AppRoute.TODAY
            AppRoute.DAY_ENTRIES -> AppRoute.HISTORY
            else -> route
        }
    }

    val showBottomBar = route != AppRoute.NEW_COUNTER
    val selectedTab = when (route) {
        AppRoute.TODAY, AppRoute.NEW_COUNTER -> BottomTab.TODAY
        AppRoute.HISTORY, AppRoute.DAY_ENTRIES -> BottomTab.HISTORY
        AppRoute.SETTINGS -> BottomTab.SETTINGS
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        containerColor = palette.background,
        contentColor = palette.bodyText,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = palette.surface,
                    contentColor = palette.bodyText,
                    actionColor = palette.action,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                CounterBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { tab ->
                        route = when (tab) {
                            BottomTab.TODAY -> AppRoute.TODAY
                            BottomTab.HISTORY -> AppRoute.HISTORY
                            BottomTab.SETTINGS -> AppRoute.SETTINGS
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val state = uiState
            if (state == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.action)
                }
            } else {
                when (route) {
                    AppRoute.TODAY -> TodayScreen(
                        snapshot = state.snapshot,
                        onIncrement = model::increment,
                        onDecrement = model::decrement,
                        onRequestRemove = { pendingRemoveCounter = it },
                        onOpenNewCounter = {
                            model.clearAddCounterError()
                            route = AppRoute.NEW_COUNTER
                        },
                    )

                    AppRoute.NEW_COUNTER -> NewCounterScreen(
                        isSubmitting = state.isAddingCounter,
                        storageError = state.addCounterError,
                        onClearError = model::clearAddCounterError,
                        onSubmit = model::addCounter,
                        onCancel = { route = AppRoute.TODAY },
                    )

                    AppRoute.HISTORY -> HistoryScreen(
                        state = state,
                        onSetPeriod = model::setPeriod,
                        onShiftPeriod = model::shiftPeriod,
                        onSetMetric = model::setMetric,
                        onSelectDay = model::selectDay,
                        onOpenDayEntries = { route = AppRoute.DAY_ENTRIES },
                    )

                    AppRoute.DAY_ENTRIES -> DayEntriesScreen(
                        date = state.snapshot.selectedDay,
                        entries = state.snapshot.selectedDayEntries,
                        onBack = { route = AppRoute.HISTORY },
                        onRequestDelete = { pendingDeleteEntry = it },
                    )

                    AppRoute.SETTINGS -> SettingsScreen(
                        notificationStatus = notificationStatus,
                        notificationPreferenceOn = notificationsPref,
                        onToggleNotifications = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                model.setNotificationsEnabled(enabled)
                            }
                        },
                        onOpenAppSettings = onOpenAppNotificationSettings,
                        onOpenChannelSettings = onOpenChannelSettings,
                    )
                }
            }
        }
    }

    pendingRemoveCounter?.let { counter ->
        val committing = uiState?.isArchivingCounterId == counter.id
        RemoveCounterDialog(
            counter = counter,
            isCommitting = committing,
            onDismiss = { pendingRemoveCounter = null },
            onConfirm = { model.archiveCounter(counter.id) },
        )
    }

    pendingDeleteEntry?.let { entry ->
        val committing = uiState?.isDeletingTapId == entry.id
        DeleteEntryDialog(
            entry = entry,
            isCommitting = committing,
            onDismiss = { pendingDeleteEntry = null },
            onConfirm = { model.deleteEntry(entry.id) },
        )
    }
}
