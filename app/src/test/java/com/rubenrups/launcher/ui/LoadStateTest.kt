package com.rubenrups.launcher.ui

import com.rubenrups.launcher.data.GlucosePoint
import com.rubenrups.launcher.data.GlucoseReading
import com.rubenrups.launcher.data.GlucoseSnapshot
import com.rubenrups.launcher.data.GlucoseState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadStateTest {
    private val snap = GlucoseSnapshot(GlucoseReading(100, 3, 1L), listOf(GlucosePoint(100, 1L)))

    @Test
    fun glucoseNothingYetIsLoading() = assertEquals(Load.Loading, glucoseLoad(GlucoseState()))

    @Test
    fun glucoseSnapshotIsData() = assertEquals(Load.Data(snap), glucoseLoad(GlucoseState(snapshot = snap)))

    @Test
    fun glucoseErrorWithoutSnapshotIsError() =
        assertEquals(Load.Error("offline", null), glucoseLoad(GlucoseState(error = "offline")))

    @Test
    fun glucoseErrorKeepsStaleSnapshot() =
        assertEquals(Load.Error("offline", snap), glucoseLoad(GlucoseState(snapshot = snap, error = "offline")))

    @Test
    fun fetchSuccessIsData() = assertEquals(Load.Data(listOf(1)), fetchLoad(Load.Loading, listOf(1), "x"))

    @Test
    fun fetchFailureFromLoadingIsError() = assertEquals(Load.Error<List<Int>>("x"), fetchLoad<Int>(Load.Loading, null, "x"))

    @Test
    fun fetchFailureKeepsLastData() {
        assertEquals(Load.Error("x", listOf(1)), fetchLoad(Load.Data(listOf(1)), emptyList(), "x"))
        assertEquals(Load.Error("x", listOf(1)), fetchLoad(Load.Error("y", listOf(1)), null, "x"))
    }

    @Test
    fun weatherOnlyHidesWhileLoading() {
        assertTrue(!weatherVisible<Int>(Load.Loading))
        assertTrue(weatherVisible(Load.Error<List<Int>>("x")))
        assertTrue(weatherVisible(Load.Data(listOf(1))))
    }

    @Test
    fun agendaModes() {
        assertEquals(AgendaMode.NEEDS_PERMISSION, agendaMode(false, 3))
        assertEquals(AgendaMode.EMPTY, agendaMode(true, 0))
        assertEquals(AgendaMode.EVENTS, agendaMode(true, 2))
    }
}
