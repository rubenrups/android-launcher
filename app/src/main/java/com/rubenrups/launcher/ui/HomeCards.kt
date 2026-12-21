package com.rubenrups.launcher.ui

import com.rubenrups.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rubenrups.launcher.data.LauncherSettings
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The panel behind a home card: the same dark, adjustable-opacity panel the notification list uses. */
@Composable
private fun HomeCardPanel(opacity: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = opacity / 100f), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) { content() }
}

/** Big time, and (optionally) the date under it. Colours and font come from the theme, like the rest of home. */
@Composable
fun HomeClockCard(settings: LauncherSettings, modifier: Modifier = Modifier) {
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(10_000)
        }
    }
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }
    HomeCardPanel(settings.homeCardsOpacity, modifier) {
        Text(timeFormat.format(now), color = Accent, fontSize = 56.sp, fontWeight = FontWeight.Light)
        if (settings.homeClockShowDate) {
            Text(dateFormat.format(now), color = Color.White.copy(alpha = 0.75f), fontSize = 18.sp, maxLines = 1)
        }
    }
}

/**
 * Current temperature and condition, then the same hourly row car mode shows. Data comes from the same hooks car
 * mode uses (open-meteo, city from the header weather settings), so there is no extra permission or request path.
 */
@Composable
fun HomeWeatherCard(settings: LauncherSettings, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configured = settings.showWeather && settings.weatherCity.isNotBlank()
    val current = rememberWeather(settings.showWeather, settings.weatherCity, settings.weatherFahrenheit)
    val hours = rememberHourlyWeather(settings.showWeather, settings.weatherCity, settings.weatherFahrenheit)
    HomeCardPanel(
        settings.homeCardsOpacity,
        modifier.clickable { if (configured) openWeatherSearch(context, settings.weatherCity) else onOpenSettings() },
    ) {
        if (!configured) {
            Text(stringResource(R.string.home_cards_turn_on_weather_and_choose), color = Accent, fontSize = 16.sp)
            return@HomeCardPanel
        }
        Text(stringResource(R.string.home_cards_weather, settings.weatherCity), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        Text(current ?: "…", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light)
        if (settings.homeWeatherShowHourly && hours.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                hours.forEach { point ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(point.time, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        Text(point.emoji, fontSize = 22.sp)
                        Text(stringResource(R.string.home_cards_text, point.temp), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
