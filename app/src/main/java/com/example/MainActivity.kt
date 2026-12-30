package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.DeskClockOverlay
import com.example.ui.components.MidShiftChangeDialog
import com.example.ui.components.PhaseAlertOverlay
import com.example.ui.components.ShiftGreetingOverlay
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ShiftClockTheme
import com.example.ui.theme.ShiftTheme
import com.example.viewmodel.ShiftClockViewModel

private enum class ShiftTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CLOCK(R.string.nav_clock, Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_tab_clock"),
    CALENDAR(R.string.nav_calendar, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_calendar"),
    SCHEDULE(R.string.nav_schedule, Icons.Rounded.Schedule, Icons.Outlined.Schedule, "nav_tab_schedule"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_tab_settings"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ShiftClockViewModel = viewModel()
            val config by vm.config.collectAsStateWithLifecycle()

            // Keep screen awake while the shift clock is open if user enabled it
            DisposableEffect(config.keepScreenOn) {
                if (config.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            ShiftClockTheme(darkTheme = config.darkTheme) {
                // Full Persian RTL layout direction
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ShiftClockRoot(viewModel = vm)
                }
            }
        }
    }
}

@Composable
private fun ShiftClockRoot(viewModel: ShiftClockViewModel) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val runtime by viewModel.runtimeState.collectAsStateWithLifecycle()
    val activeAlert by viewModel.activeAlert.collectAsStateWithLifecycle()
    val greetingEvent by viewModel.greetingEvent.collectAsStateWithLifecycle()
    val previewingKey by viewModel.previewingKey.collectAsStateWithLifecycle()
    val pendingScheduleChange by viewModel.pendingScheduleChange.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ShiftTab.CLOCK) }
    var showDeskMode by remember { mutableStateOf(false) }

    // Android 13+ notification permission check
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Back button returns from Schedule/Settings back to the hero Clock tab
    BackHandler(enabled = currentTab != ShiftTab.CLOCK) {
        currentTab = ShiftTab.CLOCK
    }

    val palette = ShiftTheme.palette

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        ShiftTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.workBright,
                                    selectedTextColor = palette.workBright,
                                    indicatorColor = palette.workContainer,
                                    unselectedIconColor = palette.textMuted,
                                    unselectedTextColor = palette.textMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        ShiftTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.workBright,
                                    selectedTextColor = palette.workBright,
                                    indicatorColor = palette.workContainer,
                                    unselectedIconColor = palette.textMuted,
                                    unselectedTextColor = palette.textMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        ShiftTab.CLOCK -> DashboardScreen(
                            config = config,
                            runtime = runtime,
                            needsNotificationPermission = !hasNotificationPermission && config.backgroundNotifyEnabled,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onSelectMode = viewModel::selectMode,
                            onApplyCycleShortcut = viewModel::applyCycleToAllModes,
                            onSetFirstRestMinutes = viewModel::setFirstRestMinutes,
                            onToggleSound = viewModel::toggleSound,
                            onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                            onSetDialDisplayMode = viewModel::setDialDisplayMode,
                            onOpenDeskMode = { showDeskMode = true },
                            onOpenSchedule = { currentTab = ShiftTab.SCHEDULE },
                            onOpenSettings = { currentTab = ShiftTab.SETTINGS },
                        )

                        ShiftTab.CALENDAR -> CalendarScreen(
                            config = config,
                            onAssignBiweeklyMode = viewModel::assignBiweeklyMode,
                            onAssignBiweeklyShiftType = viewModel::assignBiweeklyShiftType,
                            onAutoFillRotation = viewModel::autoFillBiweeklyRotation,
                            onToggleAutoCalendar = viewModel::toggleAutoCalendarSchedule,
                            onRecordTodayShift = viewModel::recordTodayShift,
                            onUpdateHistoryRecord = viewModel::updateHistoryRecord,
                            onDeleteHistoryRecord = viewModel::deleteHistoryRecord,
                            onSetDayNote = viewModel::setDayNote,
                        )

                        ShiftTab.SCHEDULE -> ScheduleScreen(
                            config = config,
                            runtime = runtime,
                            onUpdateStartTime = viewModel::updateShiftStart,
                            onUpdateEndTime = viewModel::updateShiftEnd,
                            onApplyMorningShift = viewModel::applyMorningShiftPreset,
                            onApplyNightShift = viewModel::applyNightShiftPreset,
                            onSaveAsMorningPreset = viewModel::saveCurrentAsMorningPreset,
                            onSaveAsNightPreset = viewModel::saveCurrentAsNightPreset,
                            onResetShiftPresets = viewModel::resetShiftPresetsToDefault,
                            onSelectMode = viewModel::selectMode,
                        )

                        ShiftTab.SETTINGS -> SettingsScreen(
                            config = config,
                            previewingKey = previewingKey,
                            onUpdateMode = viewModel::updateRestMode,
                            onSelectActiveMode = viewModel::selectMode,
                            onSetManualScheduleMode = viewModel::setManualScheduleMode,
                            onSetFirstRestMinutes = viewModel::setFirstRestMinutes,
                            onApplySmartCycle = viewModel::applyCycleToAllModes,
                            onUpdateManualOpening = viewModel::updateManualOpeningSegment,
                            onResetModeToSmart = viewModel::resetModeToSmart,
                            onWorkMelodyChange = viewModel::setWorkMelody,
                            onRestMelodyChange = viewModel::setRestMelody,
                            onEndMelodyChange = viewModel::setEndMelody,
                            onPreAlertMelodyChange = viewModel::setPreAlertMelody,
                            onApplySoundProfile = viewModel::applySoundProfile,
                            onExportBackupJson = viewModel::exportBackupJson,
                            onRestoreBackupJson = viewModel::restoreBackupJson,
                            onSetCustomSound = viewModel::setCustomSound,
                            onPreviewMelody = viewModel::previewMelody,
                            onVolumeChange = viewModel::setVolume,
                            onRepeatChange = viewModel::setRepeatCount,
                            onToggleSound = viewModel::toggleSound,
                            onToggleVibration = viewModel::toggleVibration,
                            onToggleBackgroundNotify = viewModel::toggleBackgroundNotify,
                            onToggleOngoingNotification = viewModel::toggleOngoingNotification,
                            onToggleRepeatUntilDismissed = viewModel::toggleRepeatUntilDismissed,
                            onPreAlertMinutesChange = viewModel::setPreAlertMinutes,
                            onTestFullAlarm = viewModel::triggerTestAlarm,
                            onPreviewGreeting = viewModel::previewGreeting,
                            onToggleDarkTheme = viewModel::toggleDarkTheme,
                            onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                            onResetDefaults = viewModel::resetDefaults,
                            onSaveCustomPreset = viewModel::saveCustomPreset,
                            onApplyCustomPreset = viewModel::applyCustomPreset,
                            onRenameCustomPreset = viewModel::renameCustomPreset,
                            onDeleteCustomPreset = viewModel::deleteCustomPreset,
                            onClearMidShiftOverride = viewModel::clearMidShiftOverride,
                            onUpdateDownloadLink = viewModel::setDownloadLink,
                        )
                    }
                }
            }
        }

        // Full-Screen High-Contrast Desk Clock Mode
        DeskClockOverlay(
            visible = showDeskMode,
            config = config,
            runtime = runtime,
            onToggleSound = viewModel::toggleSound,
            onToggleAnalog = viewModel::toggleDeskClockAnalog,
            onToggleDimMode = viewModel::toggleDeskClockDimMode,
            onToggleLandscape = viewModel::toggleDeskClockLandscapeLock,
            onDismiss = { showDeskMode = false }
        )

        // Animated Bell Alert Overlay when Work/Rest/Shift End triggers
        PhaseAlertOverlay(
            alert = activeAlert,
            onDismiss = viewModel::dismissAlert,
            onSnooze = { viewModel.snoozeAlert(5) }
        )

        // Graceful fading greeting at Shift Start ("درود بر شما") and Shift End ("خداقوت")
        ShiftGreetingOverlay(
            event = greetingEvent,
            onFinished = viewModel::dismissGreeting
        )

        // Confirmation dialog when editing work/rest hours during an active shift
        MidShiftChangeDialog(
            pending = pendingScheduleChange,
            onApplyFromNow = { viewModel.confirmPendingScheduleChange(fromNowOnOnly = true) },
            onApplyWholeShift = { viewModel.confirmPendingScheduleChange(fromNowOnOnly = false) },
            onCancel = viewModel::dismissPendingScheduleChange
        )
    }
}
