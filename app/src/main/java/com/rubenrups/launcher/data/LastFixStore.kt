package com.rubenrups.launcher.data

import android.content.Context

/**
 * The newest position seen while car mode is open, kept outside [LauncherSettings] so a GPS fix does not make the whole
 * settings flow emit. Held in memory and written to disk at most every [WRITE_EVERY_MS] (and on [flush]), so the
 * receiver can still read it when the launcher process was restarted. Device-only, never part of a backup.
 */
object LastFixStore {
    private const val FILE = "last_fix"
    private const val KEY = "fix"
    private const val WRITE_EVERY_MS = 30_000L

    /** The manual "park here now" button wants a fix this fresh: the user is standing at the car. */
    const val PARK_NOW_MAX_AGE_MS = 5 * 60_000L

    /** On Bluetooth disconnect the launcher may have been closed a few minutes before, so allow longer. */
    const val DISCONNECT_MAX_AGE_MS = 10 * 60_000L

    @Volatile private var cached: GeoFix? = null
    @Volatile private var dirty = false
    private var lastWriteMs = 0L

    fun put(context: Context, fix: GeoFix) {
        cached = fix
        dirty = true
        val now = System.currentTimeMillis()
        if (now - lastWriteMs >= WRITE_EVERY_MS) flush(context)
    }

    /** Writes the newest fix if it has not been saved yet; call when tracking stops. */
    @Synchronized
    fun flush(context: Context) {
        val fix = cached ?: return
        if (!dirty) return
        dirty = false
        lastWriteMs = System.currentTimeMillis()
        prefs(context).edit().putString(KEY, fix.encode()).apply()
    }

    /** The newest fix no older than [maxAgeMs], or null. */
    fun recent(context: Context, maxAgeMs: Long): GeoFix? {
        val fix = cached ?: GeoFix.decode(prefs(context).getString(KEY, null)).also { cached = it }
        return fix?.takeIf { System.currentTimeMillis() - it.timeMs < maxAgeMs }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
