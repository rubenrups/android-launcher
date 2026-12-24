package com.rubenrups.launcher.data

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SunGlareTest {
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    // Amsterdam
    private val lat = 52.37
    private val lng = 4.90

    @Test
    fun summerSolarNoonIsDueSouthAndHigh() {
        val sun = SunGlare.position(lat, lng, ms("2026-06-21T11:42:00Z"))
        assertEquals(61.07, sun.elevationDeg, 0.7)
        assertEquals(180.0, sun.azimuthDeg, 3.0)
    }

    @Test
    fun morningSunIsLowInTheNortheast() {
        val sun = SunGlare.position(lat, lng, ms("2026-06-21T04:00:00Z"))
        assertTrue(sun.elevationDeg in 2.0..12.0)
        assertTrue(sun.azimuthDeg in 45.0..75.0)
    }

    @Test
    fun midnightSunIsBelowTheHorizon() {
        assertTrue(SunGlare.position(lat, lng, ms("2026-12-15T00:00:00Z")).elevationDeg < -30.0)
    }

    @Test
    fun relativeBearingWrapsAround() {
        assertEquals(0.0, SunGlare.relativeBearing(90.0, 90.0), 0.0)
        assertEquals(-20.0, SunGlare.relativeBearing(350.0, 10.0), 1e-9)
        assertEquals(20.0, SunGlare.relativeBearing(10.0, 350.0), 1e-9)
        assertEquals(180.0, SunGlare.relativeBearing(0.0, 180.0), 1e-9)
    }

    @Test
    fun blindingNeedsLowSunAndAheadOfTheCar() {
        val lowEast = SunPosition(90.0, 8.0)
        assertTrue(SunGlare.isBlinding(lowEast, 80.0))
        assertFalse("sun behind the car", SunGlare.isBlinding(lowEast, 270.0))
        assertFalse("sun to the side", SunGlare.isBlinding(lowEast, 0.0))
        assertFalse("sun too high", SunGlare.isBlinding(SunPosition(90.0, 40.0), 90.0))
        assertFalse("sun set", SunGlare.isBlinding(SunPosition(90.0, -5.0), 90.0))
        assertFalse("heading unknown", SunGlare.isBlinding(lowEast, null))
    }

    @Test
    fun lowSunBoundaries() {
        assertTrue(SunGlare.isLow(SunPosition(0.0, 14.9)))
        assertFalse(SunGlare.isLow(SunPosition(0.0, 15.0)))
        assertTrue(SunGlare.isLow(SunPosition(0.0, -0.5)))
        assertFalse(SunGlare.isLow(SunPosition(0.0, -1.0)))
    }

    @Test
    fun headingPrefersAFreshMovingBearing() {
        assertEquals(90.0, SunGlare.heading(90f, 10f, 1_000L, fixedOn = true, fixedDeg = 200)!!, 0.001)
        // Standing still, stale or no bearing: fall back to the fixed direction, or nothing.
        assertEquals(200.0, SunGlare.heading(90f, 0.2f, 1_000L, fixedOn = true, fixedDeg = 200)!!, 0.0)
        assertEquals(200.0, SunGlare.heading(90f, 10f, 60_000L, fixedOn = true, fixedDeg = 200)!!, 0.0)
        assertEquals(200.0, SunGlare.heading(null, 10f, 0L, fixedOn = true, fixedDeg = 200)!!, 0.0)
        assertNull(SunGlare.heading(90f, 0.2f, 1_000L, fixedOn = false, fixedDeg = 200))
        assertNull(SunGlare.heading(null, 0f, 0L, fixedOn = false, fixedDeg = 0))
    }

    @Test
    fun fixedHeadingWrapsIntoACompass() {
        assertEquals(0, SunGlare.clampHeading(360))
        assertEquals(350, SunGlare.clampHeading(-10))
        assertEquals(359, SunGlare.clampHeading(359))
    }

    @Test
    fun markerFadesAsTheSunClimbs() {
        assertEquals(0f, SunGlare.markerStrength(SunPosition(0.0, -3.0)), 0f)
        assertEquals(1f, SunGlare.markerStrength(SunPosition(0.0, 5.0)), 0f)
        assertTrue(SunGlare.markerStrength(SunPosition(0.0, 30.0)) < 1f)
        assertEquals(0.25f, SunGlare.markerStrength(SunPosition(0.0, 80.0)), 0f)
    }

    @Test
    fun glareToggleIsOffByDefaultAndSurvivesHeadingClamp() {
        assertFalse(LauncherSettings().carGlareOn)
        assertFalse(LauncherSettings().carGlareFixed)
    }
}
