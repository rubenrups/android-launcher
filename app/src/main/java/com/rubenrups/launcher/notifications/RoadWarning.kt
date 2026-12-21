package com.rubenrups.launcher.notifications

/**
 * Road warnings from Google Maps (incidents, objects on the road, police, roadworks) for the car-mode warning card.
 *
 * Maps has no stable category or channel for these that a notification listener can rely on, and its wording depends on
 * the app version and the phone's language. So detection is a best-effort heuristic: a non-ongoing notification from
 * [MAPS_PACKAGE] whose title or text contains one of the keywords (case-insensitive substring). The keyword list is
 * editable in the card's settings; [DEFAULT_KEYWORDS] cover English and Dutch.
 */
object RoadWarning {
    const val MAPS_PACKAGE = "com.google.android.apps.maps"

    val DEFAULT_KEYWORDS: List<String> = listOf(
        "accident", "incident", "crash", "collision", "hazard", "object on", "debris", "police", "roadwork", "road work",
        "road closed", "road closure", "stationary vehicle", "broken down", "slow traffic", "traffic jam",
        "ongeval", "gevaar", "object op de weg", "politie", "wegwerkzaamheden", "stilstaand voertuig", "pech", "file ",
    )

    /** Words that make a warning red instead of amber: something on or blocking the road. */
    val SEVERE_WORDS: List<String> = listOf("accident", "crash", "collision", "object on", "debris", "ongeval", "object op de weg", "stationary vehicle", "stilstaand voertuig")

    /** The editable list as stored: one string, comma or line separated. */
    fun parseKeywords(raw: String): List<String> =
        raw.split(',', '\n').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()

    /** The list to match with: what was typed, or the defaults when nothing usable was typed. */
    fun effectiveKeywords(raw: String): List<String> = parseKeywords(raw).ifEmpty { DEFAULT_KEYWORDS }

    fun matches(title: String, text: String, keywords: List<String>): Boolean {
        val haystack = "$title $text".lowercase()
        return keywords.any { it.isNotEmpty() && haystack.contains(it) }
    }

    /** The most recent active warning, or null. [items] is the live notification list, so a cleared one is gone by itself. */
    fun latest(items: List<NotificationItem>, rawKeywords: String): NotificationItem? {
        val keywords = effectiveKeywords(rawKeywords)
        return items
            .filter { it.packageName == MAPS_PACKAGE && matches(it.title, it.text, keywords) }
            .maxByOrNull { it.postTime }
    }

    /** The single line shown: title and text joined, or whichever exists. */
    fun line(item: NotificationItem): String = listOf(item.title, item.text).filter { it.isNotBlank() }.joinToString(" · ")

    fun isSevere(item: NotificationItem): Boolean = matches(item.title, item.text, SEVERE_WORDS)

    /** Order helper: puts [card] directly before (above) or after (below) [anchor]; unchanged when [anchor] is missing. */
    fun place(order: List<String>, card: String, anchor: String, below: Boolean): List<String> {
        if (anchor !in order) return order
        val rest = order.filter { it != card }
        val at = rest.indexOf(anchor) + if (below) 1 else 0
        return rest.take(at) + card + rest.drop(at)
    }
}
