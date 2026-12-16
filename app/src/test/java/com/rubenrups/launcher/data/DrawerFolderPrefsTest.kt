package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerFolderPrefsTest {
    @Test
    fun drawerFoldersDefaultToPopupAndNotAlwaysOpen() {
        val s = LauncherSettings()
        assertTrue(s.drawerFolderPopup)
        assertFalse(s.drawerInlineAlwaysOpen)
    }

    @Test
    fun newKeysSurviveCopyAndStayIndependent() {
        val s = LauncherSettings().copy(drawerFolderPopup = false, drawerInlineAlwaysOpen = true)
        assertFalse(s.drawerFolderPopup)
        assertTrue(s.drawerInlineAlwaysOpen)
        // The home-screen setting is a separate key.
        assertTrue(s.folderPopupOnHome)
        assertEquals(s, s.copy())
    }
}
