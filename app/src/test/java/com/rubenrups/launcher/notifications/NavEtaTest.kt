package com.rubenrups.launcher.notifications

import com.rubenrups.launcher.data.DashboardModules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavEtaTest {
    @Test
    fun parses24hArrivalFromSummary() {
        val eta = NavEtaParser.parse("Turn left", "Main St", "12 min · 5.3 km · 17:42")!!
        assertEquals("17:42", eta.arrival)
        assertEquals(0, eta.delayMin)
        assertEquals("Arrival 17:42", eta.line())
    }

    @Test
    fun parses12hArrival() {
        assertEquals("17:42", NavEtaParser.parse("5:42 PM ETA")!!.arrival)
        assertEquals("00:05", NavEtaParser.parse("12:05 a.m.")!!.arrival)
        assertEquals("12:30", NavEtaParser.parse("12:30 pm")!!.arrival)
    }

    @Test
    fun explicitDelayIsUsed() {
        val eta = NavEtaParser.parse("Arrival 17:42", "+6 min")!!
        assertEquals(6, eta.delayMin)
        assertEquals("Arrival 17:42 - +6 min", eta.line())
        assertEquals(65, NavEtaParser.parse("17:42 +1 h 5 min")!!.delayMin)
    }

    @Test
    fun durationIsNotAClockTime() {
        assertNull(NavEtaParser.parse("1:30 h left"))
        assertNull(NavEtaParser.parse("Turn left", "in 300 m"))
        assertNull(NavEtaParser.parse("", "", ""))
    }

    @Test
    fun unrecognisedTextGivesNull() = assertNull(NavEtaParser.parse("Google Maps", "Navigatie actief"))

    @Test
    fun trackerDerivesDelayFromFirstArrival() {
        val t = EtaTracker()
        assertEquals(0, t.track(NavEtaParser.parse("17:42"))!!.delayMin)
        assertEquals(6, t.track(NavEtaParser.parse("17:48"))!!.delayMin)
        assertEquals(0, t.track(NavEtaParser.parse("17:40"))!!.delayMin)
        assertNull(t.track(null))
        t.reset()
        assertEquals(0, t.track(NavEtaParser.parse("18:00"))!!.delayMin)
    }

    @Test
    fun trackerHandlesMidnight() {
        val t = EtaTracker()
        t.track(NavEtaParser.parse("23:55"))
        assertEquals(10, t.track(NavEtaParser.parse("00:05"))!!.delayMin)
    }

    @Test
    fun cardIsRegisteredOnce() = assertEquals(1, DashboardModules.all.count { it.first == DashboardModules.ETA })

    @Test
    fun mapsPackage() = assertTrue(MAPS_PACKAGE == "com.google.android.apps.maps")
}
