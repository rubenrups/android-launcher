package com.rubenrups.launcher.data

import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.pow
import kotlin.math.roundToInt

/** One 5-minute step of the rain forecast: [offsetMin] minutes from the first step, [mmPerHour] expected rain. */
data class RainStep(val offsetMin: Int, val mmPerHour: Double) {
    val wet: Boolean get() = mmPerHour >= RainOutlook.WET_MM_H
}

/**
 * Where the rain card looks. The pin in settings is either "lat, lon" or a city name (looked up like the weather
 * city). [parse] returns coordinates only for the first form.
 */
object RainPlace {
    fun parse(text: String): Pair<Double, Double>? {
        val parts = text.split(',', ';', ' ').filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        return if (lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
    }
}

/**
 * The Buienradar rain forecast for one place. The documented 2.0 JSON feed (data.buienradar.nl/2.0/feed/json) only
 * holds station measurements and a 5-day forecast, no per-location rain nowcast; the same service's keyless
 * "raintext" text endpoint is the nowcast: 24 lines "value|HH:mm", one per 5 minutes, covering the next two hours,
 * where value 0..255 maps to mm/h as 10^((value - 109) / 32) and 0 means dry.
 */
object RainText {
    const val STEP_MIN = 5

    /** Lines that do not parse are skipped; an empty list means the feed had nothing usable. Offsets wrap past midnight. */
    fun parse(text: String): List<RainStep> {
        var first: Int? = null
        var previous = 0
        var dayShift = 0
        val steps = ArrayList<RainStep>()
        for (line in text.lineSequence()) {
            val value = line.substringBefore('|', "").trim().toIntOrNull() ?: continue
            val clock = line.substringAfter('|', "").trim().split(':')
            val h = clock.getOrNull(0)?.toIntOrNull() ?: continue
            val m = clock.getOrNull(1)?.toIntOrNull() ?: continue
            if (h !in 0..23 || m !in 0..59 || value !in 0..255) continue
            var minutes = h * 60 + m + dayShift * 24 * 60
            if (first != null && minutes < previous) {
                dayShift++
                minutes += 24 * 60
            }
            previous = minutes
            val start = first ?: minutes.also { first = it }
            steps.add(RainStep(minutes - start, mmPerHour(value)))
        }
        return steps
    }

    fun mmPerHour(value: Int): Double = if (value <= 0) 0.0 else 10.0.pow((value - 109) / 32.0)
}

/** What the card says, worked out from the steps. */
sealed class RainOutlook {
    /** Nothing falls for at least [minutes] minutes (the whole horizon when [open]: it may stay dry beyond it). */
    data class Dry(val minutes: Int, val open: Boolean) : RainOutlook()

    /** Raining at the start; [dryInMin] is when it stops, or null when it lasts the whole horizon. */
    data class Raining(val dryInMin: Int?) : RainOutlook()

    companion object {
        /** About 0.1 mm/h: the lightest drizzle worth mentioning. */
        const val WET_MM_H = 0.09

        /** Rain closer than this tints and pulses the card. */
        const val SOON_MIN = 10

        fun of(steps: List<RainStep>): RainOutlook? {
            if (steps.isEmpty()) return null
            val horizon = steps.last().offsetMin + RainText.STEP_MIN
            if (steps.first().wet) {
                return Raining(steps.firstOrNull { !it.wet }?.offsetMin)
            }
            val firstWet = steps.firstOrNull { it.wet }
            return if (firstWet != null) Dry(firstWet.offsetMin, open = false) else Dry(horizon, open = true)
        }

        /** The big line: "dry ~35 min", "rain in ~10 min", "raining · dry in ~15 min". */
        fun headline(outlook: RainOutlook?): String = when (outlook) {
            null -> "no rain data"
            is Dry -> if (outlook.open) "dry ${outlook.minutes / 60} h+" else if (outlook.minutes <= 0) "rain now" else "dry ~${outlook.minutes} min"
            is Raining -> outlook.dryInMin?.let { "raining · dry ~$it min" } ?: "raining 2 h+"
        }

        fun imminent(outlook: RainOutlook?): Boolean = when (outlook) {
            is Raining -> true
            is Dry -> !outlook.open && outlook.minutes < SOON_MIN
            null -> false
        }

        /** The strip: the next hour, 12 steps. */
        fun strip(steps: List<RainStep>): List<RainStep> = steps.take(12)

        /** Blob height 0..1 for a step: dry stays a small dot, heavier rain grows (about 5 mm/h fills it). */
        fun blob(step: RainStep): Float =
            if (!step.wet) 0f else (0.2f + 0.8f * (step.mmPerHour / 5.0).toFloat()).coerceIn(0.2f, 1f)

        /** A result older than this is shown greyed with a stale marker. */
        const val STALE_MS = 15 * 60_000L

        const val POLL_MS = 5 * 60_000L

        fun staleText(ageMs: Long): String = "stale · ${(ageMs / 60_000L).coerceAtLeast(1)} min ago"
    }
}

/** Fetches the rain forecast. Blocking: call from a background dispatcher; any exception means "no data right now". */
object RainRadarClient {
    fun fetch(lat: Double, lon: Double): List<RainStep> {
        val url = URL("https://gpsgadget.buienradar.nl/data/raintext?lat=${"%.2f".format(java.util.Locale.US, lat)}&lon=${"%.2f".format(java.util.Locale.US, lon)}")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            if (connection.responseCode != 200) error("Buienradar HTTP ${connection.responseCode}")
            val steps = RainText.parse(connection.inputStream.bufferedReader().use { it.readText() })
            if (steps.isEmpty()) error("Buienradar returned no steps")
            return steps
        } finally {
            connection.disconnect()
        }
    }

    /** Resolves a pinned place: "lat, lon" directly, otherwise a city name through the weather geocoder. */
    fun resolve(pin: String): Pair<Double, Double>? = RainPlace.parse(pin) ?: WeatherClient.coordinates(pin.trim())
}
