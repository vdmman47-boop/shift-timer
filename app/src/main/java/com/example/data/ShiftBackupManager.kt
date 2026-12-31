package com.example.data

import com.example.domain.PersianCalendarUtil
import com.example.model.CustomShiftPreset
import com.example.model.DialDisplayMode
import com.example.model.MelodyStyle
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftHistoryRecord
import com.example.model.ShiftType
import org.json.JSONArray
import org.json.JSONObject

object ShiftBackupManager {

    private const val SCHEMA_VERSION = 1

    fun exportToJson(config: ShiftConfig): String {
        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAtMillis", System.currentTimeMillis())
            .put("shiftStartHour", config.shiftStartHour)
            .put("shiftStartMinute", config.shiftStartMinute)
            .put("shiftEndHour", config.shiftEndHour)
            .put("shiftEndMinute", config.shiftEndMinute)
            .put("activeShiftType", config.activeShiftType.id)
            .put("morningStartHour", config.morningStartHour)
            .put("morningStartMinute", config.morningStartMinute)
            .put("morningEndHour", config.morningEndHour)
            .put("morningEndMinute", config.morningEndMinute)
            .put("nightStartHour", config.nightStartHour)
            .put("nightStartMinute", config.nightStartMinute)
            .put("nightEndHour", config.nightEndHour)
            .put("nightEndMinute", config.nightEndMinute)
            .put("activeModeId", config.activeModeId)
            .put("soundEnabled", config.soundEnabled)
            .put("vibrationEnabled", config.vibrationEnabled)
            .put("backgroundNotifyEnabled", config.backgroundNotifyEnabled)
            .put("workMelody", config.workMelody.id)
            .put("restMelody", config.restMelody.id)
            .put("endMelody", config.endMelody.id)
            .put("preAlertMelody", config.preAlertMelody.id)
            .put("volume", config.volume.toDouble())
            .put("repeatCount", config.repeatCount)
            .put("darkTheme", config.darkTheme)
            .put("keepScreenOn", config.keepScreenOn)
            .put("dialDisplayMode", config.dialDisplayMode.name)
            .put("autoCalendarSchedule", config.autoCalendarSchedule)
            .put("preAlertMinutes", config.preAlertMinutes)
            .put("ongoingStatusNotification", config.ongoingStatusNotification)
            .put("repeatUntilDismissed", config.repeatUntilDismissed)
            .put("firstRestMinutes", if (config.firstRestMinutes >= 45) 60 else 30)
            .put("manualScheduleMode", config.manualScheduleMode)
            .put("deskClockAnalog", config.deskClockAnalog)
            .put("deskClockDimMode", config.deskClockDimMode)
            .put("deskClockLandscapeLock", config.deskClockLandscapeLock)
            .put("downloadLink", config.downloadLink.trim().take(300))

        val modesArr = JSONArray()
        config.modes.forEach { m ->
            modesArr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("workMinutes", m.workMinutes)
                    .put("restMinutes", m.restMinutes)
                    .put("startOffsetMinutes", m.startOffsetMinutes)
            )
        }
        root.put("modes", modesArr)

        val dailyArr = JSONArray()
        config.dailyRotationSchedule.take(7).forEach { dailyArr.put(it) }
        root.put("dailyRotationSchedule", dailyArr)

        val assignObj = JSONObject()
        config.biweeklyAssignments.forEach { (k, v) -> assignObj.put(k.toString(), v) }
        root.put("biweeklyAssignments", assignObj)

        val shiftTypesObj = JSONObject()
        config.biweeklyShiftTypes.forEach { (k, v) -> shiftTypesObj.put(k.toString(), v.id) }
        root.put("biweeklyShiftTypes", shiftTypesObj)

        val notesObj = JSONObject()
        config.dayNotes.forEach { (k, v) ->
            val trimmed = v.trim()
            if (trimmed.isNotEmpty()) notesObj.put(k.toString(), trimmed.take(200))
        }
        root.put("dayNotes", notesObj)

        val historyArr = JSONArray()
        config.shiftHistory.sortedByDescending { it.epochDay }.take(180).forEach { rec ->
            historyArr.put(
                JSONObject()
                    .put("epochDay", rec.epochDay)
                    .put("workMinutes", rec.workMinutes)
                    .put("restMinutes", rec.restMinutes)
                    .put("modeName", rec.modeName)
                    .put("shiftType", rec.shiftType.id)
            )
        }
        root.put("shiftHistory", historyArr)

        val customPresetsArr = JSONArray()
        config.customPresets.filter { it.slotId in 0..2 }.sortedBy { it.slotId }.forEach { p ->
            val pModes = JSONArray()
            p.modes.take(3).forEach { m ->
                pModes.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("name", m.name)
                        .put("workMinutes", m.workMinutes)
                        .put("restMinutes", m.restMinutes)
                        .put("startOffsetMinutes", m.startOffsetMinutes)
                )
            }
            customPresetsArr.put(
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
                    .put("modes", pModes)
            )
        }
        root.put("customPresets", customPresetsArr)

        return root.toString(2)
    }

    fun importFromJson(json: String, fallback: ShiftConfig): ShiftConfig? {
        return try {
            val root = JSONObject(json)
            if (!root.has("modes") && !root.has("shiftStartHour") && !root.has("shiftHistory")) {
                return null
            }

            val defaultModes = ShiftConfig.defaultModes()
            val modes = root.optJSONArray("modes")?.let { arr ->
                if (arr.length() != 3) defaultModes
                else (0 until 3).map { i ->
                    val o = arr.getJSONObject(i)
                    val fb = defaultModes[i]
                    RestModeConfig(
                        id = o.optInt("id", fb.id).coerceIn(0, 2),
                        name = o.optString("name", fb.name).ifBlank { fb.name }.take(18),
                        workMinutes = o.optInt("workMinutes", fb.workMinutes).coerceIn(1, 240),
                        restMinutes = o.optInt("restMinutes", fb.restMinutes).coerceIn(1, 180),
                        startOffsetMinutes = o.optInt("startOffsetMinutes", fb.startOffsetMinutes).coerceIn(0, 420),
                    )
                }
            } ?: fallback.modes

            val dailyRotation = root.optJSONArray("dailyRotationSchedule")?.let { arr ->
                if (arr.length() == 7) (0 until 7).map { arr.optInt(it, it % 3).coerceIn(0, 2) }
                else PersianCalendarUtil.DEFAULT_DAILY_ROTATION
            } ?: fallback.dailyRotationSchedule

            val biweeklyAssignments = mutableMapOf<Long, Int>()
            root.optJSONObject("biweeklyAssignments")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val day = key.toLongOrNull() ?: continue
                    val modeId = obj.optInt(key, -1)
                    if (modeId in 0..2) biweeklyAssignments[day] = modeId
                }
            }

            val biweeklyShiftTypes = mutableMapOf<Long, ShiftType>()
            root.optJSONObject("biweeklyShiftTypes")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val day = key.toLongOrNull() ?: continue
                    val type = ShiftType.fromId(obj.optString(key, "")) ?: continue
                    biweeklyShiftTypes[day] = type
                }
            }

            val dayNotes = mutableMapOf<Long, String>()
            root.optJSONObject("dayNotes")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val day = key.toLongOrNull() ?: continue
                    val note = obj.optString(key, "").trim().take(200)
                    if (note.isNotEmpty()) dayNotes[day] = note
                }
            }

            val history = root.optJSONArray("shiftHistory")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val epochDay = o.optLong("epochDay", Long.MIN_VALUE)
                    if (epochDay == Long.MIN_VALUE) return@mapNotNull null
                    ShiftHistoryRecord(
                        epochDay = epochDay,
                        workMinutes = o.optInt("workMinutes", 0).coerceAtLeast(0),
                        restMinutes = o.optInt("restMinutes", 0).coerceAtLeast(0),
                        modeName = o.optString("modeName", "استراحت").ifBlank { "استراحت" },
                        shiftType = ShiftType.fromId(o.optString("shiftType", null)) ?: ShiftType.MORNING,
                    )
                }.sortedByDescending { it.epochDay }.take(180)
            } ?: fallback.shiftHistory

            val customPresets = root.optJSONArray("customPresets")?.let { arr ->
                val bySlot = mutableMapOf<Int, CustomShiftPreset>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val slotId = o.optInt("slotId", -1)
                    if (slotId !in 0..2) continue
                    val pModes = o.optJSONArray("modes")?.let { mArr ->
                        if (mArr.length() != 3) defaultModes
                        else (0 until 3).map { idx ->
                            val mo = mArr.optJSONObject(idx) ?: JSONObject()
                            val fb = defaultModes[idx]
                            RestModeConfig(
                                id = mo.optInt("id", fb.id).coerceIn(0, 2),
                                name = mo.optString("name", fb.name).ifBlank { fb.name }.take(18),
                                workMinutes = mo.optInt("workMinutes", fb.workMinutes).coerceIn(1, 240),
                                restMinutes = mo.optInt("restMinutes", fb.restMinutes).coerceIn(1, 180),
                                startOffsetMinutes = mo.optInt("startOffsetMinutes", fb.startOffsetMinutes).coerceIn(0, 420),
                            )
                        }
                    } ?: defaultModes
                    val rawName = o.optString("name", "").trim().take(24)
                    bySlot[slotId] = CustomShiftPreset(
                        slotId = slotId,
                        name = rawName.ifBlank { "حالت شخصی ${slotId + 1}" },
                        shiftStartHour = o.optInt("shiftStartHour", ShiftConfig.DEFAULT_MORNING_START_HOUR).coerceIn(0, 23),
                        shiftStartMinute = o.optInt("shiftStartMinute", ShiftConfig.DEFAULT_MORNING_START_MINUTE).coerceIn(0, 59),
                        shiftEndHour = o.optInt("shiftEndHour", ShiftConfig.DEFAULT_MORNING_END_HOUR).coerceIn(0, 23),
                        shiftEndMinute = o.optInt("shiftEndMinute", ShiftConfig.DEFAULT_MORNING_END_MINUTE).coerceIn(0, 59),
                        activeShiftType = ShiftType.fromId(o.optString("activeShiftType", null)) ?: ShiftType.MORNING,
                        activeModeId = o.optInt("activeModeId", 0).coerceIn(0, 2),
                        modes = pModes,
                        firstRestMinutes = if (o.optInt("firstRestMinutes", 30) >= 45) 60 else 30,
                        manualScheduleMode = o.optBoolean("manualScheduleMode", false),
                    )
                }
                bySlot.values.sortedBy { it.slotId }
            } ?: fallback.customPresets

            fallback.copy(
                shiftStartHour = root.optInt("shiftStartHour", fallback.shiftStartHour).coerceIn(0, 23),
                shiftStartMinute = root.optInt("shiftStartMinute", fallback.shiftStartMinute).coerceIn(0, 59),
                shiftEndHour = root.optInt("shiftEndHour", fallback.shiftEndHour).coerceIn(0, 23),
                shiftEndMinute = root.optInt("shiftEndMinute", fallback.shiftEndMinute).coerceIn(0, 59),
                activeShiftType = ShiftType.fromId(root.optString("activeShiftType", null)) ?: fallback.activeShiftType,
                morningStartHour = root.optInt("morningStartHour", fallback.morningStartHour).coerceIn(0, 23),
                morningStartMinute = root.optInt("morningStartMinute", fallback.morningStartMinute).coerceIn(0, 59),
                morningEndHour = root.optInt("morningEndHour", fallback.morningEndHour).coerceIn(0, 23),
                morningEndMinute = root.optInt("morningEndMinute", fallback.morningEndMinute).coerceIn(0, 59),
                nightStartHour = root.optInt("nightStartHour", fallback.nightStartHour).coerceIn(0, 23),
                nightStartMinute = root.optInt("nightStartMinute", fallback.nightStartMinute).coerceIn(0, 59),
                nightEndHour = root.optInt("nightEndHour", fallback.nightEndHour).coerceIn(0, 23),
                nightEndMinute = root.optInt("nightEndMinute", fallback.nightEndMinute).coerceIn(0, 59),
                activeModeId = root.optInt("activeModeId", fallback.activeModeId).coerceIn(0, 2),
                modes = modes,
                soundEnabled = root.optBoolean("soundEnabled", fallback.soundEnabled),
                vibrationEnabled = root.optBoolean("vibrationEnabled", fallback.vibrationEnabled),
                backgroundNotifyEnabled = root.optBoolean("backgroundNotifyEnabled", fallback.backgroundNotifyEnabled),
                workMelody = MelodyStyle.fromId(root.optString("workMelody", fallback.workMelody.id)),
                restMelody = MelodyStyle.fromId(root.optString("restMelody", fallback.restMelody.id)),
                endMelody = MelodyStyle.fromId(root.optString("endMelody", fallback.endMelody.id)),
                preAlertMelody = MelodyStyle.fromId(root.optString("preAlertMelody", fallback.preAlertMelody.id)),
                volume = root.optDouble("volume", fallback.volume.toDouble()).toFloat().coerceIn(0.1f, 1.0f),
                repeatCount = root.optInt("repeatCount", fallback.repeatCount).coerceIn(1, 4),
                darkTheme = root.optBoolean("darkTheme", fallback.darkTheme),
                keepScreenOn = root.optBoolean("keepScreenOn", fallback.keepScreenOn),
                dialDisplayMode = runCatching {
                    DialDisplayMode.valueOf(root.optString("dialDisplayMode", fallback.dialDisplayMode.name))
                }.getOrDefault(fallback.dialDisplayMode),
                biweeklyAssignments = biweeklyAssignments,
                autoCalendarSchedule = root.optBoolean("autoCalendarSchedule", fallback.autoCalendarSchedule),
                preAlertMinutes = root.optInt("preAlertMinutes", fallback.preAlertMinutes).coerceIn(0, 15),
                ongoingStatusNotification = root.optBoolean("ongoingStatusNotification", fallback.ongoingStatusNotification),
                repeatUntilDismissed = root.optBoolean("repeatUntilDismissed", fallback.repeatUntilDismissed),
                biweeklyShiftTypes = biweeklyShiftTypes,
                shiftHistory = history,
                dailyRotationSchedule = dailyRotation,
                firstRestMinutes = if (root.optInt("firstRestMinutes", fallback.firstRestMinutes) >= 45) 60 else 30,
                manualScheduleMode = root.optBoolean("manualScheduleMode", fallback.manualScheduleMode),
                dayNotes = dayNotes,
                customPresets = customPresets,
                deskClockAnalog = root.optBoolean("deskClockAnalog", fallback.deskClockAnalog),
                deskClockDimMode = root.optBoolean("deskClockDimMode", fallback.deskClockDimMode),
                deskClockLandscapeLock = root.optBoolean("deskClockLandscapeLock", fallback.deskClockLandscapeLock),
                downloadLink = root.optString("downloadLink", fallback.downloadLink)
                    .trim()
                    .take(300)
                    .ifBlank { fallback.downloadLink },
            )
        } catch (_: Exception) {
            null
        }
    }
}
