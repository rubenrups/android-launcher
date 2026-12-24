package com.rubenrups.launcher.data

/** One tile of the car-mode radio card: a label and the public stream it plays. */
data class RadioPreset(val label: String, val url: String) {
    /** A tile can be played only with a usable stream address. */
    val playable: Boolean get() = RadioPresets.isStreamUrl(url)
}

/** The radio card's presets: always [COUNT] slots, with a few Dutch public stations as editable placeholders. */
object RadioPresets {
    const val COUNT = 4
    const val MAX_LABEL = 16

    val defaults: List<RadioPreset> = listOf(
        RadioPreset("NPO Radio 2", "https://icecast.omroep.nl/radio2-bb-mp3"),
        RadioPreset("NPO 3FM", "https://icecast.omroep.nl/3fm-bb-mp3"),
        RadioPreset("Radio 538", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO538.mp3"),
        RadioPreset("Sky Radio", "https://playerservices.streamtheworld.com/api/livestream-redirect/SKYRADIO.mp3"),
    )

    /** Only web addresses: the player is never pointed at a file, content or app link. */
    fun isStreamUrl(url: String): Boolean {
        val u = url.trim()
        val rest = when {
            u.startsWith("https://", ignoreCase = true) -> u.substring(8)
            u.startsWith("http://", ignoreCase = true) -> u.substring(7)
            else -> return false
        }
        return rest.isNotEmpty() && rest.none { it.isWhitespace() } && !rest.startsWith("/")
    }

    /** Exactly [COUNT] presets: missing slots fall back to the default, labels are capped. Text is not trimmed, so typing a space works. */
    fun normalize(presets: List<RadioPreset>): List<RadioPreset> = List(COUNT) { i ->
        val p = presets.getOrNull(i) ?: defaults[i]
        RadioPreset(p.label.take(MAX_LABEL), p.url)
    }

    /** What the tile shows: the label, or a plain slot name when it was left empty. */
    fun displayLabel(preset: RadioPreset, index: Int): String = preset.label.trim().ifBlank { "Preset ${index + 1}" }

    /** The "now playing" line: what the stream reports (artist and title), else the station label. */
    fun nowPlaying(title: CharSequence?, artist: CharSequence?, stationLabel: String): String {
        val t = title?.toString()?.trim().orEmpty()
        val a = artist?.toString()?.trim().orEmpty()
        return when {
            t.isEmpty() -> stationLabel
            a.isEmpty() || t.contains(a, ignoreCase = true) -> t
            else -> "$a – $t"
        }
    }

    /** What a tap on [index] does when [activeIndex] is playing: tapping the active tile stops, any other tile switches. */
    fun tapTarget(activeIndex: Int?, index: Int): Int? = if (activeIndex == index) null else index
}
