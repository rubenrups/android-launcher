package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnThisDayTest {
    private val feed = """{"events":[
        {"text":"Apollo 11 lands on the Moon.","year":1969,"pages":[]},
        {"text":"","year":1900},
        {"text":"No year here"},
        {"text":"${"x".repeat(300)}","year":1500},
        {"text":"  The Berlin Wall falls. ","year":1989}
    ]}"""

    @Test
    fun parsesFeedAndDropsBadEntries() {
        val items = OnThisDay.parseFeed(feed)
        assertEquals(listOf(OnThisDayItem(1969, "Apollo 11 lands on the Moon."), OnThisDayItem(1989, "The Berlin Wall falls.")), items)
    }

    @Test
    fun feedWithoutEventsIsEmpty() = assertTrue(OnThisDay.parseFeed("{}").isEmpty())

    @Test
    fun lineReadsAsOnThisDay() = assertEquals("On this day in 1969: Apollo 11 lands", OnThisDayItem(1969, "Apollo 11 lands").line)

    @Test
    fun feedUrlIsZeroPadded() =
        assertEquals("https://api.wikimedia.org/feed/v1/wikipedia/en/onthisday/events/03/07", OnThisDay.feedUrl(3, 7))

    @Test
    fun fetchesOnlyOncePerDay() {
        val today = OnThisDay.dayKey(2026, 12, 15)
        assertFalse(OnThisDay.needsFetch(today, today))
        assertTrue(OnThisDay.needsFetch(OnThisDay.dayKey(2026, 12, 14), today))
        assertTrue(OnThisDay.needsFetch(null, today))
    }

    @Test
    fun rotationWrapsAndHandlesEmpty() {
        assertEquals(1, OnThisDay.next(0, 3))
        assertEquals(0, OnThisDay.next(2, 3))
        assertEquals(0, OnThisDay.next(0, 0))
        assertEquals(0, OnThisDay.startIndex("2026-12-15", 0))
        assertTrue(OnThisDay.startIndex("2026-12-15", 7) in 0..6)
    }

    @Test
    fun secondsAreClamped() {
        assertEquals(30, OnThisDay.clampSeconds(5))
        assertEquals(45, OnThisDay.clampSeconds(45))
        assertEquals(60, OnThisDay.clampSeconds(600))
    }

    @Test
    fun cacheRoundTrips() {
        val items = listOf(OnThisDayItem(1969, "Apollo 11 lands"), OnThisDayItem(1989, "Wall falls"))
        assertEquals("2026-12-15" to items, OnThisDay.decode(OnThisDay.encode("2026-12-15", items)))
    }

    @Test
    fun badCacheDecodesToNull() {
        assertNull(OnThisDay.decode(null))
        assertNull(OnThisDay.decode("not json"))
    }
}
