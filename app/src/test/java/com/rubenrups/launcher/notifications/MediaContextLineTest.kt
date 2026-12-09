package com.rubenrups.launcher.notifications

import com.rubenrups.launcher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MediaContextLineTest {
    @Test
    fun bothShowPlaylistThenAlbum() = assertEquals("Road trip · Abbey Road", mediaContextLine("Abbey Road", "Road trip"))

    @Test
    fun albumAloneWhenThereIsNoPlaylist() = assertEquals("Abbey Road", mediaContextLine("Abbey Road", ""))

    @Test
    fun playlistAloneWhenThereIsNoAlbum() = assertEquals("Road trip", mediaContextLine("", " Road trip "))

    @Test
    fun hiddenWhenNeitherIsKnown() = assertNull(mediaContextLine(" ", ""))

    @Test
    fun sameNameIsNotRepeated() = assertEquals("Abbey Road", mediaContextLine("Abbey Road", "abbey road"))

    @Test
    fun placeholderQueueLabelIsHiddenNextToAlbum() = assertEquals("Abbey Road", mediaContextLine("Abbey Road", "Play Queue"))

    @Test
    fun placeholderVariantsAreHidden() {
        assertEquals("Abbey Road", mediaContextLine("Abbey Road", " play queue "))
        assertEquals("Abbey Road", mediaContextLine("Abbey Road", "QUEUE"))
    }

    @Test
    fun placeholderAloneHidesTheLine() = assertNull(mediaContextLine("", "Play Queue"))

    @Test
    fun realNamesContainingQueueStillShow() = assertEquals("Queue of Hits · Abbey Road", mediaContextLine("Abbey Road", "Queue of Hits"))

    @Test
    fun togglesDefaultToOff() {
        val s = LauncherSettings()
        assertFalse(s.mediaShowAlbum)
        assertFalse(s.carMediaShowAlbum)
    }

    @Test
    fun contextTitleWinsOverQueueTitle() = assertEquals("GTAVI Radio: Cocoteo FM", resolvePlaylist("GTAVI Radio: Cocoteo FM", "My Queue"))

    @Test
    fun contextTitleIsVerbatim() = assertEquals(" Mix ", resolvePlaylist(" Mix ", null))

    @Test
    fun blankOrAbsentContextFallsToRealQueueTitle() {
        assertEquals("Road Trip", resolvePlaylist("  ", "Road Trip"))
        assertEquals("Road Trip", resolvePlaylist(null, "Road Trip"))
    }

    @Test
    fun placeholderQueueTitleIsFilteredCaseInsensitively() {
        assertEquals("", resolvePlaylist(null, "Play Queue"))
        assertEquals("", resolvePlaylist("", "PLAY QUEUE"))
        assertEquals("", resolvePlaylist(null, " queue "))
    }

    @Test
    fun everythingAbsentHides() {
        assertEquals("", resolvePlaylist(null, null))
        assertNull(mediaContextLine("", resolvePlaylist(null, null)))
    }
}
