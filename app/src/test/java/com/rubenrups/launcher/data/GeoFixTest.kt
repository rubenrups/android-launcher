package com.rubenrups.launcher.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeoFixTest {
    @Test
    fun roundTrip() {
        val fix = GeoFix(52.370216, 4.895168, 1_700_000_000_000L, 12.5f)
        assertEquals(fix, GeoFix.decode(fix.encode()))
    }

    @Test
    fun roundTripNegativeCoordinates() {
        val fix = GeoFix(-33.8688, -70.6693, 1L, 0f)
        assertEquals(fix, GeoFix.decode(fix.encode()))
    }

    @Test
    fun badInputGivesNull() {
        assertNull(GeoFix.decode(null))
        assertNull(GeoFix.decode(""))
        assertNull(GeoFix.decode("1.0,2.0,3"))
        assertNull(GeoFix.decode("1.0,2.0,3,4.0,5"))
        assertNull(GeoFix.decode("a,b,c,d"))
        assertNull(GeoFix.decode("1.0,2.0,notatime,4.0"))
    }

    @Test
    fun encodingIgnoresTheDefaultLocale() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val fix = GeoFix(52.5, 4.25, 99L, 8.5f)
            assertEquals("52.5,4.25,99,8.5", fix.encode())
            assertEquals(fix, GeoFix.decode(fix.encode()))
        } finally {
            Locale.setDefault(old)
        }
    }
}
