package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrivalWeatherTest {
    @Test
    fun parsesCoordinatesAndCities() {
        assertEquals(ArrivalPlace.Coords(52.37, 4.89), ArrivalPlace.parse(" 52.37, 4.89 "))
        assertEquals(ArrivalPlace.City("Amsterdam"), ArrivalPlace.parse("Amsterdam"))
        assertEquals(ArrivalPlace.City("Paris, France"), ArrivalPlace.parse("Paris, France"))
        assertNull(ArrivalPlace.parse("   "))
        assertNull(ArrivalPlace.parse(null))
        assertNull(ArrivalPlace.parse("95.0,4.0"))
    }

    @Test
    fun deltaUsesRoundedTemperaturesAndSigns() {
        assertEquals("+3°", ArrivalWeather.delta(18.4, 15.4))
        assertEquals("−2°", ArrivalWeather.delta(10.0, 12.0))
        assertEquals("±0°", ArrivalWeather.delta(10.2, 9.8))
    }

    @Test
    fun forecastWithoutHereHasNoDelta() {
        assertNull(ArrivalForecast(PlaceWeather(12.0, 3), null).deltaText)
        assertEquals("+2°", ArrivalForecast(PlaceWeather(12.0, 3), PlaceWeather(10.0, 0)).deltaText)
    }

    @Test
    fun pollsAtMostEveryFifteenMinutes() {
        assertTrue(ArrivalWeather.shouldPoll(null, 1_000L))
        assertFalse(ArrivalWeather.shouldPoll(1_000L, 1_000L + ArrivalWeather.POLL_MS - 1))
        assertTrue(ArrivalWeather.shouldPoll(1_000L, 1_000L + ArrivalWeather.POLL_MS))
    }

    @Test
    fun cardOnlyShowsWhileNavigatingWithADestination() {
        val dest = ArrivalPlace.City("Utrecht")
        assertTrue(ArrivalWeather.visible(true, true, dest))
        assertFalse(ArrivalWeather.visible(false, true, dest))
        assertFalse(ArrivalWeather.visible(true, false, dest))
        assertFalse(ArrivalWeather.visible(true, true, null))
    }

    @Test
    fun originPrefersFixThenHome() {
        val fix = ArrivalPlace.Coords(1.0, 2.0)
        assertEquals(fix, ArrivalWeather.origin(fix, "Amsterdam"))
        assertEquals(ArrivalPlace.City("Amsterdam"), ArrivalWeather.origin(null, "Amsterdam"))
        assertNull(ArrivalWeather.origin(null, ""))
    }
}
