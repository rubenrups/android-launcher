package com.rubenrups.launcher.ui

import com.rubenrups.launcher.R
import androidx.compose.ui.res.stringResource
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.net.Uri
import android.media.session.MediaController
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.TextButton
import com.rubenrups.launcher.data.HomeCards
import com.rubenrups.launcher.data.UpdateInfo
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubenrups.launcher.DashboardEdge
import com.rubenrups.launcher.LauncherViewModel
import com.rubenrups.launcher.data.AgendaEvent
import com.rubenrups.launcher.data.AppEntry
import com.rubenrups.launcher.data.CalendarReader
import com.rubenrups.launcher.data.AppInfo
import com.rubenrups.launcher.data.Entry
import com.rubenrups.launcher.data.FolderEntry
import com.rubenrups.launcher.data.LauncherSettings
import com.rubenrups.launcher.data.NextEvent
import com.rubenrups.launcher.data.GestureActions
import com.rubenrups.launcher.data.HeaderItems
import com.rubenrups.launcher.data.HomeRecentsAlign
import com.rubenrups.launcher.data.UpdateState
import com.rubenrups.launcher.data.appSections
import com.rubenrups.launcher.data.VirtualApps
import com.rubenrups.launcher.expandNotificationShade
import com.rubenrups.launcher.notifications.MediaState
import com.rubenrups.launcher.notifications.mediaContextLine
import com.rubenrups.launcher.notifications.NotificationItem
import com.rubenrups.launcher.notifications.NotificationStore
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SWIPE_THRESHOLD_PX = 120f

/** Rows of favourites that always stay visible, however much sits above them. */
private const val MIN_FAVOURITE_ROWS = 3

/** A swipe shorter than this shows no label yet, so ordinary taps and scrolls stay uncluttered. */
private const val HINT_START_PX = 24f

private enum class SwipeDir { UP, DOWN, LEFT, RIGHT }

/** The label shown while swiping: what will happen, how far along the swipe is, and whether releasing now triggers it. */
private data class SwipeHint(val text: String, val dir: SwipeDir, val progress: Float, val armed: Boolean)

/** The most the home content leans during a swipe, in pixels. */
private const val PULL_MAX_PX = 160f

/**
 * The screen has no side margin of its own, so favourite rows can be tappable edge to edge.
 * Everything else (clock, cards, hints) applies this margin itself.
 */
private val SidePadding = Modifier.padding(horizontal = 24.dp)

/** The colour of text drawn straight on the wallpaper: white, or near-black on a light wallpaper (optional). */
internal val LocalHomeInk = compositionLocalOf { Color.White }
private val DarkInk = Color(0xFF14181B)

/** Soft shadow so white text stays readable on bright wallpapers. */
private val HomeTextStyle = TextStyle(
    shadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 2f), blurRadius = 8f),
)

@Composable
fun HomeScreen(
    viewModel: LauncherViewModel,
    onOpenDrawer: (focusSearch: Boolean) -> Unit,
    onDrawerDrag: (upPx: Float) -> Unit,
    onDrawerRelease: (open: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val drawerOpen by viewModel.drawerOpen.collectAsStateWithLifecycle()
    val settingsOpen by viewModel.settingsOpen.collectAsStateWithLifecycle()
    val dashboardOpen by viewModel.dashboardOpen.collectAsStateWithLifecycle()
    // Dark ink only while the bare wallpaper is showing; the drawer, settings and dashboard are dark overlays.
    val darkInk = rememberLightWallpaper(settings.adaptiveText) && !drawerOpen && !settingsOpen && !dashboardOpen
    val view = LocalView.current
    SideEffect {
        // Status and navigation bar icons are drawn by the system: flip them with the text.
        view.context.findActivity()?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = darkInk
            controller.isAppearanceLightNavigationBars = darkInk
        }
    }
    CompositionLocalProvider(LocalHomeInk provides if (darkInk) DarkInk else Color.White) {
        HomeContent(viewModel, onOpenDrawer, onDrawerDrag, onDrawerRelease, onOpenSettings)
    }
}

@Composable
private fun HomeContent(
    viewModel: LauncherViewModel,
    onOpenDrawer: (focusSearch: Boolean) -> Unit,
    onDrawerDrag: (upPx: Float) -> Unit,
    onDrawerRelease: (open: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    // The home screen sees the settings with the active context profile laid over them.
    val settings by viewModel.effectiveSettings.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val notifications by NotificationStore.notifications.collectAsStateWithLifecycle()
    val media by NotificationStore.media.collectAsStateWithLifecycle()
    val listenerConnected by NotificationStore.listenerConnected.collectAsStateWithLifecycle()
    val navigation by NotificationStore.navigation.collectAsStateWithLifecycle()
    val glucose by viewModel.glucose.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val allApps by viewModel.visibleApps.collectAsStateWithLifecycle()
    val focusActive by viewModel.focusActive.collectAsStateWithLifecycle()
    val badgeCounts = remember(notifications) { notifications.groupingBy { it.packageName }.eachCount() }
    var editMode by remember { mutableStateOf(false) }
    // Where a long-press landed; non-null while the home-screen menu is showing.
    var homeMenuAt by remember { mutableStateOf<Offset?>(null) }
    var addMenuOpen by remember { mutableStateOf(false) }
    val listScroll = rememberScrollState()
    val pageScroll = rememberScrollState()
    val favouriteKeys = remember(favourites) { favourites.mapTo(HashSet()) { it.key } }
    val weather = rememberWeather(settings.showWeather, settings.weatherCity, settings.weatherFahrenheit)
    val nextEvent = rememberNextEvent(settings.showCalendar)
    val agenda = rememberAgenda(settings.showAgenda, settings.agendaCount, settings.agendaAllDay)
    var showWidgetPicker by remember { mutableStateOf(false) }
    var notesFor by remember { mutableStateOf<UpdateInfo?>(null) }

    val haptics = LocalHapticFeedback.current
    // The content leans after the finger during a configured swipe and springs back, so a swipe visibly "does something".
    var pullX by remember { mutableFloatStateOf(0f) }
    var pullY by remember { mutableFloatStateOf(0f) }
    var pulling by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<SwipeHint?>(null) }
    val shownPullX by animateFloatAsState(pullX, if (pulling) snap() else spring(dampingRatio = 0.55f, stiffness = 300f), label = "pullX")
    val shownPullY by animateFloatAsState(pullY, if (pulling) snap() else spring(dampingRatio = 0.55f, stiffness = 300f), label = "pullY")

    val currentSettings by rememberUpdatedState(settings)
    val currentOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val currentDrawerDrag by rememberUpdatedState(onDrawerDrag)
    val currentDrawerRelease by rememberUpdatedState(onDrawerRelease)
    // One place that runs a gesture action; the home menu opens where the finger was.
    val runGesture: (String, Offset, DashboardEdge) -> Unit = { action, at, edge ->
        when (action) {
            GestureActions.NONE -> Unit
            GestureActions.DRAWER -> currentOpenDrawer(false)
            GestureActions.SEARCH -> currentOpenDrawer(true)
            GestureActions.NOTIFICATIONS -> expandNotificationShade(context)
            GestureActions.MENU -> homeMenuAt = at
            else -> viewModel.launchByKey(action, edge)
        }
    }

    // One row of icons, or two (recent and most used) when both are wanted.
    val homeRecentRows = remember(allApps, settings.recents, settings.usage, settings.showHomeRecents, settings.homeRecentsCount, settings.homeRecentsSource, settings.mostUsedWindow) {
        if (!settings.showHomeRecents) emptyList() else {
            val byKey = allApps.associateBy { it.key }
            settings.appSections(settings.homeRecentsSource, settings.homeRecentsCount) { it in byKey }
                .map { (_, keys) -> keys.mapNotNull { byKey[it] } }
        }
    }
    // Room the icon row takes at the bottom, so the favourites and the clock section stop above it.
    // A search bar along the bottom takes the whole width, so everything else stops above it.
    val searchBarReserve = if (settings.showSearchButton && settings.searchButtonStyle == "bar") (settings.searchButtonSizeDp + 24).dp else 0.dp
    val recentsSideBySide = recentRowsSideBySide(
        settings, homeRecentRows,
        landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE,
        screenWidthDp = LocalConfiguration.current.screenWidthDp,
    )
    val recentsReserve = (
        if (homeRecentRows.isEmpty()) 0.dp else {
            val heights = homeRecentRows.map { apps -> homeRecentsRowHeight(settings) * homeRecentsRowCount(settings, apps.size) }
            // Side by side they share the height of the taller one; stacked they add up.
            (if (recentsSideBySide) heights.maxOf { it.value }.dp else heights.fold(0.dp) { total, h -> total + h }) +
                settings.homeRecentsBottomDp.dp
        }
        ) + searchBarReserve

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The favourites always keep room for a few rows; everything above them (clock, notifications, media,
        // widgets) gets the rest and scrolls if it is taller, instead of squeezing the favourites away.
        val tileLayout = settings.favouritesLayout != "list" && !editMode
        val rowHeightForMin = if (tileLayout) {
            (settings.favouritesIconDp + 12 + (if (settings.favouritesLayout == "grid" && settings.favouritesGridLabels) 18 else 0)).dp
        } else {
            (settings.favouriteTextSp * 1.5f).dp + 14.dp
        }
        val landscapeNow = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val favouriteRows = if (favourites.isEmpty()) 1 else {
            val rows = when {
                tileLayout && settings.favouritesLayout == "grid" -> (favourites.size + settings.favouritesGridColumns - 1) / settings.favouritesGridColumns
                tileLayout -> favourites.size
                landscapeNow && settings.twoColumnsLandscape -> (favourites.size + 1) / 2
                else -> favourites.size
            }
            // A landscape screen is short: keep room for one row only, so the clock, notifications and media get the rest.
            rows.coerceIn(1, if (landscapeNow) 1 else MIN_FAVOURITE_ROWS)
        }
        val bars = launcherInsets().asPaddingValues()
        val topSectionMax = (maxHeight - bars.calculateTopPadding() - bars.calculateBottomPadding() - 32.dp -
            rowHeightForMin * favouriteRows - 16.dp - recentsReserve).coerceAtLeast(120.dp)
        val topScroll = rememberScrollState()
        // A scrolling section swallows the swipe before the detector below sees it. Whatever the scroll cannot use
        // (it is already at the top or the end) is passed up here, so the swipe actions work on a full page too:
        // swipe up follows the finger when it opens the drawer, and any swipe up or down runs its action on release.
        val middle = Offset(constraints.maxWidth / 2f, constraints.maxHeight / 2f)
        val currentMiddle by rememberUpdatedState(middle)
        val overscroll = remember {
            object : NestedScrollConnection {
                /** Leftover finger travel: negative = up past the end, positive = down past the top. */
                var over = 0f

                private fun followDrawer() {
                    if (currentSettings.swipeUp == GestureActions.DRAWER) currentDrawerDrag(maxOf(-over, 0f))
                }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (over == 0f || available.y * over >= 0f) return Offset.Zero
                    val back = if (over < 0f) minOf(-over, available.y) else maxOf(-over, available.y)
                    over += back
                    followDrawer()
                    return Offset(0f, back)
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                    over += available.y
                    followDrawer()
                    return Offset(0f, available.y)
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    val travelled = over
                    over = 0f
                    if (travelled == 0f) return Velocity.Zero
                    val up = travelled < 0f
                    val action = if (up) currentSettings.swipeUp else currentSettings.swipeDown
                    val longEnough = abs(travelled) > SWIPE_THRESHOLD_PX
                    if (up && action == GestureActions.DRAWER) {
                        currentDrawerRelease(longEnough)
                    } else if (longEnough && action.isNotBlank()) {
                        runGesture(action, currentMiddle, if (up) DashboardEdge.BOTTOM else DashboardEdge.TOP)
                    }
                    return Velocity.Zero
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(launcherInsets())
                .nestedScroll(overscroll)
                // Taps and a hold on empty space run the actions set in settings (child rows consume their own presses).
                .multiTap(
                    enabled = !editMode,
                    maxTaps = {
                        val s = currentSettings
                        if (s.tripleTapAction.isNotBlank()) 3 else if (s.doubleTapAction.isNotBlank()) 2 else 1
                    },
                    onLongPress = { at -> runGesture(currentSettings.holdAction, at, DashboardEdge.NONE) },
                    onTaps = { count, at ->
                        val action = when (count) {
                            2 -> currentSettings.doubleTapAction
                            3 -> currentSettings.tripleTapAction
                            else -> ""
                        }
                        if (action.isNotBlank()) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            runGesture(action, at, DashboardEdge.NONE)
                        }
                    },
                )
                // Each direction runs the action chosen in settings. When swipe-up is the drawer, it follows the finger.
                .pointerInput(editMode) {
                    if (editMode) return@pointerInput
                    var dx = 0f
                    var dy = 0f
                    var crossed = false
                    fun settle() {
                        pulling = false
                        pullX = 0f
                        pullY = 0f
                        crossed = false
                        hint = null
                    }
                    fun directionOf(horizontalBias: Float): SwipeDir =
                        if (abs(dy) > abs(dx) * horizontalBias) {
                            if (dy < 0f) SwipeDir.UP else SwipeDir.DOWN
                        } else {
                            if (dx < 0f) SwipeDir.LEFT else SwipeDir.RIGHT
                        }
                    fun actionFor(dir: SwipeDir): String = with(currentSettings) {
                        when (dir) {
                            SwipeDir.UP -> swipeUp
                            SwipeDir.DOWN -> swipeDown
                            SwipeDir.LEFT -> swipeLeftApp
                            SwipeDir.RIGHT -> swipeRightApp
                        }
                    }
                    fun distanceOf(dir: SwipeDir) = if (dir == SwipeDir.UP || dir == SwipeDir.DOWN) abs(dy) else abs(dx)
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f; crossed = false; pulling = true },
                        onDrag = { _, amount ->
                            dx += amount.x
                            dy += amount.y
                            val dir = directionOf(1f)
                            val action = actionFor(dir)
                            val drawerFollowsFinger = dir == SwipeDir.UP && action == GestureActions.DRAWER
                            if (drawerFollowsFinger) currentDrawerDrag(-dy)
                            val active = action.isNotBlank() && !drawerFollowsFinger
                            val distance = distanceOf(dir)
                            val horizontal = dir == SwipeDir.LEFT || dir == SwipeDir.RIGHT
                            pullX = if (active && horizontal) (dx * 0.35f).coerceIn(-PULL_MAX_PX, PULL_MAX_PX) else 0f
                            pullY = if (active && !horizontal) (dy * 0.25f).coerceIn(-PULL_MAX_PX, PULL_MAX_PX) else 0f
                            // A tick, and a firmer label, the moment the swipe is long enough to count.
                            val past = active && distance > SWIPE_THRESHOLD_PX
                            if (past && !crossed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            crossed = past
                            hint = if (active && distance > HINT_START_PX) {
                                viewModel.actionHint(action)?.let {
                                    SwipeHint(it, dir, (distance / SWIPE_THRESHOLD_PX).coerceIn(0f, 1f), past)
                                }
                            } else {
                                null
                            }
                        },
                        onDragEnd = {
                            settle()
                            val clearlyVertical = abs(dy) > abs(dx) * 1.2f
                            val clearlyHorizontal = abs(dx) > abs(dy) * 1.2f
                            if (!clearlyVertical && !clearlyHorizontal) {
                                currentDrawerRelease(false)
                                return@detectDragGestures
                            }
                            val dir = directionOf(1.2f)
                            val action = actionFor(dir)
                            val longEnough = distanceOf(dir) > SWIPE_THRESHOLD_PX
                            if (dir == SwipeDir.UP && action == GestureActions.DRAWER) {
                                currentDrawerRelease(longEnough)
                            } else {
                                currentDrawerRelease(false)
                                if (longEnough && action.isNotBlank()) {
                                    val edge = when (dir) {
                                        SwipeDir.LEFT -> DashboardEdge.RIGHT
                                        SwipeDir.RIGHT -> DashboardEdge.LEFT
                                        SwipeDir.DOWN -> DashboardEdge.TOP
                                        SwipeDir.UP -> DashboardEdge.BOTTOM
                                    }
                                    runGesture(action, Offset(size.width / 2f, size.height / 2f), edge)
                                }
                            }
                        },
                        onDragCancel = { settle(); currentDrawerRelease(false) },
                    )
                }
                .graphicsLayer {
                    translationX = shownPullX
                    translationY = shownPullY
                    alpha = 1f - (abs(shownPullX) / (PULL_MAX_PX * 4f)).coerceIn(0f, 0.4f)
                }
                .padding(top = 16.dp, bottom = 16.dp + recentsReserve)
                // One scrolling page: the whole column moves, so nothing is squeezed into a small area of its own.
                .then(if (settings.homeScrollAsOne) Modifier.verticalScroll(pageScroll, enabled = !editMode && pageScroll.maxValue > 0) else Modifier),
            horizontalAlignment = if (settings.alignEnd) Alignment.End else Alignment.Start,
        ) {
            // The notification list can sit in four places (see settings), so it is built once and placed below.
            val notificationsBlock: @Composable () -> Unit = {
                if (settings.showNotifications) {
                    if (!listenerConnected) Box(SidePadding) { EnableNotificationsPrompt() }
                    Box(SidePadding.fillMaxWidth()) {
                        NotificationList(notifications.take(settings.notificationsCount), settings.notificationsStyle, settings.notificationsOpacity)
                    }
                }
            }
            // In landscape there is room beside the clock, so the media card moves up next to it.
            val landscape = landscapeNow
            Column(
                if (settings.homeScrollAsOne) Modifier else Modifier.heightIn(max = topSectionMax).verticalScroll(topScroll, enabled = topScroll.maxValue > 0),
                horizontalAlignment = if (settings.alignEnd) Alignment.End else Alignment.Start,
            ) {
            val mediaState = if (settings.showMedia && !(settings.mediaHideWhenPaused && media?.isPlaying == false)) media else null
            val glucoseLine: @Composable () -> Unit = {
                if (settings.glucoseEnabled) {
                    GlucoseChip(glucose, settings, LocalHomeInk.current) { viewModel.openGlucoseApp() }
                }
            }
            val mediaBesideClock = landscape && settings.showClock && mediaState != null
            if (settings.showClock) {
                if (mediaBesideClock) {
                    Row(
                        SidePadding.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        // Both halves get a share of the width: a clock that fills the row would leave the media card none.
                        val clock: @Composable () -> Unit = {
                            Box(Modifier.weight(1f)) { Clock(settings, weather, nextEvent, glucoseLine) }
                        }
                        val card: @Composable () -> Unit = {
                            mediaState?.let { MediaCard(it, settings, Modifier.weight(1f)) }
                        }
                        // Keep the clock on the side the list is aligned to.
                        if (settings.alignEnd) { card(); clock() } else { clock(); card() }
                    }
                } else {
                    Box(SidePadding) { Clock(settings, weather, nextEvent, glucoseLine) }
                }
                Spacer(Modifier.height(16.dp))
            }
            if (settings.showAgenda && agenda.isNotEmpty()) {
                AgendaList(agenda, SidePadding)
                Spacer(Modifier.height(12.dp))
            }
            if (settings.showNavigation) {
                navigation?.let { Box(SidePadding.fillMaxWidth()) { NavigationCard(it) }; Spacer(Modifier.height(8.dp)) }
            }
            if (focusActive) {
                Text(
                    stringResource(R.string.home_screen_focus_mode_is_on_tap),
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = SidePadding
                        .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                        .clickable { viewModel.pauseFocus(60) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
            UpdateChip(
                updateState,
                settings.dismissedUpdate,
                onInstall = viewModel::installUpdate,
                onDismiss = viewModel::dismissUpdate,
                onShowNotes = { notesFor = it },
            )
            if (settings.notificationsPlacement == "top") notificationsBlock()
            if (!mediaBesideClock) {
                mediaState?.let {
                    Box(SidePadding.fillMaxWidth()) { MediaCard(it, settings) }
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (settings.notificationsPlacement == "below_media") notificationsBlock()
            settings.homeCards.forEachIndexed { index, card ->
                key(card) {
                    // Hold a card for Move up / Move down / Remove, like a widget.
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        val cardModifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).onLongPressAbove { menuOpen = true }
                        when (card) {
                            HomeCards.CLOCK -> HomeClockCard(settings, cardModifier)
                            HomeCards.WEATHER -> HomeWeatherCard(
                                settings,
                                onOpenSettings = { viewModel.openSettings("HOME", "Home cards") },
                                modifier = cardModifier,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (index > 0) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_move_up)) }, onClick = {
                                    menuOpen = false
                                    viewModel.moveHomeCard(card, -1)
                                })
                            }
                            if (index < settings.homeCards.lastIndex) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_move_down)) }, onClick = {
                                    menuOpen = false
                                    viewModel.moveHomeCard(card, 1)
                                })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_remove_card)) }, onClick = {
                                menuOpen = false
                                viewModel.removeHomeCard(card)
                            })
                        }
                    }
                }
            }
            settings.widgetIds.forEachIndexed { index, id ->
                key(id) {
                    // Hold a widget for Move up / Move down / Remove.
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        WidgetView(
                            id,
                            viewModel.widgets,
                            Modifier.padding(horizontal = 24.dp, vertical = 4.dp).onLongPressAbove { menuOpen = true },
                        )
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (index > 0) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_move_up)) }, onClick = {
                                    menuOpen = false
                                    viewModel.moveWidget(id, -1)
                                })
                            }
                            if (index < settings.widgetIds.lastIndex) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_move_down)) }, onClick = {
                                    menuOpen = false
                                    viewModel.moveWidget(id, 1)
                                })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_remove_widget)) }, onClick = {
                                menuOpen = false
                                viewModel.removeWidget(id)
                            })
                        }
                    }
                }
            }
            if (settings.notificationsPlacement == "below_widgets") notificationsBlock()
            }

            // Top/bottom placement is its own setting, independent of left/right alignment.
            val favouritesContent: @Composable () -> Unit = {
                if (favourites.isEmpty()) {
                    Text(
                        stringResource(R.string.home_screen_swipe_up_and_long_press),
                        color = LocalHomeInk.current.copy(alpha = 0.7f),
                        fontSize = 16.sp,
                        style = HomeTextStyle,
                        textAlign = if (settings.alignEnd) TextAlign.End else TextAlign.Start,
                        modifier = SidePadding,
                    )
                } else {
                    FavouritesList(
                        favourites = favourites,
                        badgeCounts = badgeCounts,
                        settings = settings,
                        favouriteKeys = favouriteKeys,
                        viewModel = viewModel,
                        editMode = editMode,
                        onEditModeChange = { editMode = it },
                        // A top-anchored list can run under the floating search button; keep the last rows clear of it.
                        bottomPadding = if (!settings.anchorBottom && settings.showSearchButton && settings.searchButtonStyle != "bar") (settings.searchButtonSizeDp + 32).dp else 0.dp,
                        twoColumns = landscape && settings.twoColumnsLandscape,
                    )
                }
            }
            // Only intercept drags when the list actually overflows, so swipe-up still reaches the drawer.
            val scrollModifier = Modifier.verticalScroll(listScroll, enabled = !editMode && listScroll.maxValue > 0)

            if (settings.homeScrollAsOne) {
                // The page scrolls as a whole; pinned-to-the-bottom lists sit at the bottom while the page is short.
                if (settings.anchorBottom) Spacer(Modifier.weight(1f))
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = if (settings.alignEnd) Alignment.TopEnd else Alignment.TopStart,
                ) { favouritesContent() }
                if (settings.anchorBottom) Spacer(Modifier.height(8.dp))
            } else if (settings.anchorBottom) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = if (settings.alignEnd) Alignment.BottomEnd else Alignment.BottomStart,
                ) {
                    Box(scrollModifier) { favouritesContent() }
                }
                Spacer(Modifier.height(8.dp))
            } else {
                Box(Modifier.weight(1f, fill = false).then(scrollModifier)) { favouritesContent() }
            }
            if (settings.notificationsPlacement == "bottom") {
                Spacer(Modifier.height(8.dp))
                notificationsBlock()
            }
        }

        hint?.let { h ->
            val alignment = when (h.dir) {
                SwipeDir.LEFT -> Alignment.CenterEnd
                SwipeDir.RIGHT -> Alignment.CenterStart
                SwipeDir.UP -> Alignment.BottomCenter
                SwipeDir.DOWN -> Alignment.TopCenter
            }
            Text(
                h.text,
                color = if (h.armed) Color(0xFF14181B) else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(alignment)
                    .windowInsetsPadding(launcherInsets())
                    .padding(horizontal = 20.dp, vertical = if (h.dir == SwipeDir.UP) 96.dp else 24.dp)
                    .alpha(0.35f + 0.65f * h.progress)
                    .background(if (h.armed) Color.White else Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        notesFor?.let { info ->
            AlertDialog(
                onDismissRequest = { notesFor = null },
                title = { Text(stringResource(R.string.home_screen_what_s_new_in_build, info.build)) },
                text = { Text(info.notes, modifier = Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { notesFor = null; viewModel.installUpdate() }) { Text(stringResource(R.string.home_screen_install)) } },
                dismissButton = { TextButton(onClick = { notesFor = null }) { Text(stringResource(R.string.home_screen_later)) } },
            )
        }

        if (showWidgetPicker) WidgetPickerDialog(viewModel, onDismiss = { showWidgetPicker = false })

        homeMenuAt?.let { at ->
            // A zero-size anchor at the finger, so the menu pops up where you pressed.
            Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
                DropdownMenu(expanded = true, onDismissRequest = { homeMenuAt = null }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_settings)) }, onClick = {
                        homeMenuAt = null
                        onOpenSettings()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_add_to_home)) }, onClick = { addMenuOpen = true })
                    if (favourites.isNotEmpty()) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_reorder_favourites)) }, onClick = {
                            homeMenuAt = null
                            editMode = true
                        })
                    }
                    if (settings.focusApps.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(if (focusActive) "Pause focus mode (1 hour)" else "Start focus mode") },
                            onClick = {
                                homeMenuAt = null
                                if (focusActive) viewModel.pauseFocus(60) else viewModel.setFocusManual(true)
                            },
                        )
                    }
                    if (settings.profiles.isNotEmpty()) {
                        val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
                        DropdownMenuItem(
                            text = { Text("Switch profile" + (activeProfile?.let { " (${it.name})" } ?: "")) },
                            onClick = {
                                homeMenuAt = null
                                viewModel.cycleProfile()
                            },
                        )
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_car_mode)) }, onClick = {
                        homeMenuAt = null
                        viewModel.setDashboardOpen(true)
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_change_wallpaper)) }, onClick = {
                        homeMenuAt = null
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    })
                }
                if (addMenuOpen) {
                    // Nested from the same finger anchor; an outside tap closes the submenu and the menu with it.
                    val addEntries = HomeMenu.addEntries(
                        VirtualApps.all.map { it.key to it.label }, favouriteKeys, HomeCards.all, settings.homeCards,
                    )
                    DropdownMenu(expanded = true, onDismissRequest = { addMenuOpen = false; homeMenuAt = null }) {
                        addEntries.forEach { entry ->
                            DropdownMenuItem(text = { Text(entry.label) }, onClick = {
                                addMenuOpen = false
                                homeMenuAt = null
                                when (entry) {
                                    is AddToHomeEntry.Widget -> showWidgetPicker = true
                                    is AddToHomeEntry.Button -> VirtualApps.byKey(entry.key)?.let { viewModel.addFavourite(it) }
                                    is AddToHomeEntry.Card -> viewModel.addHomeCard(entry.key)
                                }
                            })
                        }
                        if (HomeMenu.isFull(addEntries)) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_home_is_full)) }, enabled = false, onClick = {})
                        }
                    }
                }
            }
        }

        if (homeRecentRows.isNotEmpty() && !editMode) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(launcherInsets())
                    .padding(bottom = settings.homeRecentsBottomDp.dp + searchBarReserve),
            ) {
                if (recentsSideBySide) {
                    Row(Modifier.fillMaxWidth()) {
                        homeRecentRows.forEachIndexed { index, apps ->
                            HomeRecentsRow(
                                apps = apps, viewModel = viewModel, settings = settings,
                                modifier = Modifier.weight(1f),
                                side = if (index == 0) RecentsSide.LEFT else RecentsSide.RIGHT,
                            )
                        }
                    }
                } else {
                    homeRecentRows.forEach { apps -> HomeRecentsRow(apps = apps, viewModel = viewModel, settings = settings) }
                }
            }
        }

        if (settings.showSearchButton && !editMode) {
            val bar = settings.searchButtonStyle == "bar"
            SearchButton(
                onClick = { onOpenDrawer(true) },
                style = settings.searchButtonStyle,
                sizeDp = settings.searchButtonSizeDp,
                opacity = settings.searchButtonOpacity,
                modifier = Modifier
                    .align(if (bar) Alignment.BottomCenter else if (searchButtonAtEnd(settings)) Alignment.BottomEnd else Alignment.BottomStart)
                    .windowInsetsPadding(launcherInsets())
                    .padding(24.dp),
            )
        }
    }
}

/** Whether the round / pill search button sits at the right: "auto" puts it in the corner opposite the favourites. */
private fun searchButtonAtEnd(settings: LauncherSettings) = when (settings.searchButtonPosition) {
    "left" -> false
    "right" -> true
    else -> !settings.alignEnd
}

/** How far (dp) other bottom items keep from the search button's side of the screen. */
private fun searchClearanceDp(settings: LauncherSettings): Int = when {
    !settings.showSearchButton || settings.searchButtonStyle == "bar" -> EDGE_PADDING_DP
    settings.searchButtonStyle == "pill" -> 24 + 140 + 16
    else -> 24 + settings.searchButtonSizeDp + 8
}

private const val SEARCH_BUTTON_CLEARANCE_DP = 88
private const val EDGE_PADDING_DP = 24

/** Which part of the bottom icon area a recent-apps row is: the whole of it, or the left or right half in landscape. */
private enum class RecentsSide { ALONE, LEFT, RIGHT }

/**
 * Whether the recent-apps rows (when there are two) go next to each other: only in landscape, when the setting is on and
 * both rows still fit in half the width. Otherwise they stack, as in portrait.
 */
private fun recentRowsSideBySide(settings: LauncherSettings, rows: List<List<AppInfo>>, landscape: Boolean, screenWidthDp: Int): Boolean {
    if (!landscape || !settings.homeRecentsSideBySide || rows.size != 2) return false
    val half = (screenWidthDp - 2 * EDGE_PADDING_DP - searchClearanceDp(settings)) / 2
    return rows.all { apps ->
        val slots = when {
            homeRecentsRowCount(settings, apps.size) == 2 -> (apps.size + 1) / 2
            settings.homeRecentsAlign == HomeRecentsAlign.SPREAD -> settings.homeRecentsCount
            else -> apps.size
        }
        slots * (settings.homeRecentsIconDp + 4) <= half
    }
}

private fun homeRecentsRowHeight(settings: LauncherSettings) = (settings.homeRecentsIconDp + 24).dp

private fun homeRecentsRowCount(settings: LauncherSettings, apps: Int) = if (settings.homeRecentsTwoRows && apps > 5) 2 else 1

/** The last launched apps as bare icons along the bottom of the home screen. */
@Composable
private fun HomeRecentsRow(
    apps: List<AppInfo>,
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    modifier: Modifier = Modifier,
    side: RecentsSide = RecentsSide.ALONE,
) {
    // Each icon fills its cell exactly, so the first one starts on the same left line as the favourites and the clock.
    val cell = settings.homeRecentsIconDp.dp
    // The search button floats in one bottom corner (the one opposite the favourites); keep the icons off it.
    val clear = searchClearanceDp(settings).dp
    val edge = EDGE_PADDING_DP.dp
    val searchAtEnd = searchButtonAtEnd(settings)
    val (startPad, endPad) = when (settings.homeRecentsAlign) {
        // Left-aligned and spread rows start on the same line as the favourites; only the search-button side is kept clear.
        HomeRecentsAlign.START, HomeRecentsAlign.SPREAD -> edge to (if (searchAtEnd) clear else edge)
        HomeRecentsAlign.END -> (if (searchAtEnd) edge else clear) to edge
        // Centred rows stay symmetric, so the clearance applies on both sides.
        else -> clear to clear
    }
    val arrangement = when (settings.homeRecentsAlign) {
        HomeRecentsAlign.START -> Arrangement.spacedBy(settings.homeRecentsGapDp.dp, Alignment.Start)
        HomeRecentsAlign.CENTER -> Arrangement.spacedBy(settings.homeRecentsGapDp.dp, Alignment.CenterHorizontally)
        HomeRecentsAlign.END -> Arrangement.spacedBy(settings.homeRecentsGapDp.dp, Alignment.End)
        else -> Arrangement.SpaceBetween
    }
    val rows = homeRecentsRowCount(settings, apps.size)
    val chunks = if (rows == 2) apps.chunked((apps.size + 1) / 2) else listOf(apps)
    // Side by side, the outer edges keep their padding (and the search button's clearance); the middle only gets the edge gap.
    val (leftPad, rightPad) = when (side) {
        RecentsSide.LEFT -> startPad to edge
        RecentsSide.RIGHT -> edge to endPad
        RecentsSide.ALONE -> startPad to endPad
    }
    Column(modifier.fillMaxWidth().padding(start = leftPad, end = rightPad)) {
        chunks.forEach { rowApps ->
            Row(
                Modifier.fillMaxWidth().height(homeRecentsRowHeight(settings)),
                horizontalArrangement = arrangement,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowApps.forEach { app ->
                    Box(
                        Modifier.size(cell).clickable { viewModel.launch(app) }.semantics { contentDescription = app.label },
                        contentAlignment = Alignment.Center,
                    ) { AppIcon(app, viewModel, settings.homeRecentsIconDp.dp) }
                }
                // Spread evenly: keep the icons where they are while fewer apps than the chosen number have been launched.
                if (settings.homeRecentsAlign == HomeRecentsAlign.SPREAD) {
                    val slots = if (rows == 2) chunks.first().size else settings.homeRecentsCount
                    repeat((slots - rowApps.size).coerceAtLeast(0)) { Spacer(Modifier.size(cell)) }
                }
            }
        }
    }
}

/** The search entry on the home screen: a round button, a pill with the word Search, or a bar along the bottom. */
@Composable
private fun SearchButton(onClick: () -> Unit, style: String, sizeDp: Int, opacity: Int, modifier: Modifier = Modifier) {
    val fill = Color.Black.copy(alpha = opacity / 100f)
    val glyph = (sizeDp * 0.4f).dp
    when (style) {
        "bar" -> Row(
            modifier
                .fillMaxWidth()
                .height(sizeDp.dp)
                .background(fill, RoundedCornerShape((sizeDp / 2).dp))
                .accessibleButton("Search apps", onClick = onClick)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchGlyph(glyph)
            Text(stringResource(R.string.home_screen_search_apps), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
        }
        "pill" -> Row(
            modifier
                .height(sizeDp.dp)
                .background(fill, RoundedCornerShape((sizeDp / 2).dp))
                .accessibleButton("Search apps", onClick = onClick)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchGlyph(glyph)
            Text(stringResource(R.string.home_screen_search), color = Color.White, fontSize = 16.sp)
        }
        else -> Box(
            modifier
                .size(sizeDp.dp)
                .background(fill, CircleShape)
                .accessibleButton("Search apps", onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { SearchGlyph(glyph) }
    }
}

/** A hand-drawn magnifier, so we don't need the icons library. */
@Composable
private fun SearchGlyph(size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        val stroke = size.toPx() * 0.11f
        val radius = this.size.minDimension * 0.32f
        val centre = Offset(this.size.width * 0.42f, this.size.height * 0.42f)
        drawCircle(Color.White, radius = radius, center = centre, style = Stroke(width = stroke))
        val handleStart = Offset(centre.x + radius * 0.71f, centre.y + radius * 0.71f)
        drawLine(
            Color.White,
            start = handleStart,
            end = Offset(this.size.width * 0.92f, this.size.height * 0.92f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun rememberBatteryPercent(): Int {
    val context = LocalContext.current
    var percent by remember { mutableIntStateOf(-1) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
            }
        }
        // ACTION_BATTERY_CHANGED is sticky, so this also delivers the current value immediately.
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return percent
}

/**
 * Lays out the first child (the time) in a corner and flows the other children around it: lines that start beside
 * the time are indented past it, lines below it use the full width. [alignEnd] mirrors everything to the right.
 */
@Composable
private fun WrapAroundClock(alignEnd: Boolean, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = 16.dp.roundToPx()
        val itemGap = 12.dp.roundToPx()
        val clock = measurables.first().measure(Constraints())
        val bounded = constraints.maxWidth != Constraints.Infinity
        // Every item is measured once, narrow enough to fit beside the time, so it fits on any line.
        val narrow = if (bounded) (constraints.maxWidth - clock.width - gap).coerceAtLeast(0) else Constraints.Infinity
        val items = measurables.drop(1).map { it.measure(Constraints(maxWidth = narrow)) }
        val width = if (bounded) constraints.maxWidth else clock.width + gap + items.sumOf { it.width + itemGap }

        // Greedy line breaking: a line may use the width beside the time only while it starts above the time's bottom.
        class Line(val items: List<Placeable>, val y: Int, val indented: Boolean, val width: Int)
        val lines = ArrayList<Line>()
        var current = ArrayList<Placeable>()
        var currentWidth = 0
        var currentHeight = 0
        var y = 0
        fun flush() {
            if (current.isEmpty()) return
            lines.add(Line(current, y, y < clock.height, currentWidth))
            y += currentHeight
            current = ArrayList()
            currentWidth = 0
            currentHeight = 0
        }
        items.forEach { item ->
            val available = if (y < clock.height) width - clock.width - gap else width
            val needed = if (current.isEmpty()) item.width else currentWidth + itemGap + item.width
            if (current.isNotEmpty() && needed > available) flush()
            currentWidth = if (current.isEmpty()) item.width else currentWidth + itemGap + item.width
            current.add(item)
            currentHeight = maxOf(currentHeight, item.height)
        }
        flush()
        val height = maxOf(clock.height, y)

        layout(width, height) {
            clock.placeRelative(if (alignEnd) width - clock.width else 0, 0)
            lines.forEach { line ->
                val indent = if (line.indented) clock.width + gap else 0
                var x = if (alignEnd) width - indent - line.width else indent
                line.items.forEach { item ->
                    item.placeRelative(x, line.y)
                    x += item.width + itemGap
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Clock(
    settings: LauncherSettings,
    weather: String?,
    event: NextEvent?,
    glucoseLine: @Composable () -> Unit,
) {
    val alignEnd = settings.alignEnd
    val ink = LocalHomeInk.current
    val context = LocalContext.current
    val now by produceState(Date()) {
        while (true) {
            value = Date()
            delay(15_000)
        }
    }
    val battery = rememberBatteryPercent()
    val dateFormat = remember(settings.dateFormat) {
        when (settings.dateFormat) {
            "long" -> SimpleDateFormat("EEEE d MMMM", Locale.getDefault())
            "day_month" -> SimpleDateFormat("d MMM", Locale.getDefault())
            "numeric" -> DateFormat.getDateInstance(DateFormat.SHORT)
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        }
    }
    val timeFormat = remember(settings.timeFormat) {
        when (settings.timeFormat) {
            "24h" -> SimpleDateFormat("HH:mm", Locale.getDefault())
            "12h" -> SimpleDateFormat("h:mm a", Locale.getDefault())
            else -> DateFormat.getTimeInstance(DateFormat.SHORT)
        }
    }
    val textSp = settings.headerTextSp
    val horizontal = if (alignEnd) Alignment.End else Alignment.Start
    // Each piece is its own tap target: time -> clock app, date -> calendar, battery -> battery usage,
    // weather -> forecast, event -> that event.
    val time: @Composable () -> Unit = {
        Text(
            timeFormat.format(now),
            color = ink,
            fontSize = settings.clockSizeSp.sp,
            fontWeight = when (settings.clockWeight) {
                "bold" -> FontWeight.Bold
                "normal" -> FontWeight.Normal
                else -> FontWeight.Light
            },
            style = HomeTextStyle,
            modifier = Modifier.clickable { startSafely(context, Intent(AlarmClock.ACTION_SHOW_ALARMS)) },
        )
    }
    val date: @Composable () -> Unit = {
        if (settings.headerShowDate) {
            HeaderText(dateFormat.format(now), textSp) {
                startSafely(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
            }
        }
    }
    val batteryText: @Composable () -> Unit = {
        if (settings.headerShowBattery && battery >= 0) {
            HeaderText("$battery%", textSp) { startSafely(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
        }
    }
    val weatherText: @Composable () -> Unit = {
        if (weather != null) {
            HeaderText(weather, textSp) {
                startSafely(
                    context,
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode("weather ${settings.weatherCity}"))),
                )
            }
        }
    }
    val eventText: @Composable () -> Unit = {
        if (event != null) {
            HeaderText(event.text, textSp) {
                startSafely(
                    context,
                    Intent(Intent.ACTION_VIEW)
                        .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId))
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end),
                )
            }
        }
    }
    val parts = mapOf(
        HeaderItems.DATE to date,
        HeaderItems.BATTERY to batteryText,
        HeaderItems.WEATHER to weatherText,
        HeaderItems.GLUCOSE to glucoseLine,
        HeaderItems.EVENT to eventText,
    )
    // In the stacked and side layouts the short items (date, battery, weather) that follow each other share a line;
    // glucose and the event each get a line of their own. The order is the user's.
    val grouped: @Composable () -> Unit = {
        val shortItems = setOf(HeaderItems.DATE, HeaderItems.BATTERY, HeaderItems.WEATHER)
        val groups = ArrayList<List<String>>()
        var run = ArrayList<String>()
        settings.headerOrder.forEach { key ->
            if (key in shortItems) {
                run.add(key)
            } else {
                if (run.isNotEmpty()) { groups.add(run); run = ArrayList() }
                groups.add(listOf(key))
            }
        }
        if (run.isNotEmpty()) groups.add(run)
        groups.forEach { group ->
            if (group.size == 1 && group[0] !in shortItems) {
                parts[group[0]]?.invoke()
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    group.forEach { parts[it]?.invoke() }
                }
            }
        }
    }
    when (settings.headerLayout) {
        "side" -> Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val details: @Composable () -> Unit = { Column(horizontalAlignment = horizontal) { grouped() } }
            if (alignEnd) { details(); time() } else { time(); details() }
        }
        // The details flow around the time like text around a floated picture: they start beside it, and once a line
        // reaches below the clock the next lines start under it, at the edge.
        "wrap" -> WrapAroundClock(alignEnd) {
            time()
            settings.headerOrder.forEach { parts[it]?.invoke() }
        }
        "inline" -> Column(horizontalAlignment = horizontal) {
            time()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, horizontal),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                settings.headerOrder.forEach { parts[it]?.invoke() }
            }
        }
        else -> Column(horizontalAlignment = horizontal) {
            time()
            grouped()
        }
    }
}

@Composable
private fun FavouritesList(
    favourites: List<Entry>,
    badgeCounts: Map<String, Int>,
    settings: LauncherSettings,
    favouriteKeys: Set<String>,
    viewModel: LauncherViewModel,
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    twoColumns: Boolean,
) {
    val haptics = LocalHapticFeedback.current
    val iconSize = (settings.favouriteTextSp * 1.5f).dp
    // Fixed row height so a drag offset maps cleanly onto "how many rows have I moved".
    val rowHeight = iconSize + 14.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val currentFavourites by rememberUpdatedState(favourites)
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var expandedKeys by remember { mutableStateOf(setOf<String>()) }
    var popupFolderKey by remember { mutableStateOf<String?>(null) }
    var renameFolderKey by remember { mutableStateOf<String?>(null) }
    var addAppsFolderId by remember { mutableStateOf<String?>(null) }
    var sortFolderKey by remember { mutableStateOf<String?>(null) }
    var iconFolderKey by remember { mutableStateOf<String?>(null) }
    val alignment = if (settings.alignEnd) Alignment.End else Alignment.Start
    // Reordering needs one straight list to drag along, so editing always shows the list layout.
    val tileLayout = settings.favouritesLayout != "list" && !editMode

    Column(Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        if (editMode) {
            Text(
                stringResource(R.string.home_screen_drag_to_reorder_done),
                color = Color.White,
                fontSize = 14.sp,
                modifier = SidePadding
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .clickable { onEditModeChange(false) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        val renderEntry: @Composable (Entry) -> Unit = { entry ->
            // key() keeps the row (and its in-flight drag gesture) alive while it changes position.
            key(entry.key) {
                val dragging = dragKey == entry.key
                val expanded = !editMode && entry.key in expandedKeys
                val dragModifier = if (editMode) {
                    Modifier.pointerInput(entry.key) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragKey = entry.key
                                dragOffset = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = { dragKey = null; dragOffset = 0f },
                            onDragCancel = { dragKey = null; dragOffset = 0f },
                            onVerticalDrag = { change, delta ->
                                change.consume()
                                dragOffset += delta
                                val list = currentFavourites
                                val from = list.indexOfFirst { it.key == entry.key }
                                val to = (from + (dragOffset / rowPx).roundToInt()).coerceIn(0, list.lastIndex)
                                if (from >= 0 && to != from) {
                                    viewModel.moveFavourite(from, to)
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragOffset -= (to - from) * rowPx
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                }
                Column(horizontalAlignment = alignment) {
                    FavouriteRow(
                        entry = entry,
                        badge = when (entry) {
                            is AppEntry -> badgeCounts[entry.app.packageName] ?: 0
                            is FolderEntry -> entry.apps.sumOf { badgeCounts[it.packageName] ?: 0 }
                        },
                        settings = settings,
                        iconSize = iconSize,
                        rowHeight = rowHeight,
                        editMode = editMode,
                        expanded = expanded,
                        modifier = dragModifier
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer { translationY = if (dragging) dragOffset else 0f }
                            .alpha(if (dragging) 0.8f else 1f),
                        viewModel = viewModel,
                        onReorder = { onEditModeChange(true) },
                        onToggleFolder = {
                            // Icon layouts have no room to expand a folder in place, so they always use the popup.
                            if (settings.folderPopupOnHome || tileLayout) {
                                popupFolderKey = entry.key
                            } else {
                                expandedKeys = if (entry.key in expandedKeys) expandedKeys - entry.key else expandedKeys + entry.key
                            }
                        },
                        onRenameFolder = { renameFolderKey = entry.key },
                        onAddApps = { (entry as? FolderEntry)?.let { addAppsFolderId = it.folder.id } },
                        onSortApps = { sortFolderKey = entry.key },
                        onChangeIcon = { iconFolderKey = entry.key },
                    )
                    if (entry is FolderEntry && expanded) {
                        entry.apps.forEach { app ->
                            FolderChildRow(app, app.key in favouriteKeys, settings, iconSize, rowHeight, viewModel)
                        }
                    }
                }
            }
        }
        if (tileLayout && settings.favouritesLayout == "grid") {
            val columns = settings.favouritesGridColumns
            favourites.chunked(columns).forEach { rowEntries ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    rowEntries.forEach { entry ->
                        Box(Modifier.weight(1f), contentAlignment = if (settings.alignEnd) Alignment.TopEnd else Alignment.TopStart) { renderEntry(entry) }
                    }
                    repeat(columns - rowEntries.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else if (tileLayout) {
            favourites.forEach { entry -> Box(Modifier.padding(horizontal = 24.dp)) { renderEntry(entry) } }
        // Two columns only while browsing: reordering needs one straight list to drag along.
        } else if (twoColumns && !editMode && favourites.size > 1) {
            val split = (favourites.size + 1) / 2
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { favourites.take(split).forEach { renderEntry(it) } }
                Column(Modifier.weight(1f)) { favourites.drop(split).forEach { renderEntry(it) } }
            }
        } else {
            favourites.forEach { renderEntry(it) }
        }
        Spacer(Modifier.height(bottomPadding))
    }

    favourites.filterIsInstance<FolderEntry>().firstOrNull { it.key == popupFolderKey }?.let { folder ->
        FolderDialog(folder, viewModel, onDismiss = { popupFolderKey = null }, translucent = true)
    }
    favourites.filterIsInstance<FolderEntry>().firstOrNull { it.key == iconFolderKey }?.let { folder ->
        FolderIconDialog(folder, viewModel, onDismiss = { iconFolderKey = null })
    }
    favourites.filterIsInstance<FolderEntry>().firstOrNull { it.key == sortFolderKey }?.let { folder ->
        FolderSortDialog(folder, viewModel, onDismiss = { sortFolderKey = null })
    }
    addAppsFolderId?.let { id ->
        AppPickerDialog(id, viewModel, onDismiss = { addAppsFolderId = null })
    }
    favourites.filterIsInstance<FolderEntry>().firstOrNull { it.key == renameFolderKey }?.let { folder ->
        NameDialog(
            title = stringResource(R.string.home_screen_rename_folder),
            initial = folder.label,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.renameFolder(folder.folder.id, it)
                renameFolderKey = null
            },
            onDismiss = { renameFolderKey = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavouriteRow(
    entry: Entry,
    badge: Int,
    settings: LauncherSettings,
    iconSize: androidx.compose.ui.unit.Dp,
    rowHeight: androidx.compose.ui.unit.Dp,
    editMode: Boolean,
    expanded: Boolean,
    modifier: Modifier,
    viewModel: LauncherViewModel,
    onReorder: () -> Unit,
    onToggleFolder: () -> Unit,
    onRenameFolder: () -> Unit,
    onAddApps: () -> Unit,
    onSortApps: () -> Unit,
    onChangeIcon: () -> Unit,
) {
    val ink = LocalHomeInk.current
    var menuOpen by remember { mutableStateOf(false) }
    val alignEnd = settings.alignEnd
    val icon: @Composable () -> Unit = {
        when (entry) {
            is AppEntry -> AppIcon(entry.app, viewModel, iconSize)
            is FolderEntry -> FolderGlyph(entry.apps.size, entry.folder.icon, size = iconSize)
        }
    }
    val handle: @Composable () -> Unit = {
        Text("≡", color = ink.copy(alpha = 0.7f), fontSize = 24.sp, style = HomeTextStyle)
    }

    val tile = settings.favouritesLayout != "list" && !editMode
    Box(if (tile) modifier else modifier.fillMaxWidth()) {
        if (tile) {
            val iconDp = settings.favouritesIconDp.dp
            val labelled = settings.favouritesLayout == "grid" && settings.favouritesGridLabels
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(if (labelled) iconDp + 16.dp else iconDp)
                    .pressable(
                        onClick = {
                            when (entry) {
                                is AppEntry -> viewModel.launch(entry.app)
                                is FolderEntry -> onToggleFolder()
                            }
                        },
                        onLongClick = { menuOpen = true },
                    )
                    .padding(vertical = 6.dp),
            ) {
                Box {
                    when (entry) {
                        is AppEntry -> AppIcon(entry.app, viewModel, iconDp)
                        is FolderEntry -> FolderGlyph(entry.apps.size, entry.folder.icon, size = iconDp)
                    }
                    if (badge > 0) Box(Modifier.align(Alignment.TopEnd)) { Badge(badge) }
                }
                if (labelled) {
                    Text(
                        entry.label,
                        color = ink,
                        fontSize = 11.sp,
                        style = HomeTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        } else Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp, if (alignEnd) Alignment.End else Alignment.Start),
            // The whole row, margins included, is the touch target; the margin is padding *inside* it.
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .then(
                    if (editMode) Modifier else Modifier.pressable(
                        onClick = {
                            when (entry) {
                                is AppEntry -> viewModel.launch(entry.app)
                                is FolderEntry -> onToggleFolder()
                            }
                        },
                        onLongClick = { menuOpen = true },
                    )
                )
                .padding(horizontal = 24.dp),
        ) {
            if (editMode && !alignEnd) handle()
            if (settings.showIcons && !alignEnd) icon()
            if (badge > 0 && alignEnd) Badge(badge)
            Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
                Text(
                    entry.label,
                    color = ink,
                    fontSize = settings.favouriteTextSp.sp,
                    fontWeight = FontWeight.Light,
                    style = HomeTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry is FolderEntry && entry.apps.isNotEmpty()) {
                    Text(
                        folderPreview(entry),
                        color = ink.copy(alpha = 0.8f),
                        fontSize = (settings.favouriteTextSp * 0.6f).sp,
                        style = HomeTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge > 0 && !alignEnd) Badge(badge)
            if (settings.showIcons && alignEnd) icon()
            if (editMode && alignEnd) handle()
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (entry is AppEntry) {
                AppShortcutItems(entry.app, viewModel) { menuOpen = false }
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_reorder)) }, onClick = {
                menuOpen = false
                onReorder()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_remove_from_favourites)) }, onClick = {
                menuOpen = false
                viewModel.removeFavouriteKey(entry.key)
            })
            when (entry) {
                is AppEntry -> if (!VirtualApps.isVirtual(entry.app)) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_app_info)) }, onClick = {
                        menuOpen = false
                        viewModel.repository.openAppInfo(entry.app)
                    })
                }
                is FolderEntry -> {
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_add_apps)) }, onClick = {
                        menuOpen = false
                        onAddApps()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_sort_apps)) }, onClick = {
                        menuOpen = false
                        onSortApps()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_change_icon)) }, onClick = {
                        menuOpen = false
                        onChangeIcon()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_rename)) }, onClick = {
                        menuOpen = false
                        onRenameFolder()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_delete_folder)) }, onClick = {
                        menuOpen = false
                        viewModel.deleteFolder(entry.folder)
                    })
                }
            }
        }
    }
}

/** "WhatsApp, Telegram +1": the first two apps, then how many more. */
private fun folderPreview(entry: FolderEntry): String {
    val names = entry.apps.take(2).joinToString(", ") { it.label }
    val more = entry.apps.size - 2
    return if (more > 0) "$names +$more" else names
}

/** An app inside an expanded favourites folder; indented under its folder row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FolderChildRow(
    app: AppInfo,
    isFavourite: Boolean,
    settings: LauncherSettings,
    iconSize: androidx.compose.ui.unit.Dp,
    rowHeight: androidx.compose.ui.unit.Dp,
    viewModel: LauncherViewModel,
) {
    val ink = LocalHomeInk.current
    var menuOpen by remember { mutableStateOf(false) }
    // Indented under its folder; like the folder row, the full width is tappable.
    val start = if (settings.alignEnd) 24.dp else 52.dp
    val end = if (settings.alignEnd) 52.dp else 24.dp
    Box(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, if (settings.alignEnd) Alignment.End else Alignment.Start),
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * 0.85f)
                .pressable(onClick = { viewModel.launch(app) }, onLongClick = { menuOpen = true })
                .padding(start = start, end = end),
        ) {
            if (settings.showIcons && !settings.alignEnd) AppIcon(app, viewModel, iconSize * 0.8f)
            Text(
                app.label,
                color = ink,
                fontSize = (settings.favouriteTextSp * 0.85f).sp,
                fontWeight = FontWeight.Light,
                style = HomeTextStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (settings.showIcons && settings.alignEnd) AppIcon(app, viewModel, iconSize * 0.8f)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(if (isFavourite) "Remove from favourites" else "Add to favourites") },
                onClick = {
                    menuOpen = false
                    if (isFavourite) viewModel.removeFavourite(app) else viewModel.addFavourite(app)
                },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_remove_from_folder)) }, onClick = {
                menuOpen = false
                viewModel.removeFromFolder(app)
            })
            if (!VirtualApps.isVirtual(app)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.home_screen_app_info)) }, onClick = {
                    menuOpen = false
                    viewModel.repository.openAppInfo(app)
                })
            }
        }
    }
}

@Composable
internal fun Badge(count: Int) {
    Box(
        Modifier
            .background(Color.White, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 9) "9+" else count.toString(), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EnableNotificationsPrompt() {
    val context = LocalContext.current
    Text(
        stringResource(R.string.home_screen_enable_notification_access),
        color = Color.White,
        fontSize = 14.sp,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .clickable { openNotificationAccessSettings(context) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
    Spacer(Modifier.height(8.dp))
}

private fun openNotificationAccessSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** The next few events, one line each ("10:00  Dentist"), tap to open one. Plain text, like the header. */
@Composable
private fun AgendaList(events: List<AgendaEvent>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val format = remember { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) }
    val ink = LocalHomeInk.current
    Column(modifier) {
        events.forEach { event ->
            Row(
                Modifier.clickable { startSafely(context, CalendarReader.viewIntent(event.eventId, event.begin, event.end)) }.padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    if (event.allDay) "All day" else format.format(java.util.Date(event.begin)),
                    color = ink.copy(alpha = 0.7f), fontSize = 15.sp, style = HomeTextStyle,
                )
                Text(event.title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, style = HomeTextStyle)
            }
        }
    }
}

@Composable
private fun NotificationList(items: List<NotificationItem>, style: String, opacity: Int) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val compact = style == "compact"
    val panel = if (style == "plain") Modifier else Modifier.background(Color.Black.copy(alpha = opacity / 100f), RoundedCornerShape(16.dp))
    Column(Modifier.fillMaxWidth().then(panel).padding(vertical = 4.dp)) {
        items.forEach { item ->
            key(item.key) {
                SwipeAwayRow(onDismiss = { NotificationStore.dismiss(item.key) }) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { openNotification(context, item) }
                            .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 8.dp),
                    ) {
                        if (compact) {
                            // One line: the title, then as much of the text as fits.
                            val line = listOf(item.title, item.text).filter { it.isNotBlank() }.joinToString(" · ")
                            if (line.isNotBlank()) {
                                Text(line, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = HomeTextStyle)
                            }
                        } else {
                            if (item.title.isNotBlank()) {
                                Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, style = HomeTextStyle)
                            }
                            if (item.text.isNotBlank()) {
                                Text(item.text, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, style = HomeTextStyle)
                            }
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

/** Drag sideways past a threshold to dismiss; the row follows the finger and fades. Vertical drags pass through. */
@Composable
private fun SwipeAwayRow(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val currentDismiss by rememberUpdatedState(onDismiss)
    var offsetX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(offsetX, if (dragging) snap() else spring(), label = "swipeAway")
    val thresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    Box(
        Modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        if (abs(offsetX) > thresholdPx) currentDismiss() else offsetX = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        offsetX = 0f
                    },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        offsetX += delta
                    },
                )
            }
            .graphicsLayer {
                translationX = shown
                alpha = 1f - (abs(shown) / (thresholdPx * 3f)).coerceIn(0f, 0.8f)
            },
    ) { content() }
}

@Composable
internal fun MediaCard(media: MediaState, settings: LauncherSettings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controls = media.controller.transportControls
    val large = settings.mediaLarge
    val buttons: @Composable () -> Unit = {
        // The player's own extra buttons (Spotify: add to / remove from liked songs). Icons come from the player app.
        if (settings.mediaShowExtras) {
            media.customActions.take(3).forEach { action ->
                CustomActionButton(media.controller.packageName, action) { controls.sendCustomAction(action, null) }
            }
        }
        if (settings.mediaShowSkip) MediaButton("|◀", large, description = "Previous track") { controls.skipToPrevious() }
        MediaButton(if (media.isPlaying) "❚❚" else "▶", large, description = if (media.isPlaying) "Pause" else "Play") {
            if (media.isPlaying) controls.pause() else controls.play()
        }
        if (settings.mediaShowSkip) MediaButton("▶|", large, description = "Next track") { controls.skipToNext() }
    }
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = settings.mediaOpacity / 100f), RoundedCornerShape(16.dp))
            // Tapping the card opens the player; the transport buttons below handle their own taps.
            .clickable { openMediaApp(context, media.controller) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (settings.mediaShowArt) {
                media.art?.let { art ->
                    val picture = remember(art) { art.asImageBitmap() }
                    androidx.compose.foundation.Image(
                        bitmap = picture,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.padding(end = 12.dp).size(if (large) 72.dp else 44.dp).clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    media.title,
                    color = Color.White,
                    fontSize = if (large) 18.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (settings.mediaShowArtist && media.artist.isNotBlank()) {
                    Text(
                        media.artist,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = if (large) 15.sp else 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (settings.mediaShowAlbum) {
                    mediaContextLine(media.album, media.playlist)?.let {
                        Text(
                            it,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = if (large) 15.sp else 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            // The compact card keeps its buttons on the same line; the large one gives them a row of their own below.
            if (!large) buttons()
        }
        if (settings.mediaSeekBar) MediaSeekBar(media)
        if (large) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                buttons()
            }
        }
    }
}

/** A draggable position bar with elapsed and total time. Only drawn when the player has a length and allows seeking. */
@Composable
internal fun MediaSeekBar(media: MediaState, big: Boolean = false) {
    val controller = media.controller
    val duration = controller.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val canSeek = duration > 0L &&
        ((controller.playbackState?.actions ?: 0L) and android.media.session.PlaybackState.ACTION_SEEK_TO) != 0L
    if (!canSeek) return
    var dragging by remember { mutableStateOf<Float?>(null) }
    val position by produceState(0L, controller, duration) {
        while (true) {
            val state = controller.playbackState
            value = when {
                state == null -> 0L
                state.state == android.media.session.PlaybackState.STATE_PLAYING ->
                    (state.position + ((android.os.SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong())
                        .coerceIn(0L, duration)
                else -> state.position.coerceIn(0L, duration)
            }
            delay(500)
        }
    }
    val shown = dragging ?: position.toFloat()
    // Fixed-width time labels, wide enough for the longest time of this track, so the bar never shifts as digits change.
    val sp = if (big) 16 else 12
    val labelWidth = (if (duration >= 3_600_000L) sp * 4.4f else sp * 3.1f).dp
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatClock(shown.toLong()), color = Color.White.copy(alpha = 0.75f), fontSize = sp.sp, maxLines = 1, textAlign = TextAlign.Start, modifier = Modifier.width(labelWidth))
        androidx.compose.material3.Slider(
            value = shown.coerceIn(0f, duration.toFloat()),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { controller.transportControls.seekTo(it.toLong()) }
                dragging = null
            },
            valueRange = 0f..duration.toFloat(),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).height(if (big) 48.dp else 32.dp),
        )
        Text(formatClock(duration), color = Color.White.copy(alpha = 0.75f), fontSize = sp.sp, maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.width(labelWidth))
    }
}

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).toInt()
    return if (total >= 3600) "%d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60) else "%d:%02d".format(total / 60, total % 60)
}

/**
 * Opens the player behind [controller]: the screen the app itself registered for its session
 * (usually "now playing"), or failing that the app's normal launcher entry.
 */
internal fun openMediaApp(context: Context, controller: MediaController) {
    val opened = controller.sessionActivity?.sendAllowingLaunch(context) == true
    if (!opened) {
        context.packageManager.getLaunchIntentForPackage(controller.packageName)?.let {
            runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

/** One line of header text that opens something when tapped; the padding makes the target comfortable. */
@Composable
private fun HeaderText(text: String, sizeSp: Int = 16, onClick: () -> Unit) {
    val ink = LocalHomeInk.current
    Text(
        text,
        color = ink.copy(alpha = 0.9f),
        fontSize = sizeSp.sp,
        style = HomeTextStyle,
        maxLines = 1,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
    )
}

private fun startSafely(context: Context, intent: Intent) {
    // Not every phone has every app (no calendar, no battery screen…); a tap should just do nothing then.
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun MediaButton(label: String, large: Boolean = false, description: String = label, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White,
        fontSize = if (large) 24.sp else 18.sp,
        modifier = Modifier.accessibleButton(description, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** A custom media action drawn with the icon its app supplied, or its name if that icon can't be loaded. */
@Composable
internal fun CustomActionButton(
    packageName: String,
    action: android.media.session.PlaybackState.CustomAction,
    size: androidx.compose.ui.unit.Dp = 32.dp,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val icon = remember(packageName, action.icon) {
        runCatching {
            val resources = context.packageManager.getResourcesForApplication(packageName)
            androidx.core.content.res.ResourcesCompat.getDrawable(resources, action.icon, null)
                ?.toBitmap(width = 96, height = 96)?.asImageBitmap()
        }.getOrNull()
    }
    if (icon != null) {
        androidx.compose.foundation.Image(
            bitmap = icon,
            contentDescription = action.name.toString(),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White),
            modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp).size(size),
        )
    } else {
        MediaButton(action.name.toString().take(10), onClick = onClick)
    }
}

/** A small banner for a new build: "Build 27 ready · Install". Hidden when nothing is pending or it was dismissed. */
@Composable
private fun UpdateChip(
    state: UpdateState,
    dismissedBuild: Int,
    onInstall: () -> Unit,
    onDismiss: (Int) -> Unit,
    onShowNotes: (UpdateInfo) -> Unit,
) {
    val (text, build, action) = when (state) {
        is UpdateState.Ready -> Triple("Build ${state.info.build} is ready · Install", state.info.build, true)
        is UpdateState.Available -> Triple("Build ${state.info.build} is available · Install", state.info.build, true)
        is UpdateState.Downloading -> Triple("Downloading build ${state.info.build}… ${state.percent}%", state.info.build, false)
        is UpdateState.Installing -> Triple("Installing build ${state.info.build}…", state.info.build, false)
        is UpdateState.Failed -> if (state.info != null) Triple(state.reason, state.info.build, true) else return
        else -> return
    }
    if (build <= dismissedBuild && state !is UpdateState.Downloading && state !is UpdateState.Installing) return
    Row(
        SidePadding
            .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.home_screen_text, text),
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 2,
            modifier = Modifier.weight(1f, fill = false).clickable(enabled = action, onClick = onInstall).padding(vertical = 10.dp),
        )
        val notesInfo = (state as? UpdateState.Ready)?.info ?: (state as? UpdateState.Available)?.info
        if (notesInfo != null && notesInfo.notes.isNotBlank()) {
            Text(stringResource(R.string.home_screen_what_s_new), color = Accent, fontSize = 13.sp, modifier = Modifier.clickable { onShowNotes(notesInfo) }.padding(8.dp))
        }
        if (action) {
            Text("✕", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.clickable { onDismiss(build) }.padding(12.dp))
        } else {
            Spacer(Modifier.size(14.dp))
        }
    }
    Spacer(Modifier.height(8.dp))
}
