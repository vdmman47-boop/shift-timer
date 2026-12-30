package com.example.domain

import java.util.Calendar
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun formatNumeric(): String = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)

    fun formatShortNumeric(): String = String.format(Locale.US, "%02d/%02d", month, day)
}

data class BiweeklyPeriod(
    val startEpochDay: Long,
    val endEpochDay: Long,
    val startDate: JalaliDate,
    val endDate: JalaliDate,
)

/**
 * Pure Kotlin Solar Hijri (Jalali / Shamsi) calendar converter based on the Borkowski algorithm.
 * Works identically on Android API 24+ with zero external dependencies.
 */
object PersianCalendarUtil {

    val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    // Iranian week order: Saturday (شنبه) = index 0 .. Friday (جمعه) = index 6
    val shortWeekdays = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    val fullWeekdays = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    private const val MILLIS_PER_DAY = 86_400_000L

    // Anchor: Gregorian 2026-03-21 (epochDay) = Jalali 1405-01-01 (Saturday)
    // We use exact Gregorian <-> JDN conversion with local-date integer math to avoid timezone drift.
    fun epochDayFromGregorian(year: Int, month: Int, day: Int): Long {
        val jdn = g2d(year, month, day)
        // Unix epoch 1970-01-01 is JDN 2440588
        return (jdn - 2440588).toLong()
    }

    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return epochDayFromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochDayToJalali(epochDay: Long): JalaliDate {
        val jdn = (epochDay + 2440588L).toInt()
        return d2j(jdn)
    }

    fun jalaliToEpochDay(year: Int, month: Int, day: Int): Long {
        return (j2d(year, month, day) - 2440588).toLong()
    }

    fun jalaliToEpochDay(date: JalaliDate): Long = jalaliToEpochDay(date.year, date.month, date.day)

    fun todayJalali(nowMillis: Long = System.currentTimeMillis()): JalaliDate =
        epochDayToJalali(todayEpochDay(nowMillis))

    /** Returns 0 for Saturday (شنبه) through 6 for Friday (جمعه). */
    fun dayOfWeekIndex(epochDay: Long): Int {
        // 1970-01-01 (epochDay 0) was Thursday -> index 5 in Sat=0..Fri=6
        return (((epochDay + 5L) % 7L) + 7L).toInt() % 7
    }

    fun weekdayName(epochDay: Long): String = fullWeekdays[dayOfWeekIndex(epochDay)]

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    fun isLeapJalaliYear(year: Int): Boolean = jalCalLeap(year) == 0

    fun daysInJalaliMonth(year: Int, month: Int): Int = when {
        month <= 6 -> 31
        month <= 11 -> 30
        isLeapJalaliYear(year) -> 30
        else -> 29
    }

    /** Returns the Saturday (شنبه) epochDay starting the week that contains [epochDay]. */
    fun weekStartEpochDay(epochDay: Long): Long = epochDay - dayOfWeekIndex(epochDay)

    /**
     * Returns a 14-day (2-week) period starting on the Saturday (شنبه) of [epochDay]'s week
     * and ending on the second Friday (13 days later).
     */
    fun twoWeekPeriodStartingAt(epochDay: Long): BiweeklyPeriod {
        val start = weekStartEpochDay(epochDay)
        val end = start + 13L
        return BiweeklyPeriod(
            startEpochDay = start,
            endEpochDay = end,
            startDate = epochDayToJalali(start),
            endDate = epochDayToJalali(end),
        )
    }

    /** Alias kept for compatibility — selects the 14-day span starting from [epochDay]'s Saturday. */
    fun biweeklyPeriodFor(epochDay: Long): BiweeklyPeriod = twoWeekPeriodStartingAt(epochDay)

    /** Shifts a 14-day period week-by-week (7 days per step) while keeping its 14-day width. */
    fun shiftByWeeks(period: BiweeklyPeriod, deltaWeeks: Int): BiweeklyPeriod {
        val newStart = period.startEpochDay + deltaWeeks * 7L
        val newEnd = newStart + 13L
        return BiweeklyPeriod(
            startEpochDay = newStart,
            endEpochDay = newEnd,
            startDate = epochDayToJalali(newStart),
            endDate = epochDayToJalali(newEnd),
        )
    }

    /** Shifts a 14-day period in full 2-week (14-day) steps. */
    fun shiftBiweeklyPeriod(period: BiweeklyPeriod, deltaPeriods: Int): BiweeklyPeriod {
        val newStart = period.startEpochDay + deltaPeriods * 14L
        val newEnd = newStart + 13L
        return BiweeklyPeriod(
            startEpochDay = newStart,
            endEpochDay = newEnd,
            startDate = epochDayToJalali(newStart),
            endDate = epochDayToJalali(newEnd),
        )
    }

    /**
     * Default daily rest mode sequence for the 7 Iranian weekdays (Saturday..Friday):
     * Sat=0 (اول), Sun=1 (دوم), Mon=2 (سوم), Tue=0 (اول), Wed=1 (دوم), Thu=2 (سوم), Fri=0 (اول).
     */
    val DEFAULT_DAILY_ROTATION: List<Int> = listOf(0, 1, 2, 0, 1, 2, 0)

    /**
     * Daily rotating rest mode index (0, 1, or 2) across the Iranian week based on the user-configured [schedule].
     */
    fun dailyRotatingMode(
        epochDay: Long,
        schedule: List<Int> = DEFAULT_DAILY_ROTATION,
    ): Int {
        val idx = dayOfWeekIndex(epochDay)
        return schedule.getOrElse(idx) { idx % 3 }.coerceIn(0, 2)
    }

    /**
     * Resolves which rest mode (0, 1, or 2) covers [dayEpoch].
     * Uses an explicit 14-day assignment if saved for the day's week start or previous week start,
     * otherwise falls back to the user-customized daily rotation schedule.
     */
    fun assignedModeForDay(
        assignments: Map<Long, Int>,
        dayEpoch: Long,
        schedule: List<Int> = DEFAULT_DAILY_ROTATION,
    ): Pair<Long, Int>? {
        val weekStart = weekStartEpochDay(dayEpoch)
        assignments[weekStart]?.let { return weekStart to it }
        val prevWeekStart = weekStart - 7L
        assignments[prevWeekStart]?.let { return prevWeekStart to it }
        return dayEpoch to dailyRotatingMode(dayEpoch, schedule)
    }

    fun <T> assignedValueForDay(assignments: Map<Long, T>, dayEpoch: Long): Pair<Long, T>? {
        val weekStart = weekStartEpochDay(dayEpoch)
        assignments[weekStart]?.let { return weekStart to it }
        val prevWeekStart = weekStart - 7L
        assignments[prevWeekStart]?.let { return prevWeekStart to it }
        return null
    }

    fun formatReadableDate(epochDay: Long): String {
        val j = epochDayToJalali(epochDay)
        val wd = weekdayName(epochDay)
        val mName = monthName(j.month)
        return "$wd ${j.day} $mName ${j.year}"
    }

    fun formatMonthYear(year: Int, month: Int): String = "${monthName(month)} $year"

    // -------------------------------------------------------------------------
    // Borkowski Jalaali Calendar Algorithms (exact integer arithmetic)
    // -------------------------------------------------------------------------
    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
        1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private data class JalCalResult(val leap: Int, val gy: Int, val march: Int)

    private fun jalCal(jy: Int): JalCalResult {
        val bl = breaks.size
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += (jump / 33) * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    private fun jalCalLeap(jy: Int): Int {
        val bl = breaks.size
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            jp = jm
        }
        var n = jy - jp
        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return leap
    }

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = ((gy + (gm - 8) / 6 + 100100) * 1461) / 4 +
            (153 * ((gm + 9) % 12) + 2) / 5 + gd - 34840408
        d = d - (((gy + 100100 + (gm - 8) / 6) / 100) * 3) / 4 + 752
        return d
    }

    private fun d2g(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j = j + ((((4 * jdn + 183187720) / 146097) * 3) / 4) * 4 - 3908
        val i = ((j % 1461) / 4) * 5 + 308
        val gd = (i % 153) / 5 + 1
        val gm = ((i / 153) % 12) + 1
        val gy = j / 1461 - 100100 + (8 - gm) / 6
        return Triple(gy, gm, gd)
    }

    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - (jm / 7) * (jm - 7) + jd - 1
    }

    private fun d2j(jdn: Int): JalaliDate {
        val (gy, _, _) = d2g(jdn)
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        val jm: Int
        val jd: Int
        if (k >= 0) {
            if (k <= 185) {
                jm = 1 + k / 31
                jd = (k % 31) + 1
                return JalaliDate(jy, jm, jd)
            } else {
                k -= 186
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        jm = 7 + k / 30
        jd = (k % 30) + 1
        return JalaliDate(jy, jm, jd)
    }
}
