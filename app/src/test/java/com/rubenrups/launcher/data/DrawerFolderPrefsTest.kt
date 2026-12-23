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

class DrawerShowFolderAppsTest {
    private val keys = listOf("a", "b", "c", "d")
    private val folders = listOf(AppFolder("f1", "F", listOf("b", "c")))

    @Test
    fun defaultIsOff() = assertFalse(LauncherSettings().drawerShowFolderApps)

    @Test
    fun offListsOnlyLooseApps() {
        assertEquals(listOf("a", "d"), DrawerSort.listedAppKeys(keys, folders, false))
    }

    @Test
    fun onAlsoListsFolderedApps() {
        assertEquals(keys, DrawerSort.listedAppKeys(keys, folders, true))
    }

    @Test
    fun drawerButtonIsAlwaysExcluded() {
        assertEquals(listOf("a", "b", "c"), DrawerSort.listedAppKeys(keys, folders, true, excludeKey = "d"))
    }

    @Test
    fun appInTwoFoldersStillGivesOneRow() {
        val dup = folders + AppFolder("f2", "G", listOf("c", "d"))
        assertEquals(keys, DrawerSort.listedAppKeys(keys, dup, true))
    }
}
