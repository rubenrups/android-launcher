package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RainRadarTest {
    private fun steps(vararg values: Int) = values.mapIndexed { i, v -> RainStep(i * 5, RainText.mmPerHour(v)) }

    @Test
    fun parsesRaintextAndWrapsPastMidnight() {
        val parsed = RainText.parse("000|23:50\n000|23:55\n077|00:00\njunk\n255|00:05")
        assertEquals(listOf(0, 5, 10, 15), parsed.map { it.offsetMin })
        assertEquals(0.1, parsed[2].mmPerHour, 0.01)
        assertTrue(parsed[3].mmPerHour > 1000)
    }

    @Test
    fun emptyOrGarbageGivesNoSteps() {
        assertTrue(RainText.parse("").isEmpty())
        assertTrue(RainText.parse("<html>").isEmpty())
    }

    @Test
    fun dryUntilFirstShower() {
        val outlook = RainOutlook.of(steps(0, 0, 0, 0, 0, 0, 0, 100))
        assertEquals(RainOutlook.Dry(35, open = false), outlook)
        assertEquals("dry ~35 min", RainOutlook.headline(outlook))
    }

    @Test
    fun dryAllTwoHours() {
        val outlook = RainOutlook.of(steps(*IntArray(24)))
        assertEquals("dry 2 h+", RainOutlook.headline(outlook))
        assertFalse(RainOutlook.imminent(outlook))
    }

    @Test
    fun rainingNowSaysWhenItStops() {
        val outlook = RainOutlook.of(steps(120, 120, 0))
        assertEquals("raining · dry ~10 min", RainOutlook.headline(outlook))
        assertTrue(RainOutlook.imminent(outlook))
        assertEquals("raining 2 h+", RainOutlook.headline(RainOutlook.of(steps(120, 120))))
    }

    @Test
    fun imminentOnlyUnderTenMinutes() {
        assertTrue(RainOutlook.imminent(RainOutlook.of(steps(0, 120))))
        assertFalse(RainOutlook.imminent(RainOutlook.of(steps(0, 0, 120))))
    }

    @Test
    fun noDataHeadline() {
        assertNull(RainOutlook.of(emptyList()))
        assertEquals("no rain data", RainOutlook.headline(null))
    }

    @Test
    fun stripIsOneHourAndBlobsGrowWithIntensity() {
        assertEquals(12, RainOutlook.strip(steps(*IntArray(24))).size)
        assertEquals(0f, RainOutlook.blob(RainStep(0, 0.0)), 0f)
        assertTrue(RainOutlook.blob(RainStep(0, 4.0)) > RainOutlook.blob(RainStep(0, 0.5)))
        assertEquals(1f, RainOutlook.blob(RainStep(0, 50.0)), 0f)
    }

    @Test
    fun placeParsesCoordinatesOnly() {
        assertEquals(52.37 to 4.89, RainPlace.parse("52.37, 4.89"))
        assertNull(RainPlace.parse("Amsterdam"))
        assertNull(RainPlace.parse("152.0, 4.0"))
    }

    @Test
    fun staleText() = assertEquals("stale · 12 min ago", RainOutlook.staleText(12 * 60_000L))
}
