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

class DrawerShowInDrawerPerFolderTest {
    private val keys = listOf("a", "b", "c", "d")
    private fun folder(id: String, on: Boolean, vararg apps: String) = AppFolder(id, id, apps.toList(), showInDrawer = on)

    @Test
    fun defaultsToOff() = assertFalse(AppFolder("f", "F", emptyList()).showInDrawer)

    @Test
    fun globalOffFolderOffUnchanged() {
        assertEquals(listOf("a", "d"), DrawerSort.listedAppKeys(keys, listOf(folder("f1", false, "b", "c")), false))
    }

    @Test
    fun globalOffFolderOnIncluded() {
        assertEquals(keys, DrawerSort.listedAppKeys(keys, listOf(folder("f1", true, "b", "c")), false))
    }

    @Test
    fun globalOnFolderOffIncluded() {
        assertEquals(keys, DrawerSort.listedAppKeys(keys, listOf(folder("f1", false, "b", "c")), true))
    }

    @Test
    fun globalOnFolderOnIncluded() {
        assertEquals(keys, DrawerSort.listedAppKeys(keys, listOf(folder("f1", true, "b", "c")), true))
    }

    @Test
    fun onlyTheToggledFolderIsIncluded() {
        val two = listOf(folder("f1", true, "b"), folder("f2", false, "c"))
        assertEquals(listOf("a", "b", "d"), DrawerSort.listedAppKeys(keys, two, false))
    }

    @Test
    fun toggledFolderStillDedupesAndKeepsExclude() {
        val dup = listOf(folder("f1", true, "b", "c"), folder("f2", true, "c", "d"))
        assertEquals(listOf("a", "b", "c"), DrawerSort.listedAppKeys(keys, dup, false, excludeKey = "d"))
    }
}
