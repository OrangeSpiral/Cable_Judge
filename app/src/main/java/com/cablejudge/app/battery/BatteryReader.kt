package com.cablejudge.app.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.cablejudge.app.judge.Judge

enum class PlugType(val label: String) { AC("Wall charger"), USB("USB port"), WIRELESS("Wireless"), DOCK("Dock") }

enum class ChargeStatus { CHARGING, DISCHARGING, NOT_CHARGING, FULL, UNKNOWN }

/** How warm the battery is. Phones cut charging speed when the battery gets hot. */
enum class Heat(val label: String) {
    COOL("Cool"),
    WARM("Warm"),
    HOT("Hot: charging slows down");

    companion object {
        const val WARM_AT = 35.0
        const val HOT_AT = 40.0

        fun of(celsius: Double): Heat = when {
            celsius >= HOT_AT -> HOT
            celsius >= WARM_AT -> WARM
            else -> COOL
        }
    }
}

/** A snapshot of the battery right now. */
data class BatteryStatus(
    val plug: PlugType?,          // null = not plugged in
    val status: ChargeStatus,
    val levelPercent: Int,
    val voltageMv: Int,
    val currentMa: Int?,          // null = this phone doesn't report current
    val temperatureC: Double? = null, // null = this phone doesn't report temperature
) {
    val heat: Heat?
        get() = temperatureC?.let(Heat::of)

    /** Power going into the battery right now, or null if we can't tell. */
    val watts: Double?
        get() = if (status == ChargeStatus.CHARGING && currentMa != null) {
            currentMa.toDouble() * voltageMv / 1_000_000.0
        } else null
}

/**
 * Reads the battery using two Android APIs:
 *  - the "sticky" ACTION_BATTERY_CHANGED broadcast: plug type, status, level, voltage
 *  - BatteryManager.getIntProperty: the live current
 * Neither needs a permission.
 */
class BatteryReader(context: Context) {
    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(BatteryManager::class.java)

    fun read(): BatteryStatus {
        // Registering with a null receiver just returns the last battery broadcast.
        val intent: Intent? = ContextCompat.registerReceiver(
            appContext, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val plug = when (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> PlugType.AC
            BatteryManager.BATTERY_PLUGGED_USB -> PlugType.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> PlugType.WIRELESS
            8 /* BATTERY_PLUGGED_DOCK, API 33+ */ -> PlugType.DOCK
            else -> null
        }

        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> ChargeStatus.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeStatus.DISCHARGING
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> ChargeStatus.NOT_CHARGING
            BatteryManager.BATTERY_STATUS_FULL -> ChargeStatus.FULL
            else -> ChargeStatus.UNKNOWN
        }

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPercent = if (level >= 0 && scale > 0) level * 100 / scale else -1

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        // Int.MIN_VALUE (or sometimes 0) means "not supported on this phone".
        val raw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (raw == Int.MIN_VALUE || raw == 0) null else Judge.toMilliamps(raw)

        // Reported in tenths of a degree Celsius: 312 = 31.2 °C.
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temperatureC = if (tenths == Int.MIN_VALUE) null else tenths / 10.0

        return BatteryStatus(plug, status, levelPercent, voltageMv, currentMa, temperatureC)
    }
}
