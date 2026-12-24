package com.rubenrups.launcher.data

/** One media output the phone can play to (speaker, headset, Bluetooth, car...). [id] is stable across a session. */
data class AudioRoute(val id: String, val label: String, val kind: Kind) {
    enum class Kind { PHONE, WIRED, BLUETOOTH, CAR, OTHER }
}

/**
 * Which route the flip button switches to. Two routes: the other one. More: the last two used are swapped between
 * (the previously used one that is still around), falling back to cycling through the list when there is no usable
 * history yet. The card is dimmed when [canFlip] is false.
 */
object AudioRoutes {
    private const val HISTORY_MAX = 4

    fun canFlip(routes: List<AudioRoute>): Boolean = routes.size >= 2

    /** [history] is most recent first. Returns null when there is nothing to flip to. */
    fun next(routes: List<AudioRoute>, activeId: String?, history: List<String>): AudioRoute? {
        if (!canFlip(routes)) return null
        val others = routes.filter { it.id != activeId }
        if (others.isEmpty()) return null
        if (routes.size == 2) return others.first()
        history.firstNotNullOfOrNull { id -> others.firstOrNull { it.id == id } }?.let { return it }
        val at = routes.indexOfFirst { it.id == activeId }
        return routes[(at + 1).mod(routes.size)]
    }

    /** [history] after [id] became the active route: most recent first, no repeats, capped. */
    fun remember(history: List<String>, id: String): List<String> =
        (listOf(id) + history.filter { it != id }).take(HISTORY_MAX)

    fun parse(stored: String, separator: String): List<String> =
        stored.split(separator).filter { it.isNotBlank() }.distinct().take(HISTORY_MAX)
}
