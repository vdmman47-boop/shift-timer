package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.export.ShiftTableExporter
import com.example.model.ShiftBlock
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.ui.components.ShiftTimePickerDialog
import com.example.ui.components.ShiftTimelineRibbon
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

@Composable
fun ScheduleScreen(
    config: ShiftConfig,
    runtime: ShiftRuntimeState,
    onUpdateStartTime: (hour: Int, minute: Int) -> Unit,
    onUpdateEndTime: (hour: Int, minute: Int) -> Unit,
    onApplyMorningShift: () -> Unit,
    onApplyNightShift: () -> Unit,
    onSaveAsMorningPreset: () -> Unit,
    onSaveAsNightPreset: () -> Unit,
    onResetShiftPresets: () -> Unit,
    onSelectMode: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ShiftTheme.palette
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var showTable by remember { mutableStateOf(true) }
    var showExportMenu by remember { mutableStateOf(false) }

    val comparisonTable = remember(
        config.shiftStartHour,
        config.shiftStartMinute,
        config.shiftEndHour,
        config.shiftEndMinute,
        config.modes
    ) {
        ShiftScheduleEngine.buildComparisonTable(config)
    }

    val elapsedShiftMinutes = remember(runtime.currentSecondOfDay, config.shiftStartHour, config.shiftStartMinute, config.shiftEndHour, config.shiftEndMinute) {
        val startMin = config.shiftStartHour * 60 + config.shiftStartMinute
        val nowMin = runtime.currentHour * 60 + runtime.currentMinute
        val elapsed = ((nowMin - startMin) + 1440) % 1440
        if (elapsed < config.shiftDurationMinutes) elapsed else -1
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.nav_schedule),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.saved_auto_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }

        // Shift Start & End Time Card + Morning / Night Shift Quick Presets
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.shift_window_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (config.isOvernight) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.restContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bedtime,
                                            contentDescription = null,
                                            tint = palette.restBright,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.overnight_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.restBright
                                        )
                                    }
                                }
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = ShiftScheduleEngine.formatDurationShort(config.shiftDurationMinutes),
                                    style = digitTextStyle(14, FontWeight.Bold),
                                    color = palette.workBright
                                )
                            }
                        }
                    }

                    // One-tap saved Morning & Night Shift Presets + small Reset-to-Default button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val morningRange = "${ShiftScheduleEngine.formatClockHHMM(config.morningStartHour, config.morningStartMinute)}–${ShiftScheduleEngine.formatClockHHMM(config.morningEndHour, config.morningEndMinute)}"
                        val nightRange = "${ShiftScheduleEngine.formatClockHHMM(config.nightStartHour, config.nightStartMinute)}–${ShiftScheduleEngine.formatClockHHMM(config.nightEndHour, config.nightEndMinute)}"
                        ShiftPresetPill(
                            label = stringResource(R.string.morning_shift_preset),
                            rangeText = morningRange,
                            icon = Icons.Rounded.WbSunny,
                            selected = config.isMorningShiftPreset,
                            isCustomized = config.isMorningCustomized,
                            accent = palette.restBright,
                            container = palette.restContainer,
                            onClick = onApplyMorningShift,
                            tag = "preset_morning_shift",
                            modifier = Modifier.weight(1f)
                        )
                        ShiftPresetPill(
                            label = stringResource(R.string.night_shift_preset),
                            rangeText = nightRange,
                            icon = Icons.Rounded.Bedtime,
                            selected = config.isNightShiftPreset,
                            isCustomized = config.isNightCustomized,
                            accent = palette.preShift,
                            container = palette.preShiftContainer,
                            onClick = onApplyNightShift,
                            tag = "preset_night_shift",
                            modifier = Modifier.weight(1f)
                        )
                        val isCustomized = config.hasCustomShiftPresetTimes
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCustomized) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.dp,
                                    if (isCustomized) palette.workBright.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onResetShiftPresets()
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.shift_times_reset_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .testTag("reset_shift_presets_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = stringResource(R.string.reset_shift_times_default),
                                    tint = if (isCustomized) palette.workBright else palette.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TimeSelectorCard(
                            label = stringResource(R.string.shift_start_label),
                            timeText = ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute),
                            accent = palette.workBright,
                            container = palette.workContainer,
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { pickingStart = true },
                            tag = "pick_shift_start_card",
                            modifier = Modifier.weight(1f)
                        )
                        TimeSelectorCard(
                            label = stringResource(R.string.shift_end_label),
                            timeText = ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute),
                            accent = palette.restBright,
                            container = palette.restContainer,
                            icon = Icons.Rounded.Stop,
                            onClick = { pickingEnd = true },
                            tag = "pick_shift_end_card",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Explicit save-as personal Morning / Night preset buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveAsMorningPreset()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.saved_as_morning_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_as_morning_preset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = palette.restBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.save_as_morning_shift),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.restBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveAsNightPreset()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.saved_as_night_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_as_night_preset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = palette.preShift,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.save_as_night_shift),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.preShift,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Active Mode Summary Ribbon
                    ShiftTimelineRibbon(
                        timeline = runtime.timeline,
                        currentBlockIndex = runtime.currentBlock?.index,
                        totalShiftMinutes = config.shiftDurationMinutes,
                        height = 14.dp,
                        splitOffsetMinutes = runtime.activeSplitOffsetMinutes,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryChip(
                            label = stringResource(R.string.total_work_summary),
                            value = ShiftScheduleEngine.formatDurationShort(runtime.totalWorkMinutes),
                            color = palette.workBright,
                            bg = palette.workContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChip(
                            label = stringResource(R.string.total_rest_summary),
                            value = ShiftScheduleEngine.formatDurationShort(runtime.totalRestMinutes),
                            color = palette.restBright,
                            bg = palette.restContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // View Switcher: Full 3-Mode Comparison Table vs Single Mode List
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ViewToggleTab(
                    label = stringResource(R.string.schedule_view_table),
                    icon = Icons.Rounded.TableChart,
                    selected = showTable,
                    onClick = { showTable = true },
                    tag = "schedule_tab_table",
                    modifier = Modifier.weight(1f)
                )
                ViewToggleTab(
                    label = stringResource(R.string.schedule_view_list),
                    icon = Icons.Rounded.ViewAgenda,
                    selected = !showTable,
                    onClick = { showTable = false },
                    tag = "schedule_tab_list",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (showTable) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showExportMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.export_menu_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_table_pdf)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        tint = palette.restBright
                                    )
                                },
                                onClick = {
                                    showExportMenu = false
                                    val ok = ShiftTableExporter.exportAndShareTablePdf(context, config)
                                    if (!ok) {
                                        Toast.makeText(context, context.getString(R.string.export_error_msg), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("export_table_pdf_button")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_table_png)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = palette.workBright
                                    )
                                },
                                onClick = {
                                    showExportMenu = false
                                    val ok = ShiftTableExporter.exportAndShareTablePng(context, config)
                                    if (!ok) {
                                        Toast.makeText(context, context.getString(R.string.export_error_msg), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("export_table_png_button")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share_schedule_text)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = palette.preShift
                                    )
                                },
                                onClick = {
                                    showExportMenu = false
                                    val ok = ShiftTableExporter.shareTextSummary(context, config)
                                    if (!ok) {
                                        Toast.makeText(context, context.getString(R.string.share_error_msg), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("share_schedule_text_button")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.table_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Table Header Row (Sticky feel inside card)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                    color = palette.surfaceElevated,
                    tonalElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.table_time_column),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1.32f)
                        )
                        config.modes.forEach { mode ->
                            val isSelected = mode.id == config.activeModeId
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) palette.workContainer else Color.Transparent)
                                    .border(
                                        if (isSelected) 1.dp else 0.dp,
                                        if (isSelected) palette.workBright else Color.Transparent,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectMode(mode.id) }
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                                    .testTag("table_header_mode_${mode.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.name,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) palette.workBright else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Comparison Rows across all 3 modes
            items(comparisonTable.rows, key = { "${it.startOffsetMinutes}_${it.endOffsetMinutes}" }) { row ->
                val isCurrentRow = elapsedShiftMinutes in row.startOffsetMinutes until row.endOffsetMinutes
                val isPastRow = elapsedShiftMinutes >= 0 && row.endOffsetMinutes <= elapsedShiftMinutes

                ComparisonTableRowCard(
                    row = row,
                    activeModeId = config.activeModeId,
                    isCurrentRow = isCurrentRow,
                    isPastRow = isPastRow,
                )
            }

            // Footer Totals Row
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                    color = palette.surfaceElevated,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.table_summary_row),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1.32f)
                        )
                        config.modes.forEachIndexed { idx, mode ->
                            val wMin = comparisonTable.workMinutesPerMode.getOrElse(idx) { 0 }
                            val rMin = comparisonTable.restMinutesPerMode.getOrElse(idx) { 0 }
                            val isSelected = mode.id == config.activeModeId
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) palette.workContainer.copy(alpha = 0.45f) else Color.Transparent)
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = ShiftScheduleEngine.formatDurationShort(wMin),
                                        style = digitTextStyle(11, FontWeight.Bold),
                                        color = palette.workBright
                                    )
                                    Text(
                                        text = ShiftScheduleEngine.formatDurationShort(rMin),
                                        style = digitTextStyle(11, FontWeight.Bold),
                                        color = palette.restBright
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Single-Mode Active Switcher + Detailed List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    config.modes.forEach { mode ->
                        val selected = mode.id == config.activeModeId
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.dp,
                                    if (selected) palette.work else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectMode(mode.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = mode.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onWorkContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            }

            items(runtime.timeline, key = { it.index }) { block ->
                val isCurrent = runtime.currentBlock?.index == block.index
                val isPast = runtime.currentBlock != null && block.index < runtime.currentBlock.index
                val isSplitStart = runtime.activeSplitOffsetMinutes != null &&
                    block.startOffsetMinutes == runtime.activeSplitOffsetMinutes
                TimelineBlockCard(
                    block = block,
                    isCurrent = isCurrent,
                    isPast = isPast,
                    isSplitStart = isSplitStart,
                    progress = if (isCurrent) runtime.currentBlockProgress else if (isPast) 1f else 0f,
                    remainingSeconds = if (isCurrent) runtime.remainingPhaseSeconds else 0
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (pickingStart) {
        ShiftTimePickerDialog(
            title = stringResource(R.string.select_start_time),
            initialHour = config.shiftStartHour,
            initialMinute = config.shiftStartMinute,
            onDismiss = { pickingStart = false },
            onConfirm = { h, m ->
                onUpdateStartTime(h, m)
                pickingStart = false
            }
        )
    }

    if (pickingEnd) {
        ShiftTimePickerDialog(
            title = stringResource(R.string.select_end_time),
            initialHour = config.shiftEndHour,
            initialMinute = config.shiftEndMinute,
            onDismiss = { pickingEnd = false },
            onConfirm = { h, m ->
                onUpdateEndTime(h, m)
                pickingEnd = false
            }
        )
    }
}

@Composable
private fun ComparisonTableRowCard(
    row: ShiftScheduleEngine.ComparisonRow,
    activeModeId: Int,
    isCurrentRow: Boolean,
    isPastRow: Boolean,
) {
    val palette = ShiftTheme.palette
    val startText = ShiftScheduleEngine.formatClockHHMM(row.startClockMinutes)
    val endText = ShiftScheduleEngine.formatClockHHMM(row.endClockMinutes)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrentRow) {
                    Modifier.border(1.6.dp, palette.workBright, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(12.dp),
        color = when {
            isCurrentRow -> palette.surfaceElevated
            isPastRow -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time Range Cell (English LTR tabular digits)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = "$startText–$endText",
                    style = digitTextStyle(12, if (isCurrentRow) FontWeight.Bold else FontWeight.SemiBold),
                    color = when {
                        isCurrentRow -> palette.workBright
                        isPastRow -> palette.textMuted
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1.32f)
                )
            }

            // Mode 0 / 1 / 2 Status Cells
            row.modePhases.forEachIndexed { modeId, phase ->
                val isWork = phase == ShiftPhaseType.WORK
                val isActiveCol = modeId == activeModeId
                val bg = when {
                    isPastRow -> if (isWork) palette.workContainer.copy(alpha = 0.35f) else palette.restContainer.copy(alpha = 0.35f)
                    isWork -> if (isActiveCol) palette.work.copy(alpha = 0.28f) else palette.workContainer.copy(alpha = 0.7f)
                    else -> if (isActiveCol) palette.rest.copy(alpha = 0.30f) else palette.restContainer.copy(alpha = 0.72f)
                }
                val fg = when {
                    isPastRow -> palette.textMuted
                    isWork -> palette.workBright
                    else -> palette.restBright
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .then(
                            if (isActiveCol && !isPastRow) {
                                Modifier.border(
                                    0.8.dp,
                                    (if (isWork) palette.work else palette.rest).copy(alpha = 0.65f),
                                    RoundedCornerShape(8.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 7.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(if (isWork) R.string.phase_work_short else R.string.phase_rest_short),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isActiveCol || isCurrentRow) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = fg,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftPresetPill(
    label: String,
    rangeText: String,
    icon: ImageVector,
    selected: Boolean,
    isCustomized: Boolean,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                1.2.dp,
                if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) container else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (isCustomized) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.18f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.custom_preset_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                maxLines = 1
                            )
                        }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = rangeText,
                        style = digitTextStyle(10, FontWeight.SemiBold),
                        color = if (selected) accent.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewToggleTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val palette = ShiftTheme.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.surfaceElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.workBright else palette.textMuted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface else palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimeSelectorCard(
    label: String,
    timeText: String,
    accent: Color,
    container: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        color = container.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = timeText,
                    style = digitTextStyle(28, FontWeight.Bold),
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    value: String,
    color: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = digitTextStyle(14, FontWeight.Bold),
                    color = color
                )
            }
        }
    }
}

@Composable
private fun TimelineBlockCard(
    block: ShiftBlock,
    isCurrent: Boolean,
    isPast: Boolean,
    isSplitStart: Boolean = false,
    progress: Float,
    remainingSeconds: Int,
) {
    val palette = ShiftTheme.palette
    val isWork = block.type == ShiftPhaseType.WORK
    val accent = if (isWork) palette.workBright else palette.restBright
    val container = if (isWork) palette.workContainer else palette.restContainer

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) {
                    Modifier.border(1.5.dp, accent, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(18.dp),
        color = when {
            isCurrent -> container.copy(alpha = 0.72f)
            isPast -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (isCurrent) 3.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isPast) palette.dialTrack else accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isWork) Icons.Rounded.Workspaces else Icons.Rounded.Coffee,
                            contentDescription = null,
                            tint = if (isPast) palette.textMuted else accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(if (isWork) R.string.phase_work else R.string.phase_rest),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isPast) palette.textMuted else MaterialTheme.colorScheme.onSurface
                            )
                            val badge = when {
                                isCurrent -> stringResource(R.string.active_now_badge)
                                isPast -> stringResource(R.string.done_badge)
                                else -> null
                            }
                            if (badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCurrent) accent.copy(alpha = 0.22f) else palette.dialTrack
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCurrent) accent else palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (isSplitStart) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.preShiftContainer.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.mid_shift_active_badge,
                                            ShiftScheduleEngine.formatClockHHMM(block.startClockMinutes)
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.preShift,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${ShiftScheduleEngine.formatClockHHMM(block.startClockMinutes)} → ${ShiftScheduleEngine.formatClockHHMM(block.endClockMinutes)}",
                                style = digitTextStyle(15, FontWeight.SemiBold),
                                color = if (isPast) palette.textMuted else accent
                            )
                        }
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = if (isCurrent) {
                            ShiftScheduleEngine.formatCountdown(remainingSeconds)
                        } else {
                            "${block.durationMinutes}m"
                        },
                        style = digitTextStyle(if (isCurrent) 18 else 15, FontWeight.Bold),
                        color = if (isPast) palette.textMuted else accent
                    )
                }
            }

            if (isCurrent) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = palette.dialTrack,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
