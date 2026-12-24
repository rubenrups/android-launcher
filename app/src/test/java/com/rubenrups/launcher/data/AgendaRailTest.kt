package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaRailTest {
    private fun ev(begin: Long, end: Long, cal: Long = 1, id: Long = begin, title: String = "E$begin") =
        RailEvent(title, begin, end, id, cal)

    @Test
    fun shortTitleKeepsTwoWords() {
        assertEquals("Team standup", AgendaRail.shortTitle("Team standup with the whole crew"))
        assertEquals("Dentist", AgendaRail.shortTitle("  Dentist "))
    }

    @Test
    fun shortTitleCutsLongWordsAndHandlesBlank() {
        val t = AgendaRail.shortTitle("Internationalisation Committee")
        assertTrue(t.length <= 16)
        assertTrue(t.endsWith("…"))
        assertEquals("(No title)", AgendaRail.shortTitle("   "))
    }

    @Test
    fun countIsClampedToThreeOrFour() {
        assertEquals(3, AgendaRail.clampCount(1))
        assertEquals(4, AgendaRail.clampCount(9))
        assertEquals(3, AgendaRail.clampCount(3))
    }

    @Test
    fun stateSkipsFinishedEventsSortsAndLimits() {
        val events = listOf(ev(500, 600), ev(10, 20), ev(100, 200), ev(300, 400), ev(50, 150), ev(700, 800))
        val s = AgendaRail.state(events, now = 120, count = 3, calendars = emptySet())
        assertEquals(listOf(50L, 100L, 300L), s.chips.map { it.begin })
        assertFalse(s.free)
    }

    @Test
    fun nothingLeftMeansFree() {
        val s = AgendaRail.state(listOf(ev(10, 20)), now = 100, count = 4, calendars = emptySet())
        assertTrue(s.free)
        assertTrue(s.chips.isEmpty())
        assertTrue(AgendaRail.state(emptyList(), 0, 4, emptySet()).free)
    }

    @Test
    fun calendarFilterOnlyKeepsChosenCalendars() {
        val events = listOf(ev(100, 200, cal = 1), ev(110, 210, cal = 2), ev(120, 220, cal = 3))
        val s = AgendaRail.state(events, 0, 4, setOf(2L, 3L))
        assertEquals(listOf(2L, 3L), s.chips.map { it.calendarId })
        assertEquals(3, AgendaRail.state(events, 0, 4, emptySet()).chips.size)
    }

    @Test
    fun currentEventIsOneThatIsRunning() {
        val e = ev(100, 200)
        assertFalse(AgendaRail.isCurrent(e, 99))
        assertTrue(AgendaRail.isCurrent(e, 100))
        assertFalse(AgendaRail.isCurrent(e, 200))
    }

    @Test
    fun calendarFilterRoundTrips() {
        val raw = AgendaRail.encodeCalendars(setOf(7L, 3L), "|")
        assertEquals("3|7", raw)
        assertEquals(setOf(3L, 7L), AgendaRail.decodeCalendars(raw, "|"))
        assertEquals(emptySet<Long>(), AgendaRail.decodeCalendars("", "|"))
        assertEquals(setOf(5L), AgendaRail.decodeCalendars("x|5|", "|"))
    }

    @Test
    fun toggleStartsFromAllAndResetsWhenAllOrNoneAreTicked() {
        val all = listOf(CalendarInfo(1, "a"), CalendarInfo(2, "b"), CalendarInfo(3, "c"))
        var sel = AgendaRail.toggle(emptySet(), all, 2, on = false)
        assertEquals(setOf(1L, 3L), sel)
        sel = AgendaRail.toggle(sel, all, 2, on = true)
        assertEquals(emptySet<Long>(), sel)
        sel = AgendaRail.toggle(setOf(1L), all, 1, on = false)
        assertEquals(emptySet<Long>(), sel)
    }

    @Test
    fun railCardIsListedOnceAndOffByDefault() {
        assertEquals(1, DashboardModules.all.count { it.first == DashboardModules.RAIL })
        assertFalse(LauncherSettings().carRailOn)
        assertEquals(AgendaRail.DEFAULT_COUNT, LauncherSettings().carRailCount)
        assertTrue(LauncherSettings().carRailCalendars.isEmpty())
    }
}
