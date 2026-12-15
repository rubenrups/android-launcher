package com.rubenrups.launcher.data

import kotlin.math.roundToInt

/** A place for the arrival-weather card: coordinates, or a city name still to be geocoded. */
sealed class ArrivalPlace {
    data class Coords(val lat: Double, val lon: Double) : ArrivalPlace()
    data class City(val name: String) : ArrivalPlace()

    companion object {
        /** "52.37, 4.89" is coordinates, anything else non-blank is a city, blank is nothing. */
        fun parse(text: String?): ArrivalPlace? {
            val t = text?.trim().orEmpty()
            if (t.isEmpty()) return null
            val parts = t.split(',', ';').map { it.trim() }
            if (parts.size == 2) {
                val lat = parts[0].toDoubleOrNull()
                val lon = parts[1].toDoubleOrNull()
                if (lat != null && lon != null) {
                    return if (lat in -90.0..90.0 && lon in -180.0..180.0) Coords(lat, lon) else null
                }
            }
            return City(t)
        }
    }
}

/** Temperature and WMO weather code at one place. */
data class PlaceWeather(val temp: Double, val code: Int)

/** What the card shows: the destination's weather and how far it is from the weather here. */
data class ArrivalForecast(val destination: PlaceWeather, val here: PlaceWeather?) {
    val deltaText: String? get() = here?.let { ArrivalWeather.delta(destination.temp, it.temp) }
}

object ArrivalWeather {
    /** The weather is fetched at most this often while the card is visible. */
    const val POLL_MS = 15 * 60_000L

    /** "+3°", "-2°" or "±0°": the difference of the rounded temperatures, so it matches what is on screen. */
    fun delta(destination: Double, here: Double): String {
        val d = destination.roundToInt() - here.roundToInt()
        return when {
            d > 0 -> "+$d°"
            d < 0 -> "−${-d}°"
            else -> "±0°"
        }
    }

    fun shouldPoll(lastFetchMs: Long?, nowMs: Long): Boolean = lastFetchMs == null || nowMs - lastFetchMs >= POLL_MS || nowMs < lastFetchMs

    /** The card is only there while a route is active and there is somewhere to look up. */
    fun visible(on: Boolean, navigating: Boolean, destination: ArrivalPlace?): Boolean = on && navigating && destination != null

    /** The place to compare against: a fix when location is allowed, else the home setting. */
    fun origin(fix: ArrivalPlace.Coords?, home: String?): ArrivalPlace? = fix ?: ArrivalPlace.parse(home)
}
