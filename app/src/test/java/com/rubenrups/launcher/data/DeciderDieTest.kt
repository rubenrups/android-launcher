package com.rubenrups.launcher.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeciderDieTest {
    @Test
    fun modeCyclesCoinD6D20AndWraps() {
        assertEquals(DieMode.D6, DieMode.COIN.next())
        assertEquals(DieMode.D20, DieMode.D6.next())
        assertEquals(DieMode.COIN, DieMode.D20.next())
    }

    @Test
    fun rollsStayWithinTheSides() {
        val random = Random(42)
        DieMode.entries.forEach { mode ->
            repeat(500) { assertTrue(mode.roll(random) in 1..mode.sides) }
        }
    }

    @Test
    fun everySideComesUp() {
        val random = Random(7)
        DieMode.entries.forEach { mode ->
            assertEquals(mode.sides, (1..2000).map { mode.roll(random) }.toSet().size)
        }
    }

    @Test
    fun facesAreReadable() {
        assertEquals("HEADS", DieMode.COIN.face(1))
        assertEquals("TAILS", DieMode.COIN.face(2))
        assertEquals("⚀", DieMode.D6.face(1))
        assertEquals("⚅", DieMode.D6.face(6))
        assertEquals("20", DieMode.D20.face(20))
    }

    @Test
    fun storedKeyRoundTripsAndBadKeysFallBackToTheCoin() {
        DieMode.entries.forEach { assertEquals(it, DieMode.fromKey(it.key)) }
        assertEquals(DieMode.COIN, DieMode.fromKey("d100"))
        assertEquals(DieMode.COIN, DieMode.fromKey(null))
    }

    @Test
    fun cardIsOffByDefaultAndListedOnce() {
        val s = LauncherSettings()
        assertFalse(s.carDieOn)
        assertEquals(DieMode.COIN.key, s.carDieMode)
        assertEquals(1, DashboardModules.all.count { it.first == DashboardModules.DIE })
        assertTrue(DashboardModules.DIE in DashboardModules.reconcileOrder(listOf(DashboardModules.CLOCK)))
    }
}
