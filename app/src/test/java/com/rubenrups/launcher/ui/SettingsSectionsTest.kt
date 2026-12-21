package com.rubenrups.launcher.ui

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSectionsTest {
    private fun def(id: String) = SettingsTaxonomy.get(id)!!

    @Test
    fun firstSectionOfEachScopeStartsOpenAndTheRestFolded() {
        val state = SectionState()
        SettingsTaxonomy.all.groupBy { it.scope }.forEach { (scope, defs) ->
            assertTrue(scope, state.isOpen(defs.first()))
            defs.drop(1).forEach { assertFalse(it.id, state.isOpen(it)) }
        }
    }

    @Test
    fun toggleFoldsAnOpenSectionAndOpensAFoldedOne() {
        val first = def("HOME/header")
        val second = def("HOME/cards")
        var state = SectionState()
        state = state.toggle(first)
        assertFalse(state.isOpen(first))
        state = state.toggle(first)
        assertTrue(state.isOpen(first))
        state = state.toggle(second)
        assertTrue(state.isOpen(second))
        assertTrue("other sections untouched", state.isOpen(first))
        state = state.toggle(second)
        assertFalse(state.isOpen(second))
    }

    @Test
    fun revealOpensAFoldedSectionAndIsIdempotent() {
        val folded = def("DRAWER/search")
        val once = SectionState().reveal(folded)
        assertTrue(once.isOpen(folded))
        assertEquals(once, once.reveal(folded))
        assertEquals(SectionState(), SectionState().reveal(null))
        // Revealing the default-open section after the user folded it opens it again.
        val first = def("DRAWER/order")
        assertTrue(SectionState().toggle(first).reveal(first).isOpen(first))
    }

    @Test
    fun stateSurvivesTheSavedFormat() {
        val state = SectionState().toggle(def("HOME/header")).toggle(def("HOME/buttons")).toggle(def("DRAWER/folders"))
        val saved = with(SectionState.Saver) {
            val list = (SaverScope { true }).save(state)!!
            restore(list)
        }
        assertEquals(state, saved)
    }

    @Test
    fun stateIsPerSectionSoPagesDoNotShareIt() {
        val state = SectionState().toggle(def("HOME/cards"))
        assertTrue(state.isOpen(def("HOME/cards")))
        assertFalse(state.isOpen(def("APPEARANCE/favourites")))
    }

    @Test
    fun singleSectionPagesHaveNoFoldout() {
        assertFalse(SettingsTaxonomy.collapsible(def("GLUCOSE/glucose")))
        assertFalse(SettingsTaxonomy.collapsible(def("PROFILES/list")))
        assertTrue(SettingsTaxonomy.collapsible(def("HOME/header")))
    }

    @Test
    fun sectionIdsAreUniqueAndGroupsAreNotListedTwiceOnAPage() {
        assertEquals(SettingsTaxonomy.all.size, SettingsTaxonomy.all.map { it.id }.toSet().size)
        SettingsTaxonomy.all.groupBy { it.scope }.forEach { (scope, defs) ->
            val groups = defs.flatMap { it.groups }
            assertEquals(scope, groups.size, groups.toSet().size)
        }
    }

    @Test
    fun everyPageHasSections() {
        Page.entries.forEach { page ->
            assertTrue(page.name, SettingsTaxonomy.all.any { it.page == page.name })
        }
    }

    // ---- search auto-expand hook ----

    @Test
    fun everySearchHitNamesAGroupThatLivesInASectionOfItsPage() {
        SearchIndex.forEach { hit ->
            assertTrue("${hit.title} has no group", hit.group.isNotBlank())
            assertNotNull("${hit.title} -> ${hit.group} not in ${hit.page}", SettingsTaxonomy.sectionFor(hit.page.name, hit.group))
        }
    }

    @Test
    fun aHitInAFoldedSectionUnfoldsThatSectionOnly() {
        val hit = SearchIndex.first { it.title == "Update check interval" }
        val target = SettingsTaxonomy.sectionFor(hit.page.name, hit.group)!!
        assertEquals("BACKUP/updates", target.id)
        val state = SectionState().reveal(target)
        assertTrue(state.isOpen(target))
        assertFalse(state.isOpen(def("BACKUP/help")))
        assertTrue("first section still open", state.isOpen(def("BACKUP/backup")))
    }

    @Test
    fun shortcutTargetsStillResolve() {
        // The group titles car-mode cards and the home menu deep-link to (DashboardScreen.settingsTargetFor, HomeScreen).
        mapOf(
            "HOME" to listOf("Header", "Agenda", "Home cards"),
            "GLUCOSE" to listOf("LibreLinkUp"),
            "DASHBOARD" to listOf(
                "Media card", "Volume card", "Parked car card", "Speedometer card", "Decider die card", "Road warning card",
                "Navigation places", "Quick launch apps", "Call buttons", "Notifications card", "Cards, in order",
            ),
        ).forEach { (page, groups) -> groups.forEach { assertNotNull("$page/$it", SettingsTaxonomy.sectionFor(page, it)) } }
    }

    @Test
    fun unknownOrBlankTargetsOpenNothing() {
        assertNull(SettingsTaxonomy.sectionFor("HOME", ""))
        assertNull(SettingsTaxonomy.sectionFor("HOME", "No such group"))
    }

    @Test
    fun sectionTitleAlsoWorksAsATarget() {
        assertEquals("DRAWER/folders", SettingsTaxonomy.sectionFor("DRAWER", "Folders")?.id)
    }
}
