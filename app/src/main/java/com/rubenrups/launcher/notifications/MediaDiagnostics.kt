package com.rubenrups.launcher.notifications

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.service.notification.StatusBarNotification

/**
 * SPIKE RUP-1167, throwaway: dumps what media sessions and their notifications carry, as text for the screen only.
 * Deliberately NOT connected to any log, file or upload: the text lives in a dialog until the user copies or shares it.
 */
object MediaDiagnostics {
    /** Set by the notification listener while it is connected. */
    @Volatile
    var notificationSource: (() -> List<StatusBarNotification>)? = null

    fun truncate(value: String, max: Int = 120): String =
        if (value.length <= max) value else value.take(max) + "…(+${value.length - max})"

    fun describeValue(value: Any?): String = when (value) {
        null -> "null"
        is Array<*> -> value.joinToString(prefix = "[", postfix = "]") { describeValue(it) }
        is Bundle -> value.keySet().sorted().joinToString(prefix = "{", postfix = "}") { "$it=${describeValue(value.get(it))}" }
        else -> truncate(value.toString().replace('\n', ' '))
    }

    /** One "key = value" line per bundle entry, sorted; "(none)" when empty. */
    fun describeBundle(bundle: Bundle?, indent: String = "  "): String {
        if (bundle == null || bundle.isEmpty) return "$indent(none)"
        return bundle.keySet().sorted().joinToString("\n") { "$indent$it = ${describeValue(bundle.get(it))}" }
    }

    private val metadataKeys = listOf(
        MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM,
        MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_AUTHOR, MediaMetadata.METADATA_KEY_COMPOSER,
        MediaMetadata.METADATA_KEY_WRITER, MediaMetadata.METADATA_KEY_GENRE, MediaMetadata.METADATA_KEY_COMPILATION,
        MediaMetadata.METADATA_KEY_DATE, MediaMetadata.METADATA_KEY_YEAR, MediaMetadata.METADATA_KEY_DISPLAY_TITLE,
        MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION,
        MediaMetadata.METADATA_KEY_MEDIA_ID, MediaMetadata.METADATA_KEY_MEDIA_URI, MediaMetadata.METADATA_KEY_ART_URI,
        MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        MediaMetadata.METADATA_KEY_DURATION, MediaMetadata.METADATA_KEY_TRACK_NUMBER, MediaMetadata.METADATA_KEY_NUM_TRACKS,
        MediaMetadata.METADATA_KEY_DISC_NUMBER,
    )

    fun collect(context: Context): String {
        val out = StringBuilder("Media diagnostics (spike RUP-1167)\n")
        val listener = ComponentName(context, LauncherNotificationService::class.java)
        val sessions = runCatching {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener)
        }.getOrElse {
            return out.append("Cannot read sessions: ${it.javaClass.simpleName} (is notification access on?)").toString()
        }
        val notifications = notificationSource?.invoke().orEmpty()
        out.append("Active sessions: ${sessions.size}\n")
        sessions.forEach { out.append('\n').append(describeSession(it, notifications)) }
        if (sessions.isEmpty()) out.append("(play something first)\n")
        return out.toString()
    }

    private fun describeSession(c: MediaController, notifications: List<StatusBarNotification>): String {
        val sb = StringBuilder("=== ${c.packageName} ===\n")
        sb.append("session id/tag: ${c.tag}  token: ${c.sessionToken}\n")
        val md = c.metadata
        sb.append("-- metadata${if (md == null) ": none" else ""}\n")
        if (md != null) {
            val shown = HashSet<String>()
            (metadataKeys + md.keySet().sorted()).forEach { key ->
                if (md.containsKey(key) && shown.add(key)) {
                    val v = runCatching { md.getString(key) ?: md.getText(key)?.toString() ?: md.getLong(key).toString() }.getOrNull()
                    sb.append("  $key = ${truncate(v.orEmpty().replace('\n', ' '))}\n")
                }
            }
            md.description.let { sb.append("  [description] title=${it.title} subtitle=${it.subtitle} desc=${it.description} mediaId=${it.mediaId}\n") }
        }
        sb.append("-- queue title: ${c.queueTitle}\n")
        val queue = c.queue
        sb.append("-- queue size: ${queue?.size ?: "null"}\n")
        queue?.take(3)?.forEachIndexed { i, item ->
            val d = item.description
            sb.append("  #$i id=${item.queueId} title=${truncate(d.title?.toString().orEmpty())} subtitle=${truncate(d.subtitle?.toString().orEmpty())} " +
                "desc=${truncate(d.description?.toString().orEmpty())} mediaId=${truncate(d.mediaId.orEmpty())} uri=${truncate(d.mediaUri?.toString().orEmpty())}\n")
            if (d.extras != null) sb.append("     extras:\n${describeBundle(d.extras, "       ")}\n")
        }
        val ps = c.playbackState
        sb.append("-- playback state: ${ps?.state}  actions=${ps?.actions}  activeQueueItemId=${ps?.activeQueueItemId}\n")
        sb.append("  extras:\n${describeBundle(ps?.extras, "    ")}\n")
        sb.append("  errorMessage=${ps?.errorMessage}\n")
        sb.append("  custom actions: ${ps?.customActions?.joinToString { it.name.toString() + "/" + it.action }}\n")
        sb.append("  session extras:\n${describeBundle(c.extras, "    ")}\n")
        sb.append("-- notifications of ${c.packageName}\n")
        val mine = notifications.filter { it.packageName == c.packageName }
        if (mine.isEmpty()) sb.append("  (none visible)\n")
        mine.forEach { n ->
            sb.append("  key=${n.key} id=${n.id} tag=${n.tag} channel=${n.notification.channelId} category=${n.notification.category}\n")
            sb.append("  ticker=${n.notification.tickerText}\n")
            sb.append(describeBundle(n.notification.extras, "    ")).append('\n')
        }
        return sb.toString()
    }
}
