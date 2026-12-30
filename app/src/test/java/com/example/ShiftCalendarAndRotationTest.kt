package com.example

import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType
import org.junit.Assert.assertEquals
import org.junit.Test

class ShiftCalendarAndRotationTest {

    @Test
    fun jalaliConversion_matchesKnownDates() {
        val nowruzEpoch = PersianCalendarUtil.epochDayFromGregorian(2026, 3, 21)
        val nowruz = PersianCalendarUtil.epochDayToJalali(nowruzEpoch)
        assertEquals(1405, nowruz.year)
        assertEquals(1, nowruz.month)
        assertEquals(1, nowruz.day)
        assertEquals(0, PersianCalendarUtil.dayOfWeekIndex(nowruzEpoch)) // Saturday (شنبه)

        val todayEpoch = PersianCalendarUtil.epochDayFromGregorian(2026, 12, 23)
        val today = PersianCalendarUtil.epochDayToJalali(todayEpoch)
        assertEquals(1405, today.year)
        assertEquals(10, today.month)
        assertEquals(2, today.day)
        assertEquals(4, PersianCalendarUtil.dayOfWeekIndex(todayEpoch)) // Wednesday (چهارشنبه)

        val period = PersianCalendarUtil.twoWeekPeriodStartingAt(todayEpoch)
        assertEquals(13L, period.endEpochDay - period.startEpochDay)
        assertEquals(0, PersianCalendarUtil.dayOfWeekIndex(period.startEpochDay))

        // Shifting by +1 week slides start by 7 days while preserving the 14-day highlighted span
        val nextWeekPeriod = PersianCalendarUtil.shiftByWeeks(period, 1)
        assertEquals(period.startEpochDay + 7L, nextWeekPeriod.startEpochDay)
        assertEquals(13L, nextWeekPeriod.endEpochDay - nextWeekPeriod.startEpochDay)

        // Assigning a mode to week N covers days in BOTH week N and week N+1
        val assignments = mapOf(nextWeekPeriod.startEpochDay to 1)
        assertEquals(1, PersianCalendarUtil.assignedModeForDay(assignments, nextWeekPeriod.startEpochDay)?.second)
        assertEquals(1, PersianCalendarUtil.assignedModeForDay(assignments, nextWeekPeriod.startEpochDay + 10L)?.second)
    }

    @Test
    fun threeRestModes_followExactStaggeredOrder() {
        val cfg = ShiftConfig(shiftStartHour = 8, shiftStartMinute = 0, shiftEndHour = 14, shiftEndMinute = 0)

        // استراحت اول: 30m Rest, 60m Work, 30m Rest, 60m Work
        val m1 = ShiftScheduleEngine.buildTimeline(cfg, cfg.modes[0]).take(4)
        assertEquals(
            listOf(
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
            ),
            m1.map { it.type to it.durationMinutes }
        )

        // استراحت دوم: 30m Work, 30m Rest, 60m Work, 30m Rest, 60m Work
        val m2 = ShiftScheduleEngine.buildTimeline(cfg, cfg.modes[1]).take(5)
        assertEquals(
            listOf(
                ShiftPhaseType.WORK to 30,
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
            ),
            m2.map { it.type to it.durationMinutes }
        )

        // استراحت سوم: 60m Work, 30m Rest, 60m Work, 30m Rest
        val m3 = ShiftScheduleEngine.buildTimeline(cfg, cfg.modes[2]).take(4)
        assertEquals(
            listOf(
                ShiftPhaseType.WORK to 60,
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
                ShiftPhaseType.REST to 30,
            ),
            m3.map { it.type to it.durationMinutes }
        )
    }

    @Test
    fun morningAndNightDefaults_andComparisonTable_areAccurate() {
        val morning = ShiftConfig()
        assertEquals(5, morning.shiftStartHour)
        assertEquals(30, morning.shiftStartMinute)
        assertEquals(17, morning.shiftEndHour)
        assertEquals(0, morning.shiftEndMinute)
        assertEquals(690, morning.shiftDurationMinutes)

        val table = ShiftScheduleEngine.buildComparisonTable(morning)
        assertEquals(23, table.rows.size) // 690 / 30 = 23 half-hour slots
        // First slot 05:30-06:00: Mode1=REST, Mode2=WORK, Mode3=WORK
        assertEquals(
            listOf(ShiftPhaseType.REST, ShiftPhaseType.WORK, ShiftPhaseType.WORK),
            table.rows[0].modePhases
        )
        // Second slot 06:00-06:30: Mode1=WORK, Mode2=REST, Mode3=WORK
        assertEquals(
            listOf(ShiftPhaseType.WORK, ShiftPhaseType.REST, ShiftPhaseType.WORK),
            table.rows[1].modePhases
        )
        // Third slot 06:30-07:00: Mode1=WORK, Mode2=WORK, Mode3=REST
        assertEquals(
            listOf(ShiftPhaseType.WORK, ShiftPhaseType.WORK, ShiftPhaseType.REST),
            table.rows[2].modePhases
        )

        val night = ShiftConfig(shiftStartHour = 17, shiftStartMinute = 0, shiftEndHour = 5, shiftEndMinute = 30)
        assertEquals(true, night.isOvernight)
        assertEquals(750, night.shiftDurationMinutes) // 12h 30m overnight
    }

    @Test
    fun dailyRotatingShift_cyclesEveryDayAcrossIranianWeek() {
        // 1405-01-01 (2026-03-21) is Saturday (شنبه)
        val saturday = PersianCalendarUtil.epochDayFromGregorian(2026, 3, 21)
        val expectedModes = listOf(0, 1, 2, 0, 1, 2, 0) // Sat..Fri
        val actualModes = (0L..6L).map { offset ->
            PersianCalendarUtil.assignedModeForDay(emptyMap(), saturday + offset)?.second
        }
        assertEquals(expectedModes, actualModes)

        // Explicit assignment still overrides daily fallback
        val explicit = mapOf(saturday to 2)
        assertEquals(2, PersianCalendarUtil.assignedModeForDay(explicit, saturday)?.second)
        assertEquals(2, PersianCalendarUtil.assignedModeForDay(explicit, saturday + 1L)?.second)
    }

    @Test
    fun smartFirstRest_30And60_adjustsWorkRestAndTimeline() {
        val base = ShiftConfig(shiftStartHour = 6, shiftStartMinute = 0, shiftEndHour = 18, shiftEndMinute = 0)

        // 1) Selecting 60m First Rest on 60/30 smartly promotes cycle to 60/60
        val (promotedW, promotedR) = ShiftScheduleEngine.resolveSmartCycleForFirstRest(60, 30, 60)
        assertEquals(60 to 60, promotedW to promotedR)
        val modes60 = ShiftScheduleEngine.smartSyncModes(base.modes, promotedW, promotedR, firstRestMinutes = 60)
        assertEquals(
            listOf(ShiftPhaseType.REST to 60, ShiftPhaseType.WORK to 60, ShiftPhaseType.REST to 60),
            ShiftScheduleEngine.buildTimeline(base, modes60[0]).take(3).map { it.type to it.durationMinutes }
        )
        assertEquals(
            listOf(ShiftPhaseType.WORK to 30, ShiftPhaseType.REST to 60, ShiftPhaseType.WORK to 60),
            ShiftScheduleEngine.buildTimeline(base, modes60[1]).take(3).map { it.type to it.durationMinutes }
        )

        // 2) Selecting 30m First Rest on 60/60 keeps 60/60 and starts Mode 0 with 30m rest
        val (keptW, keptR) = ShiftScheduleEngine.resolveSmartCycleForFirstRest(60, 60, 30)
        assertEquals(60 to 60, keptW to keptR)
        val modes30on60 = ShiftScheduleEngine.smartSyncModes(base.modes, keptW, keptR, firstRestMinutes = 30)
        assertEquals(
            listOf(ShiftPhaseType.REST to 30, ShiftPhaseType.WORK to 60, ShiftPhaseType.REST to 60),
            ShiftScheduleEngine.buildTimeline(base, modes30on60[0]).take(3).map { it.type to it.durationMinutes }
        )

        // 3) Selecting 30m or 60m on 135/135 keeps 135/135 and adjusts opening rest cleanly
        val modes135_60 = ShiftScheduleEngine.smartSyncModes(base.modes, 135, 135, firstRestMinutes = 60)
        assertEquals(
            ShiftScheduleEngine.OpeningSegment(ShiftPhaseType.REST, 60),
            ShiftScheduleEngine.getOpeningSegment(modes135_60[0])
        )
        val modes135_30 = ShiftScheduleEngine.smartSyncModes(base.modes, 135, 135, firstRestMinutes = 30)
        assertEquals(
            ShiftScheduleEngine.OpeningSegment(ShiftPhaseType.REST, 30),
            ShiftScheduleEngine.getOpeningSegment(modes135_30[0])
        )
    }

    @Test
    fun manualOpeningSegment_roundTripsAndPreservesPhaseWhenResizing() {
        val base = ShiftConfig(shiftStartHour = 6, shiftStartMinute = 0, shiftEndHour = 18, shiftEndMinute = 0)

        // Start with 45m work on 60/30 -> offset 15
        val workOffset = ShiftScheduleEngine.computeOffsetForOpening(60, 30, ShiftPhaseType.WORK, 45)
        assertEquals(15, workOffset)
        val workMode = base.modes[0].copy(startOffsetMinutes = workOffset)
        assertEquals(
            ShiftScheduleEngine.OpeningSegment(ShiftPhaseType.WORK, 45),
            ShiftScheduleEngine.getOpeningSegment(workMode)
        )

        // Start with 20m rest on 60/30 -> offset 70
        val restOffset = ShiftScheduleEngine.computeOffsetForOpening(60, 30, ShiftPhaseType.REST, 20)
        assertEquals(70, restOffset)
        val restMode = base.modes[0].copy(startOffsetMinutes = restOffset)
        assertEquals(
            ShiftScheduleEngine.OpeningSegment(ShiftPhaseType.REST, 20),
            ShiftScheduleEngine.getOpeningSegment(restMode)
        )

        // Shrinking rest to 15m preserves REST phase and clamps opening duration to 15m (no phase flip!)
        val resizedOffset = ShiftScheduleEngine.computeOffsetForOpening(60, 15, ShiftPhaseType.REST, 20)
        val resizedMode = restMode.copy(restMinutes = 15, startOffsetMinutes = resizedOffset)
        assertEquals(
            ShiftScheduleEngine.OpeningSegment(ShiftPhaseType.REST, 15),
            ShiftScheduleEngine.getOpeningSegment(resizedMode)
        )
    }

    @Test
    fun midShiftOverride_morningShift_freezesPrefixAndReschedulesRemaining() {
        val base = ShiftConfig(
            shiftStartHour = 6,
            shiftStartMinute = 0,
            shiftEndHour = 12,
            shiftEndMinute = 0,
            activeModeId = 0,
        )
        // 07:30 -> 90 minutes into shift (06:00-06:30 REST, 06:30-07:30 WORK)
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 7, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis

        val override = ShiftScheduleEngine.createMidShiftOverride(base, nowMillis, targetModeId = 0)!!
        assertEquals(90, override.splitOffsetMinutes)
        assertEquals(
            listOf(
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
            ),
            override.prefixBlocks.map { it.type to (it.endOffsetMinutes - it.startOffsetMinutes) }
        )

        // Switch active mode to 45/45 starting with work (offset 0) from 07:30 onward
        val updatedModes = base.modes.map { mode ->
            if (mode.id == 0) mode.copy(workMinutes = 45, restMinutes = 45, startOffsetMinutes = 0) else mode
        }
        val updatedCfg = base.copy(modes = updatedModes, midShiftOverride = override)

        val splitTimeline = ShiftScheduleEngine.buildTimeline(updatedCfg, updatedCfg.activeMode, nowMillis)
        assertEquals(
            listOf(
                ShiftPhaseType.REST to 30,
                ShiftPhaseType.WORK to 60,
                ShiftPhaseType.WORK to 45,
                ShiftPhaseType.REST to 45,
            ),
            splitTimeline.take(4).map { it.type to it.durationMinutes }
        )
        assertEquals(base.shiftDurationMinutes, splitTimeline.sumOf { it.durationMinutes })
        assertEquals(90, ShiftScheduleEngine.evaluate(updatedCfg, nowMillis).activeSplitOffsetMinutes)

        // Comparison table / full-shift call (nowMillis = null) ignores mid-shift override
        val fullTimeline = ShiftScheduleEngine.buildTimeline(updatedCfg, updatedCfg.activeMode)
        assertEquals(ShiftPhaseType.WORK to 45, fullTimeline.first().let { it.type to it.durationMinutes })

        // Different modeId ignores the override
        val otherModeTimeline = ShiftScheduleEngine.buildTimeline(updatedCfg, updatedCfg.modes[1], nowMillis)
        assertEquals(ShiftPhaseType.WORK to 30, otherModeTimeline.first().let { it.type to it.durationMinutes })
        assertEquals(null, ShiftScheduleEngine.evaluate(updatedCfg.copy(activeModeId = 1), nowMillis).activeSplitOffsetMinutes)

        // Next day shift ignores previous day's override
        val nextDayMillis = nowMillis + 24L * 60L * 60L * 1000L
        val nextDayTimeline = ShiftScheduleEngine.buildTimeline(updatedCfg, updatedCfg.activeMode, nextDayMillis)
        assertEquals(ShiftPhaseType.WORK to 45, nextDayTimeline.first().let { it.type to it.durationMinutes })
        assertEquals(null, ShiftScheduleEngine.evaluate(updatedCfg, nextDayMillis).activeSplitOffsetMinutes)
    }

    @Test
    fun midShiftOverride_overnightAndStackedChanges_preserveFullHistory() {
        val night = ShiftConfig(
            shiftStartHour = 20,
            shiftStartMinute = 0,
            shiftEndHour = 4,
            shiftEndMinute = 0,
            activeModeId = 0,
        )
        // First edit at 21:00 (60m into overnight shift: 30m REST, 30m WORK elapsed)
        val firstCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 21, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val firstOverride = ShiftScheduleEngine.createMidShiftOverride(night, firstCal.timeInMillis)!!
        assertEquals(60, firstOverride.splitOffsetMinutes)

        val afterFirstModes = night.modes.map { mode ->
            if (mode.id == 0) mode.copy(workMinutes = 60, restMinutes = 60, startOffsetMinutes = 0) else mode
        }
        val afterFirstCfg = night.copy(modes = afterFirstModes, midShiftOverride = firstOverride)

        // Second edit at 01:00 next morning (300m into overnight shift)
        val secondCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 30, 1, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val secondOverride = ShiftScheduleEngine.createMidShiftOverride(afterFirstCfg, secondCal.timeInMillis)!!
        assertEquals(300, secondOverride.splitOffsetMinutes)
        assertEquals(
            firstOverride.prefixBlocks,
            secondOverride.prefixBlocks.take(firstOverride.prefixBlocks.size)
        )

        val finalModes = afterFirstCfg.modes.map { mode ->
            if (mode.id == 0) mode.copy(workMinutes = 30, restMinutes = 30, startOffsetMinutes = 30) else mode
        }
        val finalCfg = afterFirstCfg.copy(modes = finalModes, midShiftOverride = secondOverride)
        val finalTimeline = ShiftScheduleEngine.buildTimeline(finalCfg, finalCfg.activeMode, secondCal.timeInMillis)
        assertEquals(night.shiftDurationMinutes, finalTimeline.sumOf { it.durationMinutes })
        assertEquals(ShiftPhaseType.REST to 30, finalTimeline.first { it.startOffsetMinutes == 300 }.let { it.type to it.durationMinutes })
    }
}
