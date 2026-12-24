package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefrostTest {
    @Test
    fun noEstimateAtOrAboveThreshold() {
        assertNull(DefrostEstimate.minutes(3.0))
        assertNull(DefrostEstimate.minutes(12.5))
        assertFalse(DefrostEstimate.isFrosty(3.0))
        assertTrue(DefrostEstimate.isFrosty(2.9))
    }

    @Test
    fun estimateGrowsWithTheCold() {
        assertEquals(5, DefrostEstimate.minutes(2.0))
        assertEquals(8, DefrostEstimate.minutes(0.0))
        assertEquals(15, DefrostEstimate.minutes(-5.0))
    }

    @Test
    fun estimateIsCappedAndAtLeastOneMinute() {
        assertEquals(DefrostEstimate.MAX_MINUTES, DefrostEstimate.minutes(-10.0))
        assertEquals(DefrostEstimate.MAX_MINUTES, DefrostEstimate.minutes(-40.0))
        assertEquals(3, DefrostEstimate.minutes(2.99))
    }

    @Test
    fun parsesOpenMeteoCurrentTemperature() {
        val json = """{"latitude":52.5,"current":{"time":"2026-12-15T07:00","interval":900,"temperature_2m":-1.4}}"""
        assertEquals(-1.4, DefrostEstimate.parseTemperatureC(json)!!, 0.0001)
    }

    @Test
    fun badOrMissingTemperatureIsNull() {
        assertNull(DefrostEstimate.parseTemperatureC("""{"current":{}}"""))
        assertNull(DefrostEstimate.parseTemperatureC("not json"))
    }

    @Test
    fun newCardIsInTheDefaultOrderAndOffByDefault() {
        assertTrue(DashboardModules.all.any { it.first == DashboardModules.DEFROST })
        assertFalse(LauncherSettings().carDefrostOn)
    }
}
