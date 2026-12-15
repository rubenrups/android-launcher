package com.rubenrups.launcher.data

import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Current temperature from Open-Meteo (free, no API key). The city is geocoded once and remembered;
 * results are cached for 30 minutes. Blocking: call from a background dispatcher, and treat any
 * exception as "no weather right now".
 */
/** One step of the hourly forecast: "16:00", an emoji, and the temperature. */
data class HourlyPoint(val time: String, val emoji: String, val temp: Int)

object WeatherClient {
    private class Place(val lat: Double, val lon: Double)

    private val places = HashMap<String, Place>()
    private var cacheKey: String? = null
    private var cacheTime = 0L
    private var cacheText: String? = null

    @Synchronized
    fun fetch(city: String, fahrenheit: Boolean): String? {
        val key = "$city|$fahrenheit"
        if (key == cacheKey && System.currentTimeMillis() - cacheTime < CACHE_MS) return cacheText

        val place = places[city] ?: geocode(city)?.also { places[city] = it } ?: return null
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        val current = JSONObject(
            get(
                "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}" +
                    "&current=temperature_2m,weather_code&temperature_unit=$unit"
            )
        ).getJSONObject("current")
        val text = "${emoji(current.getInt("weather_code"))} ${current.getDouble("temperature_2m").roundToInt()}°"
        cacheKey = key
        cacheTime = System.currentTimeMillis()
        cacheText = text
        return text
    }

    private var hourlyKey: String? = null
    private var hourlyTime = 0L
    private var hourlyCache: List<HourlyPoint> = emptyList()

    /** The next 12 hours in two-hour steps. Same city lookup and 30 minute cache as [fetch]. */
    @Synchronized
    fun fetchHourly(city: String, fahrenheit: Boolean): List<HourlyPoint> {
        val key = "$city|$fahrenheit"
        if (key == hourlyKey && System.currentTimeMillis() - hourlyTime < CACHE_MS) return hourlyCache
        val place = places[city] ?: geocode(city)?.also { places[city] = it } ?: return emptyList()
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        val hourly = JSONObject(
            get(
                "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}" +
                    "&hourly=temperature_2m,weather_code&forecast_hours=12&timezone=auto&temperature_unit=$unit"
            )
        ).getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val codes = hourly.getJSONArray("weather_code")
        val points = (0 until times.length() step 2).map { i ->
            // "2026-10-13T16:00" -> "16:00"
            HourlyPoint(times.getString(i).substringAfter('T'), emoji(codes.getInt(i)), temps.getDouble(i).roundToInt())
        }
        hourlyKey = key
        hourlyTime = System.currentTimeMillis()
        hourlyCache = points
        return points
    }

    private val spotCache = HashMap<String, Pair<Long, PlaceWeather>>()

    /** Current weather at a place (Open-Meteo, no key), cached per place for [CACHE_MS]. City names are geocoded once. */
    @Synchronized
    fun fetchAt(place: ArrivalPlace, fahrenheit: Boolean): PlaceWeather? {
        val (lat, lon) = when (place) {
            is ArrivalPlace.Coords -> place.lat to place.lon
            is ArrivalPlace.City -> (places[place.name] ?: geocode(place.name)?.also { places[place.name] = it } ?: return null).let { it.lat to it.lon }
        }
        // Rounded to ~1 km so a few metres of drift reuse the cached answer.
        val key = "%.2f,%.2f|%b".format(java.util.Locale.ROOT, lat, lon, fahrenheit)
        spotCache[key]?.let { (time, w) -> if (System.currentTimeMillis() - time < CACHE_MS) return w }
        val unit = if (fahrenheit) "fahrenheit" else "celsius"
        val current = JSONObject(
            get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&temperature_unit=$unit")
        ).getJSONObject("current")
        val w = PlaceWeather(current.getDouble("temperature_2m"), current.getInt("weather_code"))
        spotCache[key] = System.currentTimeMillis() to w
        return w
    }

    fun iconFor(code: Int): String = emoji(code)

    private fun geocode(city: String): Place? {
        val results = JSONObject(
            get("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + Uri.encode(city))
        ).optJSONArray("results") ?: return null
        val first = results.optJSONObject(0) ?: return null
        return Place(first.getDouble("latitude"), first.getDouble("longitude"))
    }

    /** WMO weather interpretation codes, as documented by Open-Meteo. */
    private fun emoji(code: Int): String = when (code) {
        0 -> "☀️"
        1 -> "🌤️"
        2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..57 -> "🌦️"
        in 61..67, in 80..82 -> "🌧️"
        in 71..77, 85, 86 -> "❄️"
        in 95..99 -> "⛈️"
        else -> "🌡️"
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        try {
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private const val CACHE_MS = 30 * 60 * 1000L
    private const val TIMEOUT_MS = 8_000
}
