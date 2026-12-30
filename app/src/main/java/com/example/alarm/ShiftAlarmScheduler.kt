package com.example.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.ShiftScheduleEngine
import com.example.model.AlertKind
import com.example.model.ShiftConfig
import com.example.model.ShiftPhaseType

object ShiftAlarmScheduler {

    const val CHANNEL_ID = "shift_bell_channel"
    const val ONGOING_CHANNEL_ID = "shift_ongoing_channel"
    const val ONGOING_NOTIFICATION_ID = 4205

    const val ACTION_SHIFT_BELL = "com.aistudio.shiftclock.ACTION_SHIFT_BELL"
    const val ACTION_PRE_ALERT = "com.aistudio.shiftclock.ACTION_PRE_ALERT"
    const val ACTION_STOP_ALARM = "com.aistudio.shiftclock.ACTION_STOP_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.aistudio.shiftclock.ACTION_SNOOZE_ALARM"
    const val ACTION_TOGGLE_SOUND = "com.aistudio.shiftclock.ACTION_TOGGLE_SOUND"

    const val EXTRA_ALERT_KIND = "extra_alert_kind"

    private const val REQUEST_CODE = 4201
    private const val PRE_ALERT_REQUEST_CODE = 4203
    private const val SNOOZE_REQUEST_CODE = 4204

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val bellChannel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notif_channel_desc)
                    enableVibration(true)
                    setSound(null, null) // Played via MelodyPlayer on USAGE_ALARM with LoudnessEnhancer
                }
                manager.createNotificationChannel(bellChannel)
            }
            if (manager.getNotificationChannel(ONGOING_CHANNEL_ID) == null) {
                val ongoingChannel = NotificationChannel(
                    ONGOING_CHANNEL_ID,
                    context.getString(R.string.ongoing_notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.ongoing_notif_channel_desc)
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                }
                manager.createNotificationChannel(ongoingChannel)
            }
        }
    }

    fun scheduleNextTransition(context: Context, config: ShiftConfig) {
        cancel(context)
        if (!config.backgroundNotifyEnabled) return

        val state = ShiftScheduleEngine.evaluate(config)
        val triggerAt = state.nextTransitionEpochMillis ?: return
        val alertKind = state.nextTransitionAlertKind ?: return
        val now = System.currentTimeMillis()
        if (triggerAt <= now + 500L) return

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return

        // 1. Main phase-transition bell
        val intent = Intent(context, ShiftAlarmReceiver::class.java).apply {
            action = ACTION_SHIFT_BELL
            putExtra(EXTRA_ALERT_KIND, alertKind.name)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }

        // 2. Pre-alert warning bell (2 / 5 / 10 min before transition)
        if (config.preAlertMinutes > 0 && config.soundEnabled) {
            val preAt = triggerAt - config.preAlertMinutes * 60_000L
            if (preAt > now + 2_000L) {
                val preIntent = Intent(context, ShiftAlarmReceiver::class.java).apply {
                    action = ACTION_PRE_ALERT
                    putExtra(EXTRA_ALERT_KIND, AlertKind.PRE_ALERT.name)
                }
                val prePi = PendingIntent.getBroadcast(
                    context,
                    PRE_ALERT_REQUEST_CODE,
                    preIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                runCatching {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, preAt, prePi)
                }
            }
        }
    }

    fun scheduleSnooze(context: Context, kind: AlertKind, snoozeMinutes: Int = 5) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val intent = Intent(context, ShiftAlarmReceiver::class.java).apply {
            action = ACTION_SHIFT_BELL
            putExtra(EXTRA_ALERT_KIND, kind.name)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        listOf(
            REQUEST_CODE to ACTION_SHIFT_BELL,
            PRE_ALERT_REQUEST_CODE to ACTION_PRE_ALERT,
            SNOOZE_REQUEST_CODE to ACTION_SHIFT_BELL,
        ).forEach { (code, action) ->
            val intent = Intent(context, ShiftAlarmReceiver::class.java).apply {
                this.action = action
            }
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun updateOngoingNotification(context: Context, config: ShiftConfig) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!config.ongoingStatusNotification) {
            manager.cancel(ONGOING_NOTIFICATION_ID)
            return
        }
        ensureNotificationChannel(context)
        val runtime = ShiftScheduleEngine.evaluate(config)

        val phaseTitle = when (runtime.phase) {
            ShiftPhaseType.WORK -> context.getString(R.string.phase_work)
            ShiftPhaseType.REST -> context.getString(R.string.phase_rest)
            ShiftPhaseType.BEFORE_SHIFT -> context.getString(R.string.phase_before_shift)
            ShiftPhaseType.AFTER_SHIFT -> context.getString(R.string.phase_after_shift)
        }
        val nextText = runtime.nextTransitionClockMinutes?.let {
            "${context.getString(R.string.next_transition_label)}: ${ShiftScheduleEngine.formatClockHHMM(it)}"
        } ?: config.activeMode.name

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleSoundIntent = Intent(context, ShiftAlarmReceiver::class.java).apply {
            action = ACTION_TOGGLE_SOUND
        }
        val toggleSoundPi = PendingIntent.getBroadcast(
            context,
            11,
            toggleSoundIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_notif_vdm_large)
        }.getOrNull()

        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vdm)
            .setLargeIcon(largeIcon)
            .setContentTitle("$phaseTitle • ${config.activeMode.name}")
            .setContentText(nextText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPi)
            .addAction(
                0,
                context.getString(if (config.soundEnabled) R.string.sound_off else R.string.sound_on),
                toggleSoundPi
            )

        val nextEpoch = runtime.nextTransitionEpochMillis
        if (nextEpoch != null && nextEpoch > System.currentTimeMillis()) {
            builder.setShowWhen(true)
            builder.setWhen(nextEpoch)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setUsesChronometer(true)
                builder.setChronometerCountDown(true)
            }
        } else {
            builder.setShowWhen(false)
        }

        runCatching {
            manager.notify(ONGOING_NOTIFICATION_ID, builder.build())
        }
    }

    fun cancelOngoingNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(ONGOING_NOTIFICATION_ID)
    }
}
