package com.rubenrups.launcher.data

/** PlaybackState.ACTION_* bits, copied so the rules below stay plain JVM code (the values are part of the Android API). */
private const val ACTION_SKIP_TO_NEXT = 32L
private const val ACTION_REWIND = 8L
private const val ACTION_FAST_FORWARD = 64L
private const val ACTION_SEEK_TO = 256L

/** The car-mode skip card: -15 s, +30 s and next track, each only enabled when the active player reports it can do it. */
object SkipControls {
    const val BACK_MS = 15_000L
    const val FORWARD_MS = 30_000L

    /** Back and forward work through an exact seek, or else through the player's own rewind / fast-forward. */
    fun canSeekBack(actions: Long): Boolean = actions and (ACTION_SEEK_TO or ACTION_REWIND) != 0L
    fun canSeekForward(actions: Long): Boolean = actions and (ACTION_SEEK_TO or ACTION_FAST_FORWARD) != 0L
    fun canNext(actions: Long): Boolean = actions and ACTION_SKIP_TO_NEXT != 0L
    fun canSeekTo(actions: Long): Boolean = actions and ACTION_SEEK_TO != 0L

    /**
     * Where the player is right now: the last reported position, moved on by the time since that report while it plays.
     * [positionMs] below zero means the player does not know.
     */
    fun currentPosition(positionMs: Long, updatedAtMs: Long, speed: Float, playing: Boolean, nowMs: Long): Long {
        if (positionMs < 0) return 0L
        if (!playing || updatedAtMs <= 0L) return positionMs
        return positionMs + ((nowMs - updatedAtMs).coerceAtLeast(0L) * speed).toLong()
    }

    /** The position to seek to after moving by [deltaMs]; never before the start, and not past [durationMs] when it is known. */
    fun target(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val moved = (currentMs + deltaMs).coerceAtLeast(0L)
        return if (durationMs > 0) moved.coerceAtMost(durationMs) else moved
    }
}
