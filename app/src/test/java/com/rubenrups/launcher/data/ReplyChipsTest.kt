package com.rubenrups.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplyChipsTest {
    private data class Msg(val pkg: String, val time: Long)

    private fun latest(items: List<Msg>, packages: List<String> = ReplyChips.DEFAULT_PACKAGES) =
        ReplyChips.latest(items, packages, "com.rubenrups.launcher", { it.pkg }, { it.time })

    @Test
    fun defaultsAreDiscordTelegramAndThreeReplies() {
        assertEquals(listOf("com.discord", "org.telegram.messenger"), ReplyChips.DEFAULT_PACKAGES)
        assertEquals(listOf("OK", "brb", "on my way"), ReplyChips.DEFAULT_REPLIES)
    }

    @Test
    fun picksTheNewestFromSelectedPackagesOnly() {
        val items = listOf(Msg("com.discord", 10), Msg("org.telegram.messenger", 30), Msg("com.other", 99))
        assertEquals(Msg("org.telegram.messenger", 30), latest(items))
        assertNull(latest(items, listOf("com.nothing")))
    }

    @Test
    fun neverPicksTheLaunchersOwnNotifications() {
        val items = listOf(Msg("com.rubenrups.launcher", 50), Msg("com.discord", 10))
        assertEquals(Msg("com.discord", 10), latest(items, listOf("com.rubenrups.launcher", "com.discord")))
        assertNull(latest(listOf(Msg("com.rubenrups.launcher", 50)), listOf("com.rubenrups.launcher")))
    }

    @Test
    fun parseSplitsTrimsAndDeduplicates() {
        assertEquals(listOf("OK", "on my way", "brb"), ReplyChips.parse(" OK, on my way |brb,, OK\n"))
    }

    @Test
    fun repliesAreLimitedToFourAndFallBackBelowTwo() {
        assertEquals(listOf("a", "b", "c", "d"), ReplyChips.normalizeReplies(listOf("a", "b", "c", "d", "e")))
        assertEquals(ReplyChips.DEFAULT_REPLIES, ReplyChips.normalizeReplies(listOf("only")))
        assertEquals(ReplyChips.DEFAULT_REPLIES, ReplyChips.normalizeReplies(emptyList()))
        assertEquals(ReplyChips.MAX_REPLY_LENGTH, ReplyChips.normalizeReplies(listOf("x".repeat(100), "y"))[0].length)
    }

    @Test
    fun packagesFallBackToDefaultsWhenEmptyOrInvalid() {
        assertEquals(ReplyChips.DEFAULT_PACKAGES, ReplyChips.normalizePackages(emptyList()))
        assertEquals(ReplyChips.DEFAULT_PACKAGES, ReplyChips.normalizePackages(listOf(" ", "bad pkg")))
        assertEquals(listOf("com.whatsapp"), ReplyChips.normalizePackages(listOf(" com.whatsapp ", "com.whatsapp")))
    }
}
