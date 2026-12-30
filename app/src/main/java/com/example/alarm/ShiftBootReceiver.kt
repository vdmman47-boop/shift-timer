package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.ShiftPreferencesRepository
import com.example.widget.ShiftWidgetProvider

/**
 * Automatically restores scheduled shift alarms, pre-alerts, ongoing notification,
 * and home screen widgets after a device reboot or app update.
 */
class ShiftBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON" &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val repo = ShiftPreferencesRepository(context)
        val config = repo.config.value
        ShiftAlarmScheduler.ensureNotificationChannel(context)
        ShiftAlarmScheduler.scheduleNextTransition(context, config)
        ShiftAlarmScheduler.updateOngoingNotification(context, config)
        ShiftWidgetProvider.updateAllWidgets(context)
    }
}
