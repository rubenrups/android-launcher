package com.rubenrups.launcher.data

import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Heuristic for how long a frosted windshield takes to clear (scraping or running the defroster) from the outside
 * temperature. A rule of thumb, not physics: it ignores wind, humidity, ice thickness and how warm the car is.
 *
 *     minutes = BASE_MINUTES + MINUTES_PER_DEGREE * (THRESHOLD_C - outsideC), capped at MAX_MINUTES
 *
 * With the defaults: 3 °C or warmer shows nothing, 0 °C is about 8 min, -5 °C about 15 min, -10 °C and colder 20 min.
 */
object DefrostEstimate {
    /** The tile only shows below this outside temperature (°C); at or above it the car is assumed frost-free. */
    const val THRESHOLD_C = 3.0
    /** Minutes at the threshold itself: a thin film of frost. */
    const val BASE_MINUTES = 3.0
    /** Extra minutes for every degree below [THRESHOLD_C]. */
    const val MINUTES_PER_DEGREE = 1.5
    /** The estimate stops growing here; colder than this and it is a long scrape anyway. */
    const val MAX_MINUTES = 20

    /** How often the temperature is fetched again (the feed itself only changes every 15 minutes). */
    const val REFRESH_MS = 20 * 60_000L

    /** One-line explanation shown on the card. */
    const val INFO_LINE = "Rough guess: 3 min + 1.5 min per °C below 3 °C, max 20 min. Ignores wind and ice thickness."

    fun isFrosty(outsideC: Double): Boolean = outsideC < THRESHOLD_C

    /** Whole minutes to a clear windshield, or null when it is not cold enough to need one. */
    fun minutes(outsideC: Double): Int? {
        if (!isFrosty(outsideC)) return null
        val raw = BASE_MINUTES + MINUTES_PER_DEGREE * (THRESHOLD_C - outsideC)
        return raw.roundToInt().coerceIn(1, MAX_MINUTES)
    }

    /** The `current.temperature_2m` (°C) of an Open-Meteo forecast response, or null when it is missing. */
    fun parseTemperatureC(json: String): Double? = runCatching {
        JSONObject(json).getJSONObject("current").getDouble("temperature_2m")
    }.getOrNull()?.takeIf { it.isFinite() }
}
