package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.ShiftAlarmScheduler
import com.example.audio.MelodyPlayer
import com.example.data.ShiftBackupManager
import com.example.data.ShiftPreferencesRepository
import com.example.domain.BiweeklyPeriod
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.model.ActiveAlertEvent
import com.example.model.AlertKind
import com.example.model.CustomShiftPreset
import com.example.model.DialDisplayMode
import com.example.model.MelodyStyle
import com.example.model.RestModeConfig
import com.example.model.ShiftConfig
import com.example.model.ShiftGreetingEvent
import com.example.model.ShiftGreetingKind
import com.example.model.ShiftHistoryRecord
import com.example.model.ShiftPhaseType
import com.example.model.ShiftRuntimeState
import com.example.model.ShiftType
import com.example.model.SoundProfile
import com.example.widget.ShiftWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ShiftClockViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ShiftPreferencesRepository(application)
    private val melodyPlayer = MelodyPlayer(application)

    val config: StateFlow<ShiftConfig> = repo.config

    private val _runtimeState = MutableStateFlow(ShiftScheduleEngine.evaluate(repo.config.value))
    val runtimeState: StateFlow<ShiftRuntimeState> = _runtimeState.asStateFlow()

    private val _activeAlert = MutableStateFlow<ActiveAlertEvent?>(null)
    val activeAlert: StateFlow<ActiveAlertEvent?> = _activeAlert.asStateFlow()

    private val _greetingEvent = MutableStateFlow<ShiftGreetingEvent?>(null)
    val greetingEvent: StateFlow<ShiftGreetingEvent?> = _greetingEvent.asStateFlow()

    private val _previewingKey = MutableStateFlow<String?>(null)
    val previewingKey: StateFlow<String?> = _previewingKey.asStateFlow()

    data class PendingScheduleChange(
        val summary: String,
        val transform: (ShiftConfig) -> ShiftConfig,
    )

    private val _pendingScheduleChange = MutableStateFlow<PendingScheduleChange?>(null)
    val pendingScheduleChange: StateFlow<PendingScheduleChange?> = _pendingScheduleChange.asStateFlow()

    private var lastPhase: ShiftPhaseType? = null
    private var lastBlockIndex: Int? = null
    private var lastEpochDay: Long = -1L
    private var lastPreAlertKey: String? = null

    init {
        ShiftAlarmScheduler.ensureNotificationChannel(application)
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        lastEpochDay = todayEpoch
        syncModeFromCalendarIfNeeded(todayEpoch)
        ShiftAlarmScheduler.scheduleNextTransition(application, repo.config.value)
        ShiftAlarmScheduler.updateOngoingNotification(application, repo.config.value)
        startTicker()
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val todayEpoch = PersianCalendarUtil.todayEpochDay(now)
                if (todayEpoch != lastEpochDay) {
                    lastEpochDay = todayEpoch
                    syncModeFromCalendarIfNeeded(todayEpoch)
                }
                val cfg = repo.config.value
                val evaluated = ShiftScheduleEngine.evaluate(cfg, now)
                _runtimeState.value = evaluated

                val prevPhase = lastPhase
                val prevBlock = lastBlockIndex
                val curPhase = evaluated.phase
                val curBlock = evaluated.currentBlock?.index

                // Pre-alert chime X minutes before next phase switch
                if (
                    cfg.preAlertMinutes > 0 &&
                    cfg.soundEnabled &&
                    (curPhase == ShiftPhaseType.WORK || curPhase == ShiftPhaseType.REST) &&
                    evaluated.remainingPhaseSeconds in 1..(cfg.preAlertMinutes * 60) &&
                    evaluated.remainingPhaseSeconds >= cfg.preAlertMinutes * 60 - 2
                ) {
                    val key = "${todayEpoch}_${curBlock}_${cfg.preAlertMinutes}"
                    if (lastPreAlertKey != key) {
                        lastPreAlertKey = key
                        _activeAlert.value = ActiveAlertEvent(
                            kind = AlertKind.PRE_ALERT,
                            triggeredAtMillis = now,
                            nextTransitionClockMinutes = evaluated.nextTransitionClockMinutes
                        )
                        melodyPlayer.playPreAlert(
                            volume = (cfg.volume * 0.8f).coerceAtLeast(0.25f),
                            vibrate = cfg.vibrationEnabled,
                            style = cfg.preAlertMelody,
                        )
                        ShiftWidgetProvider.updateAllWidgets(getApplication())
                    }
                }

                if (prevPhase != null && (prevPhase != curPhase || prevBlock != curBlock)) {
                    val isShiftStart = prevPhase == ShiftPhaseType.BEFORE_SHIFT &&
                        (curPhase == ShiftPhaseType.WORK || curPhase == ShiftPhaseType.REST)
                    val isShiftEnd = (prevPhase == ShiftPhaseType.WORK || prevPhase == ShiftPhaseType.REST) &&
                        (curPhase == ShiftPhaseType.AFTER_SHIFT || curPhase == ShiftPhaseType.BEFORE_SHIFT)

                    when {
                        isShiftStart -> {
                            showGreeting(ShiftGreetingKind.SHIFT_START, cfg)
                        }
                        isShiftEnd -> {
                            recordTodayShift()
                            if (cfg.midShiftOverride != null) {
                                repo.updateConfig(immediate = true) { it.copy(midShiftOverride = null) }
                            }
                            showGreeting(ShiftGreetingKind.SHIFT_END, cfg)
                        }
                        else -> {
                            val alertKind = when {
                                curPhase == ShiftPhaseType.REST -> AlertKind.REST_START
                                curPhase == ShiftPhaseType.WORK -> AlertKind.WORK_START
                                else -> null
                            }
                            if (alertKind != null) {
                                triggerAlert(alertKind, cfg, evaluated.nextTransitionClockMinutes)
                            }
                        }
                    }
                    ShiftAlarmScheduler.scheduleNextTransition(getApplication(), cfg)
                    ShiftAlarmScheduler.updateOngoingNotification(getApplication(), cfg)
                    ShiftWidgetProvider.updateAllWidgets(getApplication())
                }

                lastPhase = curPhase
                lastBlockIndex = curBlock

                val millisToNextSecond = 1000L - (now % 1000L)
                delay(millisToNextSecond.coerceIn(100L, 1000L))
            }
        }
    }

    private fun triggerAlert(
        kind: AlertKind,
        cfg: ShiftConfig,
        nextTransitionClockMinutes: Int?,
    ) {
        _activeAlert.value = ActiveAlertEvent(
            kind = kind,
            triggeredAtMillis = System.currentTimeMillis(),
            nextTransitionClockMinutes = nextTransitionClockMinutes,
        )
        if (cfg.soundEnabled) {
            val style = when (kind) {
                AlertKind.WORK_START -> cfg.workMelody
                AlertKind.REST_START -> cfg.restMelody
                AlertKind.SHIFT_END -> cfg.endMelody
                AlertKind.PRE_ALERT -> cfg.preAlertMelody
            }
            melodyPlayer.play(
                style = style,
                kind = kind,
                volume = cfg.volume,
                repeatCount = cfg.repeatCount,
                vibrate = cfg.vibrationEnabled,
                customUri = cfg.customSoundUriFor(kind),
                maxDurationMs = 12_000L,
                loopUntilStopped = cfg.repeatUntilDismissed && kind != AlertKind.PRE_ALERT,
            )
        }
    }

    fun triggerTestAlarm() {
        val cfg = repo.config.value
        val evaluated = ShiftScheduleEngine.evaluate(cfg)
        val kind = if (evaluated.phase == ShiftPhaseType.WORK) AlertKind.REST_START else AlertKind.WORK_START
        _activeAlert.value = ActiveAlertEvent(
            kind = kind,
            triggeredAtMillis = System.currentTimeMillis(),
            nextTransitionClockMinutes = evaluated.nextTransitionClockMinutes,
        )
        val style = if (kind == AlertKind.WORK_START) cfg.workMelody else cfg.restMelody
        melodyPlayer.play(
            style = style,
            kind = kind,
            volume = cfg.volume,
            repeatCount = cfg.repeatCount,
            vibrate = cfg.vibrationEnabled,
            customUri = cfg.customSoundUriFor(kind),
            maxDurationMs = 10_000L,
            loopUntilStopped = cfg.repeatUntilDismissed,
        )
    }

    fun dismissAlert() {
        melodyPlayer.stop()
        _activeAlert.value = null
    }

    fun snoozeAlert(snoozeMinutes: Int = 5) {
        val currentKind = _activeAlert.value?.kind ?: AlertKind.REST_START
        melodyPlayer.stop()
        _activeAlert.value = null
        if (currentKind != AlertKind.PRE_ALERT) {
            ShiftAlarmScheduler.scheduleSnooze(getApplication(), currentKind, snoozeMinutes)
        }
    }

    private fun showGreeting(kind: ShiftGreetingKind, cfg: ShiftConfig) {
        _greetingEvent.value = ShiftGreetingEvent(
            kind = kind,
            triggeredAtMillis = System.currentTimeMillis()
        )
        if (cfg.soundEnabled) {
            melodyPlayer.playShiftGreeting(
                isStart = kind == ShiftGreetingKind.SHIFT_START,
                volume = (cfg.volume * 0.72f).coerceIn(0.30f, 0.78f)
            )
        }
    }

    fun previewGreeting(kind: ShiftGreetingKind) {
        val cfg = repo.config.value
        _greetingEvent.value = ShiftGreetingEvent(
            kind = kind,
            triggeredAtMillis = System.currentTimeMillis()
        )
        melodyPlayer.playShiftGreeting(
            isStart = kind == ShiftGreetingKind.SHIFT_START,
            volume = (cfg.volume * 0.72f).coerceIn(0.30f, 0.78f)
        )
    }

    fun dismissGreeting() {
        _greetingEvent.value = null
    }

    fun selectMode(modeId: Int) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange {
            it.copy(
                activeModeId = modeId.coerceIn(0, 2),
                lastAutoRotatedEpochDay = todayEpoch,
            )
        }
    }

    fun updateShiftStart(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        applyConfigChange { cfg ->
            if (cfg.activeShiftType == ShiftType.MORNING) {
                cfg.copy(
                    shiftStartHour = h,
                    shiftStartMinute = m,
                    morningStartHour = h,
                    morningStartMinute = m,
                    midShiftOverride = null,
                )
            } else {
                cfg.copy(
                    shiftStartHour = h,
                    shiftStartMinute = m,
                    nightStartHour = h,
                    nightStartMinute = m,
                    midShiftOverride = null,
                )
            }
        }
    }

    fun updateShiftEnd(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        applyConfigChange { cfg ->
            if (cfg.activeShiftType == ShiftType.MORNING) {
                cfg.copy(
                    shiftEndHour = h,
                    shiftEndMinute = m,
                    morningEndHour = h,
                    morningEndMinute = m,
                    midShiftOverride = null,
                )
            } else {
                cfg.copy(
                    shiftEndHour = h,
                    shiftEndMinute = m,
                    nightEndHour = h,
                    nightEndMinute = m,
                    midShiftOverride = null,
                )
            }
        }
    }

    fun applyMorningShiftPreset() {
        applyConfigChange { cfg ->
            cfg.copy(
                activeShiftType = ShiftType.MORNING,
                shiftStartHour = cfg.morningStartHour,
                shiftStartMinute = cfg.morningStartMinute,
                shiftEndHour = cfg.morningEndHour,
                shiftEndMinute = cfg.morningEndMinute,
                midShiftOverride = null,
            )
        }
    }

    fun applyNightShiftPreset() {
        applyConfigChange { cfg ->
            cfg.copy(
                activeShiftType = ShiftType.NIGHT,
                shiftStartHour = cfg.nightStartHour,
                shiftStartMinute = cfg.nightStartMinute,
                shiftEndHour = cfg.nightEndHour,
                shiftEndMinute = cfg.nightEndMinute,
                midShiftOverride = null,
            )
        }
    }

    fun saveCurrentAsMorningPreset() {
        applyConfigChange { cfg ->
            cfg.copy(
                activeShiftType = ShiftType.MORNING,
                morningStartHour = cfg.shiftStartHour,
                morningStartMinute = cfg.shiftStartMinute,
                morningEndHour = cfg.shiftEndHour,
                morningEndMinute = cfg.shiftEndMinute,
            )
        }
    }

    fun saveCurrentAsNightPreset() {
        applyConfigChange { cfg ->
            cfg.copy(
                activeShiftType = ShiftType.NIGHT,
                nightStartHour = cfg.shiftStartHour,
                nightStartMinute = cfg.shiftStartMinute,
                nightEndHour = cfg.shiftEndHour,
                nightEndMinute = cfg.shiftEndMinute,
            )
        }
    }

    fun resetShiftPresetsToDefault() {
        applyConfigChange { cfg ->
            val useMorning = cfg.activeShiftType == ShiftType.MORNING
            cfg.copy(
                morningStartHour = ShiftConfig.DEFAULT_MORNING_START_HOUR,
                morningStartMinute = ShiftConfig.DEFAULT_MORNING_START_MINUTE,
                morningEndHour = ShiftConfig.DEFAULT_MORNING_END_HOUR,
                morningEndMinute = ShiftConfig.DEFAULT_MORNING_END_MINUTE,
                nightStartHour = ShiftConfig.DEFAULT_NIGHT_START_HOUR,
                nightStartMinute = ShiftConfig.DEFAULT_NIGHT_START_MINUTE,
                nightEndHour = ShiftConfig.DEFAULT_NIGHT_END_HOUR,
                nightEndMinute = ShiftConfig.DEFAULT_NIGHT_END_MINUTE,
                shiftStartHour = if (useMorning) ShiftConfig.DEFAULT_MORNING_START_HOUR else ShiftConfig.DEFAULT_NIGHT_START_HOUR,
                shiftStartMinute = if (useMorning) ShiftConfig.DEFAULT_MORNING_START_MINUTE else ShiftConfig.DEFAULT_NIGHT_START_MINUTE,
                shiftEndHour = if (useMorning) ShiftConfig.DEFAULT_MORNING_END_HOUR else ShiftConfig.DEFAULT_NIGHT_END_HOUR,
                shiftEndMinute = if (useMorning) ShiftConfig.DEFAULT_MORNING_END_MINUTE else ShiftConfig.DEFAULT_NIGHT_END_MINUTE,
                midShiftOverride = null,
            )
        }
    }

    fun confirmPendingScheduleChange(fromNowOnOnly: Boolean) {
        val pending = _pendingScheduleChange.value ?: return
        _pendingScheduleChange.value = null
        val nowMillis = System.currentTimeMillis()
        val todayEpoch = PersianCalendarUtil.todayEpochDay(nowMillis)
        applyConfigChange { currentCfg ->
            val transformed = pending.transform(currentCfg)
            if (fromNowOnOnly) {
                val override = ShiftScheduleEngine.createMidShiftOverride(
                    config = currentCfg,
                    nowMillis = nowMillis,
                    targetModeId = transformed.activeModeId,
                )
                val updatedNotes = if (override != null) {
                    val splitClock = ShiftScheduleEngine.formatClockHHMM(
                        currentCfg.shiftStartHour * 60 +
                            currentCfg.shiftStartMinute +
                            override.splitOffsetMinutes
                    )
                    val autoEntry = "تغییر از ساعت $splitClock: ${pending.summary}"
                    val nextNotes = transformed.dayNotes.toMutableMap()
                    val existing = nextNotes[todayEpoch]?.trim().orEmpty()
                    val merged = when {
                        existing.isEmpty() -> autoEntry
                        existing.contains(autoEntry) -> existing
                        else -> "$existing | $autoEntry"
                    }.take(200)
                    nextNotes[todayEpoch] = merged
                    nextNotes
                } else {
                    transformed.dayNotes
                }
                transformed.copy(
                    midShiftOverride = override,
                    dayNotes = updatedNotes,
                )
            } else {
                transformed.copy(midShiftOverride = null)
            }
        }
    }

    fun dismissPendingScheduleChange() {
        _pendingScheduleChange.value = null
    }

    fun clearMidShiftOverride() {
        applyConfigChange { it.copy(midShiftOverride = null) }
    }

    private fun applyOrConfirmScheduleChange(
        summary: String,
        transform: (ShiftConfig) -> ShiftConfig,
    ) {
        val nowMillis = System.currentTimeMillis()
        val currentCfg = repo.config.value
        val insideShift = ShiftScheduleEngine.currentShiftStartEpochMillis(currentCfg, nowMillis) != null
        if (insideShift) {
            _pendingScheduleChange.value = PendingScheduleChange(
                summary = summary,
                transform = transform,
            )
        } else {
            applyConfigChange { cfg -> transform(cfg).copy(midShiftOverride = null) }
        }
    }

    fun setManualScheduleMode(enabled: Boolean) {
        if (!enabled) {
            val base = repo.config.value.activeMode
            val summary = "تنظیم هوشمند • کار ${base.workMinutes} / استراحت ${base.restMinutes} دقیقه"
            applyOrConfirmScheduleChange(summary) { cfg ->
                val curBase = cfg.activeMode
                val effectiveFirstRest = if (curBase.restMinutes < 60) 30 else cfg.firstRestMinutes
                cfg.copy(
                    manualScheduleMode = false,
                    firstRestMinutes = effectiveFirstRest,
                    modes = ShiftScheduleEngine.smartSyncModes(
                        modes = cfg.modes,
                        workMinutes = curBase.workMinutes,
                        restMinutes = curBase.restMinutes,
                        firstRestMinutes = effectiveFirstRest,
                    )
                )
            }
        } else {
            applyConfigChange { cfg -> cfg.copy(manualScheduleMode = true) }
        }
    }

    fun setFirstRestMinutes(minutes: Int) {
        val requested = if (minutes >= 45) 60 else 30
        val current = repo.config.value
        val base = current.modes.firstOrNull { it.id == 0 } ?: current.activeMode
        val (previewWork, previewRest) = ShiftScheduleEngine.resolveSmartCycleForFirstRest(
            currentWorkMinutes = base.workMinutes,
            currentRestMinutes = base.restMinutes,
            requestedFirstRestMinutes = requested,
        )
        applyOrConfirmScheduleChange(
            summary = "استراحت اول $requested دقیقه • کار $previewWork / استراحت $previewRest دقیقه"
        ) { cfg ->
            val cfgBase = cfg.modes.firstOrNull { it.id == 0 } ?: cfg.activeMode
            val (smartWork, smartRest) = ShiftScheduleEngine.resolveSmartCycleForFirstRest(
                currentWorkMinutes = cfgBase.workMinutes,
                currentRestMinutes = cfgBase.restMinutes,
                requestedFirstRestMinutes = requested,
            )
            cfg.copy(
                firstRestMinutes = requested,
                manualScheduleMode = false,
                modes = ShiftScheduleEngine.smartSyncModes(
                    modes = cfg.modes,
                    workMinutes = smartWork,
                    restMinutes = smartRest,
                    firstRestMinutes = requested,
                )
            )
        }
    }

    fun updateManualOpeningSegment(
        modeId: Int,
        startPhase: ShiftPhaseType,
        openingDurationMinutes: Int,
    ) {
        val phaseLabel = if (startPhase == ShiftPhaseType.REST) "استراحت" else "کار"
        applyOrConfirmScheduleChange(
            summary = "شروع با $phaseLabel ($openingDurationMinutes دقیقه)"
        ) { cfg ->
            cfg.copy(
                manualScheduleMode = true,
                modes = cfg.modes.map { mode ->
                    if (mode.id == modeId) {
                        val nextOffset = ShiftScheduleEngine.computeOffsetForOpening(
                            workMinutes = mode.workMinutes,
                            restMinutes = mode.restMinutes,
                            startPhase = startPhase,
                            openingDurationMinutes = openingDurationMinutes,
                        )
                        mode.copy(startOffsetMinutes = nextOffset)
                    } else {
                        mode
                    }
                }
            )
        }
    }

    fun resetModeToSmart(modeId: Int) {
        val target = repo.config.value.modes.firstOrNull { it.id == modeId }
        val summary = if (target != null) {
            "بازنشانی هوشمند ${target.name} (${target.workMinutes}/${target.restMinutes} دقیقه)"
        } else {
            "بازنشانی هوشمند"
        }
        applyOrConfirmScheduleChange(summary) { cfg ->
            cfg.copy(
                modes = cfg.modes.map { mode ->
                    if (mode.id == modeId) {
                        val effectiveFirstRest = if (mode.restMinutes < 60) 30 else cfg.firstRestMinutes
                        mode.copy(
                            startOffsetMinutes = ShiftScheduleEngine.computeSmartOffset(
                                modeId = mode.id,
                                workMinutes = mode.workMinutes,
                                restMinutes = mode.restMinutes,
                                firstRestMinutes = effectiveFirstRest,
                            )
                        )
                    } else {
                        mode
                    }
                }
            )
        }
    }

    fun updateRestMode(updated: RestModeConfig) {
        val safeWork = updated.workMinutes.coerceIn(1, 240)
        val safeRest = updated.restMinutes.coerceIn(1, 180)
        val currentCfg = repo.config.value
        val previous = currentCfg.modes.firstOrNull { it.id == updated.id }
        val cycleChanged = previous == null ||
            previous.workMinutes != safeWork ||
            previous.restMinutes != safeRest
        val offsetChanged = previous != null && previous.startOffsetMinutes != updated.startOffsetMinutes

        // Pure rename edits apply immediately without interrupting the user with a schedule dialog
        if (!cycleChanged && !offsetChanged) {
            applyConfigChange { cfg ->
                cfg.copy(modes = cfg.modes.map { if (it.id == updated.id) it.copy(name = updated.name) else it })
            }
            return
        }

        applyOrConfirmScheduleChange(
            summary = "کار $safeWork دقیقه • استراحت $safeRest دقیقه"
        ) { cfg ->
            val prev = cfg.modes.firstOrNull { it.id == updated.id }
            val isCycleChanged = prev == null ||
                prev.workMinutes != safeWork ||
                prev.restMinutes != safeRest
            val isOffsetChanged = prev != null && prev.startOffsetMinutes != updated.startOffsetMinutes

            if (cfg.manualScheduleMode) {
                val preservedOffset = if (prev != null && isCycleChanged && !isOffsetChanged) {
                    val opening = ShiftScheduleEngine.getOpeningSegment(prev)
                    ShiftScheduleEngine.computeOffsetForOpening(
                        workMinutes = safeWork,
                        restMinutes = safeRest,
                        startPhase = opening.phase,
                        openingDurationMinutes = opening.durationMinutes,
                    )
                } else {
                    val cycleMin = safeWork + safeRest
                    ((updated.startOffsetMinutes % cycleMin) + cycleMin) % cycleMin
                }
                val sanitized = updated.copy(
                    workMinutes = safeWork,
                    restMinutes = safeRest,
                    startOffsetMinutes = preservedOffset,
                )
                cfg.copy(modes = cfg.modes.map { if (it.id == updated.id) sanitized else it })
            } else if (isCycleChanged) {
                val effectiveFirstRest = if (safeRest < 60) 30 else cfg.firstRestMinutes
                cfg.copy(
                    firstRestMinutes = effectiveFirstRest,
                    modes = ShiftScheduleEngine.smartSyncModes(
                        modes = cfg.modes,
                        workMinutes = safeWork,
                        restMinutes = safeRest,
                        firstRestMinutes = effectiveFirstRest,
                        editedId = updated.id,
                        editedName = updated.name,
                    )
                )
            } else {
                val cycleMin = safeWork + safeRest
                val sanitized = updated.copy(
                    workMinutes = safeWork,
                    restMinutes = safeRest,
                    startOffsetMinutes = ((updated.startOffsetMinutes % cycleMin) + cycleMin) % cycleMin,
                )
                cfg.copy(modes = cfg.modes.map { if (it.id == updated.id) sanitized else it })
            }
        }
    }

    fun applyCycleToAllModes(workMinutes: Int, restMinutes: Int) {
        val safeWork = workMinutes.coerceIn(1, 240)
        val safeRest = restMinutes.coerceIn(1, 180)
        applyOrConfirmScheduleChange(
            summary = "کار $safeWork دقیقه • استراحت $safeRest دقیقه"
        ) { cfg ->
            val effectiveFirstRest = if (safeRest < 60) 30 else cfg.firstRestMinutes
            cfg.copy(
                firstRestMinutes = effectiveFirstRest,
                manualScheduleMode = false,
                modes = ShiftScheduleEngine.smartSyncModes(
                    modes = cfg.modes,
                    workMinutes = safeWork,
                    restMinutes = safeRest,
                    firstRestMinutes = effectiveFirstRest,
                )
            )
        }
    }

    fun assignBiweeklyMode(periodStartEpochDay: Long, modeId: Int?) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val nextMap = cfg.biweeklyAssignments.toMutableMap()
            if (modeId == null) {
                nextMap.remove(periodStartEpochDay)
            } else {
                nextMap.remove(periodStartEpochDay + 7L)
                nextMap.remove(periodStartEpochDay - 7L)
                nextMap[periodStartEpochDay] = modeId.coerceIn(0, 2)
            }
            val todayAssigned = PersianCalendarUtil.assignedModeForDay(nextMap, todayEpoch, cfg.dailyRotationSchedule)?.second
            val nextActiveMode = if (cfg.autoCalendarSchedule && todayAssigned != null) {
                todayAssigned
            } else {
                cfg.activeModeId
            }
            cfg.copy(
                biweeklyAssignments = nextMap,
                activeModeId = nextActiveMode,
                lastAutoRotatedEpochDay = if (cfg.autoCalendarSchedule) todayEpoch else cfg.lastAutoRotatedEpochDay,
            )
        }
    }

    fun assignBiweeklyShiftType(periodStartEpochDay: Long, shiftType: ShiftType?) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val nextMap = cfg.biweeklyShiftTypes.toMutableMap()
            if (shiftType == null) {
                nextMap.remove(periodStartEpochDay)
            } else {
                nextMap.remove(periodStartEpochDay + 7L)
                nextMap.remove(periodStartEpochDay - 7L)
                nextMap[periodStartEpochDay] = shiftType
            }
            val todayShift = PersianCalendarUtil.assignedValueForDay(nextMap, todayEpoch)?.second
            if (cfg.autoCalendarSchedule && todayShift != null) {
                when (todayShift) {
                    ShiftType.MORNING -> cfg.copy(
                        biweeklyShiftTypes = nextMap,
                        activeShiftType = ShiftType.MORNING,
                        shiftStartHour = cfg.morningStartHour,
                        shiftStartMinute = cfg.morningStartMinute,
                        shiftEndHour = cfg.morningEndHour,
                        shiftEndMinute = cfg.morningEndMinute,
                    )
                    ShiftType.NIGHT -> cfg.copy(
                        biweeklyShiftTypes = nextMap,
                        activeShiftType = ShiftType.NIGHT,
                        shiftStartHour = cfg.nightStartHour,
                        shiftStartMinute = cfg.nightStartMinute,
                        shiftEndHour = cfg.nightEndHour,
                        shiftEndMinute = cfg.nightEndMinute,
                    )
                }
            } else {
                cfg.copy(biweeklyShiftTypes = nextMap)
            }
        }
    }

    fun autoFillBiweeklyRotation(startPeriod: BiweeklyPeriod, startingModeId: Int) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val nextMap = cfg.biweeklyAssignments.toMutableMap()
            val nextShifts = cfg.biweeklyShiftTypes.toMutableMap()
            val initialShift = cfg.biweeklyShiftTypes[startPeriod.startEpochDay]
            for (weekOffset in -1 until 12) {
                nextMap.remove(startPeriod.startEpochDay + weekOffset * 7L)
                if (initialShift != null) {
                    nextShifts.remove(startPeriod.startEpochDay + weekOffset * 7L)
                }
            }
            for (step in 0 until 6) {
                val period = PersianCalendarUtil.shiftBiweeklyPeriod(startPeriod, step)
                nextMap[period.startEpochDay] = (startingModeId + step) % 3
                if (initialShift != null) {
                    nextShifts[period.startEpochDay] = if (step % 2 == 0) {
                        initialShift
                    } else if (initialShift == ShiftType.MORNING) {
                        ShiftType.NIGHT
                    } else {
                        ShiftType.MORNING
                    }
                }
            }
            val todayAssigned = PersianCalendarUtil.assignedModeForDay(nextMap, todayEpoch, cfg.dailyRotationSchedule)?.second
            val nextActive = if (cfg.autoCalendarSchedule && todayAssigned != null) {
                todayAssigned
            } else {
                cfg.activeModeId
            }
            cfg.copy(
                biweeklyAssignments = nextMap,
                biweeklyShiftTypes = nextShifts,
                activeModeId = nextActive,
                lastAutoRotatedEpochDay = if (cfg.autoCalendarSchedule) todayEpoch else cfg.lastAutoRotatedEpochDay,
            )
        }
    }

    fun toggleAutoCalendarSchedule() {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val enabled = !cfg.autoCalendarSchedule
            val assigned = PersianCalendarUtil.assignedModeForDay(cfg.biweeklyAssignments, todayEpoch, cfg.dailyRotationSchedule)?.second
            val assignedShift = PersianCalendarUtil.assignedValueForDay(cfg.biweeklyShiftTypes, todayEpoch)?.second
            var updated = cfg.copy(
                autoCalendarSchedule = enabled,
                activeModeId = if (enabled && assigned != null) assigned else cfg.activeModeId,
                lastAutoRotatedEpochDay = if (enabled) todayEpoch else cfg.lastAutoRotatedEpochDay,
            )
            if (enabled && assignedShift != null) {
                updated = when (assignedShift) {
                    ShiftType.MORNING -> updated.copy(
                        activeShiftType = ShiftType.MORNING,
                        shiftStartHour = updated.morningStartHour,
                        shiftStartMinute = updated.morningStartMinute,
                        shiftEndHour = updated.morningEndHour,
                        shiftEndMinute = updated.morningEndMinute,
                    )
                    ShiftType.NIGHT -> updated.copy(
                        activeShiftType = ShiftType.NIGHT,
                        shiftStartHour = updated.nightStartHour,
                        shiftStartMinute = updated.nightStartMinute,
                        shiftEndHour = updated.nightEndHour,
                        shiftEndMinute = updated.nightEndMinute,
                    )
                }
            }
            updated
        }
    }

    fun recordTodayShift() {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val eval = ShiftScheduleEngine.evaluate(cfg)
            val shiftType = if (cfg.isOvernight) ShiftType.NIGHT else ShiftType.MORNING
            val newRecord = ShiftHistoryRecord(
                epochDay = todayEpoch,
                workMinutes = eval.totalWorkMinutes,
                restMinutes = eval.totalRestMinutes,
                modeName = cfg.activeMode.name,
                shiftType = shiftType,
            )
            val nextHistory = cfg.shiftHistory.filterNot { it.epochDay == todayEpoch } + newRecord
            cfg.copy(shiftHistory = nextHistory.sortedByDescending { it.epochDay }.take(180))
        }
    }

    fun updateHistoryRecord(updated: ShiftHistoryRecord) {
        applyConfigChange { cfg ->
            val nextHistory = cfg.shiftHistory.map { if (it.epochDay == updated.epochDay) updated else it }
            cfg.copy(shiftHistory = nextHistory.sortedByDescending { it.epochDay })
        }
    }

    fun deleteHistoryRecord(epochDay: Long) {
        applyConfigChange { cfg ->
            val nextHistory = cfg.shiftHistory.filterNot { it.epochDay == epochDay }
            cfg.copy(shiftHistory = nextHistory)
        }
    }

    private fun syncModeFromCalendarIfNeeded(todayEpoch: Long = PersianCalendarUtil.todayEpochDay()) {
        val cfg = repo.config.value
        if (!cfg.autoCalendarSchedule) return
        if (cfg.lastAutoRotatedEpochDay == todayEpoch) return

        val assigned = PersianCalendarUtil.assignedModeForDay(cfg.biweeklyAssignments, todayEpoch, cfg.dailyRotationSchedule)?.second
        val assignedShift = PersianCalendarUtil.assignedValueForDay(cfg.biweeklyShiftTypes, todayEpoch)?.second
        var next = cfg.copy(lastAutoRotatedEpochDay = todayEpoch)
        var changed = false
        if (assigned != null && assigned != cfg.activeModeId) {
            next = next.copy(activeModeId = assigned)
            changed = true
        }
        if (assignedShift != null) {
            val wantMorning = assignedShift == ShiftType.MORNING
            if (wantMorning && !cfg.isMorningShiftPreset) {
                next = next.copy(
                    activeShiftType = ShiftType.MORNING,
                    shiftStartHour = cfg.morningStartHour,
                    shiftStartMinute = cfg.morningStartMinute,
                    shiftEndHour = cfg.morningEndHour,
                    shiftEndMinute = cfg.morningEndMinute,
                )
                changed = true
            } else if (!wantMorning && !cfg.isNightShiftPreset) {
                next = next.copy(
                    activeShiftType = ShiftType.NIGHT,
                    shiftStartHour = cfg.nightStartHour,
                    shiftStartMinute = cfg.nightStartMinute,
                    shiftEndHour = cfg.nightEndHour,
                    shiftEndMinute = cfg.nightEndMinute,
                )
                changed = true
            }
        }
        repo.updateConfig { next }
        if (changed) {
            val evaluated = ShiftScheduleEngine.evaluate(next)
            _runtimeState.value = evaluated
            lastPhase = evaluated.phase
            lastBlockIndex = evaluated.currentBlock?.index
            ShiftAlarmScheduler.scheduleNextTransition(getApplication(), next)
            ShiftAlarmScheduler.updateOngoingNotification(getApplication(), next)
            ShiftWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun toggleSound() {
        val next = !repo.config.value.soundEnabled
        if (!next) {
            melodyPlayer.stop()
            _previewingKey.value = null
        }
        applyConfigChange { it.copy(soundEnabled = next) }
    }

    fun toggleVibration() {
        applyConfigChange { it.copy(vibrationEnabled = !it.vibrationEnabled) }
    }

    fun toggleBackgroundNotify() {
        applyConfigChange { it.copy(backgroundNotifyEnabled = !it.backgroundNotifyEnabled) }
    }

    fun toggleOngoingNotification() {
        applyConfigChange { it.copy(ongoingStatusNotification = !it.ongoingStatusNotification) }
    }

    fun toggleRepeatUntilDismissed() {
        applyConfigChange { it.copy(repeatUntilDismissed = !it.repeatUntilDismissed) }
    }

    fun setPreAlertMinutes(minutes: Int) {
        applyConfigChange { it.copy(preAlertMinutes = minutes.coerceIn(0, 15)) }
    }

    fun toggleDarkTheme() {
        applyConfigChange { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleKeepScreenOn() {
        applyConfigChange { it.copy(keepScreenOn = !it.keepScreenOn) }
    }

    fun setDialDisplayMode(mode: DialDisplayMode) {
        applyConfigChange { it.copy(dialDisplayMode = mode) }
    }

    fun setWorkMelody(style: MelodyStyle) {
        applyConfigChange { it.copy(workMelody = style) }
    }

    fun setRestMelody(style: MelodyStyle) {
        applyConfigChange { it.copy(restMelody = style) }
    }

    fun setEndMelody(style: MelodyStyle) {
        applyConfigChange { it.copy(endMelody = style) }
    }

    fun setPreAlertMelody(style: MelodyStyle) {
        applyConfigChange { it.copy(preAlertMelody = style) }
    }

    fun applySoundProfile(profile: SoundProfile) {
        if (profile == SoundProfile.SILENT) {
            melodyPlayer.stop()
            _previewingKey.value = null
        }
        applyConfigChange { cfg ->
            when (profile) {
                SoundProfile.SILENT -> cfg.copy(
                    soundEnabled = false,
                    vibrationEnabled = true,
                )
                SoundProfile.NORMAL -> cfg.copy(
                    soundEnabled = true,
                    vibrationEnabled = true,
                    volume = 0.72f,
                    repeatCount = 1,
                    repeatUntilDismissed = false,
                    preAlertMinutes = 2,
                )
                SoundProfile.LOUD -> cfg.copy(
                    soundEnabled = true,
                    vibrationEnabled = true,
                    volume = 1.0f,
                    repeatCount = 4,
                    repeatUntilDismissed = true,
                    preAlertMinutes = 5,
                    workMelody = MelodyStyle.VDM_FX_1,
                    restMelody = MelodyStyle.VDM_FX_2,
                    endMelody = MelodyStyle.VDM_FX_3,
                    preAlertMelody = MelodyStyle.TRIPLE_BEEP,
                )
            }
        }
    }

    fun setDayNote(epochDay: Long, note: String?) {
        applyConfigChange { cfg ->
            val trimmed = note?.trim().orEmpty().take(200)
            val nextNotes = cfg.dayNotes.toMutableMap()
            if (trimmed.isEmpty()) {
                nextNotes.remove(epochDay)
            } else {
                nextNotes[epochDay] = trimmed
            }
            cfg.copy(dayNotes = nextNotes)
        }
    }

    fun exportBackupJson(): String = ShiftBackupManager.exportToJson(repo.config.value)

    fun restoreBackupJson(json: String): Boolean {
        val restored = ShiftBackupManager.importFromJson(json, repo.config.value) ?: return false
        melodyPlayer.stop()
        _previewingKey.value = null
        applyConfigChange { restored }
        return true
    }

    fun saveCustomPreset(slotId: Int, rawName: String) {
        val safeSlot = slotId.coerceIn(0, 2)
        val trimmedName = rawName.trim().take(24).ifBlank { "حالت شخصی ${safeSlot + 1}" }
        applyConfigChange { cfg ->
            val snapshot = CustomShiftPreset(
                slotId = safeSlot,
                name = trimmedName,
                shiftStartHour = cfg.shiftStartHour,
                shiftStartMinute = cfg.shiftStartMinute,
                shiftEndHour = cfg.shiftEndHour,
                shiftEndMinute = cfg.shiftEndMinute,
                activeShiftType = cfg.activeShiftType,
                activeModeId = cfg.activeModeId,
                modes = cfg.modes.map { it.copy() },
                firstRestMinutes = cfg.firstRestMinutes,
                manualScheduleMode = cfg.manualScheduleMode,
            )
            val updated = cfg.customPresets
                .filterNot { it.slotId == safeSlot }
                .plus(snapshot)
                .sortedBy { it.slotId }
            cfg.copy(customPresets = updated)
        }
    }

    fun applyCustomPreset(slotId: Int) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val preset = cfg.customPresets.firstOrNull { it.slotId == slotId } ?: return@applyConfigChange cfg
            cfg.copy(
                shiftStartHour = preset.shiftStartHour,
                shiftStartMinute = preset.shiftStartMinute,
                shiftEndHour = preset.shiftEndHour,
                shiftEndMinute = preset.shiftEndMinute,
                activeShiftType = preset.activeShiftType,
                activeModeId = preset.activeModeId.coerceIn(0, 2),
                modes = preset.modes.map { it.copy() },
                firstRestMinutes = if (preset.firstRestMinutes >= 45) 60 else 30,
                manualScheduleMode = preset.manualScheduleMode,
                lastAutoRotatedEpochDay = todayEpoch,
                midShiftOverride = null,
            )
        }
    }

    fun renameCustomPreset(slotId: Int, newName: String) {
        val safeSlot = slotId.coerceIn(0, 2)
        val trimmed = newName.trim().take(24)
        if (trimmed.isEmpty()) return
        applyConfigChange { cfg ->
            val updated = cfg.customPresets.map { preset ->
                if (preset.slotId == safeSlot) preset.copy(name = trimmed) else preset
            }
            cfg.copy(customPresets = updated)
        }
    }

    fun deleteCustomPreset(slotId: Int) {
        applyConfigChange { cfg ->
            cfg.copy(customPresets = cfg.customPresets.filterNot { it.slotId == slotId })
        }
    }

    fun toggleDeskClockAnalog() {
        applyConfigChange { it.copy(deskClockAnalog = !it.deskClockAnalog) }
    }

    fun toggleDeskClockDimMode() {
        applyConfigChange { it.copy(deskClockDimMode = !it.deskClockDimMode) }
    }

    fun toggleDeskClockLandscapeLock() {
        applyConfigChange { it.copy(deskClockLandscapeLock = !it.deskClockLandscapeLock) }
    }

    fun setCustomSound(kind: AlertKind, uri: String?, displayName: String?) {
        applyConfigChange { cfg ->
            when (kind) {
                AlertKind.WORK_START -> cfg.copy(
                    workCustomSoundUri = uri,
                    workCustomSoundName = displayName,
                    workMelody = if (uri != null) MelodyStyle.CUSTOM else if (cfg.workMelody == MelodyStyle.CUSTOM) MelodyStyle.VDM_FX_1 else cfg.workMelody,
                )
                AlertKind.REST_START -> cfg.copy(
                    restCustomSoundUri = uri,
                    restCustomSoundName = displayName,
                    restMelody = if (uri != null) MelodyStyle.CUSTOM else if (cfg.restMelody == MelodyStyle.CUSTOM) MelodyStyle.VDM_FX_2 else cfg.restMelody,
                )
                AlertKind.SHIFT_END -> cfg.copy(
                    endCustomSoundUri = uri,
                    endCustomSoundName = displayName,
                    endMelody = if (uri != null) MelodyStyle.CUSTOM else if (cfg.endMelody == MelodyStyle.CUSTOM) MelodyStyle.VDM_FX_3 else cfg.endMelody,
                )
                AlertKind.PRE_ALERT -> cfg
            }
        }
    }

    fun updateDailyRotationDay(dayIndex: Int, modeId: Int) {
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val safeIndex = dayIndex.coerceIn(0, 6)
            val safeMode = modeId.coerceIn(0, 2)
            val currentList = if (cfg.dailyRotationSchedule.size == 7) cfg.dailyRotationSchedule else PersianCalendarUtil.DEFAULT_DAILY_ROTATION
            val updated = currentList.toMutableList().apply { set(safeIndex, safeMode) }
            val assigned = PersianCalendarUtil.assignedModeForDay(cfg.biweeklyAssignments, todayEpoch, updated)?.second
            val nextMode = if (cfg.autoCalendarSchedule && assigned != null) assigned else cfg.activeModeId
            cfg.copy(
                dailyRotationSchedule = updated,
                activeModeId = nextMode,
            )
        }
    }

    fun updateEntireDailyRotation(schedule: List<Int>) {
        if (schedule.size != 7) return
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        applyConfigChange { cfg ->
            val safe = schedule.map { it.coerceIn(0, 2) }
            val assigned = PersianCalendarUtil.assignedModeForDay(cfg.biweeklyAssignments, todayEpoch, safe)?.second
            val nextMode = if (cfg.autoCalendarSchedule && assigned != null) assigned else cfg.activeModeId
            cfg.copy(
                dailyRotationSchedule = safe,
                activeModeId = nextMode,
            )
        }
    }

    fun resetDailyRotationToDefault() {
        updateEntireDailyRotation(PersianCalendarUtil.DEFAULT_DAILY_ROTATION)
    }

    fun setVolume(volume: Float) {
        repo.updateConfig(immediate = false) { it.copy(volume = volume.coerceIn(0.1f, 1.0f)) }
    }

    fun setRepeatCount(count: Int) {
        applyConfigChange { it.copy(repeatCount = count.coerceIn(1, 4)) }
    }

    fun previewMelody(key: String, style: MelodyStyle, kind: AlertKind) {
        if (_previewingKey.value == key) {
            stopPreview()
            return
        }
        val cfg = repo.config.value
        _previewingKey.value = key
        melodyPlayer.play(
            style = style,
            kind = kind,
            volume = cfg.volume,
            repeatCount = 1,
            vibrate = false,
            customUri = cfg.customSoundUriFor(kind),
            maxDurationMs = 7_500L,
            onComplete = {
                if (_previewingKey.value == key) {
                    _previewingKey.value = null
                }
            }
        )
    }

    fun setDownloadLink(rawUrl: String) {
        val sanitized = rawUrl.trim().take(300)
        applyConfigChange { it.copy(downloadLink = sanitized) }
    }

    fun stopPreview() {
        melodyPlayer.stop()
        _previewingKey.value = null
    }

    fun resetDefaults() {
        melodyPlayer.stop()
        _previewingKey.value = null
        val fresh = repo.resetToDefaults()
        val todayEpoch = PersianCalendarUtil.todayEpochDay()
        lastEpochDay = todayEpoch
        syncModeFromCalendarIfNeeded(todayEpoch)
        val effective = repo.config.value
        val evaluated = ShiftScheduleEngine.evaluate(effective)
        _runtimeState.value = evaluated
        lastPhase = evaluated.phase
        lastBlockIndex = evaluated.currentBlock?.index
        ShiftAlarmScheduler.scheduleNextTransition(getApplication(), effective)
        ShiftAlarmScheduler.updateOngoingNotification(getApplication(), effective)
        ShiftWidgetProvider.updateAllWidgets(getApplication())
    }

    private fun applyConfigChange(transform: (ShiftConfig) -> ShiftConfig) {
        val updated = repo.updateConfig(immediate = true, transform = transform)
        val evaluated = ShiftScheduleEngine.evaluate(updated)
        _runtimeState.value = evaluated
        lastPhase = evaluated.phase
        lastBlockIndex = evaluated.currentBlock?.index
        ShiftAlarmScheduler.scheduleNextTransition(getApplication(), updated)
        ShiftAlarmScheduler.updateOngoingNotification(getApplication(), updated)
        ShiftWidgetProvider.updateAllWidgets(getApplication())
    }

    override fun onCleared() {
        melodyPlayer.stop()
        super.onCleared()
    }
}
