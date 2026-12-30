package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Full-screen, 100% solid (non-glassy) desk clock with switchable Analog/Digital face,
 * next-transition marker on the analog bezel, night dim mode, and landscape toggle.
 * Keeps the status card and bottom shift timeline card completely solid and clear.
 */
@Composable
fun DeskClockOverlay(
    visible: Boolean,
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    onToggleSound: () -> Unit,
    onToggleAnalog: () -> Unit = {},
    onToggleDimMode: () -> Unit = {},
    onToggleLandscape: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Apply low window brightness when Night Dim Mode is active in Desk Mode
    DisposableEffect(visible, config.deskClockDimMode, activity) {
        val window = activity?.window
        if (window != null) {
            val params = window.attributes
            params.screenBrightness = if (visible && config.deskClockDimMode) {
                0.06f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = params
        }
        onDispose {
            val w = activity?.window
            if (w != null) {
                val p = w.attributes
                p.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = p
            }
        }
    }

    // Apply landscape orientation lock when toggled inside Desk Mode
    DisposableEffect(visible, config.deskClockLandscapeLock, activity) {
        if (activity != null) {
            activity.requestedOrientation = if (visible && config.deskClockLandscapeLock) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler(enabled = visible, onBack = onDismiss)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val palette = ShiftTheme.palette
        val colorScheme = MaterialTheme.colorScheme
        val isDim = config.deskClockDimMode

        val bgColor = if (isDim) Color(0xFF000000) else colorScheme.background
        val cardSurfaceColor = if (isDim) Color(0xFF0A0F14) else colorScheme.surface
        val cardVariantColor = if (isDim) Color(0xFF121A22) else colorScheme.surfaceVariant
        val cardOutlineColor = if (isDim) Color(0xFF24313E) else colorScheme.outline
        val textPrimaryColor = if (isDim) Color(0xFFD5DCE4) else colorScheme.onSurface

        val phaseColor = when (runtime.phase) {
            ShiftPhaseType.WORK -> if (isDim) Color(0xFF0F766E) else palette.work
            ShiftPhaseType.REST -> if (isDim) Color(0xFFB45309) else palette.rest
            ShiftPhaseType.BEFORE_SHIFT -> if (isDim) Color(0xFF0369A1) else palette.preShift
            ShiftPhaseType.AFTER_SHIFT -> if (isDim) Color(0xFFBE123C) else palette.shiftEnd
        }
        val nextMarkerColor = when (runtime.phase) {
            ShiftPhaseType.WORK -> palette.rest
            ShiftPhaseType.REST -> palette.work
            ShiftPhaseType.BEFORE_SHIFT -> palette.work
            ShiftPhaseType.AFTER_SHIFT -> palette.preShift
        }
        val onPhaseSolid = remember(phaseColor) {
            if (phaseColor.luminance() >= 0.20f) Color(0xFF061318) else Color.White
        }
        val phaseLabel = when (runtime.phase) {
            ShiftPhaseType.WORK -> stringResource(R.string.phase_work)
            ShiftPhaseType.REST -> stringResource(R.string.phase_rest)
            ShiftPhaseType.BEFORE_SHIFT -> stringResource(R.string.phase_before_shift)
            ShiftPhaseType.AFTER_SHIFT -> stringResource(R.string.phase_after_shift)
        }
        val remainingLabel = when (runtime.phase) {
            ShiftPhaseType.WORK -> stringResource(R.string.remaining_to_rest)
            ShiftPhaseType.REST -> stringResource(R.string.remaining_to_work)
            ShiftPhaseType.BEFORE_SHIFT -> stringResource(R.string.remaining_to_shift_start)
            ShiftPhaseType.AFTER_SHIFT -> stringResource(R.string.phase_after_shift)
        }
        val phaseIcon = when (runtime.phase) {
            ShiftPhaseType.WORK -> Icons.Rounded.Workspaces
            ShiftPhaseType.REST -> Icons.Rounded.Coffee
            ShiftPhaseType.BEFORE_SHIFT, ShiftPhaseType.AFTER_SHIFT -> Icons.Rounded.Schedule
        }

        val clockText = ShiftScheduleEngine.formatClockHHMMSS(
            runtime.currentHour,
            runtime.currentMinute,
            runtime.currentSecond
        )
        val hoursMinutesText = remember(runtime.currentHour, runtime.currentMinute) {
            String.format(Locale.US, "%02d:%02d", runtime.currentHour, runtime.currentMinute)
        }
        val secondsText = remember(runtime.currentSecond) {
            String.format(Locale.US, ":%02d", runtime.currentSecond)
        }
        val countdownText = ShiftScheduleEngine.formatCountdown(runtime.remainingPhaseSeconds)
        val blockRangeText = runtime.currentBlock?.let { block ->
            "${ShiftScheduleEngine.formatClockHHMM(block.startClockMinutes)} → ${
                ShiftScheduleEngine.formatClockHHMM(block.endClockMinutes)
            }"
        }
        val shiftRangeText =
            "${ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)} → ${
                ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute)
            }"
        val blockPositionText = runtime.currentBlock?.let { block ->
            if (runtime.timeline.isNotEmpty()) {
                stringResource(R.string.desk_block_of_total, block.index + 1, runtime.timeline.size)
            } else {
                null
            }
        }
        val blockProgress = if (runtime.phase == ShiftPhaseType.BEFORE_SHIFT) {
            0f
        } else {
            runtime.currentBlockProgress.coerceIn(0f, 1f)
        }

        // Completely opaque solid background — no blur, no translucency, no glass gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("desk_clock_overlay")
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Solid top bar (+ quick controls bar in portrait for generous touch targets)
                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DeskModeBadge(
                                modeName = config.activeMode.name,
                                phaseColor = phaseColor,
                                containerColor = cardVariantColor,
                                outlineColor = cardOutlineColor,
                                textColor = textPrimaryColor,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeskSolidIconButton(
                                    icon = if (config.deskClockAnalog) Icons.Rounded.Timer else Icons.Rounded.Schedule,
                                    contentDescription = stringResource(
                                        if (config.deskClockAnalog) R.string.desk_mode_switch_digital
                                        else R.string.desk_mode_switch_analog
                                    ),
                                    tint = phaseColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = cardOutlineColor,
                                    onClick = onToggleAnalog,
                                    testTag = "desk_mode_toggle_style_button"
                                )
                                DeskSolidIconButton(
                                    icon = if (isDim) Icons.Rounded.DarkMode else Icons.Rounded.BrightnessLow,
                                    contentDescription = stringResource(R.string.desk_mode_dim_toggle),
                                    tint = if (isDim) palette.restBright else textPrimaryColor,
                                    containerColor = if (isDim) Color(0xFF2B1C06) else cardVariantColor,
                                    outlineColor = if (isDim) palette.rest else cardOutlineColor,
                                    onClick = onToggleDimMode,
                                    testTag = "desk_mode_dim_button"
                                )
                                DeskSolidIconButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = stringResource(R.string.desk_mode_rotate_toggle),
                                    tint = if (config.deskClockLandscapeLock) phaseColor else textPrimaryColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = if (config.deskClockLandscapeLock) phaseColor else cardOutlineColor,
                                    onClick = onToggleLandscape,
                                    testTag = "desk_mode_rotate_button"
                                )
                                DeskSolidIconButton(
                                    icon = if (config.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = stringResource(R.string.cd_sound_toggle),
                                    tint = if (config.soundEnabled) phaseColor else palette.textMuted,
                                    containerColor = cardVariantColor,
                                    outlineColor = cardOutlineColor,
                                    onClick = onToggleSound,
                                    testTag = "desk_mode_sound_button"
                                )
                                DeskSolidIconButton(
                                    icon = Icons.Rounded.CloseFullscreen,
                                    contentDescription = stringResource(R.string.desk_mode_exit),
                                    tint = textPrimaryColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = cardOutlineColor,
                                    onClick = onDismiss,
                                    testTag = "desk_mode_exit_button"
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DeskModeBadge(
                                    modeName = config.activeMode.name,
                                    phaseColor = phaseColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = cardOutlineColor,
                                    textColor = textPrimaryColor,
                                    modifier = Modifier.weight(1f, fill = false)
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DeskSolidIconButton(
                                        icon = if (config.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                        contentDescription = stringResource(R.string.cd_sound_toggle),
                                        tint = if (config.soundEnabled) phaseColor else palette.textMuted,
                                        containerColor = cardVariantColor,
                                        outlineColor = cardOutlineColor,
                                        onClick = onToggleSound,
                                        testTag = "desk_mode_sound_button"
                                    )
                                    DeskSolidIconButton(
                                        icon = Icons.Rounded.CloseFullscreen,
                                        contentDescription = stringResource(R.string.desk_mode_exit),
                                        tint = textPrimaryColor,
                                        containerColor = cardVariantColor,
                                        outlineColor = cardOutlineColor,
                                        onClick = onDismiss,
                                        testTag = "desk_mode_exit_button"
                                    )
                                }
                            }

                            // Compact portrait quick-toggle strip (Analog/Digital, Night Dim, Rotate)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DeskQuickPill(
                                    icon = if (config.deskClockAnalog) Icons.Rounded.Timer else Icons.Rounded.Schedule,
                                    label = if (config.deskClockAnalog) "دیجیتال" else "آنالوگ",
                                    active = false,
                                    accent = phaseColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = cardOutlineColor,
                                    textColor = textPrimaryColor,
                                    onClick = onToggleAnalog,
                                    testTag = "desk_mode_toggle_style_button",
                                    modifier = Modifier.weight(1f)
                                )
                                DeskQuickPill(
                                    icon = if (isDim) Icons.Rounded.DarkMode else Icons.Rounded.BrightnessLow,
                                    label = "کم‌نور",
                                    active = isDim,
                                    accent = palette.rest,
                                    containerColor = if (isDim) Color(0xFF2B1C06) else cardVariantColor,
                                    outlineColor = if (isDim) palette.rest else cardOutlineColor,
                                    textColor = if (isDim) palette.restBright else textPrimaryColor,
                                    onClick = onToggleDimMode,
                                    testTag = "desk_mode_dim_button",
                                    modifier = Modifier.weight(1f)
                                )
                                DeskQuickPill(
                                    icon = Icons.Rounded.ScreenRotation,
                                    label = "افقی",
                                    active = config.deskClockLandscapeLock,
                                    accent = phaseColor,
                                    containerColor = cardVariantColor,
                                    outlineColor = if (config.deskClockLandscapeLock) phaseColor else cardOutlineColor,
                                    textColor = if (config.deskClockLandscapeLock) phaseColor else textPrimaryColor,
                                    onClick = onToggleLandscape,
                                    testTag = "desk_mode_rotate_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Main responsive content: solid analog/digital clock + unchanged solid Work/Rest status card
                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LargeSolidClockCard(
                                config = config,
                                runtime = runtime,
                                clockText = clockText,
                                hoursMinutesText = hoursMinutesText,
                                secondsText = secondsText,
                                phaseColor = phaseColor,
                                nextMarkerColor = nextMarkerColor,
                                cardSurfaceColor = cardSurfaceColor,
                                cardVariantColor = cardVariantColor,
                                cardOutlineColor = cardOutlineColor,
                                textPrimaryColor = textPrimaryColor,
                                blockRangeText = blockRangeText,
                                fillMaxHeight = true,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .fillMaxHeight()
                            )

                            SolidPhaseStatusCard(
                                phaseLabel = phaseLabel,
                                phaseIcon = phaseIcon,
                                modeName = config.activeMode.name,
                                remainingLabel = remainingLabel,
                                countdownText = countdownText,
                                blockProgress = blockProgress,
                                blockPositionText = blockPositionText,
                                phaseColor = phaseColor,
                                onPhaseSolid = onPhaseSolid,
                                fillMaxHeight = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            // Reserve comfortable height for the second status card so it never clips
                            val maxAnalogCardHeight = if (config.deskClockAnalog) {
                                (maxHeight - 210.dp).coerceIn(220.dp, 380.dp)
                            } else {
                                (maxHeight - 210.dp).coerceIn(170.dp, 280.dp)
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                            ) {
                                LargeSolidClockCard(
                                    config = config,
                                    runtime = runtime,
                                    clockText = clockText,
                                    hoursMinutesText = hoursMinutesText,
                                    secondsText = secondsText,
                                    phaseColor = phaseColor,
                                    nextMarkerColor = nextMarkerColor,
                                    cardSurfaceColor = cardSurfaceColor,
                                    cardVariantColor = cardVariantColor,
                                    cardOutlineColor = cardOutlineColor,
                                    textPrimaryColor = textPrimaryColor,
                                    blockRangeText = blockRangeText,
                                    fillMaxHeight = false,
                                    maxPortraitAnalogHeight = maxAnalogCardHeight,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                SolidPhaseStatusCard(
                                    phaseLabel = phaseLabel,
                                    phaseIcon = phaseIcon,
                                    modeName = config.activeMode.name,
                                    remainingLabel = remainingLabel,
                                    countdownText = countdownText,
                                    blockProgress = blockProgress,
                                    blockPositionText = blockPositionText,
                                    phaseColor = phaseColor,
                                    onPhaseSolid = onPhaseSolid,
                                    fillMaxHeight = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bottom shift timeline & next transition summary (preserved unchanged)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardSurfaceColor,
                        border = BorderStroke(1.5.dp, cardOutlineColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShiftTimelineRibbon(
                                timeline = runtime.timeline,
                                currentBlockIndex = runtime.currentBlock?.index,
                                totalShiftMinutes = config.shiftDurationMinutes,
                                height = 14.dp,
                                splitOffsetMinutes = runtime.activeSplitOffsetMinutes,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(phaseColor)
                                    )
                                    Text(
                                        text = stringResource(R.string.next_transition_label),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textMuted
                                    )
                                    runtime.nextTransitionClockMinutes?.let { nextMin ->
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = ShiftScheduleEngine.formatClockHHMM(nextMin),
                                                style = digitTextStyle(20, FontWeight.Bold),
                                                color = textPrimaryColor
                                            )
                                        }
                                    }
                                }

                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = shiftRangeText,
                                        style = digitTextStyle(15, FontWeight.SemiBold),
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeskModeBadge(
    modeName: String,
    phaseColor: Color,
    containerColor: Color,
    outlineColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, outlineColor),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(phaseColor)
            )
            Text(
                text = "${stringResource(R.string.desk_mode_badge)} • $modeName",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeskSolidIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color,
    outlineColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.5.dp, outlineColor)
    ) {
        IconButton(
            onClick = onClick,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = tint
            ),
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DeskQuickPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    containerColor: Color,
    outlineColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, outlineColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else textColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LargeSolidClockCard(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    clockText: String,
    hoursMinutesText: String,
    secondsText: String,
    phaseColor: Color,
    nextMarkerColor: Color,
    cardSurfaceColor: Color,
    cardVariantColor: Color,
    cardOutlineColor: Color,
    textPrimaryColor: Color,
    blockRangeText: String?,
    fillMaxHeight: Boolean,
    maxPortraitAnalogHeight: androidx.compose.ui.unit.Dp = 340.dp,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardSurfaceColor,
        border = BorderStroke(2.5.dp, phaseColor),
        modifier = modifier.testTag("desk_clock_time")
    ) {
        BoxWithConstraints(
            modifier = (if (fillMaxHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerWidth = maxWidth
            val containerHeight = maxHeight
            val analogSizeDp = if (fillMaxHeight) {
                minOf(containerWidth - 8.dp, containerHeight - 76.dp).coerceIn(148.dp, 320.dp)
            } else {
                minOf(containerWidth - 12.dp, maxPortraitAnalogHeight - 76.dp, 268.dp).coerceIn(156.dp, 268.dp)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
            ) {
                if (config.deskClockAnalog) {
                    AnalogDeskClock(
                        config = config,
                        runtime = runtime,
                        phaseColor = phaseColor,
                        nextMarkerColor = nextMarkerColor,
                        faceColor = cardVariantColor,
                        outlineColor = cardOutlineColor,
                        numeralPrimaryColor = textPrimaryColor,
                        pivotInnerColor = cardSurfaceColor,
                        modifier = Modifier.size(analogSizeDp)
                    )
                } else {
                    val baseWidth = containerWidth.value.coerceAtLeast(220f)
                    val hmSp = if (fillMaxHeight) {
                        val baseHeight = containerHeight.value.coerceAtLeast(160f)
                        minOf(baseWidth * 0.255f, baseHeight * 0.40f).toInt().coerceIn(52, 124)
                    } else {
                        (baseWidth * 0.255f).toInt().coerceIn(56, 118)
                    }
                    val secSp = (hmSp * 0.44f).toInt().coerceIn(26, 54)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .padding(vertical = 18.dp)
                            .testTag("desk_digital_clock")
                    ) {
                        Text(
                            text = stringResource(R.string.current_time_label),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = hoursMinutesText,
                                    style = digitTextStyle(hmSp, FontWeight.Bold, letterSpacingSp = -2.0f),
                                    color = textPrimaryColor,
                                    maxLines = 1
                                )
                                Text(
                                    text = secondsText,
                                    style = digitTextStyle(secSp, FontWeight.Bold, letterSpacingSp = -0.5f),
                                    color = phaseColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = (hmSp * 0.14f).dp.coerceIn(6.dp, 16.dp))
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (config.deskClockAnalog) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardVariantColor,
                            border = BorderStroke(1.dp, cardOutlineColor)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = clockText,
                                    style = digitTextStyle(14, FontWeight.Bold, letterSpacingSp = 0.4f),
                                    color = textPrimaryColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (blockRangeText != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardVariantColor,
                            border = BorderStroke(1.dp, cardOutlineColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.desk_current_phase_range),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = blockRangeText,
                                        style = digitTextStyle(13, FontWeight.Bold),
                                        color = textPrimaryColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalogDeskClock(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    phaseColor: Color,
    nextMarkerColor: Color,
    faceColor: Color,
    outlineColor: Color,
    numeralPrimaryColor: Color,
    pivotInnerColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("desk_analog_clock"),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = minOf(maxWidth, maxHeight)
        val dialVal = dialSize.value.coerceAtLeast(140f)
        val cardinalSp = ((dialVal * 0.072f).coerceIn(14f, 22f) / fontScale).toInt().coerceAtLeast(10)
        val minorSp = ((dialVal * 0.056f).coerceIn(11f, 17f) / fontScale).toInt().coerceAtLeast(9)
        val numBoxSize = (dialSize * 0.12f).coerceIn(22.dp, 36.dp)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minSide = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRingStroke = minSide * 0.056f
            val outerRadius = (minSide / 2f) - outerRingStroke * 0.72f
            val faceRadius = outerRadius - outerRingStroke * 0.72f
            val outerTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
            val outerArcSize = Size(outerRadius * 2f, outerRadius * 2f)

            // Solid outer track for the 12-hour shift bezel
            drawCircle(
                color = palette.dialTrack,
                radius = outerRadius,
                center = center,
                style = Stroke(width = outerRingStroke)
            )

            // Solid Work/Rest blocks painted onto the 12-hour analog ring
            val nowMinuteOfDay = runtime.currentHour * 60 + runtime.currentMinute
            val windowStartMinute = nowMinuteOfDay - 60
            val stepMinutes = if (config.activeMode.workMinutes < 5 || config.activeMode.restMinutes < 5) 1 else 5
            val totalSteps = (12 * 60) / stepMinutes
            for (i in 0 until totalSteps) {
                val absMinute = windowStartMinute + i * stepMinutes
                val normMinute12 = ((absMinute % 720) + 720) % 720
                val startAngle = -90f + (normMinute12 / 720f) * 360f
                val sweepAngle = (stepMinutes / 720f) * 360f + 0.35f
                val segPhase = ShiftScheduleEngine.phaseAtClockMinute(config, runtime.timeline, absMinute)
                val segColor = when (segPhase) {
                    ShiftPhaseType.WORK -> palette.work
                    ShiftPhaseType.REST -> palette.rest
                    ShiftPhaseType.BEFORE_SHIFT, ShiftPhaseType.AFTER_SHIFT -> palette.dialTrack
                }
                val isPast = absMinute < nowMinuteOfDay
                val drawColor = when {
                    segPhase == ShiftPhaseType.BEFORE_SHIFT || segPhase == ShiftPhaseType.AFTER_SHIFT -> palette.dialTrack
                    isPast -> palette.surfaceElevated
                    else -> segColor
                }
                drawArc(
                    color = drawColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerArcSize,
                    style = Stroke(width = outerRingStroke, cap = StrokeCap.Butt)
                )
            }

            // Solid inner clock face
            drawCircle(
                color = faceColor,
                radius = faceRadius,
                center = center
            )
            drawCircle(
                color = outlineColor,
                radius = faceRadius,
                center = center,
                style = Stroke(width = minSide * 0.008f)
            )

            // Crisp 60 minute / 12 hour tick marks
            val tickOuter = faceRadius * 0.95f
            for (i in 0 until 60) {
                val isHour = i % 5 == 0
                val isCardinal = i % 15 == 0
                val tickInner = when {
                    isCardinal -> faceRadius * 0.83f
                    isHour -> faceRadius * 0.87f
                    else -> faceRadius * 0.91f
                }
                val rad = (-90.0 + i * 6.0) * PI / 180.0
                drawLine(
                    color = when {
                        isCardinal -> phaseColor
                        isHour -> numeralPrimaryColor
                        else -> palette.textMuted
                    },
                    start = Offset(
                        center.x + (tickInner * cos(rad)).toFloat(),
                        center.y + (tickInner * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (tickOuter * cos(rad)).toFloat(),
                        center.y + (tickOuter * sin(rad)).toFloat()
                    ),
                    strokeWidth = when {
                        isCardinal -> minSide * 0.015f
                        isHour -> minSide * 0.010f
                        else -> minSide * 0.005f
                    },
                    cap = StrokeCap.Round
                )
            }

            // Exact Next-Transition Marker on the outer bezel ring
            runtime.nextTransitionClockMinutes?.let { nextMin ->
                val normNext12 = ((nextMin % 720) + 720) % 720
                val markerRad = (-90.0 + (normNext12 / 720.0) * 360.0) * PI / 180.0
                val markerCenter = Offset(
                    center.x + (outerRadius * cos(markerRad)).toFloat(),
                    center.y + (outerRadius * sin(markerRad)).toFloat()
                )
                drawCircle(
                    color = pivotInnerColor,
                    radius = outerRingStroke * 0.72f,
                    center = markerCenter
                )
                drawCircle(
                    color = nextMarkerColor,
                    radius = outerRingStroke * 0.48f,
                    center = markerCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = outerRingStroke * 0.18f,
                    center = markerCenter
                )
            }

            // Mid-shift split divider marker on the analog desk bezel
            runtime.activeSplitOffsetMinutes?.takeIf { it in 1 until config.shiftDurationMinutes }?.let { splitOffset ->
                val splitClockMin = ((config.shiftStartHour * 60 + config.shiftStartMinute + splitOffset) % 720 + 720) % 720
                val splitRad = (-90.0 + (splitClockMin / 720.0) * 360.0) * PI / 180.0
                val innerSplitR = outerRadius - outerRingStroke * 0.65f
                val outerSplitR = outerRadius + outerRingStroke * 0.65f
                drawLine(
                    color = Color.White,
                    start = Offset(
                        center.x + (innerSplitR * cos(splitRad)).toFloat(),
                        center.y + (innerSplitR * sin(splitRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerSplitR * cos(splitRad)).toFloat(),
                        center.y + (outerSplitR * sin(splitRad)).toFloat()
                    ),
                    strokeWidth = minSide * 0.016f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.preShift,
                    start = Offset(
                        center.x + (innerSplitR * cos(splitRad)).toFloat(),
                        center.y + (innerSplitR * sin(splitRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerSplitR * cos(splitRad)).toFloat(),
                        center.y + (outerSplitR * sin(splitRad)).toFloat()
                    ),
                    strokeWidth = minSide * 0.009f,
                    cap = StrokeCap.Round
                )
            }

            // Analog hands: Hour, Minute, and phase-colored Second hand
            val hourAngle = (-90.0 + ((runtime.currentHour % 12) + runtime.currentMinute / 60.0 + runtime.currentSecond / 3600.0) * 30.0) * PI / 180.0
            val minuteAngle = (-90.0 + (runtime.currentMinute + runtime.currentSecond / 60.0) * 6.0) * PI / 180.0
            val secondAngle = (-90.0 + runtime.currentSecond * 6.0) * PI / 180.0

            val hourLen = faceRadius * 0.48f
            val hourTail = faceRadius * 0.10f
            drawLine(
                color = numeralPrimaryColor,
                start = Offset(
                    center.x - (hourTail * cos(hourAngle)).toFloat(),
                    center.y - (hourTail * sin(hourAngle)).toFloat()
                ),
                end = Offset(
                    center.x + (hourLen * cos(hourAngle)).toFloat(),
                    center.y + (hourLen * sin(hourAngle)).toFloat()
                ),
                strokeWidth = minSide * 0.028f,
                cap = StrokeCap.Round
            )

            val minuteLen = faceRadius * 0.72f
            val minuteTail = faceRadius * 0.13f
            drawLine(
                color = numeralPrimaryColor,
                start = Offset(
                    center.x - (minuteTail * cos(minuteAngle)).toFloat(),
                    center.y - (minuteTail * sin(minuteAngle)).toFloat()
                ),
                end = Offset(
                    center.x + (minuteLen * cos(minuteAngle)).toFloat(),
                    center.y + (minuteLen * sin(minuteAngle)).toFloat()
                ),
                strokeWidth = minSide * 0.019f,
                cap = StrokeCap.Round
            )

            val secondLen = faceRadius * 0.80f
            val secondTail = faceRadius * 0.18f
            drawLine(
                color = phaseColor,
                start = Offset(
                    center.x - (secondTail * cos(secondAngle)).toFloat(),
                    center.y - (secondTail * sin(secondAngle)).toFloat()
                ),
                end = Offset(
                    center.x + (secondLen * cos(secondAngle)).toFloat(),
                    center.y + (secondLen * sin(secondAngle)).toFloat()
                ),
                strokeWidth = minSide * 0.009f,
                cap = StrokeCap.Round
            )

            // Center pivot cap
            drawCircle(
                color = phaseColor,
                radius = minSide * 0.032f,
                center = center
            )
            drawCircle(
                color = pivotInnerColor,
                radius = minSide * 0.013f,
                center = center
            )
        }

        // Crisp LTR numerals 1..12 around the clock face
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val numRadiusDp = dialSize * 0.292f
            Box(modifier = Modifier.fillMaxSize()) {
                for (hour in 1..12) {
                    val isCardinal = hour % 3 == 0
                    val rad = (hour * 30.0) * PI / 180.0
                    val offsetX = (dialSize / 2f) + (numRadiusDp * sin(rad).toFloat()) - (numBoxSize / 2f)
                    val offsetY = (dialSize / 2f) - (numRadiusDp * cos(rad).toFloat()) - (numBoxSize / 2f)
                    Box(
                        modifier = Modifier
                            .size(numBoxSize)
                            .offset(x = offsetX, y = offsetY),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = hour.toString(),
                            style = digitTextStyle(
                                sizeSp = if (isCardinal) cardinalSp else minorSp,
                                weight = if (isCardinal) FontWeight.ExtraBold else FontWeight.Bold
                            ),
                            color = if (isCardinal) numeralPrimaryColor else palette.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SolidPhaseStatusCard(
    phaseLabel: String,
    phaseIcon: ImageVector,
    modeName: String,
    remainingLabel: String,
    countdownText: String,
    blockProgress: Float,
    blockPositionText: String?,
    phaseColor: Color,
    onPhaseSolid: Color,
    fillMaxHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = phaseColor,
        border = BorderStroke(2.dp, onPhaseSolid.copy(alpha = 0.22f)),
        modifier = modifier.testTag("desk_phase_card")
    ) {
        BoxWithConstraints(
            modifier = if (fillMaxHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val isTightHeight = maxHeight < 210.dp
            val isNarrow = maxWidth < 310.dp
            val hPad = if (isNarrow) 16.dp else 20.dp
            val vPad = if (isTightHeight) 14.dp else 18.dp
            val gap = if (isTightHeight) 10.dp else 14.dp
            val badgeSize = if (isTightHeight) 46.dp else 52.dp
            val iconSize = if (isTightHeight) 24.dp else 28.dp
            val rawCountdownSp = when {
                countdownText.length >= 8 && isNarrow -> 24f
                countdownText.length >= 8 -> 27f
                isNarrow -> 30f
                else -> 34f
            }
            val countdownSp = (rawCountdownSp / fontScale).toInt().coerceAtLeast(18)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = onPhaseSolid,
                        modifier = Modifier.size(badgeSize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = phaseIcon,
                                contentDescription = phaseLabel,
                                tint = phaseColor,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.desk_position_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = onPhaseSolid.copy(alpha = 0.85f)
                        )
                        Text(
                            text = phaseLabel,
                            style = (if (isNarrow || isTightHeight) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.headlineMedium
                            }).copy(fontWeight = FontWeight.ExtraBold),
                            color = onPhaseSolid,
                            maxLines = 2
                        )
                        Text(
                            text = if (blockPositionText != null) "$modeName • $blockPositionText" else modeName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = onPhaseSolid.copy(alpha = 0.92f),
                            maxLines = 2
                        )
                    }
                }

                Spacer(modifier = Modifier.height(gap))

                HorizontalDivider(
                    thickness = 1.5.dp,
                    color = onPhaseSolid.copy(alpha = 0.25f)
                )

                Spacer(modifier = Modifier.height(gap))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = remainingLabel,
                        style = (if (isNarrow || isTightHeight) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.titleMedium
                        }).copy(fontWeight = FontWeight.Bold),
                        color = onPhaseSolid,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = countdownText,
                            style = digitTextStyle(
                                sizeSp = countdownSp,
                                weight = FontWeight.ExtraBold,
                                letterSpacingSp = -0.6f
                            ),
                            color = onPhaseSolid,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { blockProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = onPhaseSolid,
                    trackColor = onPhaseSolid.copy(alpha = 0.24f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
