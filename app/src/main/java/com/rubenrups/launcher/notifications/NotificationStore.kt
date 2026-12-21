package com.rubenrups.launcher.notifications

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Bitmap
import android.media.session.MediaController
import android.media.session.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val contentIntent: PendingIntent?,
    val postTime: Long,
    /** Tapping it should also clear it (the app asked for that). */
    val autoCancel: Boolean,
    /** The notification's direct-reply action, when the app offers one. */
    val reply: ReplyAction? = null,
)

/** A notification's direct-reply action: the intent to fire and the text input it expects the answer in. */
class ReplyAction(val intent: PendingIntent, val input: RemoteInput) {
    /** Sends [text] as the answer. False when the app has since withdrawn the action. */
    fun send(context: Context, text: String): Boolean {
        val fill = Intent()
        RemoteInput.addResultsToIntent(arrayOf(input), fill, Bundle().apply { putCharSequence(input.resultKey, text) })
        return try {
            intent.send(context, 0, fill)
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        }
    }
}

/** The ongoing turn-by-turn notification of a navigation app (Google Maps, Waze). */
data class NavigationState(
    val packageName: String,
    /** Usually the distance to the next turn, or the street. */
    val title: String,
    /** The instruction, e.g. "Turn left onto Main St". */
    val text: String,
    /** Trip summary such as "12 min · 5.3 km · 15:42". */
    val summary: String,
    val contentIntent: PendingIntent?,
    /** The turn arrow / lane picture from the notification, when it could be read. */
    val maneuver: Bitmap? = null,
)

/** Players expose a generic placeholder (e.g. "Play Queue") when the queue has no real name; that is noise, not a playlist. */
fun isGenericQueueLabel(label: String): Boolean = label.trim().lowercase() in setOf("play queue", "queue")

/**
 * The playing-context name: a non-blank "*.extra.CONTEXT_TITLE" metadata string (verbatim) wins, else the queue title
 * unless it is a generic placeholder, else empty. Never combines the two.
 */
fun resolvePlaylist(contextTitle: String?, queueTitle: String?): String =
    contextTitle?.takeIf { it.isNotBlank() }
        ?: queueTitle?.trim().orEmpty().takeUnless(::isGenericQueueLabel).orEmpty()

/** The optional album/playlist line of a media card: "Playlist · Album", either alone, or null when there is neither. */
fun mediaContextLine(album: String, playlist: String): String? {
    val a = album.trim()
    val p = playlist.trim().takeUnless(::isGenericQueueLabel).orEmpty()
    return when {
        a.isEmpty() && p.isEmpty() -> null
        p.isEmpty() || p.equals(a, ignoreCase = true) -> a
        a.isEmpty() -> p
        else -> "$p · $a"
    }
}

data class MediaState(
    val title: String,
    val artist: String,
    /** Album from the session metadata; empty when the player gives none. */
    val album: String = "",
    /** Queue title, which players that expose a playlist put here; empty otherwise. */
    val playlist: String = "",
    val isPlaying: Boolean,
    val controller: MediaController,
    /** Extra buttons the player offers, e.g. Spotify's add-to-liked-songs plus/heart. */
    val customActions: List<PlaybackState.CustomAction> = emptyList(),
    /** Album art or thumbnail, when the player supplies a bitmap. */
    val art: Bitmap? = null,
)

/**
 * Process-wide bridge between the system-bound [LauncherNotificationService] and the UI.
 * The service is created by the framework, so it cannot be injected; a singleton is the pragmatic seam.
 */
object NotificationStore {
    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _media = MutableStateFlow<MediaState?>(null)
    val media: StateFlow<MediaState?> = _media.asStateFlow()

    private val _navigation = MutableStateFlow<NavigationState?>(null)
    val navigation: StateFlow<NavigationState?> = _navigation.asStateFlow()

    /** Arrival and delay from the Google Maps navigation notification; null when navigation is off or unreadable. */
    private val _eta = MutableStateFlow<NavEta?>(null)
    val eta: StateFlow<NavEta?> = _eta.asStateFlow()

    /** False until the user grants notification access and the system binds our service. */
    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    /** Set by the service while it is connected; lets the UI clear a notification by key. */
    @Volatile
    internal var dismisser: ((String) -> Unit)? = null

    fun dismiss(key: String) {
        dismisser?.invoke(key)
    }

    internal fun setNotifications(items: List<NotificationItem>) { _notifications.value = items }
    internal fun setNavigation(state: NavigationState?) { _navigation.value = state }
    internal fun setEta(eta: NavEta?) { _eta.value = eta }
    internal fun setMedia(state: MediaState?) { _media.value = state }
    internal fun setConnected(connected: Boolean) { _listenerConnected.value = connected }
}
