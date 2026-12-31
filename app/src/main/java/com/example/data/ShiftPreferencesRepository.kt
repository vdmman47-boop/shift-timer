package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.CustomShiftPreset
import com.example.model.DialDisplayMode
import com.example.model.MelodyStyle
import com.example.model.MidShiftScheduleOverride
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftHistoryRecord
import com.example.model.ShiftPhaseType
import com.example.model.ShiftTimelineSegment
import com.example.model.ShiftType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class ShiftPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<ShiftConfig> = _config.asStateFlow()

    fun updateConfig(immediate: Boolean = true, transform: (ShiftConfig) -> ShiftConfig): ShiftConfig {
        val updated = transform(_config.value)
        _config.value = updated
        saveConfig(updated, immediate = immediate)
        return updated
    }

    fun resetToDefaults(): ShiftConfig {
        val defaults = ShiftConfig()
        _config.value = defaults
        saveConfig(defaults, immediate = true)
        return defaults
    }

    private fun loadConfig(): ShiftConfig {
        val defaults = ShiftConfig()
        return try {
            val savedModesVersion = prefs.getInt(KEY_MODES_VERSION, 1)
            val modesJson = prefs.getString(KEY_MODES_JSON, null)
            val needsUpgrade = savedModesVersion < CURRENT_MODES_VERSION
            val modes = if (modesJson != null && !needsUpgrade) {
                parseModes(modesJson)
            } else {
                // Upgrade to exact defaults:
                // Rest 1: 30m rest then 60m work (offset 60)
                // Rest 2: 30m work, 30m rest, then 60/30 (offset 30)
                // Rest 3: 60m work, 30m rest (offset 0)
                prefs.edit()
                    .putInt(KEY_MODES_VERSION, CURRENT_MODES_VERSION)
                    .putString(KEY_MODES_JSON, serializeModes(defaults.modes))
                    .putInt(KEY_START_HOUR, defaults.shiftStartHour)
                    .putInt(KEY_START_MINUTE, defaults.shiftStartMinute)
                    .putInt(KEY_END_HOUR, defaults.shiftEndHour)
                    .putInt(KEY_END_MINUTE, defaults.shiftEndMinute)
                    .apply()
                defaults.modes
            }

            val biweeklyJson = prefs.getString(KEY_BIWEEKLY_JSON, null)
            val biweeklyMap = if (biweeklyJson != null) parseBiweekly(biweeklyJson) else emptyMap()

            ShiftConfig(
                shiftStartHour = if (needsUpgrade) defaults.shiftStartHour else prefs.getInt(KEY_START_HOUR, defaults.shiftStartHour).coerceIn(0, 23),
                shiftStartMinute = if (needsUpgrade) defaults.shiftStartMinute else prefs.getInt(KEY_START_MINUTE, defaults.shiftStartMinute).coerceIn(0, 59),
                shiftEndHour = if (needsUpgrade) defaults.shiftEndHour else prefs.getInt(KEY_END_HOUR, defaults.shiftEndHour).coerceIn(0, 23),
                shiftEndMinute = if (needsUpgrade) defaults.shiftEndMinute else prefs.getInt(KEY_END_MINUTE, defaults.shiftEndMinute).coerceIn(0, 59),
                activeShiftType = ShiftType.fromId(prefs.getString(KEY_ACTIVE_SHIFT_TYPE, null)) ?: if (
                    (if (needsUpgrade) defaults.shiftStartHour else prefs.getInt(KEY_START_HOUR, defaults.shiftStartHour)) >= 12
                ) ShiftType.NIGHT else ShiftType.MORNING,
                morningStartHour = prefs.getInt(KEY_MORNING_START_HOUR, defaults.morningStartHour).coerceIn(0, 23),
                morningStartMinute = prefs.getInt(KEY_MORNING_START_MINUTE, defaults.morningStartMinute).coerceIn(0, 59),
                morningEndHour = prefs.getInt(KEY_MORNING_END_HOUR, defaults.morningEndHour).coerceIn(0, 23),
                morningEndMinute = prefs.getInt(KEY_MORNING_END_MINUTE, defaults.morningEndMinute).coerceIn(0, 59),
                nightStartHour = prefs.getInt(KEY_NIGHT_START_HOUR, defaults.nightStartHour).coerceIn(0, 23),
                nightStartMinute = prefs.getInt(KEY_NIGHT_START_MINUTE, defaults.nightStartMinute).coerceIn(0, 59),
                nightEndHour = prefs.getInt(KEY_NIGHT_END_HOUR, defaults.nightEndHour).coerceIn(0, 23),
                nightEndMinute = prefs.getInt(KEY_NIGHT_END_MINUTE, defaults.nightEndMinute).coerceIn(0, 59),
                activeModeId = prefs.getInt(KEY_ACTIVE_MODE_ID, defaults.activeModeId).coerceIn(0, 2),
                modes = modes,
                soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, defaults.soundEnabled),
                vibrationEnabled = prefs.getBoolean(KEY_VIBRATION_ENABLED, defaults.vibrationEnabled),
                backgroundNotifyEnabled = prefs.getBoolean(KEY_BG_NOTIFY_ENABLED, defaults.backgroundNotifyEnabled),
                workMelody = MelodyStyle.fromId(prefs.getString(KEY_WORK_MELODY, defaults.workMelody.id)),
                restMelody = MelodyStyle.fromId(prefs.getString(KEY_REST_MELODY, defaults.restMelody.id)),
                endMelody = MelodyStyle.fromId(prefs.getString(KEY_END_MELODY, defaults.endMelody.id)),
                workCustomSoundUri = prefs.getString(KEY_WORK_CUSTOM_URI, null)?.takeIf { it.isNotBlank() },
                workCustomSoundName = prefs.getString(KEY_WORK_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() },
                restCustomSoundUri = prefs.getString(KEY_REST_CUSTOM_URI, null)?.takeIf { it.isNotBlank() },
                restCustomSoundName = prefs.getString(KEY_REST_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() },
                endCustomSoundUri = prefs.getString(KEY_END_CUSTOM_URI, null)?.takeIf { it.isNotBlank() },
                endCustomSoundName = prefs.getString(KEY_END_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() },
                volume = prefs.getFloat(KEY_VOLUME, defaults.volume).coerceIn(0.1f, 1.0f),
                repeatCount = prefs.getInt(KEY_REPEAT_COUNT, defaults.repeatCount).coerceIn(1, 4),
                darkTheme = prefs.getBoolean(KEY_DARK_THEME, defaults.darkTheme),
                keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, defaults.keepScreenOn),
                dialDisplayMode = runCatching {
                    DialDisplayMode.valueOf(
                        prefs.getString(KEY_DIAL_MODE, defaults.dialDisplayMode.name)
                            ?: defaults.dialDisplayMode.name
                    )
                }.getOrDefault(defaults.dialDisplayMode),
                biweeklyAssignments = biweeklyMap,
                autoCalendarSchedule = prefs.getBoolean(KEY_AUTO_CALENDAR, defaults.autoCalendarSchedule),
                preAlertMinutes = prefs.getInt(KEY_PRE_ALERT_MINUTES, defaults.preAlertMinutes).coerceIn(0, 15),
                ongoingStatusNotification = prefs.getBoolean(KEY_ONGOING_NOTIF, defaults.ongoingStatusNotification),
                repeatUntilDismissed = prefs.getBoolean(KEY_REPEAT_UNTIL_DISMISSED, defaults.repeatUntilDismissed),
                biweeklyShiftTypes = prefs.getString(KEY_BIWEEKLY_SHIFT_TYPES, null)?.let { parseShiftTypes(it) } ?: emptyMap(),
                shiftHistory = prefs.getString(KEY_SHIFT_HISTORY, null)?.let { parseHistory(it) } ?: emptyList(),
                lastAutoRotatedEpochDay = prefs.getLong(KEY_LAST_AUTO_ROTATED_EPOCH, -1L),
                dailyRotationSchedule = prefs.getString(KEY_DAILY_ROTATION, null)?.let { parseDailyRotation(it) } ?: defaults.dailyRotationSchedule,
                firstRestMinutes = if (prefs.getInt(KEY_FIRST_REST_MINUTES, defaults.firstRestMinutes) >= 45) 60 else 30,
                manualScheduleMode = prefs.getBoolean(KEY_MANUAL_SCHEDULE_MODE, defaults.manualScheduleMode),
                preAlertMelody = MelodyStyle.fromId(prefs.getString(KEY_PRE_ALERT_MELODY, defaults.preAlertMelody.id)),
                dayNotes = prefs.getString(KEY_DAY_NOTES_JSON, null)?.let { parseDayNotes(it) } ?: emptyMap(),
                customPresets = prefs.getString(KEY_CUSTOM_PRESETS_JSON, null)?.let { parseCustomPresets(it) } ?: emptyList(),
                deskClockAnalog = prefs.getBoolean(KEY_DESK_CLOCK_ANALOG, defaults.deskClockAnalog),
                deskClockDimMode = prefs.getBoolean(KEY_DESK_CLOCK_DIM, defaults.deskClockDimMode),
                deskClockLandscapeLock = prefs.getBoolean(KEY_DESK_CLOCK_LANDSCAPE, defaults.deskClockLandscapeLock),
                midShiftOverride = prefs.getString(KEY_MID_SHIFT_OVERRIDE_JSON, null)?.let { parseMidShiftOverride(it) },
                downloadLink = prefs.getString(KEY_DOWNLOAD_LINK, defaults.downloadLink)
                    .orEmpty()
                    .trim()
                    .take(300)
                    .ifBlank { defaults.downloadLink },
            )
        } catch (_: Exception) {
            defaults
        }
    }

    private fun saveConfig(config: ShiftConfig, immediate: Boolean = true) {
        val editor = prefs.edit()
            .putInt(KEY_MODES_VERSION, CURRENT_MODES_VERSION)
            .putInt(KEY_START_HOUR, config.shiftStartHour)
            .putInt(KEY_START_MINUTE, config.shiftStartMinute)
            .putInt(KEY_END_HOUR, config.shiftEndHour)
            .putInt(KEY_END_MINUTE, config.shiftEndMinute)
            .putString(KEY_ACTIVE_SHIFT_TYPE, config.activeShiftType.id)
            .putInt(KEY_MORNING_START_HOUR, config.morningStartHour)
            .putInt(KEY_MORNING_START_MINUTE, config.morningStartMinute)
            .putInt(KEY_MORNING_END_HOUR, config.morningEndHour)
            .putInt(KEY_MORNING_END_MINUTE, config.morningEndMinute)
            .putInt(KEY_NIGHT_START_HOUR, config.nightStartHour)
            .putInt(KEY_NIGHT_START_MINUTE, config.nightStartMinute)
            .putInt(KEY_NIGHT_END_HOUR, config.nightEndHour)
            .putInt(KEY_NIGHT_END_MINUTE, config.nightEndMinute)
            .putInt(KEY_ACTIVE_MODE_ID, config.activeModeId)
            .putString(KEY_MODES_JSON, serializeModes(config.modes))
            .putBoolean(KEY_SOUND_ENABLED, config.soundEnabled)
            .putBoolean(KEY_VIBRATION_ENABLED, config.vibrationEnabled)
            .putBoolean(KEY_BG_NOTIFY_ENABLED, config.backgroundNotifyEnabled)
            .putString(KEY_WORK_MELODY, config.workMelody.id)
            .putString(KEY_REST_MELODY, config.restMelody.id)
            .putString(KEY_END_MELODY, config.endMelody.id)
            .putString(KEY_WORK_CUSTOM_URI, config.workCustomSoundUri)
            .putString(KEY_WORK_CUSTOM_NAME, config.workCustomSoundName)
            .putString(KEY_REST_CUSTOM_URI, config.restCustomSoundUri)
            .putString(KEY_REST_CUSTOM_NAME, config.restCustomSoundName)
            .putString(KEY_END_CUSTOM_URI, config.endCustomSoundUri)
            .putString(KEY_END_CUSTOM_NAME, config.endCustomSoundName)
            .putFloat(KEY_VOLUME, config.volume)
            .putInt(KEY_REPEAT_COUNT, config.repeatCount)
            .putBoolean(KEY_DARK_THEME, config.darkTheme)
            .putBoolean(KEY_KEEP_SCREEN_ON, config.keepScreenOn)
            .putString(KEY_DIAL_MODE, config.dialDisplayMode.name)
            .putString(KEY_BIWEEKLY_JSON, serializeBiweekly(config.biweeklyAssignments))
            .putBoolean(KEY_AUTO_CALENDAR, config.autoCalendarSchedule)
            .putInt(KEY_PRE_ALERT_MINUTES, config.preAlertMinutes)
            .putBoolean(KEY_ONGOING_NOTIF, config.ongoingStatusNotification)
            .putBoolean(KEY_REPEAT_UNTIL_DISMISSED, config.repeatUntilDismissed)
            .putString(KEY_BIWEEKLY_SHIFT_TYPES, serializeShiftTypes(config.biweeklyShiftTypes))
            .putString(KEY_SHIFT_HISTORY, serializeHistory(config.shiftHistory))
            .putLong(KEY_LAST_AUTO_ROTATED_EPOCH, config.lastAutoRotatedEpochDay)
            .putString(KEY_DAILY_ROTATION, serializeDailyRotation(config.dailyRotationSchedule))
            .putInt(KEY_FIRST_REST_MINUTES, if (config.firstRestMinutes >= 45) 60 else 30)
            .putBoolean(KEY_MANUAL_SCHEDULE_MODE, config.manualScheduleMode)
            .putString(KEY_PRE_ALERT_MELODY, config.preAlertMelody.id)
            .putString(KEY_DAY_NOTES_JSON, serializeDayNotes(config.dayNotes))
            .putString(KEY_CUSTOM_PRESETS_JSON, serializeCustomPresets(config.customPresets))
            .putBoolean(KEY_DESK_CLOCK_ANALOG, config.deskClockAnalog)
            .putBoolean(KEY_DESK_CLOCK_DIM, config.deskClockDimMode)
            .putBoolean(KEY_DESK_CLOCK_LANDSCAPE, config.deskClockLandscapeLock)
            .putString(KEY_MID_SHIFT_OVERRIDE_JSON, config.midShiftOverride?.let { serializeMidShiftOverride(it) })
            .putString(KEY_DOWNLOAD_LINK, config.downloadLink.trim().take(300))
        if (immediate) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    private fun serializeModes(modes: List<RestModeConfig>): String {
        val array = JSONArray()
        modes.forEach { mode ->
            val obj = JSONObject()
                .put("id", mode.id)
                .put("name", mode.name)
                .put("workMinutes", mode.workMinutes)
                .put("restMinutes", mode.restMinutes)
                .put("startOffsetMinutes", mode.startOffsetMinutes)
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseModes(json: String): List<RestModeConfig> {
        val defaults = ShiftConfig.defaultModes()
        return try {
            val array = JSONArray(json)
            if (array.length() != 3) return defaults
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                val fallback = defaults[i]
                RestModeConfig(
                    id = obj.optInt("id", fallback.id),
                    name = obj.optString("name", fallback.name).ifBlank { fallback.name },
                    workMinutes = obj.optInt("workMinutes", fallback.workMinutes).coerceIn(1, 240),
                    restMinutes = obj.optInt("restMinutes", fallback.restMinutes).coerceIn(1, 180),
                    startOffsetMinutes = obj.optInt("startOffsetMinutes", fallback.startOffsetMinutes)
                        .coerceIn(0, 420),
                )
            }
        } catch (_: Exception) {
            defaults
        }
    }

    private fun serializeBiweekly(map: Map<Long, Int>): String {
        val obj = JSONObject()
        map.forEach { (epochDay, modeId) ->
            obj.put(epochDay.toString(), modeId)
        }
        return obj.toString()
    }

    private fun parseBiweekly(json: String): Map<Long, Int> {
        return try {
            val obj = JSONObject(json)
            val result = mutableMapOf<Long, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val day = key.toLongOrNull() ?: continue
                val modeId = obj.optInt(key, -1)
                if (modeId in 0..2) {
                    result[day] = modeId
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeShiftTypes(map: Map<Long, ShiftType>): String {
        val obj = JSONObject()
        map.forEach { (epochDay, type) ->
            obj.put(epochDay.toString(), type.id)
        }
        return obj.toString()
    }

    private fun parseShiftTypes(json: String): Map<Long, ShiftType> = try {
        val obj = JSONObject(json)
        val result = mutableMapOf<Long, ShiftType>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val day = key.toLongOrNull() ?: continue
            val type = ShiftType.fromId(obj.optString(key, "")) ?: continue
            result[day] = type
        }
        result
    } catch (_: Exception) {
        emptyMap()
    }

    private fun serializeHistory(list: List<ShiftHistoryRecord>): String {
        val array = JSONArray()
        list.sortedByDescending { it.epochDay }.take(180).forEach { rec ->
            array.put(
                JSONObject()
                    .put("epochDay", rec.epochDay)
                    .put("workMinutes", rec.workMinutes)
                    .put("restMinutes", rec.restMinutes)
                    .put("modeName", rec.modeName)
                    .put("shiftType", rec.shiftType.id)
            )
        }
        return array.toString()
    }

    private fun parseHistory(json: String): List<ShiftHistoryRecord> = try {
        val array = JSONArray(json)
        (0 until array.length()).mapNotNull { i ->
            val obj = array.getJSONObject(i)
            val epochDay = obj.optLong("epochDay", Long.MIN_VALUE)
            if (epochDay == Long.MIN_VALUE) return@mapNotNull null
            ShiftHistoryRecord(
                epochDay = epochDay,
                workMinutes = obj.optInt("workMinutes", 0).coerceAtLeast(0),
                restMinutes = obj.optInt("restMinutes", 0).coerceAtLeast(0),
                modeName = obj.optString("modeName", "استراحت"),
                shiftType = ShiftType.fromId(obj.optString("shiftType", null)) ?: ShiftType.MORNING,
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun serializeDailyRotation(list: List<Int>): String {
        val array = JSONArray()
        list.take(7).forEach { array.put(it) }
        return array.toString()
    }

    private fun parseDailyRotation(json: String): List<Int> = try {
        val array = JSONArray(json)
        if (array.length() != 7) {
            com.example.domain.PersianCalendarUtil.DEFAULT_DAILY_ROTATION
        } else {
            (0 until 7).map { array.getInt(it).coerceIn(0, 2) }
        }
    } catch (_: Exception) {
        com.example.domain.PersianCalendarUtil.DEFAULT_DAILY_ROTATION
    }

    private fun serializeDayNotes(map: Map<Long, String>): String {
        val obj = JSONObject()
        map.forEach { (epochDay, note) ->
            val trimmed = note.trim()
            if (trimmed.isNotEmpty()) {
                obj.put(epochDay.toString(), trimmed.take(200))
            }
        }
        return obj.toString()
    }

    private fun parseDayNotes(json: String): Map<Long, String> = try {
        val obj = JSONObject(json)
        val result = mutableMapOf<Long, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val day = key.toLongOrNull() ?: continue
            val note = obj.optString(key, "").trim().take(200)
            if (note.isNotEmpty()) {
                result[day] = note
            }
        }
        result
    } catch (_: Exception) {
        emptyMap()
    }

    private fun serializeCustomPresets(list: List<CustomShiftPreset>): String {
        val array = JSONArray()
        list.filter { it.slotId in 0..2 }
            .sortedBy { it.slotId }
            .forEach { p ->
                val modesArr = JSONArray()
                p.modes.take(3).forEach { m ->
                    modesArr.put(
                        JSONObject()
                            .put("id", m.id)
                            .put("name", m.name)
                            .put("workMinutes", m.workMinutes)
                            .put("restMinutes", m.restMinutes)
                            .put("startOffsetMinutes", m.startOffsetMinutes)
                    )
                }
                array.put(
                    JSONObject()
                        .put("slotId", p.slotId)
                        .put("name", p.name.trim().take(24))
                        .put("shiftStartHour", p.shiftStartHour)
                        .put("shiftStartMinute", p.shiftStartMinute)
                        .put("shiftEndHour", p.shiftEndHour)
                        .put("shiftEndMinute", p.shiftEndMinute)
                        .put("activeShiftType", p.activeShiftType.id)
                        .put("activeModeId", p.activeModeId)
                        .put("firstRestMinutes", if (p.firstRestMinutes >= 45) 60 else 30)
                        .put("manualScheduleMode", p.manualScheduleMode)
                        .put("modes", modesArr)
                )
            }
        return array.toString()
    }

    private fun parseCustomPresets(json: String): List<CustomShiftPreset> = try {
        val array = JSONArray(json)
        val defaults = ShiftConfig.defaultModes()
        val bySlot = mutableMapOf<Int, CustomShiftPreset>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val slotId = obj.optInt("slotId", -1)
            if (slotId !in 0..2) continue
            val parsedModes = obj.optJSONArray("modes")?.let { parseModes(it.toString()) } ?: defaults
            val rawName = obj.optString("name", "").trim().take(24)
            bySlot[slotId] = CustomShiftPreset(
                slotId = slotId,
                name = rawName.ifBlank { "حالت شخصی ${slotId + 1}" },
                shiftStartHour = obj.optInt("shiftStartHour", ShiftConfig.DEFAULT_MORNING_START_HOUR).coerceIn(0, 23),
                shiftStartMinute = obj.optInt("shiftStartMinute", ShiftConfig.DEFAULT_MORNING_START_MINUTE).coerceIn(0, 59),
                shiftEndHour = obj.optInt("shiftEndHour", ShiftConfig.DEFAULT_MORNING_END_HOUR).coerceIn(0, 23),
                shiftEndMinute = obj.optInt("shiftEndMinute", ShiftConfig.DEFAULT_MORNING_END_MINUTE).coerceIn(0, 59),
                activeShiftType = ShiftType.fromId(obj.optString("activeShiftType", null)) ?: ShiftType.MORNING,
                activeModeId = obj.optInt("activeModeId", 0).coerceIn(0, 2),
                modes = parsedModes,
                firstRestMinutes = if (obj.optInt("firstRestMinutes", 30) >= 45) 60 else 30,
                manualScheduleMode = obj.optBoolean("manualScheduleMode", false),
            )
        }
        bySlot.values.sortedBy { it.slotId }
    } catch (_: Exception) {
        emptyList()
    }

    private fun serializeMidShiftOverride(override: MidShiftScheduleOverride): String {
        val prefixArr = JSONArray()
        override.prefixBlocks.forEach { seg ->
            prefixArr.put(
                JSONObject()
                    .put("type", seg.type.name)
                    .put("start", seg.startOffsetMinutes)
                    .put("end", seg.endOffsetMinutes)
            )
        }
        return JSONObject()
            .put("shiftStartEpochMillis", override.shiftStartEpochMillis)
            .put("modeId", override.modeId)
            .put("splitOffsetMinutes", override.splitOffsetMinutes)
            .put("prefixBlocks", prefixArr)
            .toString()
    }

    private fun parseMidShiftOverride(json: String): MidShiftScheduleOverride? = try {
        val obj = JSONObject(json)
        val startMillis = obj.optLong("shiftStartEpochMillis", -1L)
        if (startMillis <= 0L) return null
        val modeId = obj.optInt("modeId", 0).coerceIn(0, 2)
        val split = obj.optInt("splitOffsetMinutes", -1)
        if (split <= 0) return null
        val arr = obj.optJSONArray("prefixBlocks") ?: return null
        val segments = (0 until arr.length()).mapNotNull { i ->
            val segObj = arr.optJSONObject(i) ?: return@mapNotNull null
            val type = runCatching { ShiftPhaseType.valueOf(segObj.optString("type", "WORK")) }
                .getOrDefault(ShiftPhaseType.WORK)
            val s = segObj.optInt("start", -1)
            val e = segObj.optInt("end", -1)
            if (s < 0 || e <= s) return@mapNotNull null
            ShiftTimelineSegment(type = type, startOffsetMinutes = s, endOffsetMinutes = e)
        }
        if (segments.isEmpty()) null else MidShiftScheduleOverride(
            shiftStartEpochMillis = startMillis,
            modeId = modeId,
            splitOffsetMinutes = split,
            prefixBlocks = segments,
        )
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val PREFS_NAME = "shift_clock_prefs"
        const val CURRENT_MODES_VERSION = 3
        const val KEY_MODES_VERSION = "modes_version"
        const val KEY_START_HOUR = "shift_start_hour"
        const val KEY_START_MINUTE = "shift_start_minute"
        const val KEY_END_HOUR = "shift_end_hour"
        const val KEY_END_MINUTE = "shift_end_minute"
        const val KEY_ACTIVE_SHIFT_TYPE = "active_shift_type"
        const val KEY_MORNING_START_HOUR = "morning_start_hour"
        const val KEY_MORNING_START_MINUTE = "morning_start_minute"
        const val KEY_MORNING_END_HOUR = "morning_end_hour"
        const val KEY_MORNING_END_MINUTE = "morning_end_minute"
        const val KEY_NIGHT_START_HOUR = "night_start_hour"
        const val KEY_NIGHT_START_MINUTE = "night_start_minute"
        const val KEY_NIGHT_END_HOUR = "night_end_hour"
        const val KEY_NIGHT_END_MINUTE = "night_end_minute"
        const val KEY_ACTIVE_MODE_ID = "active_mode_id"
        const val KEY_MODES_JSON = "modes_json"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        const val KEY_BG_NOTIFY_ENABLED = "bg_notify_enabled"
        const val KEY_WORK_MELODY = "work_melody"
        const val KEY_REST_MELODY = "rest_melody"
        const val KEY_END_MELODY = "end_melody"
        const val KEY_WORK_CUSTOM_URI = "work_custom_sound_uri"
        const val KEY_WORK_CUSTOM_NAME = "work_custom_sound_name"
        const val KEY_REST_CUSTOM_URI = "rest_custom_sound_uri"
        const val KEY_REST_CUSTOM_NAME = "rest_custom_sound_name"
        const val KEY_END_CUSTOM_URI = "end_custom_sound_uri"
        const val KEY_END_CUSTOM_NAME = "end_custom_sound_name"
        const val KEY_VOLUME = "volume"
        const val KEY_REPEAT_COUNT = "repeat_count"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_DIAL_MODE = "dial_display_mode"
        const val KEY_BIWEEKLY_JSON = "biweekly_assignments_json"
        const val KEY_AUTO_CALENDAR = "auto_calendar_schedule"
        const val KEY_PRE_ALERT_MINUTES = "pre_alert_minutes"
        const val KEY_ONGOING_NOTIF = "ongoing_status_notification"
        const val KEY_REPEAT_UNTIL_DISMISSED = "repeat_until_dismissed"
        const val KEY_BIWEEKLY_SHIFT_TYPES = "biweekly_shift_types_json"
        const val KEY_SHIFT_HISTORY = "shift_history_json"
        const val KEY_LAST_AUTO_ROTATED_EPOCH = "last_auto_rotated_epoch_day"
        const val KEY_DAILY_ROTATION = "daily_rotation_schedule_json"
        const val KEY_FIRST_REST_MINUTES = "first_rest_minutes"
        const val KEY_MANUAL_SCHEDULE_MODE = "manual_schedule_mode"
        const val KEY_PRE_ALERT_MELODY = "pre_alert_melody"
        const val KEY_DAY_NOTES_JSON = "day_notes_json"
        const val KEY_CUSTOM_PRESETS_JSON = "custom_presets_json"
        const val KEY_DESK_CLOCK_ANALOG = "desk_clock_analog"
        const val KEY_DESK_CLOCK_DIM = "desk_clock_dim_mode"
        const val KEY_DESK_CLOCK_LANDSCAPE = "desk_clock_landscape_lock"
        const val KEY_MID_SHIFT_OVERRIDE_JSON = "mid_shift_override_json"
        const val KEY_DOWNLOAD_LINK = "app_download_link"
    }
}
