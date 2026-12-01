package com.cablejudge.app.alarm

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.cablejudge.app.battery.Heat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the heat alarm should do after a new temperature reading. */
enum class AlarmAction { FIRE, REARM, NONE }

/**
 * Start/stop the background heat alarm, and the rules for when it goes off.
 * The actual watching happens in [HeatAlarmService].
 */
object HeatAlarm {
    /** Go off at this temperature while plugged in. */
    const val ALARM_AT = Heat.HOT_AT

    /** After going off, stay quiet until the battery cools below this (so it doesn't beep every 0.1 °C). */
    const val REARM_BELOW = 38.0

    internal val _running = MutableStateFlow(false)

    /** True while the background service is running. The switch on the Test screen shows this. */
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun start(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, HeatAlarmService::class.java))
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, HeatAlarmService::class.java))
    }

    fun decide(alreadyAlerted: Boolean, pluggedIn: Boolean, celsius: Double): AlarmAction = when {
        !alreadyAlerted && pluggedIn && celsius >= ALARM_AT -> AlarmAction.FIRE
        alreadyAlerted && (!pluggedIn || celsius < REARM_BELOW) -> AlarmAction.REARM
        else -> AlarmAction.NONE
    }
}
