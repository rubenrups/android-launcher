package com.rubenrups.launcher.notifications

/** Package whose navigation notification feeds the ETA strip. */
const val MAPS_PACKAGE = "com.google.android.apps.maps"

/** Arrival time ("17:42") and, when it can be known, how many minutes later than first promised ([delayMin] > 0). */
data class NavEta(val arrival: String, val arrivalMinutes: Int, val delayMin: Int = 0) {
    /** "Arrival 17:42 - +6 min", or just "Arrival 17:42" when on time. */
    fun line(): String = if (delayMin > 0) "Arrival $arrival - +$delayMin min" else "Arrival $arrival"
}

/**
 * Best-effort ETA parsing of the Google Maps navigation notification. Maps has no API for this and the text depends
 * on app version and locale, so only what is clearly recognisable is used; anything else gives null and the strip
 * stays hidden rather than showing wrong data.
 *
 * Fields read: title, text and sub-text, joined. Patterns:
 *  - Arrival: the first clock time, 24h "17:42" or 12h "5:42 PM" / "5:42 p.m." (converted to 24h). A time followed
 *    by a duration unit (e.g. "1:30 h") is not a clock time and is skipped.
 *  - Explicit delay: "+6 min" / "+ 6 min" (also "min." and "minuten"), the form Maps uses for traffic delays. Hours
 *    ("+1 h 5 min") are added up.
 *  - Otherwise the delay is derived by [EtaTracker]: how much later the arrival is than the first one seen on this
 *    route. Negative (earlier) shows no delay.
 */
object NavEtaParser {
    private val clock12 = Regex("""(?<![\d:])(1[0-2]|0?[1-9]):([0-5]\d)\s*([AaPp])\.?\s*[Mm]\.?""")
    private val clock24 = Regex("""(?<![\d:.])([01]?\d|2[0-3]):([0-5]\d)(?![\d:])(?!\s*(?:h\b|hr|uur|min))""")
    private val delay = Regex("""\+\s*(?:(\d{1,2})\s*(?:h|hr|hrs|u|uur)\.?\s*)?(\d{1,3})\s*min""", RegexOption.IGNORE_CASE)
    private val delayHoursOnly = Regex("""\+\s*(\d{1,2})\s*(?:h|hr|hrs|u|uur)\b""", RegexOption.IGNORE_CASE)

    /** The arrival (and explicit delay, if any) in [fields], or null when no arrival time is recognisable. */
    fun parse(vararg fields: String): NavEta? {
        val text = fields.filter { it.isNotBlank() }.joinToString(" | ")
        val (h, m) = arrival(text) ?: return null
        val explicit = delay.find(text)?.let { (it.groupValues[1].toIntOrNull() ?: 0) * 60 + (it.groupValues[2].toIntOrNull() ?: 0) }
            ?: delayHoursOnly.find(text)?.let { it.groupValues[1].toInt() * 60 }
            ?: 0
        return NavEta("%02d:%02d".format(h, m), h * 60 + m, explicit)
    }

    private fun arrival(text: String): Pair<Int, Int>? {
        clock12.find(text)?.let { r ->
            val pm = r.groupValues[3].equals("p", ignoreCase = true)
            return ((r.groupValues[1].toInt() % 12) + if (pm) 12 else 0) to r.groupValues[2].toInt()
        }
        return clock24.find(text)?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
    }
}

/**
 * Remembers the first arrival of a route so a later arrival can be shown as a delay when the notification does not
 * state one. Reset with [reset] when navigation ends. Arrival times are minutes of the day; a jump of more than
 * 12 h backwards/forwards is taken as crossing midnight.
 */
class EtaTracker {
    private var baseline: Int? = null

    fun reset() { baseline = null }

    fun track(eta: NavEta?): NavEta? {
        if (eta == null) return null
        val first = baseline ?: eta.arrivalMinutes.also { baseline = it }
        if (eta.delayMin > 0) return eta
        var diff = eta.arrivalMinutes - first
        if (diff < -12 * 60) diff += 24 * 60 else if (diff > 12 * 60) diff -= 24 * 60
        return eta.copy(delayMin = diff.coerceAtLeast(0))
    }
}
