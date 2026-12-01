 package com.cablejudge.app.judge

import kotlin.math.abs

/** One reading from the battery. */
data class Sample(val currentMa: Int, val voltageMv: Int) {
    /** Power flowing into the battery, in watts. */
    val watts: Double get() = currentMa.toDouble() * voltageMv / 1_000_000.0
}

enum class Grade(val verdict: String) {
    S("Blazing. Proper fast charging."),
    A("Great cable. Keep it."),
    B("Decent. Fine for overnight."),
    C("Slow. Basic 5 V charging."),
    D("Very slow. Emergency use only."),
    F("Trash. Drawer of shame."),
}

object Judge {
    /** How long one test runs, in seconds (one sample per second). */
    const val TEST_SECONDS = 20

    /**
     * BatteryManager.BATTERY_PROPERTY_CURRENT_NOW is device-dependent:
     * - most phones report microamps, some report milliamps
     * - the sign for "charging" differs between manufacturers
     * We only call this while the system says the battery IS charging,
     * so the absolute value is the charge current.
     * Anything >= 20 000 can't be milliamps (that would be 20 A), so it must be microamps.
     */
    fun toMilliamps(raw: Int): Int {
        val a = abs(raw.toLong())
        return if (a >= 20_000) (a / 1000).toInt() else a.toInt()
    }

    /** Battery-side watts -> grade. The charger itself loses ~10-20 % before the battery. */
    fun grade(watts: Double): Grade = when {
        watts >= 18.0 -> Grade.S
        watts >= 12.0 -> Grade.A
        watts >= 7.0 -> Grade.B
        watts >= 4.0 -> Grade.C
        watts >= 2.0 -> Grade.D
        else -> Grade.F
    }

    /**
     * Charging current ramps up over the first few seconds, so we skip the warm-up samples,
     * then take the median of the rest (robust against the odd spike).
     * Returns null if there aren't enough samples yet.
     */
    fun summarize(samples: List<Sample>, warmup: Int = 5, minSamples: Int = 5): Double? {
        val usable = samples.drop(warmup).map { it.watts }.sorted()
        if (usable.size < minSamples) return null
        val mid = usable.size / 2
        return if (usable.size % 2 == 1) usable[mid] else (usable[mid - 1] + usable[mid]) / 2
    }
}
