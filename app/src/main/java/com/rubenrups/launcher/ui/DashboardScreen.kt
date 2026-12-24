package com.rubenrups.launcher.ui

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.content.ContentResolver
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rubenrups.launcher.data.appSections
import com.rubenrups.launcher.data.CalendarReader
import com.rubenrups.launcher.data.CallContact
import com.rubenrups.launcher.data.GeoFix
import com.rubenrups.launcher.data.topAppKeys
import com.rubenrups.launcher.data.AgendaEvent
import com.rubenrups.launcher.data.CardDisplay
import com.rubenrups.launcher.data.DashboardModules
import com.rubenrups.launcher.data.RadioPresets
import com.rubenrups.launcher.data.SpeedSession
import com.rubenrups.launcher.data.DieMode
import com.rubenrups.launcher.notifications.RoadWarning
import com.rubenrups.launcher.data.SpeedUnit
import com.rubenrups.launcher.data.SpeedoGauge
import com.rubenrups.launcher.data.StillTimer
import com.rubenrups.launcher.data.LauncherSettings
import com.rubenrups.launcher.data.Destination
import com.rubenrups.launcher.data.HourlyPoint
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalHapticFeedback
import com.rubenrups.launcher.data.GestureActions
import com.rubenrups.launcher.expandNotificationShade
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalView
import com.rubenrups.launcher.notifications.MediaState
import com.rubenrups.launcher.notifications.mediaContextLine
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubenrups.launcher.LauncherViewModel
import com.rubenrups.launcher.notifications.NavEta
import com.rubenrups.launcher.notifications.NavigationState
import com.rubenrups.launcher.notifications.NotificationItem
import com.rubenrups.launcher.notifications.NotificationStore
import com.rubenrups.launcher.data.AppInfo
import java.util.Locale

private val CardShape = RoundedCornerShape(16.dp)

/** False while the current card's "Show card title" option is off; see [CardTitle]. */
private val LocalCardTitleShown = compositionLocalOf { true }

/** The small label row at the top of a card. Every card draws its title through this, so the option applies to all of them. */
@Composable
private fun CardTitle(text: String, modifier: Modifier = Modifier) {
    if (LocalCardTitleShown.current) Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, modifier = modifier)
}

/** Space between a card's title and its content, dropped with the title so no empty gap is left. */
@Composable
private fun TitleGap(height: androidx.compose.ui.unit.Dp) {
    if (LocalCardTitleShown.current) Spacer(Modifier.height(height))
}

/** True while a card is drawn at half width, so it can shrink its text. */
private val LocalHalfCard = compositionLocalOf { false }

/**
 * Car mode: a big, glanceable screen with glucose, navigation, media and a few extras. Cards follow the order set
 * in settings (or by holding one); on wide screens they pack into two columns.
 */
@Composable
fun DashboardScreen(viewModel: LauncherViewModel, onClose: () -> Unit, onOpenSettings: () -> Unit) {
    // Car mode sees the settings with the active profile's gestures and card layout laid over them.
    val settings by viewModel.effectiveSettings.collectAsStateWithLifecycle()
    val media by NotificationStore.media.collectAsStateWithLifecycle()
    val notifications by NotificationStore.notifications.collectAsStateWithLifecycle()
    val listenerConnected by NotificationStore.listenerConnected.collectAsStateWithLifecycle()
    val navigation by NotificationStore.navigation.collectAsStateWithLifecycle()
    val eta by NotificationStore.eta.collectAsStateWithLifecycle()
    val battery = rememberBatteryPercent()
    val weather = rememberWeather(settings.showWeather, settings.weatherCity, settings.weatherFahrenheit)
    val nextEvent = rememberNextEvent(settings.showCalendar)
    val hoursLoad = rememberHourlyLoad(settings.showWeather, settings.weatherCity, settings.weatherFahrenheit)
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    // Keep the screen on while car mode is up (it is meant to be glanced at, not tapped awake).
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val scroll = rememberScrollState()
    // While car mode is up, follow the position so the last fix before you leave the car is where it was parked.
    TrackLocation(enabled = settings.carParkedOn, onStop = { viewModel.flushFix() }) { viewModel.recordFix(it.toFix()) }
    // Scrolled down and then left alone: after a while, glide back to the top so the cards you check most are in view
    // again. Touching or scrolling restarts the wait. The glide itself must not restart it: it makes the scroll state
    // "in progress" too, which used to cancel the glide after its first frame, so it never got anywhere.
    LaunchedEffect(settings.carAutoScrollTop, settings.carAutoScrollSeconds) {
        if (!settings.carAutoScrollTop) return@LaunchedEffect
        var timer: Job? = null
        var returning = false
        snapshotFlow { scroll.isScrollInProgress to scroll.value }.collect { (scrolling, position) ->
            if (returning) return@collect
            timer?.cancel()
            if (!scrolling && position > 0) {
                timer = launch {
                    delay(settings.carAutoScrollSeconds * 1000L)
                    returning = true
                    try {
                        scroll.animateScrollTo(0)
                    } finally {
                        returning = false
                    }
                }
            }
        }
    }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val currentSettings by rememberUpdatedState(settings)
    val currentViewModel by rememberUpdatedState(viewModel)
    val currentOnClose by rememberUpdatedState(onClose)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentContext by rememberUpdatedState(context)

    // The cards that currently have something to show, in the chosen order.
    // A layout saved before the warning card existed (profiles keep their own) still gets it, above navigation.
    val warning = if (settings.carWarnOn && DashboardModules.NAVIGATION !in settings.dashboardHidden) RoadWarning.latest(notifications, settings.carWarnKeywords) else null
    val collapsed = { key: String, empty: Boolean -> CardDisplay.collapses(key, empty, settings.dashboardEmptyFlipped) }
    // Read here (not inside the card) so an empty agenda can collapse; the card still gets its events from this list.
    var calendarGranted by remember { mutableStateOf(CalendarReader.hasPermission(context)) }
    val askCalendar = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { calendarGranted = it }
    val agenda = rememberAgenda(calendarGranted, settings.agendaCount, settings.agendaAllDay)
    val visibleNow = DashboardModules.reconcileOrder(settings.dashboardOrder).filter { key ->
        key !in settings.dashboardHidden && when (key) {
            DashboardModules.WEATHER -> weatherVisible(hoursLoad)
            DashboardModules.RECENTS -> settings.topAppKeys(settings.carRecentsSource).isNotEmpty()
            // Only once it has been switched on in settings (that also asks for the location permission).
            DashboardModules.PARKED -> settings.carParkedOn
            DashboardModules.SPEEDO -> settings.carSpeedoOn
            DashboardModules.RADIO -> settings.carRadioOn
            DashboardModules.DIE -> settings.carDieOn
            // Only while Maps has a warning up; with navigation hidden (e.g. the desk profile) it never shows.
            DashboardModules.WARNING -> warning != null
            // Empty render while Maps navigation is off or its notification cannot be read.
            DashboardModules.ETA -> eta != null
            // Without calendar access the card stays and offers to ask for it.
            DashboardModules.AGENDA -> !calendarGranted || !collapsed(key, agenda.isEmpty())
            // Empty and connected: nothing to show, so the card stays out of the way (unless "Hide card when empty" is off).
            DashboardModules.NOTIFICATIONS -> !collapsed(key, notifications.isEmpty() && listenerConnected)
            DashboardModules.MEDIA -> !collapsed(key, media == null)
            DashboardModules.NAVIGATION -> !collapsed(key, navigation == null && settings.destinations.none { it.address.isNotBlank() })
            DashboardModules.APPS -> !collapsed(key, settings.carApps.isEmpty())
            DashboardModules.CALLS -> !collapsed(key, settings.callContacts.isEmpty())
            else -> true
        }
    }
    // Same list contents -> same instance, so the grid and slots below see an unchanged input when only an unrelated pref moved.
    val visible = remember(visibleNow) { visibleNow }
    // Taps on empty cards and the hold menu both land on the group of settings that configures that card.
    // One lambda instance per card (cached), so a card taking it as a parameter can be skipped when nothing else changed.
    val openSettingsCache = remember(viewModel) { HashMap<String, () -> Unit>() }
    val openSettingsFor: (String) -> (() -> Unit) = { card ->
        openSettingsCache.getOrPut(card) {
            {
                val (page, section) = settingsTargetFor(card)
                viewModel.openSettings(page, section)
            }
        }
    }
    val content: @Composable (String) -> Unit = { key ->
        when (key) {
            DashboardModules.GLUCOSE -> GlucoseCard(viewModel, openSettingsFor(key))
            DashboardModules.MEDIA -> CarMediaCard(media, settings.carMediaShowArt, settings.carMediaShowArtist, settings.carMediaShowAlbum, settings.carMediaSeekBar, settings.carMediaShowExtras)
            DashboardModules.VOLUME -> VolumeCard(settings.carVolumeMute, settings.carVolumeRing)
            // While a route is active: the next turn. Otherwise: one-tap destinations.
            DashboardModules.NAVIGATION ->
                navigation?.let { NavigationCard(it, big = true) } ?: NavigateCard(settings.destinations, openSettingsFor(key))
            DashboardModules.WEATHER -> HourlyCard(hoursLoad, settings.weatherCity)
            DashboardModules.APPS -> QuickAppsCard(viewModel, settings.carApps, openSettingsFor(key))
            DashboardModules.CALLS -> CallsCard(settings.callContacts, settings.callDirect, openSettingsFor(key))
            DashboardModules.QUICK -> QuickSettingsCard(viewModel)
            DashboardModules.NOTIFICATIONS -> NotificationsCard(notifications, listenerConnected, settings.carNotificationCount, openSettingsFor(key))
            DashboardModules.CLOCK -> ClockCard()
            DashboardModules.RECENTS -> RecentAppsCard(viewModel, settings)
            DashboardModules.STATS -> StatTiles(battery, weather, nextEvent?.text)
            DashboardModules.AGENDA -> AgendaCard(agenda, calendarGranted) { askCalendar.launch(android.Manifest.permission.READ_CALENDAR) }
            DashboardModules.PARKED -> ParkedCard(viewModel, settings.parkedSpot, settings.carParkedOn)
            DashboardModules.AGENDA -> AgendaCard(agenda, calendarGranted) { askCalendar.launch(android.Manifest.permission.READ_CALENDAR) }
            DashboardModules.RADIO -> RadioCard(settings)
            DashboardModules.SPEEDO -> SpeedometerCard(settings.carSpeedoMph, settings.carSpeedoGauge, settings.carSpeedoMax)
            DashboardModules.DIE -> DeciderDieCard(viewModel, settings.carDieMode)
            DashboardModules.WARNING -> warning?.let { RoadWarningCard(it) }
            DashboardModules.ETA -> eta?.let { EtaStrip(it) }
            else -> Unit
        }
    }
    val slot: @Composable (String) -> Unit = { key ->
        val index = visible.indexOf(key)
        CardSlot(
            hasEarlier = index > 0,
            hasLater = index < visible.lastIndex,
            onMoveEarlier = { viewModel.swapDashboardCards(key, visible[index - 1]) },
            onMoveLater = { viewModel.swapDashboardCards(key, visible[index + 1]) },
            onHide = { viewModel.setDashboardCardHidden(key, true) },
            isHalf = key in settings.dashboardHalf,
            onToggleHalf = { viewModel.setDashboardCardHalf(key, key !in settings.dashboardHalf) },
            onOpenSettings = openSettingsFor(key),
        ) {
            CompositionLocalProvider(
                LocalHalfCard provides (key in settings.dashboardHalf),
                LocalCardTitleShown provides CardDisplay.titleShown(key, settings.dashboardTitleHidden),
            ) { content(key) }
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1215).copy(alpha = settings.dashboardOpacity / 100f))
            // Tapping empty space closes it (cards swallow their own taps, see Card). A double or triple tap runs its
            // own action when one is set; the close then waits a moment to be sure it was a single tap.
            .multiTap(
                enabled = true,
                maxTaps = {
                    val s = currentSettings
                    if (s.carTripleTapAction.isNotBlank()) 3 else if (s.carDoubleTapAction.isNotBlank()) 2 else 1
                },
                onLongPress = {},
                onTaps = { count, _ ->
                    val s = currentSettings
                    when (count) {
                        1 -> currentOnClose()
                        else -> {
                            val action = if (count == 2) s.carDoubleTapAction else s.carTripleTapAction
                            if (action.isNotBlank()) {
                                currentHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                runCarAction(action, currentViewModel, currentContext)
                            }
                        }
                    }
                },
            )
            .windowInsetsPadding(launcherInsets())
            // Swipes run the actions set in settings. Watched without consuming anything, so cards and scrolling still work.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startScroll = scroll.value
                    var dx = 0f
                    var dy = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        dx = change.position.x - down.position.x
                        dy = change.position.y - down.position.y
                        if (!change.pressed) break
                    }
                    val threshold = 100.dp.toPx()
                    val s = currentSettings
                    val action = when {
                        abs(dx) > abs(dy) * 1.5f && abs(dx) > threshold -> if (dx < 0f) s.carSwipeLeft else s.carSwipeRight
                        // A vertical swipe that also scrolled the list was a scroll, not a gesture.
                        abs(dy) > abs(dx) * 1.5f && abs(dy) > threshold && scroll.value == startScroll ->
                            if (dy < 0f) s.carSwipeUp else s.carSwipeDown
                        else -> GestureActions.NONE
                    }
                    if (action.isNotBlank()) {
                        currentHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        runCarAction(action, currentViewModel, currentContext)
                    }
                }
            }
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // One packing grid for every screen: two columns on a phone, four on a wide screen. A half-width card takes one
        // column and a full-width card two (half of a wide screen), so full-width cards stay in step with each other.
        GridFlow(columns = if (wide) 4 else 2, gap = 14.dp, modifier = Modifier.fillMaxWidth()) {
            visible.forEach { k -> key(k) { Box(Modifier.gridSpan(if (k in settings.dashboardHalf) 1 else 2)) { slot(k) } } }
        }
        Text(
            "Swipe to control car mode · hold a card to move or hide it",
            color = Color.White.copy(alpha = 0.3f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
        )
    }
}

/** Where a card is configured: the settings page (a page name in the settings screen) and the group on it. */
private fun settingsTargetFor(card: String): Pair<String, String> = when (card) {
    DashboardModules.GLUCOSE -> "GLUCOSE" to "LibreLinkUp"
    // The weather city, battery and calendar toggles live with the home-screen header settings.
    DashboardModules.WEATHER, DashboardModules.STATS -> "HOME" to "Header"
    DashboardModules.MEDIA -> "DASHBOARD" to "Media card"
    DashboardModules.VOLUME -> "DASHBOARD" to "Volume card"
    DashboardModules.PARKED -> "DASHBOARD" to "Parked car card"
    DashboardModules.SPEEDO -> "DASHBOARD" to "Speedometer card"
    DashboardModules.RADIO -> "DASHBOARD" to "Radio card"
    DashboardModules.DIE -> "DASHBOARD" to "Decider die card"
    DashboardModules.WARNING -> "DASHBOARD" to "Road warning card"
    DashboardModules.ETA -> "DASHBOARD" to "Cards, in order"
    DashboardModules.AGENDA -> "HOME" to "Agenda"
    DashboardModules.NAVIGATION -> "DASHBOARD" to "Navigation places"
    DashboardModules.APPS -> "DASHBOARD" to "Quick launch apps"
    DashboardModules.CALLS -> "DASHBOARD" to "Call buttons"
    DashboardModules.NOTIFICATIONS -> "DASHBOARD" to "Notifications card"
    else -> "DASHBOARD" to "Cards, in order"
}

/** Wraps a card so holding it opens Move earlier / Move later / Hide. */
@Composable
private fun CardSlot(
    hasEarlier: Boolean,
    hasLater: Boolean,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onHide: () -> Unit,
    isHalf: Boolean,
    onToggleHalf: () -> Unit,
    onOpenSettings: () -> Unit,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(Modifier.onLongPressAbove { menuOpen = true }) {
        content()
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (hasEarlier) DropdownMenuItem(text = { Text("Move earlier") }, onClick = { menuOpen = false; onMoveEarlier() })
            if (hasLater) DropdownMenuItem(text = { Text("Move later") }, onClick = { menuOpen = false; onMoveLater() })
            DropdownMenuItem(
                text = { Text(if (isHalf) "Full width" else "Half width") },
                onClick = { menuOpen = false; onToggleHalf() },
            )
            DropdownMenuItem(text = { Text("Settings for this card") }, onClick = { menuOpen = false; onOpenSettings() })
            DropdownMenuItem(text = { Text("Hide card") }, onClick = { menuOpen = false; onHide() })
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.08f), CardShape)
            .let {
                if (onClick != null) it.clickable(onClick = onClick) else it.pointerInput(Unit) { detectTapGestures { } }
            }
            .padding(if (LocalHalfCard.current) 12.dp else 16.dp),
    ) { content() }
}

/** How many grid columns a child of [GridFlow] covers (1 for a half-width card, 2 for a full-width one). */
private class GridSpan(val span: Int) : androidx.compose.ui.layout.ParentDataModifier {
    override fun androidx.compose.ui.unit.Density.modifyParentData(parentData: Any?): Any = this@GridSpan
}

private fun Modifier.gridSpan(span: Int): Modifier = this.then(GridSpan(span))

/**
 * Packs its children, in order, into [columns] equal columns using their real measured heights: each child goes where it
 * starts highest, so the space beside a short card is filled by a later card instead of staying empty. A child wider than
 * one column (see [gridSpan]) starts on a column that is a multiple of its width, so wide cards line up with each other.
 */
@Composable
private fun GridFlow(columns: Int, gap: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val columnWidth = ((constraints.maxWidth - gapPx * (columns - 1)) / columns).coerceAtLeast(0)
        val spans = measurables.map { ((it.parentData as? GridSpan)?.span ?: 1).coerceIn(1, columns) }
        val placeables = measurables.mapIndexed { index, measurable ->
            val width = columnWidth * spans[index] + gapPx * (spans[index] - 1)
            measurable.measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width))
        }
        val slots = packGrid(columns, spans, placeables.map { it.height }, gapPx)
        val height = (slots.indices.maxOfOrNull { slots[it].top + placeables[it].height } ?: 0).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(slots[index].column * (columnWidth + gapPx), slots[index].top)
            }
        }
    }
}

/** Tiles per row inside a card: fewer when the card is half width, so each tile keeps a usable size. */
@Composable
private fun tilesPerRow(): Int = if (LocalHalfCard.current) HALF_TILES_PER_ROW else NAV_TILES_PER_ROW

@Composable
private fun GlucoseCard(viewModel: LauncherViewModel, onOpenSettings: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val state by viewModel.glucose.collectAsStateWithLifecycle()

    if (!settings.glucoseEnabled) {
        Card(onClick = onOpenSettings) {
            CardTitle("Glucose")
            Text("Set up LibreLinkUp in Settings →", color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    val latest = state.snapshot?.latest
    val age = rememberAgeMs(latest?.timeMs)
    val stale = latest != null && age > GLUCOSE_STALE_MS
    // Just the value and arrow; tapping the card opens the Libre app.
    val half = LocalHalfCard.current
    Card(onClick = { viewModel.openGlucoseApp() }) {
        CardTitle(
            "Glucose · ${glucoseUnit(settings.glucoseMmol)}",
        )
        if (latest == null) {
            when (glucoseLoad(state)) {
                is Load.Error -> Text("Offline · can't reach LibreLinkUp", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Light)
                else -> Text("Loading…", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
            }
        } else {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    formatGlucose(latest.mgdl, settings.glucoseMmol) + " " + trendArrow(latest.trend),
                    color = if (stale) Color.White.copy(alpha = 0.5f) else glucoseColor(latest.mgdl, settings),
                    fontSize = if (half) 34.sp else 44.sp,
                    fontWeight = FontWeight.Light,
                )
                Text(
                    (if (stale) "⚠ " else "") + agoText(age),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }
        state.error?.let {
            Text("$it Tap to retry.", color = Color(0xFFFFB74D), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Stat(label: String, value: String, size: androidx.compose.ui.unit.TextUnit = 16.sp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = size, fontWeight = FontWeight.Medium)
        Text(label, color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
    }
}

/** Next turn and trip summary from the navigation app's notification. Tap returns to the app. */
@Composable
internal fun NavigationCard(nav: NavigationState, modifier: Modifier = Modifier, big: Boolean = false) {
    val context = LocalContext.current
    val half = LocalHalfCard.current
    Card(
        modifier,
        onClick = {
            val opened = nav.contentIntent?.sendAllowingLaunch(context) == true
            if (!opened) {
                context.packageManager.getLaunchIntentForPackage(nav.packageName)?.let {
                    runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        },
    ) {
        CardTitle("🧭 Navigation")
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The turn arrow from the navigation app's own notification, when we managed to read it.
            nav.maneuver?.let { picture ->
                val image = remember(picture) { picture.asImageBitmap() }
                androidx.compose.foundation.Image(
                    bitmap = image,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 14.dp, top = 6.dp).size(if (!big) 48.dp else if (half) 56.dp else 88.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                val headline = listOf(nav.title, nav.text).filter { it.isNotBlank() }.joinToString(" · ")
                Text(headline, color = Color.White, fontSize = if (!big) 17.sp else if (half) 18.sp else 26.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (nav.summary.isNotBlank()) {
                    Text(nav.summary, color = Color.White.copy(alpha = 0.75f), fontSize = if (!big) 14.sp else if (half) 14.sp else 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun StatTiles(battery: Int, weather: String?, event: String?) {
    val context = LocalContext.current
    val free = remember { freeStorage(context) }
    val half = LocalHalfCard.current
    Card {
        if (half) {
            // Too narrow for three columns: one line per fact, label left and value right.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (battery >= 0) StatLine("Battery", "$battery%")
                weather?.let { StatLine("Weather", it) }
                free?.let { StatLine("Free space", it) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (battery >= 0) Stat("Battery", "$battery%", 24.sp)
                weather?.let { Stat("Weather", it, 24.sp) }
                free?.let { Stat("Free space", it, 24.sp) }
            }
        }
        event?.let {
            Text(
                "📅 $it", color = Color.White, fontSize = if (half) 15.sp else 18.sp,
                modifier = Modifier.padding(top = if (half) 8.dp else 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun freeStorage(context: Context): String? = runCatching {
    val stat = StatFs(Environment.getDataDirectory().path)
    String.format(Locale.US, "%.0f GB", stat.availableBytes / 1_000_000_000.0)
}.getOrNull()

/** The next 12 hours in two-hour steps: time, weather emoji, temperature. */
@Composable
private fun HourlyCard(load: Load<List<HourlyPoint>>, city: String) {
    val hours = when (load) {
        is Load.Data -> load.value
        is Load.Error -> load.stale.orEmpty()
        Load.Loading -> emptyList()
    }
    val context = LocalContext.current
    Card(
        onClick = { openWeatherSearch(context, city) },
    ) {
        CardTitle("Weather · $city")
        TitleGap(8.dp)
        if (load is Load.Error) {
            Text(
                if (hours.isEmpty()) "Offline · ${load.message}" else "Offline · showing the last forecast",
                color = Color(0xFFFFB74D), fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        // Half width fits three hours across, so the twelve hours wrap onto a second line instead of being squeezed.
        val half = LocalHalfCard.current
        (if (half) hours.chunked(HALF_HOURS_PER_ROW) else listOf(hours)).forEachIndexed { index, rowHours ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (half) Arrangement.SpaceEvenly else Arrangement.SpaceBetween) {
                rowHours.forEach { point ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(point.time, color = Color.White.copy(alpha = 0.6f), fontSize = if (half) 12.sp else 13.sp)
                        Text(point.emoji, fontSize = if (half) 22.sp else 26.sp)
                        Text("${point.temp}°", color = Color.White, fontSize = if (half) 17.sp else 20.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Shortcuts to the phone's own quick settings. Android only lets apps flip the torch directly; the rest open the right screen. */
@Composable
private fun QuickSettingsCard(viewModel: LauncherViewModel) {
    val context = LocalContext.current
    val camera = remember { context.getSystemService(CameraManager::class.java) }
    val torchId = remember {
        runCatching {
            camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }
    var torchOn by remember { mutableStateOf(false) }
    DisposableEffect(camera) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchId) torchOn = enabled
            }
        }
        runCatching { camera.registerTorchCallback(callback, null) }
        onDispose { runCatching { camera.unregisterTorchCallback(callback) } }
    }
    fun open(action: String) {
        runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // Lock and the system's quick-settings panel go through the gesture accessibility service; without it they
    // open Accessibility settings (see the Settings → Gestures page).
    val tiles = buildList<QuickTileSpec> {
        if (torchId != null) add(QuickTileSpec("🔦", "Torch", torchOn) { runCatching { camera.setTorchMode(torchId, !torchOn) } })
        add(QuickTileSpec("📶", "Internet") {
            open(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIFI_SETTINGS)
        })
        add(QuickTileSpec("🔵", "Bluetooth") { open(Settings.ACTION_BLUETOOTH_SETTINGS) })
        add(QuickTileSpec("🔔", "Sound") { open(Settings.ACTION_SOUND_SETTINGS) })
        add(QuickTileSpec("☀️", "Display") { open(Settings.ACTION_DISPLAY_SETTINGS) })
        add(QuickTileSpec("🔒", "Lock phone") { viewModel.launchByKey(GestureActions.LOCK) })
        add(QuickTileSpec("⚙️", "Quick panel") { viewModel.launchByKey(GestureActions.QUICK_SETTINGS) })
    }
    // Half width fits three tiles across; full width five.
    val perRow = if (LocalHalfCard.current) HALF_QUICK_TILES_PER_ROW else QUICK_TILES_PER_ROW
    Card {
        CardTitle("Quick settings")
        tiles.chunked(perRow).forEachIndexed { rowIndex, rowTiles ->
            if (rowIndex > 0) Spacer(Modifier.height(8.dp)) else TitleGap(8.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTiles.forEach { QuickTile(it.icon, it.label, it.active, it.onClick) }
                repeat(perRow - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Where the car was left: the saved spot with a walking route back, or how to get one saved. */
@Composable
private fun ParkedCard(viewModel: LauncherViewModel, spot: GeoFix?, parkedOn: Boolean) {
    val context = LocalContext.current
    var permitted by remember(parkedOn) { mutableStateOf(hasLocationPermission(context)) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permitted = result.values.any { it }
    }
    val timeFormat = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    val half = LocalHalfCard.current
    Card {
        CardTitle("🅿️ Parked car")
        when {
            !permitted -> Text(
                "＋ Allow location to remember where you park",
                color = Accent, fontSize = if (half) 15.sp else 18.sp,
                modifier = Modifier.clickable { ask.launch(LOCATION_PERMISSIONS) }.padding(vertical = 10.dp),
            )
            spot == null -> {
                Text(
                    "No spot saved yet",
                    color = Color.White, fontSize = if (half) 17.sp else 22.sp, modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "It is saved when your car's Bluetooth disconnects after a drive with car mode open.",
                    color = Color.White.copy(alpha = 0.6f), fontSize = if (half) 12.sp else 14.sp,
                )
                ParkedButton("📍 Park here now") {
                    val saved = viewModel.parkHere()
                    android.widget.Toast.makeText(
                        context, if (saved) "Parking spot saved" else "Waiting for a location fix, try again in a moment", android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            else -> {
                Text(
                    "Parked " + timeFormat.format(java.util.Date(spot.timeMs)),
                    color = Color.White, fontSize = if (half) 20.sp else 28.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(top = 4.dp),
                )
                Text(agoText(System.currentTimeMillis() - spot.timeMs), color = Color.White.copy(alpha = 0.7f), fontSize = if (half) 13.sp else 16.sp)
                ParkedButton("🚶 Walk back") {
                    val uri = Uri.parse("google.navigation:q=${spot.lat},${spot.lng}&mode=w")
                    val viaMaps = Intent(Intent.ACTION_VIEW, uri).setPackage(MAPS_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(viaMaps) }.isFailure) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
                Text(
                    "Clear",
                    color = Accent, fontSize = 14.sp,
                    modifier = Modifier.clickable { viewModel.clearParked() }.padding(top = 6.dp, bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ParkedButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier
            .padding(top = 10.dp)
            .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** The next few calendar events, big enough to read at a glance; tap one to open it. */
@Composable
private fun AgendaCard(events: List<AgendaEvent>, hasPermission: Boolean, onAsk: () -> Unit) {
    val context = LocalContext.current
    val format = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    val half = LocalHalfCard.current
    val mode = agendaMode(hasPermission, events.size)
    Card(onClick = if (mode == AgendaMode.NEEDS_PERMISSION) onAsk else null) {
        CardTitle("📅 Agenda")
        if (mode == AgendaMode.NEEDS_PERMISSION) {
            Text("Grant calendar access →", color = Color.White, fontSize = if (half) 15.sp else 18.sp, modifier = Modifier.padding(vertical = 10.dp))
        } else if (events.isEmpty()) {
            Text("Nothing coming up", color = Color.White.copy(alpha = 0.6f), fontSize = if (half) 15.sp else 18.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
        events.forEach { event ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { runCatching { context.startActivity(CalendarReader.viewIntent(event.eventId, event.begin, event.end).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                    .padding(vertical = if (half) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (event.allDay) "All day" else format.format(java.util.Date(event.begin)),
                    color = Color.White.copy(alpha = 0.65f), fontSize = if (half) 13.sp else 16.sp,
                    modifier = Modifier.width(if (half) 54.dp else 78.dp),
                )
                Text(event.title, color = Color.White, fontSize = if (half) 15.sp else 20.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Media volume (and optionally the ringtone) with big minus and plus buttons, a slider, and a mute button. */
@Composable
private fun VolumeCard(showMute: Boolean, showRing: Boolean) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    Card {
        CardTitle("Volume")
        VolumeRow("Media", AudioManager.STREAM_MUSIC, audio, showMute, context.contentResolver)
        if (showRing) {
            Spacer(Modifier.height(4.dp))
            VolumeRow("Ring", AudioManager.STREAM_RING, audio, showMute = false, resolver = context.contentResolver)
        }
    }
}

@Composable
private fun VolumeRow(label: String, stream: Int, audio: AudioManager, showMute: Boolean, resolver: ContentResolver) {
    val half = LocalHalfCard.current
    val max = remember(stream) { audio.getStreamMaxVolume(stream).coerceAtLeast(1) }
    var level by remember { mutableIntStateOf(audio.getStreamVolume(stream)) }
    var muted by remember { mutableStateOf(audio.isStreamMute(stream)) }
    // The volume keys and other apps change it too: follow the system's volume settings.
    DisposableEffect(stream) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                level = audio.getStreamVolume(stream)
                muted = audio.isStreamMute(stream)
            }
        }
        resolver.registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    fun set(value: Int) {
        // Refused (for example the ringtone while do-not-disturb is on and not allowed): leave the level as it is.
        runCatching { audio.setStreamVolume(stream, value.coerceIn(0, max), 0) }
        level = audio.getStreamVolume(stream)
        muted = audio.isStreamMute(stream)
    }
    // Half width: the name goes on its own line and the buttons and mute are smaller, so the slider keeps some length.
    if (half) Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!half) Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.width(56.dp))
        Text("−", color = Color.White, fontSize = if (half) 24.sp else 30.sp, modifier = Modifier.accessibleButton("Lower $label volume") { set(level - 1) }.padding(horizontal = if (half) 8.dp else 14.dp, vertical = 6.dp))
        Slider(
            value = if (muted) 0f else level.toFloat(),
            onValueChange = { set(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.weight(1f).semantics { contentDescription = "$label volume" },
        )
        Text("+", color = Color.White, fontSize = if (half) 24.sp else 30.sp, modifier = Modifier.accessibleButton("Raise $label volume") { set(level + 1) }.padding(horizontal = if (half) 8.dp else 14.dp, vertical = 6.dp))
        if (showMute) {
            Text(
                if (muted) "🔇" else "🔈",
                fontSize = if (half) 20.sp else 24.sp,
                modifier = Modifier
                    .accessibleButton(if (muted) "Unmute $label" else "Mute $label") {
                        runCatching { audio.adjustStreamVolume(stream, AudioManager.ADJUST_TOGGLE_MUTE, 0) }
                        muted = audio.isStreamMute(stream)
                        level = audio.getStreamVolume(stream)
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

private class QuickTileSpec(val icon: String, val label: String, val active: Boolean = false, val onClick: () -> Unit)

@Composable
private fun RowScope.QuickTile(icon: String, label: String, active: Boolean = false, onClick: () -> Unit) {
    val half = LocalHalfCard.current
    Column(
        Modifier
            .weight(1f)
            .background(if (active) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = if (half) 10.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = if (half) 22.sp else 28.sp)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = if (half) 11.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A big media card for the car: large album art, large title, and big previous / play-pause / next buttons. */
@Composable
private fun CarMediaCard(media: MediaState?, showArt: Boolean, showArtist: Boolean, showAlbum: Boolean, seekBar: Boolean, showExtras: Boolean) {
    if (media == null) {
        Card { Text("Nothing is playing", color = Color.White.copy(alpha = 0.6f), fontSize = 20.sp) }
        return
    }
    val context = LocalContext.current
    val controls = media.controller.transportControls
    // Half width: a smaller picture and text and smaller transport buttons; every control stays reachable.
    val half = LocalHalfCard.current
    Card(onClick = { openMediaApp(context, media.controller) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            media.art?.takeIf { showArt }?.let { art ->
                val picture = remember(art) { art.asImageBitmap() }
                androidx.compose.foundation.Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.padding(end = if (half) 10.dp else 16.dp).size(if (half) 56.dp else 96.dp).clip(RoundedCornerShape(if (half) 8.dp else 12.dp)),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(media.title, color = Color.White, fontSize = if (half) 17.sp else 24.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (showArtist && media.artist.isNotBlank()) {
                    Text(media.artist, color = Color.White.copy(alpha = 0.75f), fontSize = if (half) 13.sp else 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (showAlbum) {
                    mediaContextLine(media.album, media.playlist)?.let {
                        Text(it, color = Color.White.copy(alpha = 0.75f), fontSize = if (half) 13.sp else 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (seekBar) MediaSeekBar(media, big = !half)
        Spacer(Modifier.height(if (half) 8.dp else 14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TransportButton(TransportKind.PREVIOUS, if (half) 44.dp else 72.dp, filled = false, description = "Previous track") { controls.skipToPrevious() }
            TransportButton(
                if (media.isPlaying) TransportKind.PAUSE else TransportKind.PLAY, if (half) 60.dp else 96.dp, filled = true,
                description = if (media.isPlaying) "Pause" else "Play",
            ) {
                if (media.isPlaying) controls.pause() else controls.play()
            }
            TransportButton(TransportKind.NEXT, if (half) 44.dp else 72.dp, filled = false, description = "Next track") { controls.skipToNext() }
        }
        if (showExtras && media.customActions.isNotEmpty()) {
            Spacer(Modifier.height(if (half) 6.dp else 10.dp))
            // The player's own extras (Spotify: shuffle, add to liked songs…), kept smaller than the main controls.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                media.customActions.take(if (half) 2 else 3).forEach { action ->
                    CustomActionButton(media.controller.packageName, action, size = if (half) 36.dp else 48.dp) { controls.sendCustomAction(action, null) }
                }
            }
        }
    }
}

private enum class TransportKind { PREVIOUS, PLAY, PAUSE, NEXT }

/** A round transport button with a drawn icon, so it looks the same on every phone. */
@Composable
private fun TransportButton(kind: TransportKind, size: androidx.compose.ui.unit.Dp, filled: Boolean, description: String, onClick: () -> Unit) {
    val ink = if (filled) Color(0xFF14181B) else Color.White
    Box(
        Modifier
            .size(size)
            .background(if (filled) Color.White else Color.White.copy(alpha = 0.12f), CircleShape)
            .accessibleButton(description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.42f)) {
            val w = this.size.width
            val h = this.size.height
            when (kind) {
                TransportKind.PLAY -> drawPath(
                    Path().apply { moveTo(w * 0.15f, 0f); lineTo(w, h / 2); lineTo(w * 0.15f, h); close() },
                    ink,
                )
                TransportKind.PAUSE -> {
                    drawRect(ink, androidx.compose.ui.geometry.Offset(w * 0.1f, 0f), androidx.compose.ui.geometry.Size(w * 0.32f, h))
                    drawRect(ink, androidx.compose.ui.geometry.Offset(w * 0.58f, 0f), androidx.compose.ui.geometry.Size(w * 0.32f, h))
                }
                TransportKind.NEXT -> {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w * 0.8f, h / 2); lineTo(0f, h); close() }, ink)
                    drawRect(ink, androidx.compose.ui.geometry.Offset(w * 0.84f, 0f), androidx.compose.ui.geometry.Size(w * 0.16f, h))
                }
                TransportKind.PREVIOUS -> {
                    drawPath(Path().apply { moveTo(w, 0f); lineTo(w * 0.2f, h / 2); lineTo(w, h); close() }, ink)
                    drawRect(ink, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Size(w * 0.16f, h))
                }
            }
        }
    }
}

/** Shown instead of the route card when nothing is being navigated: your saved places and Maps, as big buttons. */
@Composable
private fun NavigateCard(destinations: List<Destination>, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    fun navigateTo(address: String) {
        val uri = Uri.parse("google.navigation:q=" + Uri.encode(address) + "&mode=d")
        val viaMaps = Intent(Intent.ACTION_VIEW, uri).setPackage(MAPS_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Without the Maps app, let any navigation app that understands the link take it.
        if (runCatching { context.startActivity(viaMaps) }.isFailure) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    fun openMaps() {
        val launch = context.packageManager.getLaunchIntentForPackage(MAPS_PACKAGE)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
        runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // Places with an address, then Maps; a hint tile to add places when there are none yet.
    val tiles = ArrayList<Triple<String, String, () -> Unit>>()
    destinations.filter { it.address.isNotBlank() }.forEach { place ->
        tiles.add(Triple(place.icon.ifBlank { "📍" }, place.name.ifBlank { place.address }, { navigateTo(place.address) }))
    }
    if (tiles.isEmpty()) tiles.add(Triple("＋", "Add places", onOpenSettings))
    tiles.add(Triple("🗺️", "Maps", { openMaps() }))

    Card {
        CardTitle("🧭 Navigate")
        val perRow = tilesPerRow()
        tiles.chunked(perRow).forEachIndexed { rowIndex, rowTiles ->
            if (rowIndex > 0) Spacer(Modifier.height(10.dp)) else TitleGap(10.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowTiles.forEach { (icon, label, action) -> NavTile(icon, label, action) }
                // Keep tiles in a short last row the same width as the others.
                repeat(perRow - rowTiles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.NavTile(icon: String, label: String, onClick: () -> Unit) {
    val half = LocalHalfCard.current
    Column(
        Modifier
            .weight(1f)
            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = if (half) 12.dp else 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = if (half) 26.sp else 34.sp)
        Text(label, color = Color.White, fontSize = if (half) 15.sp else 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val NAV_TILES_PER_ROW = 3
private const val HALF_TILES_PER_ROW = 2
private const val HALF_HOURS_PER_ROW = 3
private const val QUICK_TILES_PER_ROW = 5
private const val HALF_QUICK_TILES_PER_ROW = 3
private const val MAPS_PACKAGE = "com.google.android.apps.maps"

/** Runs a car-mode swipe: close, a media key, a launcher function, or an app. */
private fun runCarAction(action: String, viewModel: LauncherViewModel, context: Context) {
    when (action) {
        GestureActions.CLOSE -> viewModel.setDashboardOpen(false)
        GestureActions.DRAWER -> { viewModel.setDashboardOpen(false); viewModel.openDrawer(false) }
        GestureActions.SEARCH -> { viewModel.setDashboardOpen(false); viewModel.openDrawer(true) }
        GestureActions.NOTIFICATIONS -> expandNotificationShade(context)
        GestureActions.DASHBOARD -> Unit
        else -> viewModel.launchByKey(action)
    }
}

/** Big app buttons for the car: the apps chosen in settings (maps, music, phone…), three to a row. */
@Composable
private fun QuickAppsCard(viewModel: LauncherViewModel, keys: List<String>, onOpenSettings: () -> Unit) {
    val installed by viewModel.visibleApps.collectAsStateWithLifecycle()
    val byKey = remember(installed) { installed.associateBy { it.key } }
    val apps = keys.mapNotNull { byKey[it] }
    Card {
        CardTitle("Apps")
        if (apps.isEmpty()) {
            TitleGap(10.dp)
            Text(
                "＋ Choose apps for quick launch",
                color = Accent,
                fontSize = 18.sp,
                modifier = Modifier.clickable(onClick = onOpenSettings).padding(vertical = 10.dp),
            )
        }
        AppTiles(viewModel, apps)
    }
}

/** The apps used most recently (newest first), as big tiles. */
@Composable
private fun RecentAppsCard(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val installed by viewModel.visibleApps.collectAsStateWithLifecycle()
    val byKey = remember(installed) { installed.associateBy { it.key } }
    val sections = settings.appSections(settings.carRecentsSource, tilesPerRow() * 2) { it in byKey }
        .map { (title, keys) -> title to keys.mapNotNull { byKey[it] } }
    if (sections.isEmpty()) return
    Card {
        sections.forEachIndexed { index, (title, apps) ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            CardTitle(title)
            AppTiles(viewModel, apps)
        }
    }
}

@Composable
private fun AppTiles(viewModel: LauncherViewModel, apps: List<AppInfo>) {
    val half = LocalHalfCard.current
    val perRow = tilesPerRow()
    apps.chunked(perRow).forEach { rowApps ->
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            rowApps.forEach { app ->
                Column(
                    Modifier
                        .weight(1f)
                        .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { viewModel.launch(app) }
                        .padding(horizontal = 4.dp, vertical = if (half) 10.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(app, viewModel, if (half) 44.dp else 56.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(app.label, color = Color.White, fontSize = if (half) 13.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(perRow - rowApps.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** A big clock and date for the dashboard. */
@Composable
private fun ClockCard() {
    val now by produceState(java.util.Date()) {
        while (true) {
            value = java.util.Date()
            kotlinx.coroutines.delay(10_000)
        }
    }
    val timeFormat = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    val dateFormat = remember { java.text.SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }
    val half = LocalHalfCard.current
    Card {
        Text(timeFormat.format(now), color = Color.White, fontSize = if (half) 40.sp else 72.sp, fontWeight = FontWeight.Light)
        Text(dateFormat.format(now), color = Color.White.copy(alpha = 0.7f), fontSize = if (half) 15.sp else 20.sp, maxLines = 1)
    }
}

/** Big round buttons for the people you call from the car. One tap dials (or opens the dialer, see settings). */
@Composable
private fun CallsCard(contacts: List<CallContact>, direct: Boolean, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    fun call(contact: CallContact) {
        val uri = Uri.parse("tel:" + Uri.encode(contact.number))
        val permitted = context.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val action = if (direct && permitted) Intent.ACTION_CALL else Intent.ACTION_DIAL
        runCatching { context.startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    Card {
        CardTitle("📞 Call")
        if (contacts.isEmpty()) {
            Text(
                "＋ Choose people to call",
                color = Accent,
                fontSize = 18.sp,
                modifier = Modifier.clickable(onClick = onOpenSettings).padding(vertical = 14.dp),
            )
        }
        val half = LocalHalfCard.current
        val perRow = tilesPerRow()
        contacts.chunked(perRow).forEach { rowContacts ->
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowContacts.forEach { contact ->
                    Column(
                        Modifier
                            .weight(1f)
                            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                            .clickable { call(contact) }
                            .padding(horizontal = 4.dp, vertical = if (half) 10.dp else 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(if (half) 44.dp else 56.dp).background(Color(0xFF2E7D4F), CircleShape), contentAlignment = Alignment.Center) {
                            Text(
                                contact.name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "📞",
                                color = Color.White,
                                fontSize = if (half) 20.sp else 26.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(contact.name, color = Color.White, fontSize = if (half) 13.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(perRow - rowContacts.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}


/** The latest notifications, big enough to read at a glance: tap to open, ✕ to clear, "Clear all" for the lot. */
@Composable
private fun NotificationsCard(items: List<NotificationItem>, connected: Boolean, count: Int, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val half = LocalHalfCard.current
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (LocalCardTitleShown.current) {
                CardTitle(if (items.isEmpty()) "Notifications" else "Notifications · ${items.size}", Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (items.isNotEmpty()) {
                Text(
                    "Clear all",
                    color = Accent,
                    fontSize = if (half) 13.sp else 15.sp,
                    modifier = Modifier.clickable { items.forEach { NotificationStore.dismiss(it.key) } }.padding(8.dp),
                )
            }
        }
        if (!connected) {
            Text(
                "Turn on notification access →",
                color = Accent,
                fontSize = 18.sp,
                modifier = Modifier.clickable(onClick = onOpenSettings).padding(vertical = 10.dp),
            )
        } else if (items.isEmpty()) {
            Text("No notifications", color = Color.White.copy(alpha = 0.6f), fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
        items.take(count).forEach { item ->
            key(item.key) {
                Row(
                    Modifier.fillMaxWidth().clickable { openNotification(context, item) }.padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        if (item.title.isNotBlank()) {
                            Text(item.title, color = Color.White, fontSize = if (half) 16.sp else 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (item.text.isNotBlank()) {
                            Text(item.text, color = Color.White.copy(alpha = 0.75f), fontSize = if (half) 13.sp else 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(
                        "✕",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = if (half) 16.sp else 20.sp,
                        modifier = Modifier.clickable { NotificationStore.dismiss(item.key) }.padding(if (half) 10.dp else 14.dp),
                    )
                }
            }
        }
    }
}

/**
 * Speed from the GPS only (no maps, no internet): the big number, an optional arc gauge and a small line with the
 * session's top speed and average. The GPS is read only while this is on screen with the app in the foreground; it
 * is switched off after two minutes standing still and comes back on movement or when the launcher is reopened.
 */
@Composable
private fun DeciderDieCard(viewModel: LauncherViewModel, dieMode: String) {
    val haptics = LocalHapticFeedback.current
    val half = LocalHalfCard.current
    val mode = DieMode.fromKey(dieMode)
    var roll by remember { mutableStateOf<Int?>(null) }
    var shown by remember { mutableStateOf<String?>(null) }
    var rolling by remember { mutableStateOf(false) }
    var trigger by remember { mutableIntStateOf(0) }
    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    // A mode change clears the old result: a d20 "17" must not sit under the coin label.
    LaunchedEffect(mode) { roll = null; shown = null; rolling = false }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        val result = mode.roll()
        rolling = true
        val tumble = launch {
            spin.snapTo(0f)
            spin.animateTo(720f, androidx.compose.animation.core.tween(650, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
        // Faces flick past while it tumbles, then the real result lands.
        repeat(8) { shown = mode.face(mode.roll()); kotlinx.coroutines.delay(70) }
        tumble.join()
        roll = result
        shown = mode.face(result)
        rolling = false
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scale.snapTo(1.25f)
        scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 300f))
    }
    val accent = Accent
    // The gestures live on a node INSIDE the card: Card() has an inner tap-consuming interceptor, and pointer input
    // goes deepest-node-first, so a detector on the Card modifier would be starved of every tap.
    Card {
      Column(
        Modifier.fillMaxWidth().pointerInput(mode) {
            detectTapGestures(
                onTap = { trigger++ },
                onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.update { it.copy(carDieMode = mode.next().key) }
                },
            )
        },
      ) {
        CardTitle("🎲 Decider · ${mode.label}")
        Box(Modifier.fillMaxWidth().padding(vertical = if (half) 4.dp else 12.dp), contentAlignment = Alignment.Center) {
            val text = shown
            val big = mode == DieMode.COIN
            Text(
                text ?: "Tap to roll",
                color = if (text == null) Color.White.copy(alpha = 0.6f) else if (rolling) Color.White.copy(alpha = 0.8f) else accent,
                fontSize = when {
                    text == null -> if (half) 20.sp else 32.sp
                    big -> if (half) 40.sp else 72.sp
                    else -> if (half) 72.sp else 140.sp
                },
                fontWeight = FontWeight.Light, maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    rotationZ = if (rolling) spin.value else 0f
                    scaleX = scale.value
                    scaleY = scale.value
                },
            )
        }
        Text("Hold to switch: coin · d6 · d20", color = Color.White.copy(alpha = 0.5f), fontSize = if (half) 11.sp else 14.sp)
      }
    }
}

@Composable
private fun SpeedometerCard(mph: Boolean, showGauge: Boolean, max: Int) {
    val context = LocalContext.current
    val half = LocalHalfCard.current
    var permitted by remember { mutableStateOf(context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    var resumed by remember { mutableStateOf(true) }
    var asleep by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf(SpeedSession()) }
    var still by remember { mutableStateOf(StillTimer()) }

    // Foreground only, and look at the permission again when we come back (it can be revoked in system settings).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    asleep = false
                    still = StillTimer()
                    permitted = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val active = permitted && resumed && !asleep
    TrackLocation(
        enabled = active,
        minDistanceM = 0f,
        intervalMs = 1_000L,
        providers = listOf(android.location.LocationManager.GPS_PROVIDER),
        // The session only lives as long as the updates do.
        onStop = { session = SpeedSession(); still = StillTimer() },
    ) { location ->
        val speed = if (location.hasSpeed()) location.speed else 0f
        session = session.with(speed)
        still = still.onFix(speed, System.currentTimeMillis())
        if (still.shouldPause(System.currentTimeMillis())) asleep = true
    }
    // Asleep: a significant-motion sensor (when the phone has one) wakes the GPS up again.
    DisposableEffect(asleep) {
        val sensors = context.getSystemService(android.hardware.SensorManager::class.java)
        val motion = sensors?.getDefaultSensor(android.hardware.Sensor.TYPE_SIGNIFICANT_MOTION)
        val listener = object : android.hardware.TriggerEventListener() {
            override fun onTrigger(event: android.hardware.TriggerEvent?) {
                still = StillTimer()
                asleep = false
            }
        }
        if (asleep && sensors != null && motion != null) runCatching { sensors.requestTriggerSensor(listener, motion) }
        onDispose { if (sensors != null && motion != null) runCatching { sensors.cancelTriggerSensor(listener, motion) } }
    }

    val ask = rememberPermissionAsk { granted ->
        permitted = granted
    }
    val accent = Accent
    val unit = SpeedUnit.label(mph)
    Card {
        CardTitle("🚗 Speed")
        if (!permitted) {
            val denied = ask.isPermanentlyDenied(android.Manifest.permission.ACCESS_FINE_LOCATION)
            Text(
                if (denied) "⚙ Location was denied. Tap to open Settings and allow precise location" else "＋ Allow precise location to show your speed",
                color = accent, fontSize = if (half) 15.sp else 18.sp,
                modifier = Modifier.clickable { ask.launch(android.Manifest.permission.ACCESS_FINE_LOCATION) }.padding(vertical = 10.dp),
            )
        } else {
            val speed = if (asleep) 0f else session.speedMs
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text(
                    SpeedUnit.display(speed, mph).toString(),
                    color = Color.White, fontSize = if (half) 64.sp else 120.sp, fontWeight = FontWeight.Light, maxLines = 1,
                )
                Text(unit, color = Color.White.copy(alpha = 0.7f), fontSize = if (half) 14.sp else 24.sp, modifier = Modifier.padding(start = 8.dp, bottom = if (half) 12.dp else 22.dp))
            }
            if (showGauge) {
                val fraction = SpeedoGauge.fraction(speed, mph, max)
                Canvas(Modifier.fillMaxWidth().height(if (half) 8.dp else 14.dp).padding(top = 2.dp)) {
                    val stroke = size.height
                    val cap = androidx.compose.ui.graphics.StrokeCap.Round
                    val y = size.height / 2f
                    drawLine(Color.White.copy(alpha = 0.15f), androidx.compose.ui.geometry.Offset(stroke / 2f, y), androidx.compose.ui.geometry.Offset(size.width - stroke / 2f, y), strokeWidth = stroke, cap = cap)
                    if (fraction > 0f) {
                        val end = stroke / 2f + (size.width - stroke) * fraction
                        drawLine(accent, androidx.compose.ui.geometry.Offset(stroke / 2f, y), androidx.compose.ui.geometry.Offset(end, y), strokeWidth = stroke, cap = cap)
                    }
                }
            }
            Text(
                if (asleep) "Paused while standing still" else if (session.hasData) {
                    "Top ${SpeedUnit.display(session.topMs, mph)} · Avg ${SpeedUnit.display(session.averageMs, mph)} $unit"
                } else "Waiting for GPS…",
                color = Color.White.copy(alpha = 0.6f), fontSize = if (half) 12.sp else 15.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * Up to four big preset tiles that play a pinned public radio stream. The player lives in [com.rubenrups.launcher.RadioService]
 * (so the radio keeps playing with the screen off); this card only talks to its media session while it is on screen,
 * and lets go of it when the launcher is stopped. Tap a tile to play, tap the playing tile to stop; one stream at a time.
 */
@Composable
private fun RadioCard(settings: LauncherSettings) {
    val context = LocalContext.current
    val half = LocalHalfCard.current
    val accent = Accent
    val presets = settings.carRadioPresets
    var controller by remember { mutableStateOf<androidx.media3.session.MediaController?>(null) }
    var active by remember { mutableStateOf<Int?>(null) }
    var nowTitle by remember { mutableStateOf<CharSequence?>(null) }
    var nowArtist by remember { mutableStateOf<CharSequence?>(null) }
    var failed by remember { mutableStateOf<Int?>(null) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var future: com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.MediaController>? = null
        var listening: androidx.media3.session.MediaController? = null
        fun sync(player: androidx.media3.common.Player) {
            val index = player.currentMediaItem?.mediaId?.removePrefix("radio-")?.toIntOrNull()
            val playing = player.playWhenReady && player.playbackState != androidx.media3.common.Player.STATE_IDLE &&
                player.playbackState != androidx.media3.common.Player.STATE_ENDED
            active = if (playing) index else null
            nowTitle = player.mediaMetadata.title
            nowArtist = player.mediaMetadata.artist
        }
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onEvents(player: androidx.media3.common.Player, events: androidx.media3.common.Player.Events) = sync(player)

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                failed = listening?.currentMediaItem?.mediaId?.removePrefix("radio-")?.toIntOrNull()
            }
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> if (future == null) {
                    val token = androidx.media3.session.SessionToken(context, android.content.ComponentName(context, com.rubenrups.launcher.RadioService::class.java))
                    val f = androidx.media3.session.MediaController.Builder(context, token).buildAsync()
                    future = f
                    f.addListener({
                        val c = runCatching { f.get() }.getOrNull() ?: return@addListener
                        c.addListener(listener)
                        listening = c
                        controller = c
                        sync(c)
                    }, androidx.core.content.ContextCompat.getMainExecutor(context))
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    listening?.removeListener(listener)
                    future?.let { androidx.media3.session.MediaController.releaseFuture(it) }
                    future = null
                    listening = null
                    controller = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            listening?.removeListener(listener)
            future?.let { androidx.media3.session.MediaController.releaseFuture(it) }
            controller = null
        }
    }

    // The media notification needs this on Android 13+; playing works without it, so a refusal is not an error.
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    var asked by remember { mutableStateOf(false) }

    fun tap(index: Int) {
        val c = controller ?: return
        failed = null
        val target = RadioPresets.tapTarget(active, index)
        if (target == null) {
            c.stop()
            c.clearMediaItems()
            return
        }
        val preset = presets.getOrNull(target)?.takeIf { it.playable } ?: return
        if (Build.VERSION.SDK_INT >= 33 && !asked &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            asked = true
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val label = RadioPresets.displayLabel(preset, target)
        // Replacing the item is what stops the previous stream: the one player only ever holds one.
        c.setMediaItem(
            androidx.media3.common.MediaItem.Builder()
                .setMediaId("radio-$target")
                .setUri(preset.url.trim())
                .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(label).build())
                .build(),
        )
        c.prepare()
        c.play()
    }

    Card {
        Text("📻 Radio", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        val shown = presets.withIndex().filter { (_, p) -> p.playable || p.label.isNotBlank() }
        val tileHeight = if (half) 64.dp else 96.dp
        shown.chunked(2).forEach { rowTiles ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTiles.forEach { (index, preset) ->
                    val on = active == index
                    val label = RadioPresets.displayLabel(preset, index)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(tileHeight)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) accent else Color.White.copy(alpha = 0.1f))
                            .clickable(enabled = preset.playable) { tap(index) }
                            .semantics { contentDescription = if (on) "$label, playing. Tap to stop" else "$label. Tap to play" }
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (on) "■" else "▶", color = if (on) Color.Black else Color.White.copy(alpha = 0.7f), fontSize = if (half) 14.sp else 20.sp)
                            Text(
                                label,
                                color = if (on) Color.Black else Color.White,
                                fontSize = if (half) 16.sp else 24.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                // An odd tile out keeps its width, not the whole row.
                if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        val activePreset = active?.let { presets.getOrNull(it) }
        val line = when {
            failed != null -> "Can't play ${presets.getOrNull(failed!!)?.let { RadioPresets.displayLabel(it, failed!!) } ?: "this stream"}"
            activePreset != null -> RadioPresets.nowPlaying(nowTitle, nowArtist, RadioPresets.displayLabel(activePreset, active!!))
            else -> "Tap a station to listen"
        }
        Text(
            line,
            color = Color.White.copy(alpha = if (activePreset != null) 0.9f else 0.6f),
            fontSize = if (half) 14.sp else 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/**
 * The latest Google Maps road warning as one big line in an amber (red for something on the road) strip. Tapping opens
 * Maps. It silently appears and goes away with the notification; it makes no sound or vibration of its own.
 */
@Composable
private fun RoadWarningCard(item: NotificationItem) {
    val context = LocalContext.current
    val half = LocalHalfCard.current
    val tone = if (RoadWarning.isSevere(item)) Color(0xFFFF5252) else Color(0xFFFFB300)
    Row(
        Modifier
            .fillMaxWidth()
            .background(tone.copy(alpha = 0.18f), CardShape)
            .border(2.dp, tone, CardShape)
            .clickable {
                val opened = item.contentIntent?.sendAllowingLaunch(context) == true
                if (!opened) {
                    context.packageManager.getLaunchIntentForPackage(item.packageName)?.let {
                        runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }
            .padding(horizontal = if (half) 12.dp else 16.dp, vertical = if (half) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("⚠", color = tone, fontSize = if (half) 26.sp else 40.sp, modifier = Modifier.padding(end = 12.dp))
        Text(
            RoadWarning.line(item),
            color = Color.White, fontSize = if (half) 18.sp else 30.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
    }
}

/** One thin line, "Arrival 17:42 - +6 min", from the Google Maps notification. Late arrivals use the accent colour. */
@Composable
private fun EtaStrip(eta: NavEta) {
    val half = LocalHalfCard.current
    Text(
        eta.line(),
        color = if (eta.delayMin > 0) Accent else Color.White,
        fontSize = if (half) 18.sp else 28.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.08f), CardShape).padding(horizontal = 16.dp, vertical = if (half) 8.dp else 10.dp),
    )
}
