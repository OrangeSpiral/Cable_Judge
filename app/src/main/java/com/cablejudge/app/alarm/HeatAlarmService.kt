package com.cablejudge.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cablejudge.app.MainActivity
import com.cablejudge.app.R
import com.cablejudge.app.battery.BatteryReader

/**
 * Runs in the background (with a small always-visible notification, which Android requires)
 * and listens to battery updates. When the battery reaches [HeatAlarm.ALARM_AT] while plugged in,
 * it posts a loud notification telling you to take the phone off the charger.
 *
 * It can't stop charging itself: Android doesn't allow normal apps to do that.
 */
class HeatAlarmService : Service() {
    private lateinit var reader: BatteryReader
    private lateinit var notifications: NotificationManager
    private var alerted = false
    private var lastStatusText: String? = null

    // Android sends ACTION_BATTERY_CHANGED whenever level, plug, voltage or temperature changes.
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onBatteryChanged()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        reader = BatteryReader(this)
        notifications = getSystemService(NotificationManager::class.java)
        createChannels()

        // Must be called within a few seconds of starting, or Android kills the app.
        val notification = statusNotification("Starting…")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(STATUS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(STATUS_ID, notification)
        }

        ContextCompat.registerReceiver(
            this, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        HeatAlarm._running.value = true
        onBatteryChanged()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // If Android kills the service to save memory, bring it back.
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        HeatAlarm._running.value = false
        super.onDestroy()
    }

    private fun onBatteryChanged() {
        val battery = reader.read()
        val celsius = battery.temperatureC ?: return
        val pluggedIn = battery.plug != null

        when (HeatAlarm.decide(alerted, pluggedIn, celsius)) {
            AlarmAction.FIRE -> {
                alerted = true
                notifications.notify(ALARM_ID, alarmNotification(celsius))
            }
            AlarmAction.REARM -> {
                alerted = false
                notifications.cancel(ALARM_ID)
            }
            AlarmAction.NONE -> Unit
        }

        val text = if (pluggedIn) {
            "%.1f °C on %s. Alerts at %.0f °C.".format(celsius, battery.plug!!.label.lowercase(), HeatAlarm.ALARM_AT)
        } else {
            "%.1f °C, not charging.".format(celsius)
        }
        if (text != lastStatusText) { // only touch the notification when the text actually changes
            lastStatusText = text
            notifications.notify(STATUS_ID, statusNotification(text))
        }
    }

    private fun createChannels() {
        notifications.createNotificationChannel(
            NotificationChannel(STATUS_CHANNEL, "Heat alarm running", NotificationManager.IMPORTANCE_LOW).apply {
                description = "The always-on notification while the heat alarm watches your battery."
                setShowBadge(false)
            },
        )
        notifications.createNotificationChannel(
            NotificationChannel(ALARM_CHANNEL, "Battery too hot", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Goes off when the battery overheats while charging."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            },
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun statusNotification(text: String) = NotificationCompat.Builder(this, STATUS_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_heat)
        .setContentTitle("Heat alarm is on")
        .setContentText(text)
        .setContentIntent(openAppIntent())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .addAction(
            0, "Turn off",
            PendingIntent.getService(
                this, 1, Intent(this, HeatAlarmService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .build()

    private fun alarmNotification(celsius: Double) = NotificationCompat.Builder(this, ALARM_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_heat)
        .setContentTitle("Battery is %.1f °C".format(celsius))
        .setContentText("Take your phone off the charger and let it cool down.")
        .setPriority(NotificationCompat.PRIORITY_HIGH) // for Android 7 and older; newer ones use the channel
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setContentIntent(openAppIntent())
        .setAutoCancel(true)
        .build()

    private companion object {
        const val STATUS_CHANNEL = "heat_status"
        const val ALARM_CHANNEL = "heat_alarm"
        const val STATUS_ID = 1
        const val ALARM_ID = 2
        const val ACTION_STOP = "com.cablejudge.app.STOP_HEAT_ALARM"
    }
}
