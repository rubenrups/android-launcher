package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedometerTest {
    @Test
    fun convertsToKmhAndMph() {
        assertEquals(36, SpeedUnit.display(10f, mph = false))
        assertEquals(22, SpeedUnit.display(10f, mph = true))
        assertEquals("km/h", SpeedUnit.label(false))
        assertEquals("mph", SpeedUnit.label(true))
    }

    @Test
    fun negativeReadingShowsZero() = assertEquals(0, SpeedUnit.display(-3f, mph = false))

    @Test
    fun gaugeFractionIsClampedToTheScale() {
        assertEquals(0.5f, SpeedoGauge.fraction(80f / 3.6f, false, 160), 0.001f)
        assertEquals(1f, SpeedoGauge.fraction(100f, false, 160), 0f)
        assertEquals(0f, SpeedoGauge.fraction(-1f, false, 160), 0f)
    }

    @Test
    fun gaugeMaxIsClamped() {
        assertEquals(40, SpeedoGauge.clampMax(0))
        assertEquals(400, SpeedoGauge.clampMax(9999))
        assertEquals(SpeedoGauge.DEFAULT_MAX, SpeedoGauge.clampMax(SpeedoGauge.DEFAULT_MAX))
    }

    @Test
    fun sessionTracksTopAndAverageOfMovingFixesOnly() {
        val s = SpeedSession().with(10f).with(0f).with(20f)
        assertEquals(20f, s.topMs, 0f)
        assertEquals(15f, s.averageMs, 0.001f)
        assertEquals(20f, s.speedMs, 0f)
        assertTrue(s.hasData)
    }

    @Test
    fun freshSessionHasNoData() {
        assertFalse(SpeedSession().hasData)
        assertEquals(0f, SpeedSession().averageMs, 0f)
        assertFalse(SpeedSession().with(0.1f).hasData)
    }

    @Test
    fun stillTimerPausesAfterTwoMinutesAndMovementResetsIt() {
        var t = StillTimer().onFix(0f, 0L)
        assertFalse(t.shouldPause(119_000L))
        assertTrue(t.shouldPause(120_000L))
        t = t.onFix(0f, 60_000L) // still standing: the start time is kept
        assertTrue(t.shouldPause(120_000L))
        t = t.onFix(8f, 130_000L)
        assertFalse(t.shouldPause(10_000_000L))
    }

    @Test
    fun speedoCardIsListedOnce() {
        assertEquals(1, DashboardModules.all.count { it.first == DashboardModules.SPEEDO })
    }
}
