package com.cablejudge.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.cablejudge.app.MainActivity
import com.cablejudge.app.R
import com.cablejudge.app.battery.BatteryReader
import com.cablejudge.app.battery.Heat
import java.util.concurrent.TimeUnit

/** What the heat alarm should do after a new temperature reading. */
enum class AlarmAction { FIRE, REARM, NONE }

/**
 * The background heat alarm.
 *
 * There's no always-on notification: instead Android's WorkManager wakes the app up every couple of
 * minutes, but only while the phone is charging. Each check reads the temperature, alerts if needed,
 * and schedules the next check. Unplugged, nothing runs at all.
 */
object HeatAlarm {
    /** Go off at this temperature while plugged in. */
    const val ALARM_AT = Heat.HOT_AT

    /** After going off, stay quiet until the battery cools below this (so it doesn't beep every 0.1 °C). */
    const val REARM_BELOW = 38.0

    /** How long between checks while charging. */
    const val CHECK_EVERY_MINUTES = 2L

    private const val WORK_NAME = "heat_check"
    private const val PREFS = "heat_alarm"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_ALERTED = "alerted"
    private const val ALARM_CHANNEL = "heat_alarm"
    private const val OLD_STATUS_CHANNEL = "heat_status" // from the old always-on version
    private const val ALARM_ID = 2

    fun decide(alreadyAlerted: Boolean, pluggedIn: Boolean, celsius: Double): AlarmAction = when {
        !alreadyAlerted && pluggedIn && celsius >= ALARM_AT -> AlarmAction.FIRE
        alreadyAlerted && (!pluggedIn || celsius < REARM_BELOW) -> AlarmAction.REARM
        else -> AlarmAction.NONE
    }

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun start(context: Context) {
        prefs(context).edit { putBoolean(KEY_ENABLED, true); putBoolean(KEY_ALERTED, false) }
        schedule(context, delayMinutes = 0, ExistingWorkPolicy.REPLACE)
    }

    fun stop(context: Context) {
        prefs(context).edit { putBoolean(KEY_ENABLED, false) }
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        notifications(context).cancel(ALARM_ID)
    }

    /** One temperature check. Called by [HeatCheckWorker]. */
    internal fun check(context: Context) {
        val battery = BatteryReader(context).read()
        val celsius = battery.temperatureC ?: return
        val prefs = prefs(context)

        when (decide(prefs.getBoolean(KEY_ALERTED, false), battery.plug != null, celsius)) {
            AlarmAction.FIRE -> {
                prefs.edit { putBoolean(KEY_ALERTED, true) }
                ensureChannel(context)
                notifications(context).notify(ALARM_ID, alarmNotification(context, celsius))
            }
            AlarmAction.REARM -> {
                prefs.edit { putBoolean(KEY_ALERTED, false) }
                notifications(context).cancel(ALARM_ID)
            }
            AlarmAction.NONE -> Unit
        }
    }

    /** Queue the next check. It only runs while charging; unplugged, it waits until you plug in again. */
    internal fun scheduleNext(context: Context) =
        schedule(context, CHECK_EVERY_MINUTES, ExistingWorkPolicy.APPEND_OR_REPLACE)

    private fun schedule(context: Context, delayMinutes: Long, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<HeatCheckWorker>()
            .setConstraints(Constraints.Builder().setRequiresCharging(true).build())
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    private fun ensureChannel(context: Context) {
        val manager = notifications(context)
        manager.deleteNotificationChannel(OLD_STATUS_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(ALARM_CHANNEL, "Battery too hot", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Goes off when the battery overheats while charging."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            },
        )
    }

    /** Call when the app opens, so the channel exists in Settings and the old one disappears. */
    fun setUpNotifications(context: Context) = ensureChannel(context)

    private fun alarmNotification(context: Context, celsius: Double) =
        NotificationCompat.Builder(context, ALARM_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_heat)
            .setContentTitle("Battery is %.1f °C".format(celsius))
            .setContentText("Take your phone off the charger and let it cool down.")
            .setPriority(NotificationCompat.PRIORITY_HIGH) // for Android 7 and older; newer ones use the channel
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(
                PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
            .setAutoCancel(true)
            .build()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)
}
