package com.rubenrups.launcher.data

import kotlin.math.roundToInt

/** Units of the car-mode speedometer. Speeds come from the location fix in metres per second. */
object SpeedUnit {
    private const val KMH_PER_MS = 3.6
    private const val MPH_PER_MS = 2.2369363

    fun convert(metersPerSecond: Float, mph: Boolean): Double = metersPerSecond * if (mph) MPH_PER_MS else KMH_PER_MS

    fun label(mph: Boolean): String = if (mph) "mph" else "km/h"

    /** The whole number shown as the big readout; negative or missing readings show as 0. */
    fun display(metersPerSecond: Float, mph: Boolean): Int = convert(metersPerSecond.coerceAtLeast(0f), mph).roundToInt()
}

/** The speedometer settings that are not plain switches, with the limits the settings screen enforces. */
object SpeedoGauge {
    const val DEFAULT_MAX = 160
    val MAX_RANGE = 40..400

    fun clampMax(value: Int): Int = value.coerceIn(MAX_RANGE)

    /** How far round the arc the needle is, 0..1; a speed above the top of the scale pins at the end. */
    fun fraction(metersPerSecond: Float, mph: Boolean, max: Int): Float {
        val top = clampMax(max)
        return (SpeedUnit.convert(metersPerSecond.coerceAtLeast(0f), mph) / top).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Top speed and average of one run of the speedometer. The average only counts fixes where the car is moving, so a
 * long wait at a light does not drag it down. Immutable: [with] returns the next state.
 */
data class SpeedSession(
    val speedMs: Float = 0f,
    val topMs: Float = 0f,
    val movingSumMs: Double = 0.0,
    val movingCount: Int = 0,
) {
    val averageMs: Float get() = if (movingCount == 0) 0f else (movingSumMs / movingCount).toFloat()
    val hasData: Boolean get() = movingCount > 0

    fun with(fixSpeedMs: Float): SpeedSession {
        val s = fixSpeedMs.coerceAtLeast(0f)
        val moving = s >= MOVING_MS
        return SpeedSession(
            speedMs = s,
            topMs = maxOf(topMs, s),
            movingSumMs = if (moving) movingSumMs + s else movingSumMs,
            movingCount = if (moving) movingCount + 1 else movingCount,
        )
    }

    companion object {
        /** Below this (about 1.8 km/h) GPS jitter is treated as standing still. */
        const val MOVING_MS = 0.5f
    }
}

/** Decides when the GPS can be switched off because the car has not moved: after [STILL_MS] without movement. */
data class StillTimer(val stillSinceMs: Long? = null) {
    fun onFix(speedMs: Float, nowMs: Long): StillTimer =
        if (speedMs >= SpeedSession.MOVING_MS) StillTimer(null) else StillTimer(stillSinceMs ?: nowMs)

    fun shouldPause(nowMs: Long): Boolean = stillSinceMs?.let { nowMs - it >= STILL_MS } ?: false

    companion object {
        const val STILL_MS = 2 * 60_000L
    }
}
