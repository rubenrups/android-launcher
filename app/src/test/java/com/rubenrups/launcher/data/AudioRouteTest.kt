package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRouteTest {
    private fun r(id: String) = AudioRoute(id, id, AudioRoute.Kind.OTHER)
    private val phone = r("phone")
    private val car = r("car")
    private val buds = r("buds")

    @Test
    fun dimmedWithOneRouteOrNone() {
        assertFalse(AudioRoutes.canFlip(emptyList()))
        assertFalse(AudioRoutes.canFlip(listOf(phone)))
        assertTrue(AudioRoutes.canFlip(listOf(phone, car)))
        assertNull(AudioRoutes.next(listOf(phone), "phone", emptyList()))
    }

    @Test
    fun twoRoutesSwapRegardlessOfHistory() {
        assertEquals(car, AudioRoutes.next(listOf(phone, car), "phone", emptyList()))
        assertEquals(phone, AudioRoutes.next(listOf(phone, car), "car", listOf("car")))
    }

    @Test
    fun moreRoutesGoBackToTheLastUsed() {
        val all = listOf(phone, car, buds)
        assertEquals(buds, AudioRoutes.next(all, "car", listOf("car", "buds", "phone")))
        // A remembered route that is gone is skipped.
        assertEquals(phone, AudioRoutes.next(listOf(phone, car), "car", listOf("car", "gone")))
    }

    @Test
    fun noHistoryCyclesThroughTheList() {
        val all = listOf(phone, car, buds)
        assertEquals(car, AudioRoutes.next(all, "phone", emptyList()))
        assertEquals(buds, AudioRoutes.next(all, "car", emptyList()))
        assertEquals(phone, AudioRoutes.next(all, "buds", emptyList()))
        // Unknown active route: start at the first.
        assertEquals(phone, AudioRoutes.next(all, null, emptyList()))
    }

    @Test
    fun historyIsMostRecentFirstWithoutRepeatsAndCapped() {
        var h = emptyList<String>()
        listOf("a", "b", "a", "c", "d", "e").forEach { h = AudioRoutes.remember(h, it) }
        assertEquals(listOf("e", "d", "c", "a"), h)
    }

    @Test
    fun storedHistoryParsesAndDropsBlanksAndRepeats() {
        assertEquals(listOf("a", "b"), AudioRoutes.parse("a|b||a", "|"))
        assertEquals(emptyList<String>(), AudioRoutes.parse("", "|"))
    }

    @Test
    fun cardIsListedAndDefaultsToVisible() {
        assertTrue(DashboardModules.all.any { it.first == DashboardModules.ROUTE })
        assertTrue(DashboardModules.ROUTE in DashboardModules.reconcileOrder(listOf("clock", "media")))
        assertTrue(DashboardModules.ROUTE !in LauncherSettings().dashboardHidden)
        assertEquals(emptyList<String>(), LauncherSettings().carRouteHistory)
    }
}
