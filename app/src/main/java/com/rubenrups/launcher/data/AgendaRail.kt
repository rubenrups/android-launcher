package com.rubenrups.launcher.data

/** One calendar event as the agenda rail sees it; [calendarId] is what the per-calendar filter matches on. */
data class RailEvent(val title: String, val begin: Long, val end: Long, val eventId: Long, val calendarId: Long)

/** A visible calendar, for the filter list in settings. */
data class CalendarInfo(val id: Long, val name: String)

/** The rail's content: up to [count] chips; [free] means nothing is left today. */
data class RailState(val chips: List<RailEvent>, val free: Boolean)

/** The car-mode agenda rail: a strip of the next few events today, as chips. Pure logic; the query is in [CalendarReader]. */
object AgendaRail {
    val COUNT_RANGE = 3..4
    const val DEFAULT_COUNT = 4
    private const val TITLE_WORDS = 2
    private const val TITLE_MAX = 16

    fun clampCount(value: Int): Int = value.coerceIn(COUNT_RANGE)

    /** The first two words of the title, cut with an ellipsis when still long, so a chip stays glanceable. */
    fun shortTitle(title: String): String {
        val words = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return "(No title)"
        val joined = words.take(TITLE_WORDS).joinToString(" ")
        return if (joined.length > TITLE_MAX) joined.take(TITLE_MAX - 1).trimEnd() + "…" else joined
    }

    /** Running right now. */
    fun isCurrent(event: RailEvent, now: Long): Boolean = event.begin <= now && event.end > now

    /**
     * The chips for [now]: events that have not finished, soonest first, from the calendars in [calendars] (empty = all).
     * Nothing left means the rest of the day is free.
     */
    fun state(events: List<RailEvent>, now: Long, count: Int, calendars: Set<Long>): RailState {
        val chips = events
            .filter { it.end > now && (calendars.isEmpty() || it.calendarId in calendars) }
            .sortedWith(compareBy({ it.begin }, { it.end }))
            .take(clampCount(count))
        return RailState(chips, free = chips.isEmpty())
    }

    /** The saved calendar filter as one string (ids joined by [separator]). */
    fun encodeCalendars(ids: Set<Long>, separator: String): String = ids.sorted().joinToString(separator)

    fun decodeCalendars(raw: String?, separator: String): Set<Long> =
        raw.orEmpty().split(separator).mapNotNull { it.trim().toLongOrNull() }.toSet()

    /** Toggles one calendar in the filter. Unticking the last one clears the filter, which means all calendars again. */
    fun toggle(selected: Set<Long>, all: List<CalendarInfo>, id: Long, on: Boolean): Set<Long> {
        // An empty filter shows every calendar, so the first untick starts from "all ticked".
        val base = if (selected.isEmpty()) all.map { it.id }.toSet() else selected
        val next = if (on) base + id else base - id
        return if (next.isEmpty() || next.containsAll(all.map { it.id })) emptySet() else next
    }
}
