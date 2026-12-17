package com.rubenrups.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubenrups.launcher.data.GeoFix
import com.rubenrups.launcher.data.LastFixStore
import com.rubenrups.launcher.data.LauncherSettings
import com.rubenrups.launcher.data.SunGlare
import kotlinx.coroutines.delay

/** A position older than this is too far off to place the sun, so the dial stays empty instead. */
private const val FIX_MAX_AGE_MS = 24 * 60 * 60_000L

/**
 * The ambient low-sun glare dial: a faint arc across the top of car mode, a dot where the sun is relative to the way
 * the car points (centre = straight ahead), and, when the sun is low and ahead, a soft accent glow with an arrow.
 * Everything is computed from the clock and the position, so there is no network. It adds no permission: it follows
 * the location when car mode already has it, and otherwise uses the last known position. Luminance stays low and the
 * whole drawing drifts a few pixels every minute so nothing is burnt into an OLED screen. Takes no touches.
 */
@Composable
internal fun GlareDial(settings: LauncherSettings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var fix by remember { mutableStateOf(LastFixStore.recent(context, FIX_MAX_AGE_MS)) }
    var bearing by remember { mutableStateOf<Float?>(null) }
    var speed by remember { mutableStateOf(0f) }
    var bearingAt by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    TrackLocation(enabled = true, minDistanceM = 5f, intervalMs = 10_000L) { location ->
        fix = GeoFix(location.latitude, location.longitude, System.currentTimeMillis(), location.accuracy)
        bearing = if (location.hasBearing()) location.bearing else null
        speed = if (location.hasSpeed()) location.speed else 0f
        bearingAt = System.currentTimeMillis()
        now = bearingAt
    }
    // The sun moves a degree in four minutes, and a stale bearing has to expire: a slow tick covers both.
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000L)
            now = System.currentTimeMillis()
        }
    }

    val position = fix?.let { SunGlare.position(it.lat, it.lng, now) }
    val heading = SunGlare.heading(bearing, speed, now - bearingAt, settings.carGlareFixed, settings.carGlareHeading)
    val blinding = position != null && SunGlare.isBlinding(position, heading)
    val glow by animateFloatAsState(if (blinding) 1f else 0f, tween(durationMillis = 2_000, easing = LinearEasing), label = "glare")
    val accent = Accent
    val minuteDrift = ((now / 60_000L) % 7L).toInt() - 3

    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        val w = size.width
        val h = size.height
        val drift = minuteDrift * 1.5f
        val top = h * 0.2f + drift
        val bottom = h * 0.85f + drift
        val control = -h * 0.5f + drift
        // The arc: y on a quadratic curve for a given fraction of the width.
        fun yAt(t: Float) = (1 - t) * (1 - t) * bottom + 2 * t * (1 - t) * control + t * t * bottom
        val path = Path().apply {
            moveTo(w * 0.04f, bottom)
            quadraticBezierTo(w / 2f, control, w * 0.96f, bottom)
        }
        drawPath(path, accent.copy(alpha = 0.10f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        // Straight ahead is the middle of the arc; a tick shows it.
        drawLine(accent.copy(alpha = 0.16f), Offset(w / 2f, yAt(0.5f) - 1.dp.toPx()), Offset(w / 2f, yAt(0.5f) + 5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

        if (position == null) return@Canvas
        val strength = SunGlare.markerStrength(position)
        if (heading == null || strength <= 0f) return@Canvas
        // -90..90 degrees from ahead spread over 4%..96% of the width; behind or beside the car pins to the end.
        val rel = SunGlare.relativeBearing(position.azimuthDeg, heading).toFloat().coerceIn(-90f, 90f)
        val t = 0.5f + rel / 90f * 0.46f
        val sun = Offset(w * t, yAt(t))
        val sideways = kotlin.math.abs(SunGlare.relativeBearing(position.azimuthDeg, heading)) > 90.0
        drawCircle(accent.copy(alpha = (if (sideways) 0.12f else 0.30f) * strength), 5.dp.toPx(), sun)
        if (glow > 0f) {
            // The soft glow ahead and an arrow just under it pointing at the sun's side of the road.
            drawCircle(
                Brush.radialGradient(listOf(accent.copy(alpha = 0.45f * glow), accent.copy(alpha = 0f)), center = sun, radius = 26.dp.toPx()),
                26.dp.toPx(), sun,
            )
            val tip = Offset(sun.x, sun.y - 7.dp.toPx())
            val arrow = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x - 7.dp.toPx(), tip.y + 11.dp.toPx())
                lineTo(tip.x + 7.dp.toPx(), tip.y + 11.dp.toPx())
                close()
            }
            drawPath(arrow, accent.copy(alpha = 0.45f * glow))
        }
    }
}
