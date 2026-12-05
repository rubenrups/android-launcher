package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCardsTest {
    private val clock = HomeCards.CLOCK
    private val weather = HomeCards.WEATHER

    @Test
    fun cardsAreAddedOnceAndInOrder() {
        val cards = HomeCards.add(HomeCards.add(emptyList(), weather), clock)
        assertEquals(listOf(weather, clock), cards)
        assertEquals(cards, HomeCards.add(cards, clock))
    }

    @Test
    fun unknownKeysCannotBeAdded() = assertEquals(emptyList<String>(), HomeCards.add(emptyList(), "bogus"))

    @Test
    fun moveStepsAndStopsAtTheEnds() {
        val cards = listOf(clock, weather)
        assertEquals(listOf(weather, clock), HomeCards.move(cards, clock, 1))
        assertEquals(cards, HomeCards.move(cards, clock, -1))
        assertEquals(cards, HomeCards.move(cards, weather, 1))
        assertEquals(cards, HomeCards.move(cards, "bogus", 1))
    }

    @Test
    fun removeLeavesTheRestInOrder() = assertEquals(listOf(weather), HomeCards.remove(listOf(clock, weather), clock))

    @Test
    fun storedListSurvivesARoundTrip() {
        val cards = listOf(weather, clock)
        assertEquals(cards, HomeCards.parse(cards.joinToString("|"), "|"))
    }

    @Test
    fun parseDropsEmptyUnknownAndRepeatedKeys() {
        assertEquals(emptyList<String>(), HomeCards.parse("", "|"))
        assertEquals(listOf(clock, weather), HomeCards.parse("clock|nope|weather|clock", "|"))
    }

    @Test
    fun cardsStartOffAndOptionsOn() {
        val s = LauncherSettings()
        assertEquals(emptyList<String>(), s.homeCards)
        assertEquals(true, s.homeClockShowDate)
        assertEquals(true, s.homeWeatherShowHourly)
    }
}
