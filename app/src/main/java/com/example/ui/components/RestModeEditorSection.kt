package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

private data class ShiftPresetOption(
    val workMinutes: Int,
    val restMinutes: Int,
    val sideNoteRes: Int,
    val numericSideNote: Boolean = false,
)

@Composable
fun RestModeEditorContent(
    config: ShiftConfig,
    editingMode: RestModeConfig,
    onSelectEditingMode: (Int) -> Unit,
    onUpdateMode: (RestModeConfig) -> Unit,
    onSetManualScheduleMode: (Boolean) -> Unit,
    onSetFirstRestMinutes: (Int) -> Unit,
    onApplySmartCycle: (workMinutes: Int, restMinutes: Int) -> Unit,
    onUpdateManualOpening: (modeId: Int, startPhase: ShiftPhaseType, openingDurationMinutes: Int) -> Unit,
    onResetModeToSmart: (modeId: Int) -> Unit,
    onClearMidShiftOverride: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    val committedOpening = remember(editingMode.workMinutes, editingMode.restMinutes, editingMode.startOffsetMinutes) {
        ShiftScheduleEngine.getOpeningSegment(editingMode)
    }
    var draftWork by remember(editingMode.id, editingMode.workMinutes, editingMode.restMinutes, editingMode.startOffsetMinutes) {
        mutableIntStateOf(editingMode.workMinutes)
    }
    var draftRest by remember(editingMode.id, editingMode.workMinutes, editingMode.restMinutes, editingMode.startOffsetMinutes) {
        mutableIntStateOf(editingMode.restMinutes)
    }
    var draftOpeningPhase by remember(editingMode.id, editingMode.workMinutes, editingMode.restMinutes, editingMode.startOffsetMinutes) {
        mutableStateOf(committedOpening.phase)
    }
    var draftOpeningDuration by remember(editingMode.id, editingMode.workMinutes, editingMode.restMinutes, editingMode.startOffsetMinutes) {
        mutableIntStateOf(committedOpening.durationMinutes)
    }
    val draftOffset = remember(config.manualScheduleMode, draftWork, draftRest, draftOpeningPhase, draftOpeningDuration, editingMode.startOffsetMinutes) {
        if (config.manualScheduleMode) {
            ShiftScheduleEngine.computeOffsetForOpening(
                workMinutes = draftWork,
                restMinutes = draftRest,
                startPhase = draftOpeningPhase,
                openingDurationMinutes = draftOpeningDuration,
            )
        } else {
            val effectiveFirstRest = if (draftRest < 60) 30 else config.firstRestMinutes
            ShiftScheduleEngine.computeSmartOffset(
                modeId = editingMode.id,
                workMinutes = draftWork,
                restMinutes = draftRest,
                firstRestMinutes = effectiveFirstRest,
            )
        }
    }
    val previewMode = remember(editingMode, draftWork, draftRest, draftOffset) {
        editingMode.copy(
            workMinutes = draftWork,
            restMinutes = draftRest,
            startOffsetMinutes = draftOffset,
        )
    }
    val hasStagedChanges = draftWork != editingMode.workMinutes ||
        draftRest != editingMode.restMinutes ||
        (config.manualScheduleMode && (
            draftOpeningPhase != committedOpening.phase ||
                draftOpeningDuration != committedOpening.durationMinutes
            ))
    val opening = ShiftScheduleEngine.OpeningSegment(draftOpeningPhase, draftOpeningDuration)
    val presets = remember {
        listOf(
            ShiftPresetOption(30, 30, R.string.preset_note_minutes),
            ShiftPresetOption(45, 45, R.string.preset_note_minutes),
            ShiftPresetOption(60, 30, R.string.preset_note_one_half),
            ShiftPresetOption(60, 60, R.string.preset_note_one_one),
            ShiftPresetOption(135, 135, R.string.preset_note_2_15, numericSideNote = true),
            ShiftPresetOption(150, 150, R.string.preset_note_2_5, numericSideNote = true),
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 3 Tabs to edit Mode 1 / 2 / 3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            config.modes.forEach { mode ->
                val selected = mode.id == editingMode.id
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.5.dp,
                            if (selected) palette.work else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectEditingMode(mode.id) }
                        .testTag("settings_mode_tab_${mode.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = mode.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) palette.onWorkContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${mode.workMinutes}/${mode.restMinutes}m",
                                style = digitTextStyle(11, FontWeight.SemiBold),
                                color = if (selected) palette.workBright else palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        // Editable Name
        OutlinedTextField(
            value = editingMode.name,
            onValueChange = { newName ->
                if (newName.length <= 18) {
                    onUpdateMode(editingMode.copy(name = newName))
                }
            },
            label = { Text(stringResource(R.string.mode_name_label)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mode_name_input")
        )

        // Live sequence preview chip (up to 2 lines so long patterns never clip)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = palette.workContainer.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.rotation_pattern_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Text(
                    text = ShiftScheduleEngine.describeStartPattern(config, previewMode),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.workBright,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val activeOverride = remember(
            config.midShiftOverride,
            editingMode.id,
            config.shiftStartHour,
            config.shiftStartMinute,
            config.shiftEndHour,
            config.shiftEndMinute,
        ) {
            config.midShiftOverride?.takeIf {
                ShiftScheduleEngine.isOverrideActiveForShift(
                    override = it,
                    config = config,
                    modeId = editingMode.id,
                    nowMillis = System.currentTimeMillis(),
                )
            }
        }
        if (activeOverride != null) {
            val splitClock = ShiftScheduleEngine.formatClockHHMM(
                config.shiftStartHour * 60 + config.shiftStartMinute + activeOverride.splitOffsetMinutes
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mid_shift_active_banner"),
                shape = RoundedCornerShape(12.dp),
                color = palette.preShiftContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = palette.preShift,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.mid_shift_active_badge, splitClock),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.preShift,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onClearMidShiftOverride,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mid_shift_clear_button")
                    ) {
                        Text(
                            text = stringResource(R.string.mid_shift_clear_btn),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Smart vs Manual Segmented Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ScheduleModeTab(
                label = stringResource(R.string.schedule_mode_smart),
                icon = Icons.Rounded.AutoAwesome,
                selected = !config.manualScheduleMode,
                accent = palette.workBright,
                onClick = { onSetManualScheduleMode(false) },
                tag = "schedule_mode_smart_tab",
                modifier = Modifier.weight(1f)
            )
            ScheduleModeTab(
                label = stringResource(R.string.schedule_mode_manual),
                icon = Icons.Rounded.Tune,
                selected = config.manualScheduleMode,
                accent = palette.restBright,
                onClick = { onSetManualScheduleMode(true) },
                tag = "schedule_mode_manual_tab",
                modifier = Modifier.weight(1f)
            )
        }

        if (!config.manualScheduleMode) {
            // Smart First Rest (30 or 60 minutes) Selector
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = palette.restContainer.copy(alpha = 0.4f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.first_rest_duration_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.restBright
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FirstRestOptionPill(
                            label = stringResource(R.string.first_rest_30_btn),
                            selected = config.firstRestMinutes == 30,
                            accent = palette.restBright,
                            container = palette.restContainer,
                            onClick = { onSetFirstRestMinutes(30) },
                            tag = "settings_first_rest_30",
                            modifier = Modifier.weight(1f)
                        )
                        FirstRestOptionPill(
                            label = stringResource(R.string.first_rest_60_btn),
                            selected = config.firstRestMinutes == 60,
                            accent = palette.restBright,
                            container = palette.restContainer,
                            onClick = { onSetFirstRestMinutes(60) },
                            tag = "settings_first_rest_60",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = if (editingMode.restMinutes < 60) {
                            stringResource(R.string.first_rest_promoted_note)
                        } else {
                            stringResource(R.string.first_rest_smart_hint)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = palette.preShiftContainer.copy(alpha = 0.45f)
            ) {
                Text(
                    text = stringResource(R.string.manual_mode_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.preShift,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Quick cycle presets
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.quick_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
            presets.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { preset ->
                        val matches = editingMode.workMinutes == preset.workMinutes &&
                            editingMode.restMinutes == preset.restMinutes
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (matches) 1.5.dp else 1.dp,
                                    color = if (matches) palette.workBright else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (config.manualScheduleMode) {
                                        onUpdateMode(
                                            editingMode.copy(
                                                workMinutes = preset.workMinutes,
                                                restMinutes = preset.restMinutes
                                            )
                                        )
                                    } else {
                                        onApplySmartCycle(preset.workMinutes, preset.restMinutes)
                                    }
                                }
                                .testTag("preset_${preset.workMinutes}_${preset.restMinutes}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (matches) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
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
                                        text = "${preset.workMinutes}/${preset.restMinutes}",
                                        style = digitTextStyle(13, FontWeight.Bold),
                                        color = if (matches) palette.workBright else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                if (preset.numericSideNote) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = stringResource(preset.sideNoteRes),
                                            style = digitTextStyle(12, FontWeight.SemiBold),
                                            color = if (matches) palette.onWorkContainer else palette.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(preset.sideNoteRes),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (matches) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (matches) palette.onWorkContainer else palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        DurationStepperRow(
            label = stringResource(R.string.work_duration_label),
            valueMinutes = draftWork,
            accentColor = palette.workBright,
            valueRange = 1..240,
            stepMinutes = 1,
            quickPresets = listOf(30, 45, 60, 135, 150),
            onValueChange = { nextWork ->
                draftWork = nextWork
                if (draftOpeningPhase == ShiftPhaseType.WORK) {
                    draftOpeningDuration = draftOpeningDuration.coerceIn(1, nextWork)
                }
            }
        )

        DurationStepperRow(
            label = stringResource(R.string.rest_duration_label),
            valueMinutes = draftRest,
            accentColor = palette.restBright,
            valueRange = 1..180,
            stepMinutes = 1,
            quickPresets = listOf(30, 45, 60, 135, 150),
            onValueChange = { nextRest ->
                draftRest = nextRest
                if (draftOpeningPhase == ShiftPhaseType.REST) {
                    draftOpeningDuration = draftOpeningDuration.coerceIn(1, nextRest)
                }
            }
        )

        if (config.manualScheduleMode) {
            // Intuitive Manual Opening Phase & Duration Controls (replaces confusing raw offset)
            val maxOpening = if (opening.phase == ShiftPhaseType.REST) {
                draftRest.coerceAtLeast(1)
            } else {
                draftWork.coerceAtLeast(1)
            }
            val openingPresets = remember(maxOpening) {
                listOf(15, 30, 45, 60, 90, 120, 150)
                    .filter { it <= maxOpening }
                    .let { list -> if (list.contains(maxOpening)) list else list + maxOpening }
                    .distinct()
                    .sorted()
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.opening_phase_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FirstRestOptionPill(
                        label = stringResource(R.string.start_with_work),
                        selected = opening.phase == ShiftPhaseType.WORK,
                        accent = palette.workBright,
                        container = palette.workContainer,
                        icon = Icons.Rounded.Workspaces,
                        onClick = {
                            draftOpeningPhase = ShiftPhaseType.WORK
                            draftOpeningDuration = draftWork
                        },
                        tag = "manual_start_work_button",
                        modifier = Modifier.weight(1f)
                    )
                    FirstRestOptionPill(
                        label = stringResource(R.string.start_with_rest),
                        selected = opening.phase == ShiftPhaseType.REST,
                        accent = palette.restBright,
                        container = palette.restContainer,
                        icon = Icons.Rounded.Coffee,
                        onClick = {
                            val defaultRestOpen = minOf(config.firstRestMinutes, draftRest)
                            draftOpeningPhase = ShiftPhaseType.REST
                            draftOpeningDuration = defaultRestOpen
                        },
                        tag = "manual_start_rest_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            DurationStepperRow(
                label = stringResource(R.string.opening_duration_label),
                valueMinutes = opening.durationMinutes.coerceIn(1, maxOpening),
                accentColor = if (opening.phase == ShiftPhaseType.REST) palette.restBright else palette.workBright,
                valueRange = 1..maxOpening,
                stepMinutes = 1,
                quickPresets = openingPresets,
                onValueChange = { minutes ->
                    draftOpeningDuration = minutes.coerceIn(1, maxOpening)
                }
            )
        }

        if (hasStagedChanges) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staged_changes_bar"),
                shape = RoundedCornerShape(14.dp),
                color = palette.workContainer.copy(alpha = 0.72f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.staged_changes_label, draftWork, draftRest),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.onWorkContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (config.manualScheduleMode &&
                                    draftWork == editingMode.workMinutes &&
                                    draftRest == editingMode.restMinutes
                                ) {
                                    onUpdateManualOpening(
                                        editingMode.id,
                                        draftOpeningPhase,
                                        draftOpeningDuration
                                    )
                                } else {
                                    onUpdateMode(previewMode)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.work,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("staged_apply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.staged_apply_btn),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                draftWork = editingMode.workMinutes
                                draftRest = editingMode.restMinutes
                                draftOpeningPhase = committedOpening.phase
                                draftOpeningDuration = committedOpening.durationMinutes
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("staged_discard_button")
                        ) {
                            Text(
                                text = stringResource(R.string.staged_discard_btn),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (config.manualScheduleMode) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onResetModeToSmart(editingMode.id) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reset_mode_smart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.reset_mode_smart_btn),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { onApplySmartCycle(draftWork, draftRest) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sync_all_modes_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.workBright
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.sync_all_modes_btn),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
private fun ScheduleModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) palette.surfaceElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else palette.textMuted,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FirstRestOptionPill(
    label: String,
    selected: Boolean,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) container else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
