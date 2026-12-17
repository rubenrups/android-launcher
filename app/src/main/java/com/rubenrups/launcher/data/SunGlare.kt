package com.rubenrups.launcher.data

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Where the sun is in the sky: [azimuthDeg] is clockwise from north (0..360), [elevationDeg] is above the horizon. */
data class SunPosition(val azimuthDeg: Double, val elevationDeg: Double)

/**
 * Low-Sun Glare Dial maths. The sun's position is computed from the time and a latitude/longitude alone (a low-order
 * solar-coordinates approximation, good to well under a degree), so it needs no network and no sensor.
 */
object SunGlare {
    /** Below this elevation the sun is "low": the range in which it sits in the windscreen. */
    const val LOW_SUN_DEG = 15.0

    /** Just under the horizon still dazzles (twilight glow); further down there is nothing to glare. */
    const val HORIZON_DEG = -1.0

    /** The sun counts as "ahead" when it is within this many degrees of the direction of travel. */
    const val AHEAD_DEG = 35.0

    /** A bearing is only trusted while moving faster than this (about 5 km/h): standing still the GPS bearing wanders. */
    const val MIN_BEARING_SPEED_MS = 1.5f

    /** A bearing older than this is dropped, so the arrow does not keep pointing along a road we left. */
    const val BEARING_MAX_AGE_MS = 15_000L

    private const val MS_PER_DAY = 86_400_000.0
    private const val UNIX_EPOCH_JD = 2440587.5
    private const val J2000_JD = 2451545.0

    fun position(latDeg: Double, lngDeg: Double, timeMs: Long): SunPosition {
        val n = timeMs / MS_PER_DAY + UNIX_EPOCH_JD - J2000_JD
        val meanLongitude = (280.460 + 0.9856474 * n).mod(360.0)
        val g = Math.toRadians((357.528 + 0.9856003 * n).mod(360.0))
        val eclipticLongitude = Math.toRadians(meanLongitude + 1.915 * sin(g) + 0.020 * sin(2 * g))
        val obliquity = Math.toRadians(23.439 - 0.0000004 * n)
        val rightAscension = atan2(cos(obliquity) * sin(eclipticLongitude), cos(eclipticLongitude))
        val declination = asin(sin(obliquity) * sin(eclipticLongitude))
        val siderealDeg = (280.46061837 + 360.98564736629 * n).mod(360.0)
        val hourAngle = Math.toRadians(siderealDeg + lngDeg) - rightAscension
        val lat = Math.toRadians(latDeg)
        val elevation = asin(sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle))
        val azimuth = atan2(sin(hourAngle), cos(hourAngle) * sin(lat) - tan(declination) * cos(lat)) + Math.PI
        return SunPosition(Math.toDegrees(azimuth).mod(360.0), Math.toDegrees(elevation))
    }

    /** The sun's direction relative to where we are heading: 0 straight ahead, negative to the left, -180..180. */
    fun relativeBearing(sunAzimuthDeg: Double, headingDeg: Double): Double {
        val d = (sunAzimuthDeg - headingDeg).mod(360.0)
        return if (d > 180.0) d - 360.0 else d
    }

    fun isLow(sun: SunPosition): Boolean = sun.elevationDeg > HORIZON_DEG && sun.elevationDeg < LOW_SUN_DEG

    /** Low sun and within [AHEAD_DEG] of the heading: the glare is in the driver's eyes. [headingDeg] null = unknown. */
    fun isBlinding(sun: SunPosition, headingDeg: Double?): Boolean =
        headingDeg != null && isLow(sun) && abs(relativeBearing(sun.azimuthDeg, headingDeg)) <= AHEAD_DEG

    /**
     * The heading the dial works from: the GPS bearing while it is fresh and we are moving, else the fixed direction
     * set in settings (when [fixedOn]), else unknown.
     */
    fun heading(bearingDeg: Float?, speedMs: Float, ageMs: Long, fixedOn: Boolean, fixedDeg: Int): Double? = when {
        bearingDeg != null && speedMs >= MIN_BEARING_SPEED_MS && ageMs in 0..BEARING_MAX_AGE_MS -> bearingDeg.toDouble().mod(360.0)
        fixedOn -> clampHeading(fixedDeg).toDouble()
        else -> null
    }

    fun clampHeading(deg: Int): Int = deg.mod(360)

    /** How strongly the arc's sun marker shows, 0..1: full when low, fading as the sun climbs, gone below the horizon. */
    fun markerStrength(sun: SunPosition): Float = when {
        sun.elevationDeg <= HORIZON_DEG -> 0f
        sun.elevationDeg >= 45.0 -> 0.25f
        sun.elevationDeg <= LOW_SUN_DEG -> 1f
        else -> (1.0 - 0.75 * (sun.elevationDeg - LOW_SUN_DEG) / (45.0 - LOW_SUN_DEG)).toFloat()
    }
}
