package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.model.DialDisplayMode
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.ui.components.ShiftClockDial
import com.example.ui.components.ShiftTimelineRibbon
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

@Composable
fun DashboardScreen(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSelectMode: (Int) -> Unit,
    onApplyCycleShortcut: (workMinutes: Int, restMinutes: Int) -> Unit,
    onSetFirstRestMinutes: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onSetDialDisplayMode: (DialDisplayMode) -> Unit,
    onOpenDeskMode: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val clockFrameColor by animateColorAsState(
            targetValue = when (runtime.phase) {
                ShiftPhaseType.WORK -> palette.workBright
                ShiftPhaseType.REST -> palette.restBright
                ShiftPhaseType.BEFORE_SHIFT -> palette.preShift
                ShiftPhaseType.AFTER_SHIFT -> palette.workBright
            },
            animationSpec = tween(420),
            label = "clockFrameColor"
        )

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1.05f)
                        .border(
                            width = 2.dp,
                            color = clockFrameColor.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(30.dp)
                        )
                        .testTag("main_clock_frame"),
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DialModeToggleRow(
                            current = config.dialDisplayMode,
                            onSelect = onSetDialDisplayMode
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(clockFrameColor.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
                                .border(
                                    width = 3.dp,
                                    color = clockFrameColor,
                                    shape = CircleShape
                                )
                                .padding(7.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.dp,
                                    color = clockFrameColor.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                                .padding(4.dp)
                                .testTag("main_clock_circle_frame"),
                            contentAlignment = Alignment.Center
                        ) {
                            ShiftClockDial(config = config, runtime = runtime)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ColorLegendRow()
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DashboardHeader(
                        config = config,
                        runtime = runtime,
                        onOpenDeskMode = onOpenDeskMode,
                        onToggleSound = onToggleSound,
                        onToggleKeepScreenOn = onToggleKeepScreenOn
                    )
                    if (needsNotificationPermission) {
                        NotificationPermissionBanner(onGrant = onRequestNotificationPermission)
                    }
                    RestModeSelectorSection(
                        config = config,
                        onSelectMode = onSelectMode,
                        onApplyCycleShortcut = onApplyCycleShortcut,
                        onSetFirstRestMinutes = onSetFirstRestMinutes,
                        onEditClick = onOpenSettings
                    )
                    LiveMetricsSection(
                        config = config,
                        runtime = runtime,
                        onOpenSchedule = onOpenSchedule
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DashboardHeader(
                    config = config,
                    runtime = runtime,
                    onOpenDeskMode = onOpenDeskMode,
                    onToggleSound = onToggleSound,
                    onToggleKeepScreenOn = onToggleKeepScreenOn
                )

                if (needsNotificationPermission) {
                    NotificationPermissionBanner(onGrant = onRequestNotificationPermission)
                }

                // 3-Mode Rest Schedule Switcher right on top for instant one-tap switching
                RestModeSelectorSection(
                    config = config,
                    onSelectMode = onSelectMode,
                    onApplyCycleShortcut = onApplyCycleShortcut,
                    onSetFirstRestMinutes = onSetFirstRestMinutes,
                    onEditClick = onOpenSettings
                )

                // Hero Color-Coded Dial with crisp outer frame and inner bezel
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 2.dp,
                            color = clockFrameColor.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(30.dp)
                        )
                        .testTag("main_clock_frame"),
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DialModeToggleRow(
                            current = config.dialDisplayMode,
                            onSelect = onSetDialDisplayMode
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(clockFrameColor.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
                                .border(
                                    width = 3.dp,
                                    color = clockFrameColor,
                                    shape = CircleShape
                                )
                                .padding(7.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.dp,
                                    color = clockFrameColor.copy(alpha = 0.45f),
                                    shape = CircleShape
                                )
                                .padding(4.dp)
                                .testTag("main_clock_circle_frame"),
                            contentAlignment = Alignment.Center
                        ) {
                            ShiftClockDial(config = config, runtime = runtime)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ColorLegendRow()
                    }
                }

                // Live Remaining Metrics & Shift Progress
                LiveMetricsSection(
                    config = config,
                    runtime = runtime,
                    onOpenSchedule = onOpenSchedule
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    onOpenDeskMode: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
) {
    val palette = ShiftTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "${ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)} → ${ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute)}",
                        style = digitTextStyle(13, FontWeight.SemiBold),
                        color = palette.workBright
                    )
                }
                if (config.isOvernight) {
                    Text(
                        text = "• ${stringResource(R.string.overnight_badge)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.restBright
                    )
                }
            }
            val todayEpoch = remember(runtime.currentHour, runtime.currentMinute) {
                PersianCalendarUtil.todayEpochDay()
            }
            Text(
                text = PersianCalendarUtil.formatReadableDate(todayEpoch),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = onOpenDeskMode,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = palette.workBright
                ),
                modifier = Modifier.testTag("open_desk_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = stringResource(R.string.desk_mode_open),
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onToggleKeepScreenOn,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (config.keepScreenOn) palette.restContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (config.keepScreenOn) palette.restBright else palette.textMuted
                ),
                modifier = Modifier.testTag("toggle_keep_screen_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrightnessHigh,
                    contentDescription = stringResource(R.string.cd_keep_screen_toggle),
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onToggleSound,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (config.soundEnabled) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (config.soundEnabled) palette.workBright else palette.textMuted
                ),
                modifier = Modifier.testTag("toggle_sound_button")
            ) {
                Icon(
                    imageVector = if (config.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.cd_sound_toggle),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionBanner(onGrant: () -> Unit) {
    val palette = ShiftTheme.palette
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onGrant)
            .testTag("notification_permission_banner"),
        shape = RoundedCornerShape(16.dp),
        color = palette.preShiftContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = palette.preShift,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.notif_permission_prompt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.notif_permission_btn),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.preShift
            )
        }
    }
}

@Composable
private fun RestModeSelectorSection(
    config: ShiftConfig,
    onSelectMode: (Int) -> Unit,
    onApplyCycleShortcut: (workMinutes: Int, restMinutes: Int) -> Unit,
    onSetFirstRestMinutes: (Int) -> Unit,
    onEditClick: () -> Unit,
) {
    val modes = config.modes
    val activeModeId = config.activeModeId
    val palette = ShiftTheme.palette
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.rest_mode_title),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textMuted
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onEditClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("edit_modes_shortcut"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = palette.workBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.edit_mode_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.workBright
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            modes.forEach { mode ->
                val selected = mode.id == activeModeId
                val bg by animateColorAsState(
                    if (selected) palette.workContainer else MaterialTheme.colorScheme.surface,
                    tween(220),
                    label = "modeBg"
                )
                val borderColor by animateColorAsState(
                    if (selected) palette.work else MaterialTheme.colorScheme.outlineVariant,
                    tween(220),
                    label = "modeBorder"
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
                        .clickable { onSelectMode(mode.id) }
                        .testTag("mode_pill_${mode.id}"),
                    shape = RoundedCornerShape(18.dp),
                    color = bg,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = mode.name,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                if (palette.isDark) Color.White else palette.onWorkContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${mode.workMinutes}m",
                                    style = digitTextStyle(
                                        if (selected) 13 else 12,
                                        if (selected) FontWeight.ExtraBold else FontWeight.Bold
                                    ),
                                    color = if (selected && palette.isDark) Color(0xFF5EEAD4) else palette.workBright
                                )
                                Text(
                                    text = "/",
                                    style = digitTextStyle(11, FontWeight.SemiBold),
                                    color = if (selected && palette.isDark) Color.White.copy(alpha = 0.8f) else palette.textMuted
                                )
                                Text(
                                    text = "${mode.restMinutes}m",
                                    style = digitTextStyle(
                                        if (selected) 13 else 12,
                                        if (selected) FontWeight.ExtraBold else FontWeight.Bold
                                    ),
                                    color = if (selected && palette.isDark) Color(0xFFFDE047) else palette.restBright
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact one-tap shortcuts for 60/30 (یک / نیم) and 60/60 (یک / یک)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CycleShortcutButton(
                workMinutes = 60,
                restMinutes = 30,
                label = stringResource(R.string.preset_note_one_half),
                selected = config.activeMode.workMinutes == 60 && config.activeMode.restMinutes == 30,
                onClick = { onApplyCycleShortcut(60, 30) },
                testTag = "shortcut_60_30",
                modifier = Modifier.weight(1f)
            )
            CycleShortcutButton(
                workMinutes = 60,
                restMinutes = 60,
                label = stringResource(R.string.preset_note_one_one),
                selected = config.activeMode.workMinutes == 60 && config.activeMode.restMinutes == 60,
                onClick = { onApplyCycleShortcut(60, 60) },
                testTag = "shortcut_60_60",
                modifier = Modifier.weight(1f)
            )
        }

        // Quick 30m / 60m First Rest toggle when First Rest mode (id 0) is active
        if (config.activeModeId == 0) {
            val opening = remember(
                config.activeMode.workMinutes,
                config.activeMode.restMinutes,
                config.activeMode.startOffsetMinutes
            ) {
                ShiftScheduleEngine.getOpeningSegment(config.activeMode)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.first_rest_duration_label),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textMuted
                )
                FirstRestQuickPill(
                    label = stringResource(R.string.first_rest_30_btn),
                    selected = opening.phase == ShiftPhaseType.REST && opening.durationMinutes == 30,
                    onClick = { onSetFirstRestMinutes(30) },
                    testTag = "home_first_rest_30",
                    modifier = Modifier.weight(1f)
                )
                FirstRestQuickPill(
                    label = stringResource(R.string.first_rest_60_btn),
                    selected = opening.phase == ShiftPhaseType.REST && opening.durationMinutes == 60,
                    onClick = { onSetFirstRestMinutes(60) },
                    testTag = "home_first_rest_60",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FirstRestQuickPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val bg by animateColorAsState(
        if (selected) palette.workContainer else MaterialTheme.colorScheme.surface,
        tween(180),
        label = "firstRestBg"
    )
    val border by animateColorAsState(
        if (selected) palette.workBright else MaterialTheme.colorScheme.outlineVariant,
        tween(180),
        label = "firstRestBorder"
    )
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) palette.workBright else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CycleShortcutButton(
    workMinutes: Int,
    restMinutes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val bg by animateColorAsState(
        if (selected) palette.restContainer else MaterialTheme.colorScheme.surface,
        tween(200),
        label = "shortcutBg"
    )
    val border by animateColorAsState(
        if (selected) palette.restBright else MaterialTheme.colorScheme.outlineVariant,
        tween(200),
        label = "shortcutBorder"
    )
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = "$workMinutes/$restMinutes",
                    style = digitTextStyle(12, FontWeight.Bold),
                    color = if (selected) palette.restBright else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) palette.onRestContainer else palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DialModeToggleRow(
    current: DialDisplayMode,
    onSelect: (DialDisplayMode) -> Unit,
) {
    val palette = ShiftTheme.palette
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DialTogglePill(
            label = stringResource(R.string.dial_analog_12h),
            selected = current == DialDisplayMode.ANALOG_12H,
            onClick = { onSelect(DialDisplayMode.ANALOG_12H) },
            activeBg = palette.surfaceElevated,
            tag = "dial_mode_analog"
        )
        DialTogglePill(
            label = stringResource(R.string.dial_full_shift),
            selected = current == DialDisplayMode.FULL_SHIFT,
            onClick = { onSelect(DialDisplayMode.FULL_SHIFT) },
            activeBg = palette.surfaceElevated,
            tag = "dial_mode_full"
        )
    }
}

@Composable
private fun DialTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    activeBg: Color,
    tag: String,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) activeBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ColorLegendRow() {
    val palette = ShiftTheme.palette
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot(color = palette.work, label = stringResource(R.string.phase_work))
        LegendDot(color = palette.rest, label = stringResource(R.string.phase_rest))
        LegendDot(color = palette.dialTrack, label = stringResource(R.string.phase_after_shift))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiveMetricsSection(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    onOpenSchedule: () -> Unit,
) {
    val palette = ShiftTheme.palette
    val phaseAccent = when (runtime.phase) {
        ShiftPhaseType.WORK -> palette.workBright
        ShiftPhaseType.REST -> palette.restBright
        else -> palette.preShift
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = if (runtime.phase == ShiftPhaseType.BEFORE_SHIFT) {
                    stringResource(R.string.next_shift_start)
                } else {
                    stringResource(R.string.remaining_shift_total)
                },
                value = if (runtime.phase == ShiftPhaseType.BEFORE_SHIFT) {
                    ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)
                } else {
                    ShiftScheduleEngine.formatCountdown(runtime.remainingShiftSeconds)
                },
                accent = palette.workBright,
                modifier = Modifier.weight(1f)
            )

            MetricTile(
                label = stringResource(R.string.current_block_label),
                value = runtime.currentBlock?.let {
                    "${ShiftScheduleEngine.formatClockHHMM(it.startClockMinutes)}–${ShiftScheduleEngine.formatClockHHMM(it.endClockMinutes)}"
                } ?: ShiftScheduleEngine.formatDurationShort(config.shiftDurationMinutes),
                accent = phaseAccent,
                modifier = Modifier.weight(1f)
            )
        }

        // Shift Progress Card — tappable to jump straight to Schedule Timeline
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenSchedule)
                .testTag("shift_progress_card"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = palette.workBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.timeline_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (config.soundEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (config.soundEnabled) palette.restBright else palette.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${(runtime.shiftProgress * 100).toInt()}%",
                                style = digitTextStyle(14, FontWeight.Bold),
                                color = palette.workBright
                            )
                        }
                    }
                }

                // Lightweight Canvas color bar mirroring the whole shift
                ShiftTimelineRibbon(
                    timeline = runtime.timeline,
                    currentBlockIndex = runtime.currentBlock?.index,
                    totalShiftMinutes = config.shiftDurationMinutes,
                    height = 10.dp,
                    splitOffsetMinutes = runtime.activeSplitOffsetMinutes
                )

                LinearProgressIndicator(
                    progress = { runtime.shiftProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = phaseAccent,
                    trackColor = palette.dialTrack,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryPair(
                        label = stringResource(R.string.total_work_summary),
                        value = ShiftScheduleEngine.formatDurationShort(runtime.totalWorkMinutes),
                        color = palette.workBright
                    )
                    SummaryPair(
                        label = stringResource(R.string.total_rest_summary),
                        value = ShiftScheduleEngine.formatDurationShort(runtime.totalRestMinutes),
                        color = palette.restBright
                    )
                }

                // Subtle start-sequence preview tucked cleanly inside the progress card
                val patternText = ShiftScheduleEngine.describeStartPattern(config, config.activeMode)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.rotation_pattern_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Text(
                        text = patternText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.workBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = digitTextStyle(19, FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun SummaryPair(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = value,
                style = digitTextStyle(13, FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
