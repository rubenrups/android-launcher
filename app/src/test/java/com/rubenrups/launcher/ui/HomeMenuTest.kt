package com.rubenrups.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMenuTest {
    private val buttons = listOf("drawer" to "App drawer", "car" to "Car mode")
    private val cards = listOf("clock" to "Clock", "weather" to "Weather")

    @Test
    fun widgetFirstThenButtonsThenCards() {
        val labels = HomeMenu.addEntries(buttons, emptySet(), cards, emptyList()).map { it.label }
        assertEquals(
            listOf("Add widget", "Add App drawer button", "Add Car mode button", "Add Clock card", "Add Weather card"),
            labels,
        )
    }

    @Test
    fun placedItemsAreNotListed() {
        val entries = HomeMenu.addEntries(buttons, setOf("drawer"), cards, listOf("clock"))
        assertEquals(
            listOf(AddToHomeEntry.Widget, AddToHomeEntry.Button("car", "Add Car mode button"), AddToHomeEntry.Card("weather", "Add Weather card")),
            entries,
        )
        assertFalse(HomeMenu.isFull(entries))
    }

    @Test
    fun everythingPlacedLeavesOnlyWidgetAndIsFull() {
        val entries = HomeMenu.addEntries(buttons, setOf("drawer", "car"), cards, listOf("clock", "weather"))
        assertEquals(listOf<AddToHomeEntry>(AddToHomeEntry.Widget), entries)
        assertTrue(HomeMenu.isFull(entries))
    }
}
