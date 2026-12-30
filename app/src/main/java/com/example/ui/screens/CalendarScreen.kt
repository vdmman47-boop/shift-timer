package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.BiweeklyPeriod
import com.example.domain.JalaliDate
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.export.ShiftTableExporter
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftHistoryRecord
import com.example.model.ShiftType
import com.example.ui.theme.ShiftPalette
import com.example.ui.theme.ShiftTheme
import com.example.ui.theme.digitTextStyle

@Composable
fun CalendarScreen(
    config: ShiftConfig,
    onAssignBiweeklyMode: (periodStartEpochDay: Long, modeId: Int?) -> Unit,
    onAssignBiweeklyShiftType: (periodStartEpochDay: Long, shiftType: ShiftType?) -> Unit,
    onAutoFillRotation: (startPeriod: BiweeklyPeriod, startingModeId: Int) -> Unit,
    onToggleAutoCalendar: () -> Unit,
    onRecordTodayShift: () -> Unit,
    onUpdateHistoryRecord: (ShiftHistoryRecord) -> Unit,
    onDeleteHistoryRecord: (Long) -> Unit,
    onUpdateDailyRotationDay: (dayIndex: Int, modeId: Int) -> Unit = { _, _ -> },
    onUpdateEntireDailyRotation: (schedule: List<Int>) -> Unit = {},
    onResetDailyRotation: () -> Unit = {},
    onSetDayNote: (epochDay: Long, note: String?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ShiftTheme.palette
    var editingRecord by remember { mutableStateOf<ShiftHistoryRecord?>(null) }
    var showDailyRotationDialog by remember { mutableStateOf(false) }
    var showBiweeklyEditor by remember { mutableStateOf(false) }
    var editingNoteDayEpoch by remember { mutableStateOf<Long?>(null) }
    val todayEpoch = remember { PersianCalendarUtil.todayEpochDay() }
    var selectedDayEpoch by remember { mutableStateOf(todayEpoch) }
    val todayJalali = remember(todayEpoch) { PersianCalendarUtil.epochDayToJalali(todayEpoch) }
    val currentBiweekly = remember(todayEpoch, config.biweeklyAssignments) {
        val activeStart = PersianCalendarUtil.assignedValueForDay(config.biweeklyAssignments, todayEpoch)?.first
        if (activeStart != null) {
            PersianCalendarUtil.twoWeekPeriodStartingAt(activeStart)
        } else {
            PersianCalendarUtil.twoWeekPeriodStartingAt(todayEpoch)
        }
    }

    var displayedYear by remember { mutableIntStateOf(todayJalali.year) }
    var displayedMonth by remember { mutableIntStateOf(todayJalali.month) }
    var selectedPeriod by remember { mutableStateOf(currentBiweekly) }

    val selectedAssignedModeId = config.biweeklyAssignments[selectedPeriod.startEpochDay]
    val selectedShiftType = config.biweeklyShiftTypes[selectedPeriod.startEpochDay]
    val upcomingPeriods = remember(selectedPeriod.startEpochDay) {
        (-1..5).map { offset -> PersianCalendarUtil.shiftBiweeklyPeriod(selectedPeriod, offset) }
    }
    val monthRecords = remember(config.shiftHistory, displayedYear, displayedMonth) {
        config.shiftHistory.filter { rec ->
            val j = PersianCalendarUtil.epochDayToJalali(rec.epochDay)
            j.year == displayedYear && j.month == displayedMonth
        }
    }
    val isTodayRecorded = remember(config.shiftHistory, todayEpoch) {
        config.shiftHistory.any { it.epochDay == todayEpoch }
    }

    fun jumpToPeriod(period: BiweeklyPeriod) {
        selectedPeriod = period
        val midDate = PersianCalendarUtil.epochDayToJalali(period.startEpochDay + 6L)
        displayedYear = midDate.year
        displayedMonth = midDate.month
    }

    fun modeColor(modeId: Int): Color = when (modeId) {
        0 -> palette.workBright
        1 -> palette.restBright
        else -> palette.preShift
    }

    fun modeContainer(modeId: Int): Color = when (modeId) {
        0 -> palette.workContainer
        1 -> palette.restContainer
        else -> palette.preShiftContainer
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Today Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.calendar_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = PersianCalendarUtil.formatReadableDate(todayEpoch),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.workBright
                    )
                }

                FilledTonalButton(
                    onClick = { jumpToPeriod(currentBiweekly) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("calendar_today_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.biweekly_go_today), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Interactive Jalali Monthly Calendar Grid with Bi-Weekly 14-day Highlight
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Month navigation header (RTL: Right arrow = prev month, Left arrow = next month)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (displayedMonth == 1) {
                                    displayedMonth = 12
                                    displayedYear -= 1
                                } else {
                                    displayedMonth -= 1
                                }
                            },
                            modifier = Modifier.testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "ماه قبل",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = palette.workBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = PersianCalendarUtil.monthName(displayedMonth),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = displayedYear.toString(),
                                    style = digitTextStyle(16, FontWeight.Bold),
                                    color = palette.workBright
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (displayedMonth == 12) {
                                    displayedMonth = 1
                                    displayedYear += 1
                                } else {
                                    displayedMonth += 1
                                }
                            },
                            modifier = Modifier.testTag("calendar_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "ماه بعد",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Weekday Header Row (Saturday .. Friday)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        PersianCalendarUtil.shortWeekdays.forEachIndexed { idx, label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (idx == 6) palette.shiftEnd else palette.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Calendar Day Grid
                    val daysInMonth = PersianCalendarUtil.daysInJalaliMonth(displayedYear, displayedMonth)
                    val firstDayEpoch = PersianCalendarUtil.jalaliToEpochDay(displayedYear, displayedMonth, 1)
                    val startOffset = PersianCalendarUtil.dayOfWeekIndex(firstDayEpoch) // 0=Sat..6=Fri
                    val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (rowStart in 0 until totalCells step 7) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                for (col in 0..6) {
                                    val cellIndex = rowStart + col
                                    val dayNumber = cellIndex - startOffset + 1
                                    if (dayNumber in 1..daysInMonth) {
                                        val dayEpoch = firstDayEpoch + (dayNumber - 1)
                                        val isSelectedPeriod = dayEpoch in selectedPeriod.startEpochDay..selectedPeriod.endEpochDay
                                        val assignedMode = PersianCalendarUtil.assignedModeForDay(
                                            config.biweeklyAssignments,
                                            dayEpoch,
                                            config.dailyRotationSchedule
                                        )?.second
                                        val isToday = dayEpoch == todayEpoch
                                        val isFriday = col == 6
                                        val hasNote = !config.dayNotes[dayEpoch].isNullOrBlank()

                                        CalendarDayCell(
                                            dayNumber = dayNumber,
                                            isToday = isToday,
                                            isFriday = isFriday,
                                            isSelectedPeriod = isSelectedPeriod,
                                            hasNote = hasNote,
                                            assignedModeColor = assignedMode?.let { modeColor(it) },
                                            assignedModeContainer = assignedMode?.let { modeContainer(it) },
                                            palette = palette,
                                            onClick = {
                                                selectedDayEpoch = dayEpoch
                                                selectedPeriod = PersianCalendarUtil.twoWeekPeriodStartingAt(dayEpoch)
                                                showBiweeklyEditor = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Color Legend for the 3 Rest Modes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        config.modes.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(modeColor(mode.id))
                                )
                                Text(
                                    text = mode.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Daily Rotating Schedule Strip (Sat -> Fri: Rest 1 -> Rest 2 -> Rest 3 -> ...)
                    val todayDow = PersianCalendarUtil.dayOfWeekIndex(todayEpoch)
                    val weekStart = PersianCalendarUtil.weekStartEpochDay(todayEpoch)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("daily_rotation_strip"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.daily_rotation_title),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showDailyRotationDialog = true }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .testTag("open_daily_rotation_dialog"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.daily_rotation_edit_btn),
                                    tint = palette.workBright,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.daily_rotation_edit_btn),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.workBright
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (dow in 0..6) {
                                val modeIdx = config.dailyRotationSchedule.getOrElse(dow) { dow % 3 }
                                val isTodayDow = dow == todayDow
                                val dotColor = modeColor(modeIdx)
                                val shortMode = stringResource(
                                    when (modeIdx) {
                                        0 -> R.string.mode_first_tiny
                                        1 -> R.string.mode_second_tiny
                                        else -> R.string.mode_third_tiny
                                    }
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isTodayDow) modeContainer(modeIdx) else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (isTodayDow) 1.5.dp else 1.dp,
                                            color = if (isTodayDow) dotColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            val nextMode = (modeIdx + 1) % 3
                                            onUpdateDailyRotationDay(dow, nextMode)
                                            val dayName = PersianCalendarUtil.fullWeekdays[dow]
                                            val modeName = config.modes.getOrNull(nextMode)?.name ?: ""
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.daily_rotation_day_set_toast, dayName, modeName),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .testTag("daily_rotation_day_$dow")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = PersianCalendarUtil.shortWeekdays[dow],
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isTodayDow) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (dow == 6) palette.shiftEnd else if (isTodayDow) MaterialTheme.colorScheme.onSurface else palette.textMuted
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Text(
                                            text = shortMode,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isTodayDow) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isTodayDow) dotColor else palette.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Day Note / Leave / Shift-Change Reason Bar
                    val selectedNote = config.dayNotes[selectedDayEpoch]
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 1.dp,
                                color = if (!selectedNote.isNullOrBlank()) palette.preShift.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { editingNoteDayEpoch = selectedDayEpoch }
                            .testTag("calendar_day_note_bar"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (!selectedNote.isNullOrBlank()) palette.preShiftContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${stringResource(R.string.day_note_card_title)} • ${PersianCalendarUtil.formatReadableDate(selectedDayEpoch)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (!selectedNote.isNullOrBlank()) palette.preShift else palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = selectedNote?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.day_note_add_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!selectedNote.isNullOrBlank()) MaterialTheme.colorScheme.onSurface else palette.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.edit_action_cd),
                                tint = palette.preShift,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bi-Weekly Period Controls & Assignment Card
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showBiweeklyEditor = !showBiweeklyEditor }
                            .padding(vertical = 2.dp)
                            .testTag("toggle_biweekly_editor"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.biweekly_selected_label),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (selectedPeriod.startEpochDay == currentBiweekly.startEpochDay) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = palette.workContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.biweekly_this_period_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.workBright,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (!showBiweeklyEditor) {
                                Text(
                                    text = stringResource(R.string.biweekly_editor_expand_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showBiweeklyEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = stringResource(
                                if (showBiweeklyEditor) R.string.cd_collapse_section else R.string.cd_expand_section
                            ),
                            tint = palette.textMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    AnimatedVisibility(visible = showBiweeklyEditor) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                    // Selected 14-day Range Display in Large Readable English Digits
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = PersianCalendarUtil.weekdayName(selectedPeriod.startEpochDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = selectedPeriod.startDate.formatNumeric(),
                                        style = digitTextStyle(16, FontWeight.Bold),
                                        color = palette.workBright
                                    )
                                }
                            }

                            Text(
                                text = "14 روز",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = PersianCalendarUtil.weekdayName(selectedPeriod.endEpochDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = selectedPeriod.endDate.formatNumeric(),
                                        style = digitTextStyle(16, FontWeight.Bold),
                                        color = palette.restBright
                                    )
                                }
                            }
                        }
                    }

                    // Week-by-week hint
                    Text(
                        text = stringResource(R.string.biweekly_start_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )

                    // Prev / Next 1-Week Shift Start Buttons (keeps 14-day highlighted span)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { jumpToPeriod(PersianCalendarUtil.shiftByWeeks(selectedPeriod, -1)) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("biweekly_prev_button")
                        ) {
                            Text(stringResource(R.string.biweekly_prev_week), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { jumpToPeriod(PersianCalendarUtil.shiftByWeeks(selectedPeriod, 1)) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("biweekly_next_button")
                        ) {
                            Text(stringResource(R.string.biweekly_next_week), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Assign Mode 1 / 2 / 3 to this 2-week block
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.biweekly_assign_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                        if (selectedAssignedModeId != null) {
                            TextButton(
                                onClick = { onAssignBiweeklyMode(selectedPeriod.startEpochDay, null) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(stringResource(R.string.biweekly_clear_label), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        config.modes.forEach { mode ->
                            val isAssigned = selectedAssignedModeId == mode.id
                            val accent = modeColor(mode.id)
                            val bg by animateColorAsState(
                                if (isAssigned) modeContainer(mode.id) else MaterialTheme.colorScheme.surfaceVariant,
                                tween(200),
                                label = "biweeklyModeBg"
                            )
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.5.dp,
                                        if (isAssigned) accent else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onAssignBiweeklyMode(selectedPeriod.startEpochDay, mode.id)
                                    }
                                    .testTag("biweekly_assign_mode_${mode.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = bg
                            ) {
                                Text(
                                    text = mode.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isAssigned) accent else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                                )
                            }
                        }
                    }

                    // Assign Morning / Night Shift Type for this 2-week block
                    Text(
                        text = stringResource(R.string.biweekly_shift_type_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(ShiftType.MORNING, R.string.shift_type_morning, Icons.Rounded.WbSunny),
                            Triple(ShiftType.NIGHT, R.string.shift_type_night, Icons.Rounded.Bedtime),
                        ).forEach { (type, labelRes, icon) ->
                            val selected = selectedShiftType == type
                            val accent = if (type == ShiftType.MORNING) palette.restBright else palette.preShift
                            val bg = if (selected) {
                                if (type == ShiftType.MORNING) palette.restContainer else palette.preShiftContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.5.dp,
                                        if (selected) accent else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onAssignBiweeklyShiftType(
                                            selectedPeriod.startEpochDay,
                                            if (selected) null else type
                                        )
                                    }
                                    .testTag("biweekly_shift_type_${type.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = bg
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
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
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // One-tap Auto Rotation Fill (6 bi-weekly cycles = 12 weeks)
                    FilledTonalButton(
                        onClick = {
                            val startMode = selectedAssignedModeId ?: config.activeModeId
                            onAutoFillRotation(selectedPeriod, startMode)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.restContainer,
                            contentColor = palette.restBright
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("biweekly_auto_rotate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoMode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.biweekly_auto_rotate),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Toggle: Automatically apply assigned mode from calendar for today
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleAutoCalendar)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.auto_calendar_toggle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = config.autoCalendarSchedule,
                            onCheckedChange = { onToggleAutoCalendar() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.work
                            )
                        )
                    }
                        }
                    }
                }
            }
        }

        // Monthly History & Stats Card
        item {
            val totalWorkMin = monthRecords.sumOf { it.workMinutes }
            val totalRestMin = monthRecords.sumOf { it.restMinutes }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_stats_card"),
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
                            text = "${stringResource(R.string.monthly_stats_title)} (${PersianCalendarUtil.monthName(displayedMonth)})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (monthRecords.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    val ok = ShiftTableExporter.exportAndShareHistoryCsv(
                                        context,
                                        displayedYear,
                                        displayedMonth,
                                        monthRecords
                                    )
                                    if (!ok) {
                                        Toast.makeText(context, context.getString(R.string.export_error_msg), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(stringResource(R.string.export_stats_csv), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniCard(
                            label = stringResource(R.string.stats_shifts_count),
                            value = monthRecords.size.toString(),
                            color = palette.preShift,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = stringResource(R.string.stats_work_total),
                            value = ShiftScheduleEngine.formatDurationShort(totalWorkMin),
                            color = palette.workBright,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = stringResource(R.string.stats_rest_total),
                            value = ShiftScheduleEngine.formatDurationShort(totalRestMin),
                            color = palette.restBright,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (monthRecords.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }

                    FilledTonalButton(
                        onClick = onRecordTodayShift,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isTodayRecorded) palette.workContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isTodayRecorded) palette.workBright else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("record_today_shift_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(if (isTodayRecorded) R.string.recorded_today_badge else R.string.record_today_shift),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (monthRecords.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.history_month_days_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            monthRecords.sortedByDescending { it.epochDay }.forEach { rec ->
                                val j = PersianCalendarUtil.epochDayToJalali(rec.epochDay)
                                val dateStr = "${j.year}/${j.month.toString().padStart(2, '0')}/${j.day.toString().padStart(2, '0')}"
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (rec.shiftType == ShiftType.MORNING) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime,
                                                contentDescription = null,
                                                tint = if (rec.shiftType == ShiftType.MORNING) palette.restBright else palette.preShift,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = dateStr,
                                                    style = digitTextStyle(13, FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Text(
                                                text = rec.modeName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.history_work_prefix,
                                                    ShiftScheduleEngine.formatDurationShort(rec.workMinutes)
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.workBright
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.history_rest_prefix,
                                                    ShiftScheduleEngine.formatDurationShort(rec.restMinutes)
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.restBright
                                            )
                                            IconButton(
                                                onClick = { editingRecord = rec },
                                                modifier = Modifier.testTag("edit_history_btn_${rec.epochDay}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = stringResource(R.string.edit_action_cd),
                                                    tint = palette.workBright,
                                                    modifier = Modifier.size(18.dp)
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
        }

        // Bi-Weekly Roster List
        item {
            Text(
                text = stringResource(R.string.biweekly_roster_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(upcomingPeriods, key = { it.startEpochDay }) { period ->
            val assignedModeId = config.biweeklyAssignments[period.startEpochDay]
            val assignedShift = config.biweeklyShiftTypes[period.startEpochDay]
            val modeName = assignedModeId?.let { id -> config.modes.firstOrNull { it.id == id }?.name }
                ?: stringResource(R.string.biweekly_unassigned)
            val isSelected = period.startEpochDay == selectedPeriod.startEpochDay
            val isCurrent = todayEpoch in period.startEpochDay..period.endEpochDay
            val accent = assignedModeId?.let { modeColor(it) } ?: palette.textMuted

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        if (isSelected) 1.5.dp else 1.dp,
                        when {
                            isSelected -> palette.workBright
                            assignedModeId != null -> accent.copy(alpha = 0.4f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        RoundedCornerShape(18.dp)
                    )
                    .clickable { jumpToPeriod(period) },
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${period.startDate.formatNumeric()} → ${period.endDate.formatNumeric()}",
                                    style = digitTextStyle(14, FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (isCurrent) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = palette.workContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.biweekly_this_period_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.workBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${PersianCalendarUtil.monthName(period.startDate.month)} تا ${PersianCalendarUtil.monthName(period.endDate.month)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = assignedModeId?.let { modeContainer(it) } ?: MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = modeName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (assignedShift != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (assignedShift == ShiftType.MORNING) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = if (assignedShift == ShiftType.MORNING) palette.restBright else palette.preShift,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(if (assignedShift == ShiftType.MORNING) R.string.shift_type_morning else R.string.shift_type_night),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (assignedShift == ShiftType.MORNING) palette.restBright else palette.preShift
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }

    editingRecord?.let { rec ->
        val jalali = PersianCalendarUtil.epochDayToJalali(rec.epochDay)
        val dateFormatted = "${jalali.year}/${jalali.month.toString().padStart(2, '0')}/${jalali.day.toString().padStart(2, '0')}"
        var editWorkMinutes by remember(rec.epochDay) { mutableIntStateOf(rec.workMinutes) }
        var editRestMinutes by remember(rec.epochDay) { mutableIntStateOf(rec.restMinutes) }
        var editShiftType by remember(rec.epochDay) { mutableStateOf(rec.shiftType) }

        AlertDialog(
            onDismissRequest = { editingRecord = null },
            title = {
                Text(
                    text = stringResource(R.string.edit_history_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.edit_history_date, dateFormatted),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShiftType.entries.forEach { type ->
                            val sel = editShiftType == type
                            val col = if (type == ShiftType.MORNING) palette.restBright else palette.preShift
                            val bg = if (sel) {
                                if (type == ShiftType.MORNING) palette.restContainer else palette.preShiftContainer
                            } else MaterialTheme.colorScheme.surfaceVariant
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editShiftType = type }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (type == ShiftType.MORNING) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime,
                                        contentDescription = null,
                                        tint = if (sel) col else palette.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(
                                        text = stringResource(if (type == ShiftType.MORNING) R.string.shift_type_morning else R.string.shift_type_night),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal),
                                        color = if (sel) col else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.work_minutes_label)}: $editWorkMinutes (${ShiftScheduleEngine.formatDurationShort(editWorkMinutes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.workBright
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { editWorkMinutes = (editWorkMinutes - 30).coerceAtLeast(0) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_work_minus_30")
                            ) { Text("-30", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { editWorkMinutes += 30 },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_work_plus_30")
                            ) { Text("+30", style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.rest_minutes_label)}: $editRestMinutes (${ShiftScheduleEngine.formatDurationShort(editRestMinutes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.restBright
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { editRestMinutes = (editRestMinutes - 15).coerceAtLeast(0) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_rest_minus_15")
                            ) { Text("-15", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { editRestMinutes += 15 },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_rest_plus_15")
                            ) { Text("+15", style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    TextButton(
                        onClick = {
                            onDeleteHistoryRecord(rec.epochDay)
                            editingRecord = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(text = stringResource(R.string.delete_record_btn), style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        val updated = rec.copy(
                            workMinutes = editWorkMinutes,
                            restMinutes = editRestMinutes,
                            shiftType = editShiftType
                        )
                        onUpdateHistoryRecord(updated)
                        editingRecord = null
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingRecord = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDailyRotationDialog) {
        DailyRotationEditDialog(
            currentSchedule = config.dailyRotationSchedule,
            modes = config.modes,
            palette = palette,
            onDismiss = { showDailyRotationDialog = false },
            onSave = { newSched ->
                onUpdateEntireDailyRotation(newSched)
                showDailyRotationDialog = false
            },
            onReset = {
                onResetDailyRotation()
                showDailyRotationDialog = false
            }
        )
    }

    editingNoteDayEpoch?.let { targetEpoch ->
        DayNoteEditDialog(
            epochDay = targetEpoch,
            initialNote = config.dayNotes[targetEpoch].orEmpty(),
            onDismiss = { editingNoteDayEpoch = null },
            onSave = { text ->
                onSetDayNote(targetEpoch, text)
                editingNoteDayEpoch = null
            },
            onDelete = {
                onSetDayNote(targetEpoch, null)
                editingNoteDayEpoch = null
            }
        )
    }
}

@Composable
private fun DayNoteEditDialog(
    epochDay: Long,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = ShiftTheme.palette
    var text by remember(epochDay) { mutableStateOf(initialNote) }
    val reasons = listOf(
        stringResource(R.string.day_note_reason_leave),
        stringResource(R.string.day_note_reason_sick),
        stringResource(R.string.day_note_reason_swap),
        stringResource(R.string.day_note_reason_overtime),
        stringResource(R.string.day_note_reason_mission),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.day_note_dialog_title))
                Text(
                    text = PersianCalendarUtil.formatReadableDate(epochDay),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.workBright
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.take(3).forEach { reason ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    if (text == reason) palette.preShift else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { text = reason },
                            shape = RoundedCornerShape(10.dp),
                            color = if (text == reason) palette.preShiftContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (text == reason) palette.preShift else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.drop(3).forEach { reason ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    1.dp,
                                    if (text == reason) palette.preShift else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { text = reason },
                            shape = RoundedCornerShape(10.dp),
                            color = if (text == reason) palette.preShiftContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (text == reason) palette.preShift else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 200) text = it },
                    label = { Text(stringResource(R.string.day_note_field_label)) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_note_text_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (initialNote.isNotBlank()) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("day_note_delete_button")
                    ) {
                        Text(stringResource(R.string.day_note_delete_btn), color = palette.shiftEnd)
                    }
                }
                Button(
                    onClick = { onSave(text) },
                    modifier = Modifier.testTag("day_note_save_button")
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun DailyRotationEditDialog(
    currentSchedule: List<Int>,
    modes: List<RestModeConfig>,
    palette: ShiftPalette,
    onDismiss: () -> Unit,
    onSave: (List<Int>) -> Unit,
    onReset: () -> Unit,
) {
    var workingSchedule by remember(currentSchedule) {
        mutableStateOf(if (currentSchedule.size == 7) currentSchedule else PersianCalendarUtil.DEFAULT_DAILY_ROTATION)
    }

    fun modeColor(modeId: Int): Color = when (modeId) {
        0 -> palette.workBright
        1 -> palette.restBright
        else -> palette.preShift
    }

    fun modeContainer(modeId: Int): Color = when (modeId) {
        0 -> palette.workContainer
        1 -> palette.restContainer
        else -> palette.preShiftContainer
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.daily_rotation_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.daily_rotation_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )

                // 7 Weekday rows
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PersianCalendarUtil.fullWeekdays.forEachIndexed { dow, dayName ->
                        val selectedMode = workingSchedule.getOrElse(dow) { dow % 3 }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (dow == 6) palette.shiftEnd else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (mId in 0..2) {
                                        val isSel = selectedMode == mId
                                        val color = modeColor(mId)
                                        val bg = if (isSel) modeContainer(mId) else MaterialTheme.colorScheme.surface
                                        val labelText = stringResource(
                                            when (mId) {
                                                0 -> R.string.mode_first_tiny
                                                1 -> R.string.mode_second_tiny
                                                else -> R.string.mode_third_tiny
                                            }
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = bg,
                                            border = androidx.compose.foundation.BorderStroke(
                                                width = if (isSel) 1.5.dp else 1.dp,
                                                color = if (isSel) color else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .clickable {
                                                    val next = workingSchedule.toMutableList().apply { set(dow, mId) }
                                                    workingSchedule = next
                                                }
                                                .testTag("dialog_day_${dow}_mode_$mId")
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = labelText,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = if (isSel) color else palette.textMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            workingSchedule = PersianCalendarUtil.DEFAULT_DAILY_ROTATION
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .testTag("preset_cyclic_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.preset_cyclic_123),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .testTag("preset_reset_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.daily_rotation_reset_btn),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onSave(workingSchedule) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_daily_rotation_dialog_btn")
            ) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ShiftTheme.palette.textMuted,
                maxLines = 1
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = digitTextStyle(15, FontWeight.Bold),
                    color = color,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isToday: Boolean,
    isFriday: Boolean,
    isSelectedPeriod: Boolean,
    hasNote: Boolean,
    assignedModeColor: Color?,
    assignedModeContainer: Color?,
    palette: ShiftPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isSelectedPeriod && assignedModeContainer != null -> assignedModeContainer
        isSelectedPeriod -> palette.workContainer.copy(alpha = 0.78f)
        assignedModeContainer != null -> assignedModeContainer.copy(alpha = 0.42f)
        else -> Color.Transparent
    }
    val borderColor = when {
        isToday -> palette.restBright
        isSelectedPeriod -> assignedModeColor ?: palette.workBright
        else -> Color.Transparent
    }
    val textColor = when {
        isSelectedPeriod && assignedModeColor != null -> assignedModeColor
        isToday -> palette.restBright
        isFriday -> palette.shiftEnd
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (isToday) 1.8.dp else if (isSelectedPeriod) 1.2.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (hasNote) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.preShift)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = dayNumber.toString(),
                    style = digitTextStyle(14, if (isToday || isSelectedPeriod) FontWeight.Bold else FontWeight.Medium),
                    color = textColor
                )
            }
            if (assignedModeColor != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(assignedModeColor)
                )
            }
        }
    }
}
