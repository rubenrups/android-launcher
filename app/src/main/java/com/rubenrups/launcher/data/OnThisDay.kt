package com.rubenrups.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** One history bite of the car-mode "On this day" ticker. */
data class OnThisDayItem(val year: Int, val text: String) {
    /** The ticker line, e.g. "On this day in 1969: Apollo 11 lands". */
    val line: String get() = "On this day in $year: $text"
}

/** Pure logic of the ticker card: day keys, parsing the Wikimedia feed, the rotation interval and the cache format. */
object OnThisDay {
    const val DEFAULT_SECONDS = 45
    val SECONDS_RANGE = 30..60

    /** Longest bite kept; longer ones do not read well from a metre away. */
    const val MAX_TEXT = 200
    const val MAX_ITEMS = 40

    fun clampSeconds(value: Int): Int = value.coerceIn(SECONDS_RANGE)

    /** "2026-12-15" for the given calendar day (month is 1-based). */
    fun dayKey(year: Int, month: Int, day: Int): String = "%04d-%02d-%02d".format(year, month, day)

    fun today(now: Calendar = Calendar.getInstance()): String =
        dayKey(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))

    /** Fetched once per day: only when nothing is cached for [today]. */
    fun needsFetch(cachedDay: String?, today: String): Boolean = cachedDay != today

    /** Feed URL for a month and day (1-based), no key needed. */
    fun feedUrl(month: Int, day: Int): String =
        "https://api.wikimedia.org/feed/v1/wikipedia/en/onthisday/events/%02d/%02d".format(month, day)

    /** Reads the feed's `events` array; entries without a year or text are dropped, long ones too. */
    fun parseFeed(json: String): List<OnThisDayItem> {
        val events = JSONObject(json).optJSONArray("events") ?: return emptyList()
        val items = ArrayList<OnThisDayItem>()
        for (i in 0 until events.length()) {
            val e = events.optJSONObject(i) ?: continue
            val text = e.optString("text").trim()
            if (!e.has("year") || text.isEmpty() || text.length > MAX_TEXT) continue
            items += OnThisDayItem(e.optInt("year"), text)
            if (items.size >= MAX_ITEMS) break
        }
        return items
    }

    /** The item after [index], wrapping round; 0 for an empty list. */
    fun next(index: Int, size: Int): Int = if (size <= 0) 0 else (index + 1).mod(size)

    /** Where the ticker starts on a day, so the first item differs from day to day. */
    fun startIndex(day: String, size: Int): Int = if (size <= 0) 0 else day.hashCode().mod(size)

    fun encode(day: String, items: List<OnThisDayItem>): String = JSONObject()
        .put("day", day)
        .put("items", JSONArray(items.map { JSONObject().put("year", it.year).put("text", it.text) }))
        .toString()

    /** The cached day and items, or null when nothing (valid) is stored. */
    fun decode(stored: String?): Pair<String, List<OnThisDayItem>>? {
        if (stored.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(stored)
            val arr = o.getJSONArray("items")
            val items = (0 until arr.length()).map { arr.getJSONObject(it).let { j -> OnThisDayItem(j.getInt("year"), j.getString("text")) } }
            o.getString("day") to items
        }.getOrNull()
    }
}

/** The last fetched day, kept on the device (never part of a backup) so offline shows the last cached day. */
object OnThisDayStore {
    private const val FILE = "on_this_day"
    private const val KEY = "cache"

    fun load(context: Context): Pair<String, List<OnThisDayItem>>? = OnThisDay.decode(prefs(context).getString(KEY, null))

    fun save(context: Context, day: String, items: List<OnThisDayItem>) {
        prefs(context).edit().putString(KEY, OnThisDay.encode(day, items)).apply()
    }

    /**
     * Today's items: the cache when it is from today, otherwise a fresh fetch (blocking, call off the main thread).
     * A failed or empty fetch falls back to whatever is cached, however old.
     */
    fun items(context: Context, now: Calendar = Calendar.getInstance()): List<OnThisDayItem> {
        val cached = load(context)
        val today = OnThisDay.today(now)
        if (cached != null && !OnThisDay.needsFetch(cached.first, today)) return cached.second
        val fresh = runCatching { OnThisDayClient.fetch(now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)) }.getOrNull()
        if (!fresh.isNullOrEmpty()) {
            save(context, today, fresh)
            return fresh
        }
        return cached?.second.orEmpty()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

/** Wikimedia "on this day" REST feed (free, no key). Blocking: call from a background dispatcher. */
object OnThisDayClient {
    fun fetch(month: Int, day: Int): List<OnThisDayItem> {
        val connection = URL(OnThisDay.feedUrl(month, day)).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "RupsLauncher/1.0 (https://github.com/rubenrups/android-launcher)")
        try {
            return OnThisDay.parseFeed(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private const val TIMEOUT_MS = 8_000
}
