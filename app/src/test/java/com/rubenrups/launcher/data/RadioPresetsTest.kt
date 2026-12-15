package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioPresetsTest {
    @Test
    fun defaultsFillAllFourSlotsWithPlayableStreams() {
        assertEquals(RadioPresets.COUNT, RadioPresets.defaults.size)
        assertTrue(RadioPresets.defaults.all { it.playable && it.label.isNotBlank() })
    }

    @Test
    fun onlyWebAddressesArePlayable() {
        assertTrue(RadioPresets.isStreamUrl("https://icecast.omroep.nl/radio2-bb-mp3"))
        assertTrue(RadioPresets.isStreamUrl("  HTTP://example.nl/live  "))
        assertFalse(RadioPresets.isStreamUrl(""))
        assertFalse(RadioPresets.isStreamUrl("https://"))
        assertFalse(RadioPresets.isStreamUrl("file:///sdcard/a.mp3"))
        assertFalse(RadioPresets.isStreamUrl("content://media/1"))
        assertFalse(RadioPresets.isStreamUrl("https://a b"))
        assertFalse(RadioPresets.isStreamUrl("example.nl/stream"))
    }

    @Test
    fun normalizeKeepsExactlyFourAndFillsGapsWithDefaults() {
        val fixed = RadioPresets.normalize(listOf(RadioPreset("Mine ", "https://x.nl/s")))
        assertEquals(RadioPresets.COUNT, fixed.size)
        assertEquals(RadioPreset("Mine ", "https://x.nl/s"), fixed[0])
        assertEquals(RadioPresets.defaults[1], fixed[1])
        assertEquals(RadioPresets.COUNT, RadioPresets.normalize(List(9) { RadioPreset("a", "https://a.nl") }).size)
    }

    @Test
    fun longLabelsAreCapped() {
        val label = RadioPresets.normalize(listOf(RadioPreset("x".repeat(60), "https://a.nl")))[0].label
        assertEquals(RadioPresets.MAX_LABEL, label.length)
    }

    @Test
    fun emptyLabelShowsTheSlotNumber() {
        assertEquals("Preset 3", RadioPresets.displayLabel(RadioPreset("  ", "https://a.nl"), 2))
        assertEquals("Mine", RadioPresets.displayLabel(RadioPreset(" Mine ", "https://a.nl"), 0))
    }

    @Test
    fun nowPlayingPrefersStreamMetadataElseTheStation() {
        assertEquals("Artist – Song", RadioPresets.nowPlaying("Song", "Artist", "NPO 3FM"))
        assertEquals("Artist - Song", RadioPresets.nowPlaying("Artist - Song", null, "NPO 3FM"))
        assertEquals("Artist - Song", RadioPresets.nowPlaying("Artist - Song", "Artist", "NPO 3FM"))
        assertEquals("NPO 3FM", RadioPresets.nowPlaying(null, "Artist", "NPO 3FM"))
        assertEquals("NPO 3FM", RadioPresets.nowPlaying("  ", null, "NPO 3FM"))
    }

    @Test
    fun tappingTheActiveTileStopsAndAnyOtherSwitches() {
        assertEquals(2, RadioPresets.tapTarget(null, 2))
        assertNull(RadioPresets.tapTarget(2, 2))
        assertEquals(0, RadioPresets.tapTarget(2, 0))
    }
}
