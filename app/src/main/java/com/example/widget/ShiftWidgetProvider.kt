package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.alarm.ShiftAlarmScheduler
import com.example.data.ShiftPreferencesRepository
import com.example.domain.PersianCalendarUtil
import com.example.domain.ShiftScheduleEngine
import com.example.model.ShiftPhaseType

class ShiftWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_SELECT_MODE -> {
                val modeId = intent.getIntExtra(EXTRA_MODE_ID, 0).coerceIn(0, 2)
                val todayEpoch = PersianCalendarUtil.todayEpochDay()
                val repo = ShiftPreferencesRepository(context)
                val updated = repo.updateConfig {
                    it.copy(activeModeId = modeId, lastAutoRotatedEpochDay = todayEpoch)
                }
                ShiftAlarmScheduler.scheduleNextTransition(context, updated)
                ShiftAlarmScheduler.updateOngoingNotification(context, updated)
                updateAllWidgets(context)
            }
            ACTION_TOGGLE_SOUND -> {
                val repo = ShiftPreferencesRepository(context)
                val updated = repo.updateConfig { it.copy(soundEnabled = !it.soundEnabled) }
                ShiftAlarmScheduler.scheduleNextTransition(context, updated)
                ShiftAlarmScheduler.updateOngoingNotification(context, updated)
                updateAllWidgets(context)
            }
            ACTION_REFRESH -> {
                updateAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_SELECT_MODE = "com.aistudio.shiftclock.WIDGET_SELECT_MODE"
        const val ACTION_TOGGLE_SOUND = "com.aistudio.shiftclock.WIDGET_TOGGLE_SOUND"
        const val ACTION_REFRESH = "com.aistudio.shiftclock.WIDGET_REFRESH"
        const val EXTRA_MODE_ID = "extra_mode_id"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ShiftWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateSingleWidget(context, manager, id) }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val repo = ShiftPreferencesRepository(context)
            val config = repo.config.value
            val runtime = ShiftScheduleEngine.evaluate(config)
            val isDark = config.darkTheme

            val views = RemoteViews(context.packageName, R.layout.widget_shift_clock)

            // Root theme background
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (isDark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
            )

            // Phase badge colors & text
            val (phaseTextRes, phaseBgRes, phaseTextColor) = when (runtime.phase) {
                ShiftPhaseType.WORK -> Triple(
                    R.string.phase_work,
                    R.drawable.widget_pill_work,
                    Color.parseColor("#99F6E4")
                )
                ShiftPhaseType.REST -> Triple(
                    R.string.phase_rest,
                    R.drawable.widget_pill_rest,
                    Color.parseColor("#FDE68A")
                )
                ShiftPhaseType.BEFORE_SHIFT -> Triple(
                    R.string.phase_before_shift,
                    R.drawable.widget_pill_pre,
                    Color.parseColor("#BAE6FD")
                )
                ShiftPhaseType.AFTER_SHIFT -> Triple(
                    R.string.phase_after_shift,
                    R.drawable.widget_pill_pre,
                    Color.parseColor("#FECDD3")
                )
            }
            views.setTextViewText(R.id.widget_phase_badge, context.getString(phaseTextRes))
            views.setInt(R.id.widget_phase_badge, "setBackgroundResource", phaseBgRes)
            views.setTextColor(R.id.widget_phase_badge, phaseTextColor)

            // Jalali date + shift hours
            val jalaliShort = PersianCalendarUtil.todayJalali().formatShortNumeric()
            val rangeText = "$jalaliShort • ${ShiftScheduleEngine.formatClockHHMM(config.shiftStartHour, config.shiftStartMinute)}-${ShiftScheduleEngine.formatClockHHMM(config.shiftEndHour, config.shiftEndMinute)}"
            views.setTextViewText(R.id.widget_shift_range, rangeText)
            views.setTextColor(
                R.id.widget_shift_range,
                Color.parseColor(if (isDark) "#94A3B8" else "#475569")
            )

            // Sound toggle button
            views.setImageViewResource(
                R.id.widget_sound_toggle,
                if (config.soundEnabled) R.drawable.ic_widget_volume_up else R.drawable.ic_widget_volume_off
            )
            views.setInt(
                R.id.widget_sound_toggle,
                "setBackgroundResource",
                if (isDark) R.drawable.widget_mode_unselected_dark else R.drawable.widget_mode_unselected_light
            )
            val soundIntent = Intent(context, ShiftWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_SOUND
            }
            val soundPending = PendingIntent.getBroadcast(
                context,
                100,
                soundIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_sound_toggle, soundPending)

            // Render crisp color-coded clock dial Bitmap
            val dialBitmap = ShiftWidgetRenderer.renderDialBitmap(context, config, runtime, 520)
            views.setImageViewBitmap(R.id.widget_dial_image, dialBitmap)

            // Center live clock colors
            views.setTextColor(
                R.id.widget_live_clock,
                Color.parseColor(if (isDark) "#E2E8F0" else "#0F172A")
            )

            // Remaining label + color
            val remainingLabelRes = when (runtime.phase) {
                ShiftPhaseType.WORK -> R.string.remaining_to_rest
                ShiftPhaseType.REST -> R.string.remaining_to_work
                ShiftPhaseType.BEFORE_SHIFT -> R.string.remaining_to_shift_start
                ShiftPhaseType.AFTER_SHIFT -> R.string.phase_after_shift
            }
            val phaseBrightColor = when (runtime.phase) {
                ShiftPhaseType.WORK -> Color.parseColor(if (isDark) "#2DD4BF" else "#0D9488")
                ShiftPhaseType.REST -> Color.parseColor(if (isDark) "#FBBF24" else "#D97706")
                ShiftPhaseType.BEFORE_SHIFT -> Color.parseColor(if (isDark) "#38BDF8" else "#0284C7")
                ShiftPhaseType.AFTER_SHIFT -> Color.parseColor(if (isDark) "#FB7185" else "#E11D48")
            }
            views.setTextViewText(R.id.widget_remaining_label, context.getString(remainingLabelRes))
            views.setTextColor(
                R.id.widget_remaining_label,
                Color.parseColor(if (isDark) "#94A3B8" else "#64748B")
            )

            // Native ticking Chronometer countdown!
            val targetElapsed = SystemClock.elapsedRealtime() + runtime.remainingPhaseSeconds * 1000L
            views.setChronometerCountDown(R.id.widget_countdown, true)
            views.setChronometer(R.id.widget_countdown, targetElapsed, null, true)
            views.setTextColor(R.id.widget_countdown, phaseBrightColor)

            // Next transition clock time
            val nextText = runtime.nextTransitionClockMinutes?.let {
                "→ ${ShiftScheduleEngine.formatClockHHMM(it)}"
            } ?: ""
            views.setTextViewText(R.id.widget_next_transition, nextText)
            views.setTextColor(
                R.id.widget_next_transition,
                Color.parseColor(if (isDark) "#CBD5E1" else "#334155")
            )

            // Pre-alert warning bar before rest ends (or before work ends when preAlertMinutes > 0)
            val preAlertMinThreshold = if (config.preAlertMinutes > 0) config.preAlertMinutes else 5
            val remainingMinCeil = ((runtime.remainingPhaseSeconds + 59) / 60).coerceAtLeast(1)
            val showRestEndingWarning = runtime.phase == ShiftPhaseType.REST &&
                runtime.remainingPhaseSeconds in 1..(preAlertMinThreshold * 60)
            val showWorkEndingWarning = runtime.phase == ShiftPhaseType.WORK &&
                config.preAlertMinutes > 0 &&
                runtime.remainingPhaseSeconds in 1..(config.preAlertMinutes * 60)

            if (showRestEndingWarning || showWorkEndingWarning) {
                val warnText = if (showRestEndingWarning) {
                    context.getString(R.string.widget_warn_rest_ending, remainingMinCeil)
                } else {
                    context.getString(R.string.widget_warn_work_ending, remainingMinCeil)
                }
                views.setViewVisibility(R.id.widget_pre_alert_banner, android.view.View.VISIBLE)
                views.setTextViewText(R.id.widget_pre_alert_banner, warnText)
                views.setTextColor(
                    R.id.widget_pre_alert_banner,
                    Color.parseColor(if (isDark) "#FDE68A" else "#92400E")
                )
            } else {
                views.setViewVisibility(R.id.widget_pre_alert_banner, android.view.View.GONE)
            }

            // Shift Ribbon Bitmap (highlights ending edge when pre-alert warning is active)
            val ribbonBitmap = ShiftWidgetRenderer.renderRibbonBitmap(
                config = config,
                runtime = runtime,
                widthPx = 600,
                heightPx = 18,
                highlightWarning = showRestEndingWarning || showWorkEndingWarning,
            )
            views.setImageViewBitmap(R.id.widget_ribbon_image, ribbonBitmap)

            // Tap dial / header to open the app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                200,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_dial_container, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_phase_badge, openAppPending)

            // 3 Interactive Rest Mode Pills at the bottom
            val modeIds = listOf(
                Triple(R.id.widget_mode_0, R.id.widget_mode_0_name, R.id.widget_mode_0_ratio),
                Triple(R.id.widget_mode_1, R.id.widget_mode_1_name, R.id.widget_mode_1_ratio),
                Triple(R.id.widget_mode_2, R.id.widget_mode_2_name, R.id.widget_mode_2_ratio),
            )
            modeIds.forEachIndexed { index, (containerId, nameId, ratioId) ->
                val mode = config.modes.getOrNull(index) ?: return@forEachIndexed
                val selected = mode.id == config.activeModeId
                views.setTextViewText(nameId, mode.name)
                views.setTextViewText(ratioId, "${mode.workMinutes}/${mode.restMinutes}m")
                views.setInt(
                    containerId,
                    "setBackgroundResource",
                    when {
                        selected -> R.drawable.widget_mode_selected
                        isDark -> R.drawable.widget_mode_unselected_dark
                        else -> R.drawable.widget_mode_unselected_light
                    }
                )
                views.setTextColor(
                    nameId,
                    when {
                        selected -> Color.parseColor("#99F6E4")
                        isDark -> Color.parseColor("#E2E8F0")
                        else -> Color.parseColor("#1E293B")
                    }
                )
                views.setTextColor(
                    ratioId,
                    when {
                        selected -> Color.parseColor("#2DD4BF")
                        isDark -> Color.parseColor("#94A3B8")
                        else -> Color.parseColor("#475569")
                    }
                )

                val modeIntent = Intent(context, ShiftWidgetProvider::class.java).apply {
                    action = ACTION_SELECT_MODE
                    putExtra(EXTRA_MODE_ID, mode.id)
                }
                val modePending = PendingIntent.getBroadcast(
                    context,
                    300 + index,
                    modeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(containerId, modePending)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
