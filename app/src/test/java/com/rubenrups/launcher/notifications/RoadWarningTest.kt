package com.rubenrups.launcher.notifications

import com.rubenrups.launcher.data.DashboardModules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadWarningTest {
    private fun n(key: String, pkg: String, title: String, text: String = "", at: Long = 0L) =
        NotificationItem(key, pkg, title, text, null, at, false)

    private val maps = RoadWarning.MAPS_PACKAGE

    @Test
    fun matchesKeywordsInTitleOrTextIgnoringCase() {
        val k = RoadWarning.DEFAULT_KEYWORDS
        assertTrue(RoadWarning.matches("Accident ahead", "", k))
        assertTrue(RoadWarning.matches("Maps", "Police reported 2 km ahead", k))
        assertTrue(RoadWarning.matches("Ongeval op de A2", "", k))
        assertFalse(RoadWarning.matches("Your timeline", "See where you went today", k))
    }

    @Test
    fun onlyMapsNotificationsCount() {
        val items = listOf(n("a", "com.whatsapp", "Accident photo!", at = 5), n("b", maps, "Timeline update", at = 6))
        assertNull(RoadWarning.latest(items, ""))
    }

    @Test
    fun mostRecentWarningWinsAndClearedOneFallsBack() {
        val old = n("old", maps, "Roadworks ahead", at = 1)
        val new = n("new", maps, "Object on road", at = 9)
        assertEquals("new", RoadWarning.latest(listOf(old, new), "")?.key)
        assertEquals("old", RoadWarning.latest(listOf(old), "")?.key)
        assertNull(RoadWarning.latest(emptyList(), ""))
    }

    @Test
    fun customKeywordsReplaceDefaultsAndBlankMeansDefaults() {
        val item = n("a", maps, "Speed camera ahead")
        assertNull(RoadWarning.latest(listOf(item), ""))
        assertEquals("a", RoadWarning.latest(listOf(item), " Speed camera,\nflits ")?.key)
        assertEquals(RoadWarning.DEFAULT_KEYWORDS, RoadWarning.effectiveKeywords(" , ,"))
        assertEquals(listOf("a", "b"), RoadWarning.parseKeywords("A, b,,a"))
    }

    @Test
    fun lineJoinsTitleAndTextAndSeverityPicksRed() {
        assertEquals("Accident · A2 closed", RoadWarning.line(n("a", maps, "Accident", "A2 closed")))
        assertEquals("Police", RoadWarning.line(n("a", maps, "Police")))
        assertTrue(RoadWarning.isSevere(n("a", maps, "Object on road")))
        assertFalse(RoadWarning.isSevere(n("a", maps, "Police ahead")))
    }

    @Test
    fun placeMovesCardAboveOrBelowNavigation() {
        val order = listOf("clock", "roadwarning", "media", "navigation", "apps")
        assertEquals(listOf("clock", "media", "roadwarning", "navigation", "apps"), RoadWarning.place(order, "roadwarning", "navigation", below = false))
        assertEquals(listOf("clock", "media", "navigation", "roadwarning", "apps"), RoadWarning.place(order, "roadwarning", "navigation", below = true))
        assertEquals(listOf("a", "b"), RoadWarning.place(listOf("a", "b"), "roadwarning", "navigation", below = true))
    }

    @Test
    fun warningCardIsListedOnceAboveNavigationByDefault() {
        val keys = DashboardModules.all.map { it.first }
        assertEquals(1, keys.count { it == DashboardModules.WARNING })
        assertEquals(keys.indexOf(DashboardModules.NAVIGATION) - 1, keys.indexOf(DashboardModules.WARNING))
    }

    @Test
    fun oldSavedLayoutGetsTheWarningCardAboveNavigation() {
        val migrated = DashboardModules.reconcileOrder(listOf("media", "navigation", "bogus"))
        assertEquals(migrated.indexOf(DashboardModules.NAVIGATION) - 1, migrated.indexOf(DashboardModules.WARNING))
        assertFalse("bogus" in migrated)
        assertEquals(DashboardModules.all.size, migrated.size)
        // Saved below navigation stays below.
        val below = DashboardModules.reconcileOrder(listOf("navigation", "roadwarning"))
        assertEquals(below.indexOf(DashboardModules.NAVIGATION) + 1, below.indexOf(DashboardModules.WARNING))
    }
}
