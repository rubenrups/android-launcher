package com.rubenrups.launcher.data

/** The car-mode reply-chips card: which chat apps it listens to, the canned texts, and which conversation is "latest". */
object ReplyChips {
    val DEFAULT_PACKAGES = listOf("com.discord", "org.telegram.messenger")
    val DEFAULT_REPLIES = listOf("OK", "brb", "on my way")
    const val MIN_REPLIES = 2
    const val MAX_REPLIES = 4
    const val MAX_REPLY_LENGTH = 40

    /** Splits what was typed in settings (commas, bars or new lines) into trimmed, non-empty, de-duplicated entries. */
    fun parse(raw: String): List<String> =
        raw.split(',', '|', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** Canned texts to show: at most [MAX_REPLIES], each capped in length; fewer than [MIN_REPLIES] falls back to the defaults. */
    fun normalizeReplies(list: List<String>): List<String> {
        val cleaned = list.map { it.replace('|', ' ').trim().take(MAX_REPLY_LENGTH) }.filter { it.isNotEmpty() }.distinct().take(MAX_REPLIES)
        return if (cleaned.size < MIN_REPLIES) DEFAULT_REPLIES else cleaned
    }

    /** Chat packages to listen to; none left falls back to the defaults. */
    fun normalizePackages(list: List<String>): List<String> =
        list.map { it.trim() }.filter { it.isNotEmpty() && ' ' !in it && '|' !in it }.distinct().ifEmpty { DEFAULT_PACKAGES }

    /**
     * The conversation to show: the newest of the candidates from a selected package, never the launcher's own.
     * [T] is whatever the caller holds; it only has to say its package and when it was posted.
     */
    fun <T> latest(items: List<T>, packages: Collection<String>, ownPackage: String, packageOf: (T) -> String, postTimeOf: (T) -> Long): T? =
        items.filter { packageOf(it) in packages && packageOf(it) != ownPackage }.maxByOrNull(postTimeOf)
}
