package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardDisplayTest {
    private val keys = DashboardModules.all.map { it.first }

    @Test
    fun everyCardShowsItsTitleByDefault() {
        val s = LauncherSettings()
        keys.forEach { assertTrue(it, CardDisplay.titleShown(it, s.dashboardTitleHidden)) }
    }

    @Test
    fun hideWhenEmptyDefaultsMatchTodaysBehaviour() {
        // Notifications already collapse when empty and connected; the others keep their empty-state placeholder.
        assertTrue(CardDisplay.hideWhenEmpty(DashboardModules.NOTIFICATIONS, emptySet()))
        listOf(DashboardModules.MEDIA, DashboardModules.AGENDA, DashboardModules.APPS, DashboardModules.CALLS, DashboardModules.NAVIGATION)
            .forEach { assertFalse(it, CardDisplay.hideWhenEmpty(it, emptySet())) }
    }

    @Test
    fun titleToggleIsPerCard() {
        val s = LauncherSettings().copy(dashboardTitleHidden = setOf(DashboardModules.CLOCK))
        assertFalse(CardDisplay.titleShown(DashboardModules.CLOCK, s.dashboardTitleHidden))
        assertTrue(CardDisplay.titleShown(DashboardModules.VOLUME, s.dashboardTitleHidden))
    }

    @Test
    fun hideWhenEmptyIsStoredAsADifferenceFromTheDefault() {
        val key = DashboardModules.MEDIA
        val on = CardDisplay.withHideWhenEmpty(key, true, emptySet())
        assertEquals(setOf(key), on)
        assertTrue(CardDisplay.hideWhenEmpty(key, on))
        // Back to the default leaves nothing stored.
        assertEquals(emptySet<String>(), CardDisplay.withHideWhenEmpty(key, false, on))
        // A card that defaults to hiding stores the "off" choice instead.
        val off = CardDisplay.withHideWhenEmpty(DashboardModules.NOTIFICATIONS, false, emptySet())
        assertFalse(CardDisplay.hideWhenEmpty(DashboardModules.NOTIFICATIONS, off))
    }

    @Test
    fun emptyCardCollapsesOnlyWhenOptionIsOn() {
        // Media (default off): shows its placeholder until the option is turned on.
        assertFalse(CardDisplay.collapses(DashboardModules.MEDIA, isEmpty = true, flipped = emptySet()))
        assertTrue(CardDisplay.collapses(DashboardModules.MEDIA, isEmpty = true, flipped = setOf(DashboardModules.MEDIA)))
        // Never collapses while it has something to show.
        assertFalse(CardDisplay.collapses(DashboardModules.MEDIA, isEmpty = false, flipped = setOf(DashboardModules.MEDIA)))
        // Notifications (default on): collapses, until the user turns it off.
        assertTrue(CardDisplay.collapses(DashboardModules.NOTIFICATIONS, isEmpty = true, flipped = emptySet()))
        assertFalse(CardDisplay.collapses(DashboardModules.NOTIFICATIONS, isEmpty = true, flipped = setOf(DashboardModules.NOTIFICATIONS)))
        // A card without an empty state is never collapsed by the option.
        assertFalse(CardDisplay.collapses(DashboardModules.CLOCK, isEmpty = true, flipped = setOf(DashboardModules.CLOCK)))
    }

    @Test
    fun optionsLiveInTheProfileLayoutAndRoundTrip() {
        val s = LauncherSettings().copy(
            dashboardTitleHidden = setOf(DashboardModules.GLUCOSE),
            dashboardEmptyFlipped = setOf(DashboardModules.APPS),
        )
        val layout = s.carLayout()
        assertEquals(setOf(DashboardModules.GLUCOSE), layout.titleHidden)
        assertEquals(setOf(DashboardModules.APPS), layout.emptyFlipped)
        // Applying another profile's layout replaces the options, so each profile keeps its own.
        val other = s.withCarLayout(layout.copy(titleHidden = emptySet(), emptyFlipped = emptySet()))
        assertTrue(other.dashboardTitleHidden.isEmpty())
        assertTrue(other.dashboardEmptyFlipped.isEmpty())
        assertEquals(s, other.withCarLayout(layout))
    }

    @Test
    fun layoutsSavedBeforeTheOptionsExistKeepDefaults() {
        val old = CarLayout(keys, emptySet(), emptySet(), emptyList())
        assertTrue(old.titleHidden.isEmpty())
        assertTrue(old.emptyFlipped.isEmpty())
    }
}
