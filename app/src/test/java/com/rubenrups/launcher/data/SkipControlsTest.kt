package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipControlsTest {
    private val rewind = 8L
    private val next = 32L
    private val fastForward = 64L
    private val seekTo = 256L

    @Test
    fun noReportedActionsMeansEverythingIsDisabled() {
        assertFalse(SkipControls.canSeekBack(0L))
        assertFalse(SkipControls.canSeekForward(0L))
        assertFalse(SkipControls.canNext(0L))
    }

    @Test
    fun eachControlFollowsItsOwnAction() {
        assertTrue(SkipControls.canNext(next))
        assertFalse(SkipControls.canSeekBack(next or fastForward))
        assertTrue(SkipControls.canSeekBack(rewind))
        assertFalse(SkipControls.canSeekForward(rewind))
        assertTrue(SkipControls.canSeekForward(fastForward))
    }

    @Test
    fun seekToEnablesBothDirections() {
        assertTrue(SkipControls.canSeekBack(seekTo))
        assertTrue(SkipControls.canSeekForward(seekTo))
        assertFalse(SkipControls.canNext(seekTo))
    }

    @Test
    fun positionMovesOnWhilePlayingOnly() {
        assertEquals(15_000L, SkipControls.currentPosition(10_000L, 1_000L, 1f, true, 6_000L))
        assertEquals(10_000L, SkipControls.currentPosition(10_000L, 1_000L, 1f, false, 6_000L))
        assertEquals(20_000L, SkipControls.currentPosition(10_000L, 1_000L, 2f, true, 6_000L))
        assertEquals(0L, SkipControls.currentPosition(-1L, 1_000L, 1f, true, 6_000L))
    }

    @Test
    fun targetIsClampedToTheTrack() {
        assertEquals(35_000L, SkipControls.target(50_000L, -SkipControls.BACK_MS, 100_000L))
        assertEquals(0L, SkipControls.target(5_000L, -SkipControls.BACK_MS, 100_000L))
        assertEquals(100_000L, SkipControls.target(90_000L, SkipControls.FORWARD_MS, 100_000L))
        assertEquals(120_000L, SkipControls.target(90_000L, SkipControls.FORWARD_MS, 0L))
    }

    @Test
    fun skipCardIsListedOnce() {
        assertEquals(1, DashboardModules.all.count { it.first == DashboardModules.SKIP })
    }
}
