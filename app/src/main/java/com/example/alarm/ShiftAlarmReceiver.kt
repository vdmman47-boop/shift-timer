package com.example.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.MelodyPlayer
import com.example.data.ShiftPreferencesRepository
import com.example.domain.PersianCalendarUtil
import com.example.model.AlertKind
import com.example.model.ShiftType
import com.example.widget.ShiftWidgetProvider

class ShiftAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val repo = ShiftPreferencesRepository(context)
        val config = repo.config.value

        when (intent.action) {
            ShiftAlarmScheduler.ACTION_STOP_ALARM -> {
                activePlayer?.stop()
                activePlayer = null
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
                return
            }

            ShiftAlarmScheduler.ACTION_SNOOZE_ALARM -> {
                activePlayer?.stop()
                activePlayer = null
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
                val kind = parseKind(intent)
                ShiftAlarmScheduler.scheduleSnooze(context, kind, snoozeMinutes = 5)
                return
            }

            ShiftAlarmScheduler.ACTION_TOGGLE_SOUND -> {
                val updated = repo.updateConfig { it.copy(soundEnabled = !it.soundEnabled) }
                if (!updated.soundEnabled) {
                    activePlayer?.stop()
                    activePlayer = null
                }
                ShiftAlarmScheduler.scheduleNextTransition(context, updated)
                ShiftAlarmScheduler.updateOngoingNotification(context, updated)
                ShiftWidgetProvider.updateAllWidgets(context)
                return
            }

            ShiftAlarmScheduler.ACTION_PRE_ALERT -> {
                if (config.backgroundNotifyEnabled) {
                    showNotification(context, AlertKind.PRE_ALERT, isPreAlert = true)
                }
                if (config.soundEnabled && config.preAlertMinutes > 0) {
                    val pendingResult = goAsync()
                    val player = MelodyPlayer(context)
                    activePlayer = player
                    player.playPreAlert(
                        volume = (config.volume * 0.8f).coerceAtLeast(0.25f),
                        vibrate = config.vibrationEnabled,
                        onComplete = { pendingResult.finish() }
                    )
                }
                return
            }

            ShiftAlarmScheduler.ACTION_SHIFT_BELL -> {
                val kind = parseKind(intent)
                if (config.backgroundNotifyEnabled) {
                    showNotification(context, kind, isPreAlert = false)
                }
                if (config.soundEnabled) {
                    val melody = when (kind) {
                        AlertKind.WORK_START -> config.workMelody
                        AlertKind.REST_START -> config.restMelody
                        AlertKind.SHIFT_END -> config.endMelody
                        AlertKind.PRE_ALERT -> config.workMelody
                    }
                    val customUri = config.customSoundUriFor(kind)
                    val pendingResult = goAsync()
                    val player = MelodyPlayer(context)
                    activePlayer = player
                    player.play(
                        style = melody,
                        kind = kind,
                        volume = config.volume,
                        repeatCount = config.repeatCount.coerceAtMost(3),
                        vibrate = config.vibrationEnabled,
                        customUri = customUri,
                        maxDurationMs = 8_500L,
                        onComplete = { pendingResult.finish() }
                    )
                }
                val todayEpoch = PersianCalendarUtil.todayEpochDay()
                var nextConfig = config
                if (config.autoCalendarSchedule && config.lastAutoRotatedEpochDay != todayEpoch) {
                    val assignedMode = PersianCalendarUtil.assignedModeForDay(config.biweeklyAssignments, todayEpoch, config.dailyRotationSchedule)?.second
                    val assignedShift = PersianCalendarUtil.assignedValueForDay(config.biweeklyShiftTypes, todayEpoch)?.second
                    var rotated = config.copy(lastAutoRotatedEpochDay = todayEpoch)
                    if (assignedMode != null) {
                        rotated = rotated.copy(activeModeId = assignedMode)
                    }
                    if (assignedShift != null) {
                        rotated = when (assignedShift) {
                            ShiftType.MORNING -> rotated.copy(
                                activeShiftType = ShiftType.MORNING,
                                shiftStartHour = rotated.morningStartHour,
                                shiftStartMinute = rotated.morningStartMinute,
                                shiftEndHour = rotated.morningEndHour,
                                shiftEndMinute = rotated.morningEndMinute,
                            )
                            ShiftType.NIGHT -> rotated.copy(
                                activeShiftType = ShiftType.NIGHT,
                                shiftStartHour = rotated.nightStartHour,
                                shiftStartMinute = rotated.nightStartMinute,
                                shiftEndHour = rotated.nightEndHour,
                                shiftEndMinute = rotated.nightEndMinute,
                            )
                        }
                    }
                    nextConfig = repo.updateConfig { rotated }
                }
                ShiftAlarmScheduler.scheduleNextTransition(context, nextConfig)
                ShiftAlarmScheduler.updateOngoingNotification(context, nextConfig)
                ShiftWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    private fun parseKind(intent: Intent): AlertKind = runCatching {
        AlertKind.valueOf(
            intent.getStringExtra(ShiftAlarmScheduler.EXTRA_ALERT_KIND)
                ?: AlertKind.REST_START.name
        )
    }.getOrDefault(AlertKind.REST_START)

    private fun showNotification(context: Context, kind: AlertKind, isPreAlert: Boolean) {
        ShiftAlarmScheduler.ensureNotificationChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val (titleRes, bodyRes) = when (kind) {
            AlertKind.WORK_START -> R.string.alert_work_title to R.string.alert_work_body
            AlertKind.REST_START -> R.string.alert_rest_title to R.string.alert_rest_body
            AlertKind.SHIFT_END -> R.string.alert_end_title to R.string.alert_end_body
            AlertKind.PRE_ALERT -> R.string.pre_alert_title to R.string.pre_alert_body
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_notif_vdm_large)
        }.getOrNull()

        val builder = NotificationCompat.Builder(context, ShiftAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vdm)
            .setLargeIcon(largeIcon)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(bodyRes))
            .setPriority(if (isPreAlert) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isPreAlert) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        if (!isPreAlert) {
            val stopIntent = Intent(context, ShiftAlarmReceiver::class.java).apply {
                action = ShiftAlarmScheduler.ACTION_STOP_ALARM
            }
            val stopPi = PendingIntent.getBroadcast(
                context,
                21,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozeIntent = Intent(context, ShiftAlarmReceiver::class.java).apply {
                action = ShiftAlarmScheduler.ACTION_SNOOZE_ALARM
                putExtra(ShiftAlarmScheduler.EXTRA_ALERT_KIND, kind.name)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                22,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.alert_stop_button), stopPi)
            builder.addAction(0, context.getString(R.string.alert_snooze_button), snoozePi)
        }

        runCatching {
            manager.notify(if (isPreAlert) PRE_ALERT_NOTIFICATION_ID else NOTIFICATION_ID, builder.build())
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 4202
        private const val PRE_ALERT_NOTIFICATION_ID = 4206
        @Volatile
        private var activePlayer: MelodyPlayer? = null
    }
}
