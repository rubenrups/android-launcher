package com.rubenrups.launcher.ui

/** One row of the folded "Add to home…" submenu of the home long-press menu. Pure data, so it is unit-testable. */
sealed class AddToHomeEntry {
    abstract val label: String

    data object Widget : AddToHomeEntry() { override val label = "Add widget" }
    data class Button(val key: String, override val label: String) : AddToHomeEntry()
    data class Card(val key: String, override val label: String) : AddToHomeEntry()
}

object HomeMenu {
    /**
     * Rows of the "Add to home…" submenu: the widget picker first, then each virtual button not yet in the
     * favourites, then each home card not yet placed (same order as the old flat menu).
     * [buttons] and [cards] are (key, label) pairs of everything addable. Widgets are repeatable, so the
     * widget row is always offered; see [isFull] for the quiet "Home is full" row.
     */
    fun addEntries(
        buttons: List<Pair<String, String>>,
        favouriteKeys: Set<String>,
        cards: List<Pair<String, String>>,
        homeCards: List<String>,
    ): List<AddToHomeEntry> =
        buildList {
            add(AddToHomeEntry.Widget)
            buttons.filter { it.first !in favouriteKeys }.forEach { add(AddToHomeEntry.Button(it.first, "Add ${it.second} button")) }
            cards.filter { it.first !in homeCards }.forEach { add(AddToHomeEntry.Card(it.first, "Add ${it.second} card")) }
        }

    /** True when every virtual button and card is already on home: the submenu then adds a quiet, disabled "Home is full" row. */
    fun isFull(entries: List<AddToHomeEntry>) = entries.none { it !is AddToHomeEntry.Widget }
}
