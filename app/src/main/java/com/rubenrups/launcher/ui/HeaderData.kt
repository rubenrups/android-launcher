package com.rubenrups.launcher.ui

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.graphics.ColorUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.rubenrups.launcher.data.AgendaEvent
import com.rubenrups.launcher.data.CalendarReader
import com.rubenrups.launcher.data.RailEvent
import com.rubenrups.launcher.data.HourlyPoint
import com.rubenrups.launcher.data.NextEvent
import com.rubenrups.launcher.data.WeatherClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** "Office · 10:00–17:30", refreshed every few minutes while the home screen is up. */
@Composable
fun rememberNextEvent(enabled: Boolean): NextEvent? {
    val context = LocalContext.current
    val event by produceState<NextEvent?>(null, enabled) {
        value = null
        while (enabled) {
            value = withContext(Dispatchers.IO) { CalendarReader.nextEvent(context) }
            delay(5 * 60_000L)
        }
    }
    return event
}

/** The next few events for the agenda, refreshed every few minutes while it is on screen; empty when off or no permission. */
@Composable
fun rememberAgenda(enabled: Boolean, count: Int, includeAllDay: Boolean): List<AgendaEvent> {
    val context = LocalContext.current
    val events by produceState<List<AgendaEvent>>(emptyList(), enabled, count, includeAllDay) {
        value = emptyList()
        while (enabled) {
            value = withContext(Dispatchers.IO) { CalendarReader.upcoming(context, count, includeAllDay) }
            delay(5 * 60_000L)
        }
    }
    return events
}

/**
 * The agenda rail's events (the rest of today, unfiltered), re-read every minute so the current event and the
 * "free rest of day" state stay right. Empty when off or no permission.
 */
@Composable
fun rememberRailEvents(enabled: Boolean): List<RailEvent> {
    val context = LocalContext.current
    val events by produceState<List<RailEvent>>(emptyList(), enabled) {
        value = emptyList()
        while (enabled) {
            value = withContext(Dispatchers.IO) { CalendarReader.restOfToday(context) }
            delay(60_000L)
        }
    }
    return events
}

/** "⛅ 22°". Typing a city restarts this effect on every keystroke, so the first delay doubles as a debounce. */
@Composable
fun rememberWeather(enabled: Boolean, city: String, fahrenheit: Boolean): String? {
    val weather by produceState<String?>(null, enabled, city, fahrenheit) {
        value = null
        if (!enabled || city.isBlank()) return@produceState
        delay(800)
        while (true) {
            value = withContext(Dispatchers.IO) { runCatching { WeatherClient.fetch(city.trim(), fahrenheit) }.getOrNull() }
                ?: value
            delay(30 * 60_000L)
        }
    }
    return weather
}

/** Opens a web search for the weather in [city]: the target both car mode's and the home screen's weather card use. */
fun openWeatherSearch(context: android.content.Context, city: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode("weather $city")),
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** The next hours of weather for the dashboard; empty when weather is off, no city is set, or the lookup fails. */
@Composable
fun rememberHourlyWeather(enabled: Boolean, city: String, fahrenheit: Boolean): List<HourlyPoint> =
    when (val load = rememberHourlyLoad(enabled, city, fahrenheit)) {
        is Load.Data -> load.value
        is Load.Error -> load.stale.orEmpty()
        Load.Loading -> emptyList()
    }

/** Like [rememberHourlyWeather] but distinguishes loading from a failed fetch (offline), keeping the last good hours. */
@Composable
fun rememberHourlyLoad(enabled: Boolean, city: String, fahrenheit: Boolean): Load<List<HourlyPoint>> {
    val load by produceState<Load<List<HourlyPoint>>>(Load.Loading, enabled, city, fahrenheit) {
        value = Load.Loading
        if (!enabled || city.isBlank()) return@produceState
        delay(800)
        while (true) {
            val fresh = withContext(Dispatchers.IO) {
                runCatching { WeatherClient.fetchHourly(city.trim(), fahrenheit) }.getOrNull()
            }
            value = fetchLoad(value, fresh, "Can't reach the weather service.")
            delay(if (value is Load.Error) 2 * 60_000L else 30 * 60_000L)
        }
    }
    return load
}

/**
 * True when the wallpaper is light enough that white text would be hard to read. Android 8.1+ tells us
 * the wallpaper's colours (and from Android 10 whether dark text suits it); older versions get false.
 */
@Composable
fun rememberLightWallpaper(enabled: Boolean): Boolean {
    val context = LocalContext.current
    var light by remember { mutableStateOf(false) }
    DisposableEffect(enabled) {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            light = false
            return@DisposableEffect onDispose { }
        }
        val manager = WallpaperManager.getInstance(context)
        fun isLight(colors: WallpaperColors?): Boolean = when {
            colors == null -> false
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
            else -> ColorUtils.calculateLuminance(colors.primaryColor.toArgb()) > 0.5
        }
        light = isLight(runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) light = isLight(colors)
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return light
}
