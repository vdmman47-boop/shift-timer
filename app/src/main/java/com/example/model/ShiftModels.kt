package com.example.model

import androidx.compose.runtime.Immutable
import com.example.domain.PersianCalendarUtil

enum class ShiftPhaseType {
    WORK,
    REST,
    BEFORE_SHIFT,
    AFTER_SHIFT
}

enum class DialDisplayMode {
    ANALOG_12H,
    FULL_SHIFT
}

enum class MelodyStyle(val id: String, val labelResName: String, val isLoud: Boolean = false) {
    VDM_FX_1("vdm_fx_1", "melody_vdm_fx_1", isLoud = true),
    VDM_FX_2("vdm_fx_2", "melody_vdm_fx_2", isLoud = true),
    VDM_FX_3("vdm_fx_3", "melody_vdm_fx_3", isLoud = true),
    VDM_FX_4("vdm_fx_4", "melody_vdm_fx_4", isLoud = true),
    SEIKO("seiko", "melody_seiko", isLoud = true),
    SIREN("siren", "melody_siren", isLoud = true),
    TRIPLE_BEEP("triple_beep", "melody_triple_beep", isLoud = true),
    CUSTOM("custom", "melody_custom", isLoud = true);

    companion object {
        fun fromId(id: String?): MelodyStyle = when (id) {
            "vdm_fx_1", "chime", "calm" -> VDM_FX_1
            "vdm_fx_2", "classic", "marimba" -> VDM_FX_2
            "vdm_fx_3", "factory" -> VDM_FX_3
            "vdm_fx_4" -> VDM_FX_4
            "seiko", "casio" -> SEIKO
            "siren" -> SIREN
            "triple_beep" -> TRIPLE_BEEP
            "custom" -> CUSTOM
            else -> entries.firstOrNull { it.id == id } ?: VDM_FX_1
        }
    }
}

enum class AlertKind {
    WORK_START,
    REST_START,
    SHIFT_END,
    PRE_ALERT
}

enum class SoundProfile(val id: String) {
    SILENT("silent"),
    NORMAL("normal"),
    LOUD("loud"),
}

enum class ShiftType(val id: String) {
    MORNING("MORNING"),
    NIGHT("NIGHT");

    companion object {
        fun fromId(id: String?): ShiftType? = entries.firstOrNull { it.id == id }
    }
}

@Immutable
data class ShiftHistoryRecord(
    val epochDay: Long,
    val workMinutes: Int,
    val restMinutes: Int,
    val modeName: String,
    val shiftType: ShiftType,
)

enum class ShiftGreetingKind {
    SHIFT_START,
    SHIFT_END,
}

@Immutable
data class ShiftGreetingEvent(
    val kind: ShiftGreetingKind,
    val triggeredAtMillis: Long,
)

@Immutable
data class RestModeConfig(
    val id: Int,
    val name: String,
    val workMinutes: Int,
    val restMinutes: Int,
    val startOffsetMinutes: Int,
)

@Immutable
data class CustomShiftPreset(
    val slotId: Int,
    val name: String,
    val shiftStartHour: Int,
    val shiftStartMinute: Int,
    val shiftEndHour: Int,
    val shiftEndMinute: Int,
    val activeShiftType: ShiftType,
    val activeModeId: Int,
    val modes: List<RestModeConfig>,
    val firstRestMinutes: Int = 30,
    val manualScheduleMode: Boolean = false,
)

@Immutable
data class ShiftTimelineSegment(
    val type: ShiftPhaseType,
    val startOffsetMinutes: Int,
    val endOffsetMinutes: Int,
)

@Immutable
data class MidShiftScheduleOverride(
    val shiftStartEpochMillis: Long,
    val modeId: Int,
    val splitOffsetMinutes: Int,
    val prefixBlocks: List<ShiftTimelineSegment>,
)

@Immutable
data class ShiftConfig(
    val shiftStartHour: Int = DEFAULT_MORNING_START_HOUR,
    val shiftStartMinute: Int = DEFAULT_MORNING_START_MINUTE,
    val shiftEndHour: Int = DEFAULT_MORNING_END_HOUR,
    val shiftEndMinute: Int = DEFAULT_MORNING_END_MINUTE,
    val activeShiftType: ShiftType = ShiftType.MORNING,
    val morningStartHour: Int = DEFAULT_MORNING_START_HOUR,
    val morningStartMinute: Int = DEFAULT_MORNING_START_MINUTE,
    val morningEndHour: Int = DEFAULT_MORNING_END_HOUR,
    val morningEndMinute: Int = DEFAULT_MORNING_END_MINUTE,
    val nightStartHour: Int = DEFAULT_NIGHT_START_HOUR,
    val nightStartMinute: Int = DEFAULT_NIGHT_START_MINUTE,
    val nightEndHour: Int = DEFAULT_NIGHT_END_HOUR,
    val nightEndMinute: Int = DEFAULT_NIGHT_END_MINUTE,
    val activeModeId: Int = 0,
    val modes: List<RestModeConfig> = defaultModes(),
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val backgroundNotifyEnabled: Boolean = true,
    val workMelody: MelodyStyle = MelodyStyle.VDM_FX_1,
    val restMelody: MelodyStyle = MelodyStyle.VDM_FX_2,
    val endMelody: MelodyStyle = MelodyStyle.VDM_FX_3,
    val workCustomSoundUri: String? = null,
    val workCustomSoundName: String? = null,
    val restCustomSoundUri: String? = null,
    val restCustomSoundName: String? = null,
    val endCustomSoundUri: String? = null,
    val endCustomSoundName: String? = null,
    val volume: Float = 1.0f,
    val repeatCount: Int = 2,
    val darkTheme: Boolean = true,
    val keepScreenOn: Boolean = true,
    val dialDisplayMode: DialDisplayMode = DialDisplayMode.ANALOG_12H,
    /** Map of bi-weekly period start epochDay (Saturday) -> assigned modeId (0, 1, or 2) */
    val biweeklyAssignments: Map<Long, Int> = emptyMap(),
    /** Automatically apply the rest mode assigned in the Jalali bi-weekly calendar for today */
    val autoCalendarSchedule: Boolean = true,
    /** Pre-alert warning minutes before next transition (0 = disabled, 2, 5, or 10) */
    val preAlertMinutes: Int = 2,
    /** Persistent ongoing notification with live countdown in status bar */
    val ongoingStatusNotification: Boolean = true,
    /** Repeat alarm continuously in foreground until user taps dismiss or snooze */
    val repeatUntilDismissed: Boolean = false,
    /** Map of bi-weekly period start epochDay (Saturday) -> MORNING or NIGHT shift */
    val biweeklyShiftTypes: Map<Long, ShiftType> = emptyMap(),
    /** Saved daily shift history records for monthly statistics */
    val shiftHistory: List<ShiftHistoryRecord> = emptyList(),
    /** Epoch day when automatic calendar/daily rotation was last applied (prevents overwriting same-day manual choices) */
    val lastAutoRotatedEpochDay: Long = -1L,
    /** Customizable daily rest mode schedule for Saturday..Friday (7 elements, each 0..2) */
    val dailyRotationSchedule: List<Int> = PersianCalendarUtil.DEFAULT_DAILY_ROTATION,
    /** Target opening rest duration in First Rest mode (30 or 60 minutes) for smart scheduling */
    val firstRestMinutes: Int = 30,
    /** When true, work/rest/opening edits apply per-mode manually without overwriting other modes */
    val manualScheduleMode: Boolean = false,
    /** Distinct melody style used for pre-alert chime before phase switch */
    val preAlertMelody: MelodyStyle = MelodyStyle.TRIPLE_BEEP,
    /** Per-day notes or leave / shift-change reasons keyed by epochDay */
    val dayNotes: Map<Long, String> = emptyMap(),
    /** Up to 3 user-named custom saved shift configurations (slotId 0..2) */
    val customPresets: List<CustomShiftPreset> = emptyList(),
    /** Desk Mode clock face preference: true = Analog, false = Digital */
    val deskClockAnalog: Boolean = true,
    /** Desk Mode night dim preference for low glare and battery saving */
    val deskClockDimMode: Boolean = false,
    /** Desk Mode landscape orientation preference */
    val deskClockLandscapeLock: Boolean = false,
    /** Active "from now on" schedule override scoped strictly to the current shift instance */
    val midShiftOverride: MidShiftScheduleOverride? = null,
    /** App download link (Google Play by default, editable by user) included when sharing */
    val downloadLink: String = DEFAULT_DOWNLOAD_LINK,
) {
    fun customSoundUriFor(kind: AlertKind): String? = when (kind) {
        AlertKind.WORK_START -> workCustomSoundUri
        AlertKind.REST_START -> restCustomSoundUri
        AlertKind.SHIFT_END -> endCustomSoundUri
        AlertKind.PRE_ALERT -> null
    }

    fun customSoundNameFor(kind: AlertKind): String? = when (kind) {
        AlertKind.WORK_START -> workCustomSoundName
        AlertKind.REST_START -> restCustomSoundName
        AlertKind.SHIFT_END -> endCustomSoundName
        AlertKind.PRE_ALERT -> null
    }
    val activeMode: RestModeConfig
        get() = modes.firstOrNull { it.id == activeModeId } ?: modes.first()

    val isMorningShiftPreset: Boolean
        get() = activeShiftType == ShiftType.MORNING &&
            shiftStartHour == morningStartHour &&
            shiftStartMinute == morningStartMinute &&
            shiftEndHour == morningEndHour &&
            shiftEndMinute == morningEndMinute

    val isNightShiftPreset: Boolean
        get() = activeShiftType == ShiftType.NIGHT &&
            shiftStartHour == nightStartHour &&
            shiftStartMinute == nightStartMinute &&
            shiftEndHour == nightEndHour &&
            shiftEndMinute == nightEndMinute

    val isMorningCustomized: Boolean
        get() = morningStartHour != DEFAULT_MORNING_START_HOUR ||
            morningStartMinute != DEFAULT_MORNING_START_MINUTE ||
            morningEndHour != DEFAULT_MORNING_END_HOUR ||
            morningEndMinute != DEFAULT_MORNING_END_MINUTE

    val isNightCustomized: Boolean
        get() = nightStartHour != DEFAULT_NIGHT_START_HOUR ||
            nightStartMinute != DEFAULT_NIGHT_START_MINUTE ||
            nightEndHour != DEFAULT_NIGHT_END_HOUR ||
            nightEndMinute != DEFAULT_NIGHT_END_MINUTE

    val hasCustomShiftPresetTimes: Boolean
        get() = isMorningCustomized || isNightCustomized

    val isOvernight: Boolean
        get() {
            val start = shiftStartHour * 60 + shiftStartMinute
            val end = shiftEndHour * 60 + shiftEndMinute
            return end <= start
        }

    val shiftDurationMinutes: Int
        get() {
            val start = shiftStartHour * 60 + shiftStartMinute
            val end = shiftEndHour * 60 + shiftEndMinute
            val diff = if (end > start) end - start else (24 * 60 - start) + end
            return diff.coerceAtLeast(30)
        }

    companion object {
        const val DEFAULT_MORNING_START_HOUR = 5
        const val DEFAULT_MORNING_START_MINUTE = 30
        const val DEFAULT_MORNING_END_HOUR = 17
        const val DEFAULT_MORNING_END_MINUTE = 0
        const val DEFAULT_NIGHT_START_HOUR = 17
        const val DEFAULT_NIGHT_START_MINUTE = 0
        const val DEFAULT_NIGHT_END_HOUR = 5
        const val DEFAULT_NIGHT_END_MINUTE = 30
        const val DEFAULT_DOWNLOAD_LINK =
            "https://play.google.com/store/apps/details?id=com.aistudio.shiftclock.nvqtwk"
        /**
         * Exact requested rotation order (cycle = 60m work + 30m rest = 90m):
         * - استراحت اول (offset = 60): 30m Rest, then 60m Work, then repeat (30m Rest / 60m Work)
         * - استراحت دوم (offset = 30): 30m Work, 30m Rest, then repeat (60m Work / 30m Rest)
         * - استراحت سوم (offset = 0):  60m Work, 30m Rest, then repeat (60m Work / 30m Rest)
         */
        fun defaultModes(): List<RestModeConfig> = listOf(
            RestModeConfig(
                id = 0,
                name = "استراحت اول",
                workMinutes = 60,
                restMinutes = 30,
                startOffsetMinutes = 60,
            ),
            RestModeConfig(
                id = 1,
                name = "استراحت دوم",
                workMinutes = 60,
                restMinutes = 30,
                startOffsetMinutes = 30,
            ),
            RestModeConfig(
                id = 2,
                name = "استراحت سوم",
                workMinutes = 60,
                restMinutes = 30,
                startOffsetMinutes = 0,
            ),
        )
    }
}

@Immutable
data class ShiftBlock(
    val index: Int,
    val type: ShiftPhaseType,
    /** Minutes relative to shift start (0 .. shiftDurationMinutes) */
    val startOffsetMinutes: Int,
    val endOffsetMinutes: Int,
    /** Absolute minute-of-day (0 .. 1439) */
    val startClockMinutes: Int,
    val endClockMinutes: Int,
) {
    val durationMinutes: Int
        get() = (endOffsetMinutes - startOffsetMinutes).coerceAtLeast(0)
}

@Immutable
data class ShiftRuntimeState(
    val currentHour: Int,
    val currentMinute: Int,
    val currentSecond: Int,
    val currentSecondOfDay: Int,
    val phase: ShiftPhaseType,
    val currentBlock: ShiftBlock?,
    val nextBlock: ShiftBlock?,
    val remainingPhaseSeconds: Int,
    val remainingShiftSeconds: Int,
    val secondsUntilShiftStart: Int,
    val currentBlockProgress: Float,
    val shiftProgress: Float,
    val totalWorkMinutes: Int,
    val totalRestMinutes: Int,
    val timeline: List<ShiftBlock>,
    val nextTransitionClockMinutes: Int?,
    val nextTransitionEpochMillis: Long?,
    val nextTransitionAlertKind: AlertKind?,
    val activeSplitOffsetMinutes: Int? = null,
)

@Immutable
data class ActiveAlertEvent(
    val kind: AlertKind,
    val triggeredAtMillis: Long,
    val nextTransitionClockMinutes: Int?,
)
