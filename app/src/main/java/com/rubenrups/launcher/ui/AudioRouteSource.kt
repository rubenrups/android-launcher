package com.rubenrups.launcher.ui

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import com.rubenrups.launcher.data.AudioRoute

/** What the phone can play media to right now, and which of those it is playing to. No permissions needed. */
data class AudioRouteState(val routes: List<AudioRoute>, val activeId: String?)

/**
 * Reads and switches the media output. Android 11+ uses the system [MediaRouter2] (live list, selected route, and a
 * programmatic switch); older versions list the [AudioManager] outputs and can only open the system chooser.
 * Whether a switch took effect is checked by [isActive]; the card falls back to [openChooser] when it did not,
 * because many devices refuse a route change for another app's playback.
 */
class AudioRouteSource(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val router: MediaRouter2? = if (Build.VERSION.SDK_INT >= 30) runCatching { MediaRouter2.getInstance(context) }.getOrNull() else null
    private val byId = HashMap<String, MediaRoute2Info>()

    fun read(): AudioRouteState {
        val r = router
        if (r != null) {
            val state = runCatching { readRouter(r) }.getOrNull()
            if (state != null && state.routes.isNotEmpty()) return state
        }
        return readDevices()
    }

    private fun readRouter(router: MediaRouter2): AudioRouteState {
        val selected = router.systemController.selectedRoutes.map { it.id }.toSet()
        val all = router.routes.toList()
        byId.clear()
        all.forEach { byId[it.id] = it }
        val routes = all.map { AudioRoute(it.id, it.name.toString(), kindOf(it)) }
        return AudioRouteState(routes, routes.firstOrNull { it.id in selected }?.id)
    }

    private fun kindOf(route: MediaRoute2Info): AudioRoute.Kind {
        val name = route.name.toString().lowercase()
        if (Build.VERSION.SDK_INT >= 34) {
            when (route.type) {
                MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> return AudioRoute.Kind.PHONE
                MediaRoute2Info.TYPE_WIRED_HEADSET, MediaRoute2Info.TYPE_WIRED_HEADPHONES, MediaRoute2Info.TYPE_USB_HEADSET,
                MediaRoute2Info.TYPE_USB_DEVICE, MediaRoute2Info.TYPE_USB_ACCESSORY, MediaRoute2Info.TYPE_DOCK -> return AudioRoute.Kind.WIRED
            }
        }
        return when {
            "car" in name || "auto" in name -> AudioRoute.Kind.CAR
            "speaker" in name && "bluetooth" !in name -> AudioRoute.Kind.PHONE
            Build.VERSION.SDK_INT >= 34 && route.type in setOf(MediaRoute2Info.TYPE_BLUETOOTH_A2DP, MediaRoute2Info.TYPE_HEARING_AID, MediaRoute2Info.TYPE_BLE_HEADSET) -> AudioRoute.Kind.BLUETOOTH
            else -> AudioRoute.Kind.OTHER
        }
    }

    /** Fallback listing (Android 8-10, or no route from the system): the connected outputs, the first one being the likely active one. */
    private fun readDevices(): AudioRouteState {
        val devices = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { d ->
            val kind = when (d.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioRoute.Kind.PHONE
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> AudioRoute.Kind.WIRED
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HEARING_AID -> AudioRoute.Kind.BLUETOOTH
                else -> return@mapNotNull null
            }
            AudioRoute("dev:${d.type}:${d.id}", d.productName?.toString()?.takeIf { it.isNotBlank() && kind != AudioRoute.Kind.PHONE } ?: defaultLabel(kind), kind)
        }
        // Playback goes to a connected headset / Bluetooth device ahead of the phone speaker.
        val ordered = devices.sortedBy { if (it.kind == AudioRoute.Kind.PHONE) 1 else 0 }
        return AudioRouteState(ordered, ordered.firstOrNull()?.id)
    }

    /** Asks the system to move media to [route]. Returns false when this device has no way to even try. */
    fun transferTo(route: AudioRoute): Boolean {
        val target = byId[route.id] ?: return false
        return runCatching { router?.transferTo(target) }.isSuccess && router != null
    }

    /** True when the system now reports [id] as the selected route. */
    fun isActive(id: String): Boolean = read().activeId == id

    /** The system's own output picker, for when switching from here is refused. */
    fun openChooser() {
        val intents = buildList {
            add(Intent("com.android.settings.panel.action.MEDIA_OUTPUT").putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName))
            if (Build.VERSION.SDK_INT >= 30) add(Intent(Settings.Panel.ACTION_VOLUME))
            add(Intent(Settings.ACTION_SOUND_SETTINGS))
        }
        for (intent in intents) {
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    companion object {
        fun defaultLabel(kind: AudioRoute.Kind) = when (kind) {
            AudioRoute.Kind.PHONE -> "Phone speaker"
            AudioRoute.Kind.WIRED -> "Headphones"
            AudioRoute.Kind.BLUETOOTH -> "Bluetooth"
            AudioRoute.Kind.CAR -> "Car"
            AudioRoute.Kind.OTHER -> "Speaker"
        }

        fun icon(kind: AudioRoute.Kind) = when (kind) {
            AudioRoute.Kind.PHONE -> "📱"
            AudioRoute.Kind.WIRED -> "🎧"
            AudioRoute.Kind.BLUETOOTH -> "🎧"
            AudioRoute.Kind.CAR -> "🚗"
            AudioRoute.Kind.OTHER -> "🔊"
        }
    }
}

/** The current [AudioRouteState], refreshed when the system's routes or its selected route change. */
@Composable
fun rememberAudioRoutes(source: AudioRouteSource): State<AudioRouteState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(runCatching { source.read() }.getOrDefault(AudioRouteState(emptyList(), null))) }
    DisposableEffect(source) {
        val audio = context.getSystemService(AudioManager::class.java)
        val refresh = { state.value = runCatching { source.read() }.getOrDefault(state.value) }
        val deviceCallback = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
        }
        audio.registerAudioDeviceCallback(deviceCallback, android.os.Handler(android.os.Looper.getMainLooper()))
        var routerCallback: MediaRouter2.RouteCallback? = null
        var controllerCallback: MediaRouter2.ControllerCallback? = null
        if (Build.VERSION.SDK_INT >= 30) runCatching {
            val router = MediaRouter2.getInstance(context)
            val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
            val rc = object : MediaRouter2.RouteCallback() {
                override fun onRoutesAdded(routes: MutableList<MediaRoute2Info>) = refresh()
                override fun onRoutesRemoved(routes: MutableList<MediaRoute2Info>) = refresh()
                override fun onRoutesChanged(routes: MutableList<MediaRoute2Info>) = refresh()
            }
            val cc = object : MediaRouter2.ControllerCallback() {
                override fun onControllerUpdated(controller: MediaRouter2.RoutingController) = refresh()
            }
            router.registerRouteCallback(executor, rc, android.media.RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build())
            router.registerControllerCallback(executor, cc)
            routerCallback = rc
            controllerCallback = cc
        }
        refresh()
        onDispose {
            audio.unregisterAudioDeviceCallback(deviceCallback)
            if (Build.VERSION.SDK_INT >= 30) runCatching {
                val router = MediaRouter2.getInstance(context)
                routerCallback?.let { router.unregisterRouteCallback(it) }
                controllerCallback?.let { router.unregisterControllerCallback(it) }
            }
        }
    }
    return state
}
