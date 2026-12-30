package com.example.domain

import com.example.model.AlertKind
import com.example.model.MidShiftScheduleOverride
import com.example.model.RestModeConfig
import com.example.model.ShiftBlock
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.model.ShiftTimelineSegment
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

object ShiftScheduleEngine {

    private const val MINUTES_PER_DAY = 24 * 60
    private const val SECONDS_PER_DAY = MINUTES_PER_DAY * 60

    fun currentShiftStartEpochMillis(config: ShiftConfig, nowMillis: Long): Long? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val secondOfDay = cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
        val startSecondsOfDay = (config.shiftStartHour * 60 + config.shiftStartMinute) * 60
        val shiftDurationSeconds = config.shiftDurationMinutes * 60
        val elapsedSeconds = ((secondOfDay - startSecondsOfDay) + SECONDS_PER_DAY) % SECONDS_PER_DAY
        if (elapsedSeconds >= shiftDurationSeconds) return null
        return nowMillis - elapsedSeconds * 1000L - cal.get(Calendar.MILLISECOND)
    }

    /**
     * Captures the elapsed portion of the currently running shift (from start up to now)
     * so future blocks can switch to a newly chosen work/rest cycle without rewriting past history.
     */
    fun createMidShiftOverride(
        config: ShiftConfig,
        nowMillis: Long,
        targetModeId: Int = config.activeModeId,
    ): MidShiftScheduleOverride? {
        val shiftStartMillis = currentShiftStartEpochMillis(config, nowMillis) ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val secondOfDay = cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
        val startSecondsOfDay = (config.shiftStartHour * 60 + config.shiftStartMinute) * 60
        val elapsedMinutes = (((secondOfDay - startSecondsOfDay) + SECONDS_PER_DAY) % SECONDS_PER_DAY) / 60
        val totalMinutes = config.shiftDurationMinutes
        if (elapsedMinutes !in 1 until totalMinutes) return null

        val currentTimeline = buildTimeline(config, config.activeMode, nowMillis)
        val prefix = currentTimeline.mapNotNull { block ->
            if (block.startOffsetMinutes >= elapsedMinutes) {
                null
            } else {
                val clippedEnd = minOf(block.endOffsetMinutes, elapsedMinutes)
                if (clippedEnd > block.startOffsetMinutes) {
                    ShiftTimelineSegment(
                        type = block.type,
                        startOffsetMinutes = block.startOffsetMinutes,
                        endOffsetMinutes = clippedEnd,
                    )
                } else {
                    null
                }
            }
        }
        if (prefix.isEmpty()) return null

        return MidShiftScheduleOverride(
            shiftStartEpochMillis = shiftStartMillis,
            modeId = targetModeId.coerceIn(0, 2),
            splitOffsetMinutes = elapsedMinutes,
            prefixBlocks = prefix,
        )
    }

    fun isOverrideActiveForShift(
        override: MidShiftScheduleOverride?,
        config: ShiftConfig,
        modeId: Int,
        nowMillis: Long?,
    ): Boolean {
        if (override == null || nowMillis == null) return false
        if (override.modeId != modeId) return false
        if (override.splitOffsetMinutes !in 1 until config.shiftDurationMinutes) return false
        if (override.prefixBlocks.isEmpty()) return false
        val shiftStartMillis = currentShiftStartEpochMillis(config, nowMillis) ?: return false
        return abs(shiftStartMillis - override.shiftStartEpochMillis) <= 2_000L
    }

    fun buildTimeline(
        config: ShiftConfig,
        mode: RestModeConfig = config.activeMode,
        nowMillis: Long? = null,
    ): List<ShiftBlock> {
        val totalMinutes = config.shiftDurationMinutes
        val startClock = config.shiftStartHour * 60 + config.shiftStartMinute
        val workMin = mode.workMinutes.coerceAtLeast(1)
        val restMin = mode.restMinutes.coerceAtLeast(1)
        val cycleMin = workMin + restMin
        val effectiveOffset = ((mode.startOffsetMinutes % cycleMin) + cycleMin) % cycleMin

        val blocks = mutableListOf<ShiftBlock>()
        var cursor = 0
        var idx = 0
        val activeOverride = config.midShiftOverride?.takeIf {
            isOverrideActiveForShift(it, config, mode.id, nowMillis)
        }
        val suffixOrigin = if (activeOverride != null) {
            activeOverride.prefixBlocks.forEach { seg ->
                val safeStart = seg.startOffsetMinutes.coerceIn(0, activeOverride.splitOffsetMinutes)
                val safeEnd = seg.endOffsetMinutes.coerceIn(safeStart, activeOverride.splitOffsetMinutes)
                if (safeEnd > safeStart) {
                    blocks += ShiftBlock(
                        index = idx++,
                        type = if (seg.type == ShiftPhaseType.REST) ShiftPhaseType.REST else ShiftPhaseType.WORK,
                        startOffsetMinutes = safeStart,
                        endOffsetMinutes = safeEnd,
                        startClockMinutes = (startClock + safeStart) % MINUTES_PER_DAY,
                        endClockMinutes = (startClock + safeEnd) % MINUTES_PER_DAY,
                    )
                }
            }
            cursor = activeOverride.splitOffsetMinutes.coerceIn(0, totalMinutes)
            cursor
        } else {
            0
        }

        while (cursor < totalMinutes) {
            val cyclePos = ((cursor - suffixOrigin) + effectiveOffset) % cycleMin
            val isWork = cyclePos < workMin
            val remainingInSegment = if (isWork) {
                workMin - cyclePos
            } else {
                cycleMin - cyclePos
            }
            val blockLength = minOf(remainingInSegment, totalMinutes - cursor)
            val endCursor = cursor + blockLength

            blocks += ShiftBlock(
                index = idx++,
                type = if (isWork) ShiftPhaseType.WORK else ShiftPhaseType.REST,
                startOffsetMinutes = cursor,
                endOffsetMinutes = endCursor,
                startClockMinutes = (startClock + cursor) % MINUTES_PER_DAY,
                endClockMinutes = (startClock + endCursor) % MINUTES_PER_DAY,
            )
            cursor = endCursor
        }
        return blocks
    }

    /** Short readable summary of the opening work/rest sequence, e.g. "30m استراحت ← 60m کار". */
    fun describeStartPattern(config: ShiftConfig, mode: RestModeConfig): String {
        val sampleBlocks = buildTimeline(config, mode).take(3)
        if (sampleBlocks.isEmpty()) return "${mode.workMinutes}m / ${mode.restMinutes}m"
        return sampleBlocks.joinToString(" ← ") { block ->
            val label = if (block.type == ShiftPhaseType.WORK) "کار" else "استراحت"
            "${block.durationMinutes}m $label"
        }
    }

    /** Exact opening block (WORK or REST) and its length in minutes for a mode config. */
    data class OpeningSegment(
        val phase: ShiftPhaseType,
        val durationMinutes: Int,
    )

    fun getOpeningSegment(mode: RestModeConfig): OpeningSegment {
        val workMin = mode.workMinutes.coerceAtLeast(1)
        val restMin = mode.restMinutes.coerceAtLeast(1)
        val cycleMin = workMin + restMin
        val effectiveOffset = ((mode.startOffsetMinutes % cycleMin) + cycleMin) % cycleMin
        return if (effectiveOffset < workMin) {
            OpeningSegment(
                phase = ShiftPhaseType.WORK,
                durationMinutes = (workMin - effectiveOffset).coerceIn(1, workMin),
            )
        } else {
            OpeningSegment(
                phase = ShiftPhaseType.REST,
                durationMinutes = (cycleMin - effectiveOffset).coerceIn(1, restMin),
            )
        }
    }

    /** Converts a human-friendly (startPhase, openingDurationMinutes) pair into the internal cycle offset. */
    fun computeOffsetForOpening(
        workMinutes: Int,
        restMinutes: Int,
        startPhase: ShiftPhaseType,
        openingDurationMinutes: Int,
    ): Int {
        val workMin = workMinutes.coerceAtLeast(1)
        val restMin = restMinutes.coerceAtLeast(1)
        return if (startPhase == ShiftPhaseType.REST) {
            val safeRestOpening = openingDurationMinutes.coerceIn(1, restMin)
            workMin + (restMin - safeRestOpening)
        } else {
            val safeWorkOpening = openingDurationMinutes.coerceIn(1, workMin)
            workMin - safeWorkOpening
        }
    }

    /**
     * Smart staggered offset for each of the 3 rest groups:
     * - Mode 0 (استراحت اول): opens with [firstRestMinutes] (30 or 60 min, clamped to restMinutes), then regular work/rest.
     * - Mode 1 (استراحت دوم): opens with half-work (or matching 30m when rest >= 30 on 60/xx) before first rest.
     * - Mode 2 (استراحت سوم): opens with a full work block before first rest.
     */
    fun computeSmartOffset(
        modeId: Int,
        workMinutes: Int,
        restMinutes: Int,
        firstRestMinutes: Int,
    ): Int {
        val workMin = workMinutes.coerceAtLeast(1)
        val restMin = restMinutes.coerceAtLeast(1)
        return when (modeId) {
            0 -> {
                val targetFirstRest = firstRestMinutes.coerceIn(1, restMin)
                computeOffsetForOpening(workMin, restMin, ShiftPhaseType.REST, targetFirstRest)
            }
            1 -> {
                val openingWork = (workMin / 2).coerceIn(1, workMin)
                computeOffsetForOpening(workMin, restMin, ShiftPhaseType.WORK, openingWork)
            }
            else -> 0
        }
    }

    /** Smartly adjusts work/rest across all 3 modes when user picks 30m or 60m for First Rest. */
    fun resolveSmartCycleForFirstRest(
        currentWorkMinutes: Int,
        currentRestMinutes: Int,
        requestedFirstRestMinutes: Int,
    ): Pair<Int, Int> {
        val targetFirstRest = if (requestedFirstRestMinutes >= 45) 60 else 30
        val safeWork = currentWorkMinutes.coerceIn(1, 240)
        val safeRest = currentRestMinutes.coerceIn(1, 180)
        return if (targetFirstRest == 60 && safeRest < 60) {
            // Promote cycle smartly so a full 60m opening rest is actually balanced (e.g., 60/30 -> 60/60)
            maxOf(safeWork, 60) to 60
        } else {
            safeWork to safeRest
        }
    }

    fun smartSyncModes(
        modes: List<RestModeConfig>,
        workMinutes: Int,
        restMinutes: Int,
        firstRestMinutes: Int,
        editedId: Int? = null,
        editedName: String? = null,
    ): List<RestModeConfig> {
        val safeWork = workMinutes.coerceIn(1, 240)
        val safeRest = restMinutes.coerceIn(1, 180)
        val safeFirstRest = if (firstRestMinutes >= 45) 60 else 30
        return modes.map { mode ->
            mode.copy(
                name = if (mode.id == editedId && editedName != null) editedName else mode.name,
                workMinutes = safeWork,
                restMinutes = safeRest,
                startOffsetMinutes = computeSmartOffset(mode.id, safeWork, safeRest, safeFirstRest),
            )
        }
    }

    data class ComparisonRow(
        val startOffsetMinutes: Int,
        val endOffsetMinutes: Int,
        val startClockMinutes: Int,
        val endClockMinutes: Int,
        /** Phase for each of the 3 modes (index 0, 1, 2) */
        val modePhases: List<ShiftPhaseType>,
    )

    data class ComparisonTable(
        val rows: List<ComparisonRow>,
        val workMinutesPerMode: List<Int>,
        val restMinutesPerMode: List<Int>,
    )

    /**
     * Builds a unified side-by-side table showing Work/Rest status across all 3 modes
     * for every exact time segment from shift start to shift end.
     */
    fun buildComparisonTable(config: ShiftConfig): ComparisonTable {
        val totalMinutes = config.shiftDurationMinutes
        val startClock = config.shiftStartHour * 60 + config.shiftStartMinute
        val timelines = config.modes.map { buildTimeline(config, it) }

        val boundaries = sortedSetOf(0, totalMinutes)
        timelines.forEach { list ->
            list.forEach { block ->
                boundaries.add(block.startOffsetMinutes.coerceIn(0, totalMinutes))
                boundaries.add(block.endOffsetMinutes.coerceIn(0, totalMinutes))
            }
        }
        val sortedBounds = boundaries.toList()
        val rows = ArrayList<ComparisonRow>(sortedBounds.size)

        for (i in 0 until sortedBounds.size - 1) {
            val s = sortedBounds[i]
            val e = sortedBounds[i + 1]
            if (e <= s) continue
            val phases = timelines.map { list ->
                list.firstOrNull { s >= it.startOffsetMinutes && s < it.endOffsetMinutes }?.type
                    ?: ShiftPhaseType.WORK
            }
            rows += ComparisonRow(
                startOffsetMinutes = s,
                endOffsetMinutes = e,
                startClockMinutes = (startClock + s) % MINUTES_PER_DAY,
                endClockMinutes = (startClock + e) % MINUTES_PER_DAY,
                modePhases = phases,
            )
        }

        val workTotals = timelines.map { list ->
            list.filter { it.type == ShiftPhaseType.WORK }.sumOf { it.durationMinutes }
        }
        val restTotals = timelines.map { list ->
            list.filter { it.type == ShiftPhaseType.REST }.sumOf { it.durationMinutes }
        }

        return ComparisonTable(
            rows = rows,
            workMinutesPerMode = workTotals,
            restMinutesPerMode = restTotals,
        )
    }

    fun evaluate(config: ShiftConfig, nowMillis: Long = System.currentTimeMillis()): ShiftRuntimeState {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val secondOfDay = hour * 3600 + minute * 60 + second

        val startSecondsOfDay = (config.shiftStartHour * 60 + config.shiftStartMinute) * 60
        val shiftDurationSeconds = config.shiftDurationMinutes * 60
        val timeline = buildTimeline(config, config.activeMode, nowMillis)
        val activeSplitOffset = config.midShiftOverride?.takeIf {
            isOverrideActiveForShift(it, config, config.activeMode.id, nowMillis)
        }?.splitOffsetMinutes

        val totalWorkMinutes = timeline.filter { it.type == ShiftPhaseType.WORK }.sumOf { it.durationMinutes }
        val totalRestMinutes = timeline.filter { it.type == ShiftPhaseType.REST }.sumOf { it.durationMinutes }

        // Distance from shift start wrapped inside 24h
        val elapsedSinceStartSeconds =
            ((secondOfDay - startSecondsOfDay) + SECONDS_PER_DAY) % SECONDS_PER_DAY

        val isInsideShift = elapsedSinceStartSeconds < shiftDurationSeconds

        if (isInsideShift) {
            val elapsedMinutes = elapsedSinceStartSeconds / 60
            val currentBlock = timeline.firstOrNull {
                elapsedMinutes >= it.startOffsetMinutes && elapsedMinutes < it.endOffsetMinutes
            } ?: timeline.lastOrNull()

            val nextBlock = currentBlock?.let { cur ->
                timeline.getOrNull(cur.index + 1)
            }

            val blockStartSeconds = (currentBlock?.startOffsetMinutes ?: 0) * 60
            val blockEndSeconds = (currentBlock?.endOffsetMinutes ?: config.shiftDurationMinutes) * 60
            val blockDurationSeconds = (blockEndSeconds - blockStartSeconds).coerceAtLeast(1)

            val remainingPhaseSeconds = (blockEndSeconds - elapsedSinceStartSeconds).coerceAtLeast(0)
            val remainingShiftSeconds = (shiftDurationSeconds - elapsedSinceStartSeconds).coerceAtLeast(0)
            val currentBlockProgress =
                ((elapsedSinceStartSeconds - blockStartSeconds).toFloat() / blockDurationSeconds.toFloat())
                    .coerceIn(0f, 1f)
            val shiftProgress =
                (elapsedSinceStartSeconds.toFloat() / shiftDurationSeconds.toFloat()).coerceIn(0f, 1f)

            val nextAlertKind = when (nextBlock?.type) {
                ShiftPhaseType.WORK -> AlertKind.WORK_START
                ShiftPhaseType.REST -> AlertKind.REST_START
                else -> AlertKind.SHIFT_END
            }
            val nextTransitionMillis =
                nowMillis + remainingPhaseSeconds * 1000L - cal.get(Calendar.MILLISECOND)

            return ShiftRuntimeState(
                currentHour = hour,
                currentMinute = minute,
                currentSecond = second,
                currentSecondOfDay = secondOfDay,
                phase = currentBlock?.type ?: ShiftPhaseType.WORK,
                currentBlock = currentBlock,
                nextBlock = nextBlock,
                remainingPhaseSeconds = remainingPhaseSeconds,
                remainingShiftSeconds = remainingShiftSeconds,
                secondsUntilShiftStart = 0,
                currentBlockProgress = currentBlockProgress,
                shiftProgress = shiftProgress,
                totalWorkMinutes = totalWorkMinutes,
                totalRestMinutes = totalRestMinutes,
                timeline = timeline,
                nextTransitionClockMinutes = currentBlock?.endClockMinutes,
                nextTransitionEpochMillis = nextTransitionMillis,
                nextTransitionAlertKind = nextAlertKind,
                activeSplitOffsetMinutes = activeSplitOffset,
            )
        } else {
            val secondsUntilStart =
                ((startSecondsOfDay - secondOfDay) + SECONDS_PER_DAY) % SECONDS_PER_DAY
            val firstBlock = timeline.firstOrNull()
            val startAlertKind = if (firstBlock?.type == ShiftPhaseType.REST) {
                AlertKind.REST_START
            } else {
                AlertKind.WORK_START
            }
            val nextTransitionMillis =
                nowMillis + secondsUntilStart * 1000L - cal.get(Calendar.MILLISECOND)

            return ShiftRuntimeState(
                currentHour = hour,
                currentMinute = minute,
                currentSecond = second,
                currentSecondOfDay = secondOfDay,
                phase = ShiftPhaseType.BEFORE_SHIFT,
                currentBlock = null,
                nextBlock = firstBlock,
                remainingPhaseSeconds = secondsUntilStart,
                remainingShiftSeconds = shiftDurationSeconds,
                secondsUntilShiftStart = secondsUntilStart,
                currentBlockProgress = 0f,
                shiftProgress = 0f,
                totalWorkMinutes = totalWorkMinutes,
                totalRestMinutes = totalRestMinutes,
                timeline = timeline,
                nextTransitionClockMinutes = config.shiftStartHour * 60 + config.shiftStartMinute,
                nextTransitionEpochMillis = nextTransitionMillis,
                nextTransitionAlertKind = startAlertKind,
                activeSplitOffsetMinutes = activeSplitOffset,
            )
        }
    }

    /** Returns phase type at any arbitrary minute-of-day (0..1439) for painting the 12h clock face. */
    fun phaseAtClockMinute(config: ShiftConfig, timeline: List<ShiftBlock>, clockMinute: Int): ShiftPhaseType {
        val norm = ((clockMinute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val startClock = config.shiftStartHour * 60 + config.shiftStartMinute
        val offset = ((norm - startClock) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        if (offset >= config.shiftDurationMinutes) return ShiftPhaseType.BEFORE_SHIFT
        return timeline.firstOrNull { offset >= it.startOffsetMinutes && offset < it.endOffsetMinutes }?.type
            ?: ShiftPhaseType.BEFORE_SHIFT
    }

    fun formatClockHHMMSS(hour: Int, minute: Int, second: Int): String =
        String.format(Locale.US, "%02d:%02d:%02d", hour, minute, second)

    fun formatClockHHMM(totalMinutes: Int): String {
        val norm = ((totalMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val h = norm / 60
        val m = norm % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatClockHHMM(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour, minute)

    fun formatCountdown(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationShort(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceAtLeast(0)
        val h = clamped / 60
        val m = clamped % 60
        return when {
            h > 0 && m > 0 -> String.format(Locale.US, "%dh %02dm", h, m)
            h > 0 -> String.format(Locale.US, "%dh", h)
            else -> String.format(Locale.US, "%dm", m)
        }
    }
}
