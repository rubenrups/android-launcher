package com.rubenrups.launcher.ui

import com.rubenrups.launcher.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubenrups.launcher.LauncherViewModel
import com.rubenrups.launcher.GestureService
import com.rubenrups.launcher.data.HomeCards
import com.rubenrups.launcher.data.SpeedUnit
import com.rubenrups.launcher.notifications.RoadWarning
import com.rubenrups.launcher.data.SpeedoGauge
import com.rubenrups.launcher.data.AppsSource
import com.rubenrups.launcher.data.ContextProfile
import com.rubenrups.launcher.data.Diagnostics
import com.rubenrups.launcher.data.GestureSet
import com.rubenrups.launcher.data.UsageWindow
import com.rubenrups.launcher.data.gestureSet
import com.rubenrups.launcher.data.withGestures
import com.rubenrups.launcher.data.DrawerSort
import com.rubenrups.launcher.data.AppInfo
import com.rubenrups.launcher.data.CalendarReader
import com.rubenrups.launcher.data.CardDisplay
import com.rubenrups.launcher.data.DashboardModules
import com.rubenrups.launcher.data.GestureActions
import com.rubenrups.launcher.data.HeaderItems
import com.rubenrups.launcher.data.HomeRecentsAlign
import com.rubenrups.launcher.data.LauncherPrefs
import com.rubenrups.launcher.data.LauncherSettings
import com.rubenrups.launcher.data.UpdateChecker
import com.rubenrups.launcher.data.UpdateState
import com.rubenrups.launcher.data.VirtualApps
import com.rubenrups.launcher.data.WebSearchEngine
import com.rubenrups.launcher.notifications.NotificationStore

/** The settings categories, in the order they appear on the front page. */
internal enum class Page(val title: String, val icon: String) {
    HOME("Home screen", "🏠"),
    APPEARANCE("Appearance", "🎨"),
    GESTURES("Gestures", "👆"),
    DRAWER("App drawer", "🗂️"),
    FOCUS("Focus mode", "🎯"),
    PROFILES("Profiles", "🎭"),
    GLUCOSE("Glucose", "🩸"),
    DASHBOARD("Car mode", "🚗"),
    NOTIFICATIONS("Notifications & media", "🔔"),
    APPS("Apps & widgets", "🧩"),
    BACKUP("Backup & updates", "☁️"),
}

/** One entry in the settings search: what it is called, where it lives, and extra words that should find it. */
internal data class SettingHit(val title: String, val page: Page, val keywords: String = "", val group: String = "")

internal val SearchIndex = listOf(
    SettingHit("Clock", Page.HOME, "time header", group = "Header"),
    SettingHit("Header order and text", Page.HOME, "clock date time format 12 24 hour weight size order items", group = "Header text"),
    SettingHit("Full screen", Page.APPEARANCE, "immersive hide status bar navigation bar clock battery", group = "Full screen"),
    SettingHit("Drawer layout", Page.DRAWER, "icons only grid columns names icon size", group = "Layout"),
    SettingHit("Most used window", Page.DRAWER, "last 7 30 90 days week month fading decay all time count", group = "What counts as most used"),
    SettingHit("Drawer order", Page.DRAWER, "sort alphabetical a-z z-a most used recently used folders position top bottom", group = "Order of apps"),
    SettingHit("Search ranking", Page.DRAWER, "learn remember picks most chosen apps score forget", group = "Search ranking"),
    SettingHit("Search button look", Page.HOME, "search style round pill bar position size background opacity", group = "Buttons"),
    SettingHit("Header layout", Page.HOME, "stacked side by side inline compact date battery time size", group = "Header layout"),
    SettingHit("Next calendar event", Page.HOME, "agenda", group = "Header"),
    SettingHit("Weather", Page.HOME, "city temperature fahrenheit celsius forecast", group = "Header"),
    SettingHit("Align to the right", Page.HOME, "left right alignment favourites", group = "Favourites list"),
    SettingHit("Pin list to the bottom", Page.HOME, "top bottom anchor thumb", group = "Favourites list"),
    SettingHit("Scroll the whole home screen as one", Page.HOME, "scroll page together media hidden favourites minimum height", group = "Favourites list"),
    SettingHit("Two columns in landscape", Page.HOME, "grid rotate", group = "Favourites list"),
    SettingHit("Open folders as a popup", Page.HOME, "inline expand folder", group = "Favourites list"),
    SettingHit("Folder popup look", Page.HOME, "grid list columns opacity text size dim background", group = "Folder popup"),
    SettingHit("Open folders as a popup in the drawer", Page.DRAWER, "inline expand folder popup", group = "Folders in the drawer"),
    SettingHit("Folders always open", Page.DRAWER, "inline expand folder drawer open expanded", group = "Folders in the drawer"),
    SettingHit("Folder popup in the drawer", Page.DRAWER, "grid list columns opacity text size dim background", group = "Folder popup in the drawer"),
    SettingHit("Search button", Page.HOME, "magnifier floating", group = "Buttons"),
    SettingHit("Recent apps on the home screen", Page.HOME, "icons bottom row last used dock count alignment size gap height placement", group = "Recent apps row"),
    SettingHit("App drawer button in favourites", Page.HOME, "add shortcut button", group = "Buttons"),
    SettingHit("Car mode button in favourites", Page.HOME, "dashboard add shortcut button", group = "Buttons"),
    SettingHit("Presets", Page.APPEARANCE, "left aligned right aligned large text layout", group = "Presets"),
    SettingHit("Show app icons", Page.APPEARANCE, "icons", group = "Favourites"),
    SettingHit("Text size", Page.APPEARANCE, "font favourites", group = "Favourites"),
    SettingHit("Adapt text colour to the wallpaper", Page.APPEARANCE, "dark light ink contrast", group = "Favourites"),
    SettingHit("Launch animation", Page.APPEARANCE, "motion zoom open app", group = "Motion"),
    SettingHit("Accent colour", Page.APPEARANCE, "theme colour highlight material you wallpaper", group = "Accent colour"),
    SettingHit("Font", Page.APPEARANCE, "typeface theme serif mono", group = "Font"),
    SettingHit("Icon pack", Page.APPEARANCE, "theme nova adw", group = "Icon pack"),
    SettingHit("Focus mode", Page.FOCUS, "hide apps distraction schedule work", group = "Turn it on"),
    SettingHit("Notification placement", Page.NOTIFICATIONS, "where position top bottom below media widgets favourites style compact plain count opacity", group = "Notifications on the home screen"),
    SettingHit("Profiles", Page.PROFILES, "context work home night car charging bluetooth schedule favourites switch", group = "Profiles"),
    SettingHit("Swipe up", Page.GESTURES, "gesture", group = "Swipes on the home screen"),
    SettingHit("Swipe down", Page.GESTURES, "gesture notification shade", group = "Swipes on the home screen"),
    SettingHit("Swipe left", Page.GESTURES, "gesture", group = "Swipes on the home screen"),
    SettingHit("Swipe right", Page.GESTURES, "gesture", group = "Swipes on the home screen"),
    SettingHit("Attach below the home screen", Page.DRAWER, "drawer one page slide", group = "Look"),
    SettingHit("Drawer background", Page.DRAWER, "opacity transparency solid", group = "Look"),
    SettingHit("Search extras", Page.DRAWER, "calculator conversion currency units contacts system settings", group = "Search extras"),
    SettingHit("Recent apps", Page.DRAWER, "recents most used frequent favourite apps row home car", group = "Content"),
    SettingHit("Web search when typing", Page.DRAWER, "google duckduckgo engine", group = "Web search when typing"),
    SettingHit("Car mode background", Page.DASHBOARD, "dashboard opacity transparency solid", group = "Screen"),
    SettingHit("Open car mode automatically", Page.DASHBOARD, "bluetooth charging auto open trigger car", group = "Open car mode automatically"),
    SettingHit("Do not disturb while driving", Page.DASHBOARD, "dnd silence car mode", group = "While car mode is open"),
    SettingHit("Call buttons", Page.DASHBOARD, "contacts phone dial car mode", group = "Call buttons"),
    SettingHit("Quick launch apps", Page.DASHBOARD, "car mode app buttons maps music phone", group = "Quick launch apps"),
    SettingHit("Swipes in car mode", Page.DASHBOARD, "gesture next track close skip", group = "Swipes in car mode"),
    SettingHit("Navigation places", Page.DASHBOARD, "home work address destination car mode navigate maps", group = "Navigation places"),
    SettingHit("Remember car mode", Page.DASHBOARD, "return stay open after switching apps", group = "Screen"),
    SettingHit("Keep screen on", Page.DASHBOARD, "awake car mode dashboard", group = "Screen"),
    SettingHit("Car mode cards and order", Page.DASHBOARD, "dashboard reorder hide media weather navigation", group = "Cards, in order"),
    SettingHit("Show glucose", Page.GLUCOSE, "libre librelink librelinkup sugar diabetes", group = "LibreLinkUp"),
    SettingHit("LibreLinkUp login", Page.GLUCOSE, "email password follower account", group = "LibreLinkUp"),
    SettingHit("Tapping the glucose value opens", Page.GLUCOSE, "librelink app", group = "LibreLinkUp"),
    SettingHit("mmol/L or mg/dL", Page.GLUCOSE, "units glucose", group = "LibreLinkUp"),
    SettingHit("Glucose low and high thresholds", Page.GLUCOSE, "range alert colour", group = "LibreLinkUp"),
    SettingHit("Notification access", Page.NOTIFICATIONS, "restricted settings listener permission", group = "Access"),
    SettingHit("Notifications on home", Page.NOTIFICATIONS, "show list", group = "Notifications on the home screen"),
    SettingHit("Media player", Page.NOTIFICATIONS, "music spotify card", group = "Show on the home screen"),
    SettingHit("Media player look", Page.HOME, "album art artist buttons seek bar progress scrub large opacity hide paused", group = "Media player"),
    SettingHit("Favourites layout", Page.HOME, "icons only grid columns names icon size", group = "Favourites list"),
    SettingHit("Launcher settings button", Page.HOME, "gear add home screen drawer shortcut", group = "Buttons"),
    SettingHit("Navigation", Page.NOTIFICATIONS, "google maps waze turn next", group = "Show on the home screen"),
    SettingHit("Widgets", Page.APPS, "add remove", group = "Widgets"),
    SettingHit("Work profile", Page.APPS, "pause resume work apps", group = "Work profile"),
    SettingHit("Hidden apps", Page.APPS, "unhide", group = "Hidden apps"),
    SettingHit("Setup guide", Page.BACKUP, "onboarding first run default home permissions", group = "Setup"),
    SettingHit("Automatic backup", Page.BACKUP, "schedule folder daily weekly", group = "Automatic backup"),
    SettingHit("Save a backup file", Page.BACKUP, "export", group = "Backup"),
    SettingHit("Restore from a backup file", Page.BACKUP, "import", group = "Backup"),
    SettingHit("Check for updates", Page.BACKUP, "update install build", group = "Install"),
    SettingHit("Download new builds on Wi-Fi", Page.BACKUP, "automatic update", group = "Updates"),
    SettingHit("Update check interval", Page.BACKUP, "how often every minute hour check updates", group = "Check every"),
    SettingHit("GitHub token", Page.BACKUP, "private repository access", group = "GitHub token (optional)"),
)

private val CardColor = Color.White.copy(alpha = 0.07f)
private val CardShape = RoundedCornerShape(20.dp)

@Composable
fun SettingsScreen(viewModel: LauncherViewModel, onClose: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    // The settings as the phone is using them right now (a profile's own gestures and car layout laid over the normal ones).
    val visible by viewModel.effectiveSettings.collectAsStateWithLifecycle()
    val visibleApps by viewModel.visibleApps.collectAsStateWithLifecycle()
    val listenerConnected by NotificationStore.listenerConnected.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val focusActive by viewModel.focusActive.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val installedBuild = remember { UpdateChecker.installedBuild(context) }

    // Which category is open ("" = the front page). Saved, so rotating the phone keeps your place.
    var pageName by rememberSaveable { mutableStateOf(viewModel.takeSettingsStartPage()) }
    // The group to scroll to (from a shortcut or a search hit); its foldout section is opened with it.
    var startSection by rememberSaveable { mutableStateOf(viewModel.takeSettingsStartSection()) }
    var sections by rememberSaveable(stateSaver = SectionState.Saver) {
        mutableStateOf(SectionState().reveal(SettingsTaxonomy.sectionFor(pageName, startSection)))
    }
    var query by rememberSaveable { mutableStateOf("") }
    val page = Page.entries.firstOrNull { it.name == pageName }
    var chooser by remember { mutableStateOf<String?>(null) } // up / down / left / right / glucose while the app chooser is open
    var pickWidget by remember { mutableStateOf(false) }

    BackHandler(enabled = page != null) { pageName = "" }
    // Back on the front page: forget the group a shortcut or search hit pointed at, so reopening a page does not jump again.
    LaunchedEffect(pageName) { if (pageName.isEmpty()) startSection = "" }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF00B0D10))
            .windowInsetsPadding(launcherInsets()),
    ) {
        Crossfade(targetState = page, label = "settingsPage") { current ->
            val scroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScrollbar(scroll)
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                if (current == null) {
                    Header("Settings", actionLabel = "Done", onAction = onClose)
                    Spacer(Modifier.height(8.dp))
                    PickerSearchField(query) { query = it }
                    val hits = if (query.isBlank()) emptyList() else SearchIndex.filter { matchesQuery(query, it.title, it.keywords, it.page.title) }
                    if (query.isNotBlank()) {
                        if (hits.isEmpty()) Hint("No setting matches \"$query\".")
                        hits.forEach { hit ->
                            CategoryRow(hit.page.icon, hit.title, "in ${hit.page.title}") {
                                query = ""
                                sections = sections.reveal(SettingsTaxonomy.sectionFor(hit.page.name, hit.group))
                                startSection = hit.group
                                pageName = hit.page.name
                            }
                        }
                    }
                    if (query.isBlank()) Page.entries.forEach { entry ->
                        val summary = when (entry) {
                            Page.HOME -> "Clock, weather, favourites"
                            Page.APPEARANCE -> "Text, icons, wallpaper colours"
                            Page.GESTURES -> "Swipe up, down, left, right"
                            Page.DRAWER -> "Search, recents, background"
                            Page.FOCUS -> if (focusActive) "On now" else "Hide distracting apps"
                            Page.PROFILES -> activeProfile?.let { "On now: ${it.name}" } ?: "Favourites and layout by context"
                            Page.GLUCOSE -> if (settings.glucoseEnabled) "On · LibreLinkUp" else "LibreLinkUp, units, thresholds"
                            Page.DASHBOARD -> "Big glanceable screen, cards, order"
                            Page.NOTIFICATIONS -> if (listenerConnected) "Access connected ✓" else "Access not connected"
                            Page.APPS -> "Widgets, hidden apps, work profile"
                            Page.BACKUP -> when (updateState) {
                                is UpdateState.Ready, is UpdateState.Available -> "Update available"
                                else -> "Backups, auto-update"
                            }
                        }
                        CategoryRow(entry.icon, entry.title, summary) { pageName = entry.name }
                    }
                    Text(
                        stringResource(R.string.settings_screen_rups_launcher_build, installedBuild),
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 24.dp, bottom = 16.dp).align(Alignment.CenterHorizontally),
                    )
                } else {
                    Header(current.title, backLabel = "‹", onBack = { pageName = "" })
                    CompositionLocalProvider(
                        LocalSettingsSection provides startSection,
                        LocalSectionHost provides SectionHost(sections) { sections = it },
                    ) {
                    when (current) {
                        Page.HOME -> HomePage(viewModel, settings)
                        Page.APPEARANCE -> AppearancePage(viewModel, settings)
                        Page.GESTURES -> GesturesPage(visible, visibleApps, activeProfile) { chooser = it }
                        Page.DRAWER -> DrawerPage(viewModel, settings)
                        Page.FOCUS -> FocusPage(viewModel, settings)
                        Page.PROFILES -> ProfilesPage(viewModel, settings)
                        Page.GLUCOSE -> GlucosePage(viewModel, settings, visibleApps) { chooser = it }
                        Page.DASHBOARD -> DashboardPage(viewModel, visible, visibleApps, activeProfile) { chooser = it }
                        Page.NOTIFICATIONS -> NotificationsPage(viewModel, settings, listenerConnected)
                        Page.APPS -> AppsPage(viewModel, settings) { pickWidget = true }
                        Page.BACKUP -> BackupPage(viewModel, settings, updateState)
                    }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }

    if (pickWidget) WidgetPickerDialog(viewModel, onDismiss = { pickWidget = false })

    val chooserContext = LocalContext.current
    chooser?.let { side ->
        fun set(key: String) {
            when {
                side in GestureSet.sides -> {
                    // The gestures shown are the ones in force (a profile's own, when it has them), and the change goes there.
                    // The home menu or the launcher settings must stay one gesture away, or you could lock yourself out of settings.
                    val next = visible.withGestures(visible.gestureSet().with(side, key))
                    if (!GestureActions.reachesSettings(next)) {
                        android.widget.Toast.makeText(
                            chooserContext, "Keep one gesture on Home menu or Launcher settings", android.widget.Toast.LENGTH_LONG,
                        ).show()
                        return
                    }
                    viewModel.updateGestures { it.with(side, key) }
                }
                side == "carApp" -> viewModel.addCarApp(key)
                else -> viewModel.update { it.copy(glucoseApp = key) }
            }
            chooser = null
        }
        AppChooserDialog(
            title = when (side) {
                "up" -> "Swipe up"
                "down" -> "Swipe down"
                "left" -> "Swipe left"
                "right" -> "Swipe right"
                "doubleTap" -> "Double tap"
                "tripleTap" -> "Triple tap"
                "hold" -> "Hold"
                "carDouble" -> "Car mode: double tap"
                "carTriple" -> "Car mode: triple tap"
                "carUp" -> "Car mode: swipe up"
                "carDown" -> "Car mode: swipe down"
                "carLeft" -> "Car mode: swipe left"
                "carRight" -> "Car mode: swipe right"
                "carApp" -> "Add to quick launch"
                else -> "Tapping the glucose value opens"
            },
            viewModel = viewModel,
            onPick = { app -> set(app?.key.orEmpty()) },
            onDismiss = { chooser = null },
            extras = when {
                side == "glucose" || side == "carApp" -> emptyList()
                side.startsWith("car") -> GestureActions.carBuiltIn.map { (key, label) -> label to key }
                else -> GestureActions.builtIn.map { (key, label) -> label to key }
            },
            onPickExtra = { key -> set(key) },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Pages
// ---------------------------------------------------------------------------------------------

/** The agenda: the next few calendar events on the home screen and as a car-mode card. */
@Composable
private fun AgendaGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val ask = rememberPermissionAsk { granted ->
        if (granted) viewModel.update { it.copy(showAgenda = true) }
    }
    Group("Agenda") {
        SwitchRow(stringResource(R.string.settings_screen_agenda_on_the_home_screen), settings.showAgenda, subtitle = stringResource(R.string.settings_screen_the_next_few_events_under)) { on ->
            if (on && !CalendarReader.hasPermission(context)) ask.launch(Manifest.permission.READ_CALENDAR) else viewModel.update { it.copy(showAgenda = on) }
        }
        SliderRow("Events shown", "${settings.agendaCount}", settings.agendaCount.toFloat(), 1f..6f) { v ->
            viewModel.update { it.copy(agendaCount = v.roundToInt()) }
        }
        SwitchRow(stringResource(R.string.settings_screen_include_all_day_events), settings.agendaAllDay) { v -> viewModel.update { it.copy(agendaAllDay = v) } }
        Hint("The same list is the Agenda card in car mode, which shows once calendar access is allowed. Events within the next 36 hours; tap one to open it.")
    }
}

@Composable
private fun HomePage(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val calendarPermission = rememberPermissionAsk { granted ->
        viewModel.update { it.copy(showCalendar = granted) }
    }
    Section("HOME/header") {
        Group("Header") {
            SwitchRow(stringResource(R.string.settings_screen_clock), settings.showClock) { v -> viewModel.update { it.copy(showClock = v) } }
            SwitchRow(stringResource(R.string.settings_screen_next_calendar_event), settings.showCalendar) { v ->
                if (v && !CalendarReader.hasPermission(context)) {
                    calendarPermission.launch(Manifest.permission.READ_CALENDAR)
                } else {
                    viewModel.update { it.copy(showCalendar = v) }
                }
            }
            SwitchRow(stringResource(R.string.settings_screen_date), settings.headerShowDate) { v -> viewModel.update { it.copy(headerShowDate = v) } }
            SwitchRow(stringResource(R.string.settings_screen_battery), settings.headerShowBattery) { v -> viewModel.update { it.copy(headerShowBattery = v) } }
            SliderRow("Time size", "${settings.clockSizeSp} sp", settings.clockSizeSp.toFloat(), 32f..96f) { v ->
                viewModel.update { it.copy(clockSizeSp = v.toInt()) }
            }
            SwitchRow(stringResource(R.string.settings_screen_weather), settings.showWeather) { v -> viewModel.update { it.copy(showWeather = v) } }
            if (settings.showWeather) {
                Field(settings.weatherCity, "City, e.g. Amsterdam") { v -> viewModel.update { it.copy(weatherCity = v) } }
                SwitchRow(stringResource(R.string.settings_screen_use_f_instead_of_c), settings.weatherFahrenheit) { v ->
                    viewModel.update { it.copy(weatherFahrenheit = v) }
                }
                Hint("Weather comes from open-meteo.com and only the city name is sent.")
            }
        }
        Group("Header layout") {
            ChoiceRow("Stacked (one item per row)", selected = settings.headerLayout == "stacked") {
                viewModel.update { it.copy(headerLayout = "stacked") }
            }
            ChoiceRow("Details beside the time", selected = settings.headerLayout == "side") {
                viewModel.update { it.copy(headerLayout = "side") }
            }
            ChoiceRow("Details wrap around the time (fits the most)", selected = settings.headerLayout == "wrap") {
                viewModel.update { it.copy(headerLayout = "wrap") }
            }
            ChoiceRow("Compact: details in one wrapping row", selected = settings.headerLayout == "inline") {
                viewModel.update { it.copy(headerLayout = "inline") }
            }
            Hint("The beside, wrap-around and compact layouts take less height, so more favourites fit on screen. Wrap-around starts the details next to the time and continues under it.")
        }
        Group("Header text") {
            ChoiceRow("Time: follow the phone", selected = settings.timeFormat == "system") { viewModel.update { it.copy(timeFormat = "system") } }
            ChoiceRow("Time: 24-hour", selected = settings.timeFormat == "24h") { viewModel.update { it.copy(timeFormat = "24h") } }
            ChoiceRow("Time: 12-hour", selected = settings.timeFormat == "12h") { viewModel.update { it.copy(timeFormat = "12h") } }
            ChoiceRow("Date: Mon, Oct 19", selected = settings.dateFormat == "short") { viewModel.update { it.copy(dateFormat = "short") } }
            ChoiceRow("Date: Monday 19 October", selected = settings.dateFormat == "long") { viewModel.update { it.copy(dateFormat = "long") } }
            ChoiceRow("Date: 19 Oct", selected = settings.dateFormat == "day_month") { viewModel.update { it.copy(dateFormat = "day_month") } }
            ChoiceRow("Date: numeric (the phone's format)", selected = settings.dateFormat == "numeric") { viewModel.update { it.copy(dateFormat = "numeric") } }
            ChoiceRow("Time weight: light", selected = settings.clockWeight == "light") { viewModel.update { it.copy(clockWeight = "light") } }
            ChoiceRow("Time weight: regular", selected = settings.clockWeight == "normal") { viewModel.update { it.copy(clockWeight = "normal") } }
            ChoiceRow("Time weight: bold", selected = settings.clockWeight == "bold") { viewModel.update { it.copy(clockWeight = "bold") } }
            SliderRow("Text size under the time", "${settings.headerTextSp} sp", settings.headerTextSp.toFloat(), 12f..28f) { v ->
                viewModel.update { it.copy(headerTextSp = v.roundToInt()) }
            }
        }
        Group("Header order") {
            val order = settings.headerOrder
            order.forEachIndexed { index, key ->
                val label = HeaderItems.all.firstOrNull { it.first == key }?.second ?: key
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        "▲",
                        color = if (index > 0) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 18.sp,
                        modifier = Modifier.clickable(enabled = index > 0) { viewModel.moveHeaderItem(key, -1) }.padding(12.dp),
                    )
                    Text(
                        "▼",
                        color = if (index < order.lastIndex) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 18.sp,
                        modifier = Modifier.clickable(enabled = index < order.lastIndex) { viewModel.moveHeaderItem(key, 1) }.padding(12.dp),
                    )
                }
            }
            Hint("Whether each one shows is set above (and under Glucose). In the stacked and beside layouts, date, battery and weather next to each other share a line.")
        }
    }
    Section("HOME/cards") {
        Group("Home cards") {
            HomeCards.all.forEach { (cardKey, label) ->
                SwitchRow(
                    "$label card",
                    cardKey in settings.homeCards,
                    subtitle = stringResource(R.string.settings_screen_also_in_the_home_screen, label),
                ) { v -> if (v) viewModel.addHomeCard(cardKey) else viewModel.removeHomeCard(cardKey) }
            }
            if (HomeCards.CLOCK in settings.homeCards) {
                SwitchRow(stringResource(R.string.settings_screen_clock_card_show_date), settings.homeClockShowDate) { v -> viewModel.update { it.copy(homeClockShowDate = v) } }
            }
            if (HomeCards.WEATHER in settings.homeCards) {
                SwitchRow(stringResource(R.string.settings_screen_weather_card_show_hourly_row), settings.homeWeatherShowHourly) { v ->
                    viewModel.update { it.copy(homeWeatherShowHourly = v) }
                }
                Hint("The weather card uses the Weather switch and city under Header.")
            }
            if (settings.homeCards.isNotEmpty()) {
                SliderRow("Card background", "${settings.homeCardsOpacity}%", settings.homeCardsOpacity.toFloat(), 0f..100f) { v ->
                    viewModel.update { it.copy(homeCardsOpacity = v.toInt()) }
                }
            }
        }
        AgendaGroup(viewModel, settings)
        Group("Media player") {
            SwitchRow(stringResource(R.string.settings_screen_album_art), settings.mediaShowArt) { v -> viewModel.update { it.copy(mediaShowArt = v) } }
            SwitchRow(stringResource(R.string.settings_screen_artist_name), settings.mediaShowArtist) { v -> viewModel.update { it.copy(mediaShowArtist = v) } }
            SwitchRow(stringResource(R.string.settings_screen_album_playlist), settings.mediaShowAlbum, subtitle = stringResource(R.string.settings_screen_when_the_player_shares_it)) { v -> viewModel.update { it.copy(mediaShowAlbum = v) } }
            SwitchRow(stringResource(R.string.settings_screen_previous_next_buttons), settings.mediaShowSkip) { v -> viewModel.update { it.copy(mediaShowSkip = v) } }
            SwitchRow(
                "The player's extra buttons",
                settings.mediaShowExtras,
                subtitle = stringResource(R.string.settings_screen_like_shuffle_radio_and_so),
            ) { v -> viewModel.update { it.copy(mediaShowExtras = v) } }
            SwitchRow(
                "Seek bar",
                settings.mediaSeekBar,
                subtitle = stringResource(R.string.settings_screen_shows_progress_and_lets_you),
            ) { v -> viewModel.update { it.copy(mediaSeekBar = v) } }
            SwitchRow(stringResource(R.string.settings_screen_large_card), settings.mediaLarge, subtitle = stringResource(R.string.settings_screen_bigger_art_and_text_buttons)) { v ->
                viewModel.update { it.copy(mediaLarge = v) }
            }
            SwitchRow(stringResource(R.string.settings_screen_hide_while_paused), settings.mediaHideWhenPaused) { v -> viewModel.update { it.copy(mediaHideWhenPaused = v) } }
            SliderRow("Card background", "${settings.mediaOpacity}%", settings.mediaOpacity.toFloat(), 0f..100f) { v ->
                viewModel.update { it.copy(mediaOpacity = v.roundToInt()) }
            }
            Hint("Turn the media player itself on or off under Notifications.")
        }
    }
    Section("HOME/favourites") {
        Group("Favourites list") {
            ChoiceRow("Layout: list (icon and name)", selected = settings.favouritesLayout == "list") {
                viewModel.update { it.copy(favouritesLayout = "list") }
            }
            ChoiceRow("Layout: icons only", selected = settings.favouritesLayout == "icons") {
                viewModel.update { it.copy(favouritesLayout = "icons") }
            }
            ChoiceRow("Layout: icon grid", selected = settings.favouritesLayout == "grid") {
                viewModel.update { it.copy(favouritesLayout = "grid") }
            }
            if (settings.favouritesLayout != "list") {
                SliderRow("Icon size", "${settings.favouritesIconDp} dp", settings.favouritesIconDp.toFloat(), 32f..80f) { v ->
                    viewModel.update { it.copy(favouritesIconDp = v.roundToInt()) }
                }
            }
            if (settings.favouritesLayout == "grid") {
                SliderRow("Columns", "${settings.favouritesGridColumns}", settings.favouritesGridColumns.toFloat(), 2f..6f) { v ->
                    viewModel.update { it.copy(favouritesGridColumns = v.roundToInt()) }
                }
                SwitchRow(stringResource(R.string.settings_screen_show_names_under_the_icons), settings.favouritesGridLabels) { v ->
                    viewModel.update { it.copy(favouritesGridLabels = v) }
                }
            }
            if (settings.favouritesLayout != "list") {
                Hint("Folders open as a popup in the icon layouts. Reordering (long-press → Reorder) shows the list while you drag.")
            }
            SwitchRow(stringResource(R.string.settings_screen_align_to_the_right), settings.alignEnd) { v -> viewModel.update { it.copy(alignEnd = v) } }
            SwitchRow(stringResource(R.string.settings_screen_pin_list_to_the_bottom), settings.anchorBottom) { v -> viewModel.update { it.copy(anchorBottom = v) } }
            SwitchRow(
                "Scroll the whole home screen as one",
                settings.homeScrollAsOne,
                subtitle = stringResource(R.string.settings_screen_clock_media_widgets_and_favourites),
            ) { v -> viewModel.update { it.copy(homeScrollAsOne = v) } }
            SwitchRow(stringResource(R.string.settings_screen_two_columns_in_landscape), settings.twoColumnsLandscape) { v ->
                viewModel.update { it.copy(twoColumnsLandscape = v) }
            }
            SwitchRow(
                "Open folders as a popup",
                settings.folderPopupOnHome,
                subtitle = stringResource(R.string.settings_screen_off_folders_expand_in_place),
            ) { v -> viewModel.update { it.copy(folderPopupOnHome = v) } }
        }
        Group("Folder popup") {
            if (!settings.folderPopupOnHome) {
                Hint("Turn on \"Open folders as a popup\" above to use these.")
            } else {
                PopupLookRows(
                    PopupLook(settings.folderPopupGrid, settings.folderPopupColumns, settings.folderPopupTextSp, settings.folderPopupOpacity, settings.folderPopupDim),
                ) { look ->
                    viewModel.update {
                        it.copy(
                            folderPopupGrid = look.grid,
                            folderPopupColumns = look.columns,
                            folderPopupTextSp = look.textSp,
                            folderPopupOpacity = look.opacity,
                            folderPopupDim = look.dim,
                        )
                    }
                }
            }
        }
    }
    Section("HOME/buttons") {
        Group("Buttons") {
            SwitchRow(stringResource(R.string.settings_screen_search_button), settings.showSearchButton) { v -> viewModel.update { it.copy(showSearchButton = v) } }
            if (settings.showSearchButton) {
                ChoiceRow("Search style: round button", selected = settings.searchButtonStyle == "round") { viewModel.update { it.copy(searchButtonStyle = "round") } }
                ChoiceRow("Search style: pill with a label", selected = settings.searchButtonStyle == "pill") { viewModel.update { it.copy(searchButtonStyle = "pill") } }
                ChoiceRow("Search style: bar along the bottom", selected = settings.searchButtonStyle == "bar") { viewModel.update { it.copy(searchButtonStyle = "bar") } }
                if (settings.searchButtonStyle != "bar") {
                    ChoiceRow("Position: opposite the favourites", selected = settings.searchButtonPosition == "auto") { viewModel.update { it.copy(searchButtonPosition = "auto") } }
                    ChoiceRow("Position: bottom left", selected = settings.searchButtonPosition == "left") { viewModel.update { it.copy(searchButtonPosition = "left") } }
                    ChoiceRow("Position: bottom right", selected = settings.searchButtonPosition == "right") { viewModel.update { it.copy(searchButtonPosition = "right") } }
                }
                SliderRow("Search size", "${settings.searchButtonSizeDp} dp", settings.searchButtonSizeDp.toFloat(), 40f..80f) { v ->
                    viewModel.update { it.copy(searchButtonSizeDp = v.roundToInt()) }
                }
                SliderRow("Search background", "${settings.searchButtonOpacity}%", settings.searchButtonOpacity.toFloat(), 10f..100f) { v ->
                    viewModel.update { it.copy(searchButtonOpacity = v.roundToInt()) }
                }
            }
            VirtualApps.all.forEach { button ->
                SwitchRow(
                    "${button.label} button in favourites",
                    button.key in settings.favourites,
                ) { on -> if (on) viewModel.addFavourite(button) else viewModel.removeFavourite(button) }
            }
        }
        Group("Recent apps row") {
            SwitchRow(
                "Recent apps on the home screen",
                settings.showHomeRecents,
                subtitle = stringResource(R.string.settings_screen_icons_only_along_the_bottom),
            ) { v -> viewModel.update { it.copy(showHomeRecents = v) } }
            if (settings.showHomeRecents) {
                AppsSource.options.forEach { (key, label) ->
                    ChoiceRow("Show: $label", selected = settings.homeRecentsSource == key) { viewModel.update { it.copy(homeRecentsSource = key) } }
                }
                if (settings.homeRecentsSource == AppsSource.BOTH) {
                    SwitchRow(
                        "Side by side in landscape",
                        settings.homeRecentsSideBySide,
                        subtitle = stringResource(R.string.settings_screen_put_the_recent_and_most),
                    ) { v -> viewModel.update { it.copy(homeRecentsSideBySide = v) } }
                }
                SliderRow("Number of apps", "${settings.homeRecentsCount}", settings.homeRecentsCount.toFloat(), 3f..10f) { v ->
                    viewModel.update { it.copy(homeRecentsCount = v.roundToInt()) }
                }
                listOf(
                    HomeRecentsAlign.SPREAD to "Spread across the width",
                    HomeRecentsAlign.START to "Left",
                    HomeRecentsAlign.CENTER to "Centre",
                    HomeRecentsAlign.END to "Right",
                ).forEach { (value, label) ->
                    ChoiceRow(label, selected = settings.homeRecentsAlign == value) {
                        viewModel.update { it.copy(homeRecentsAlign = value) }
                    }
                }
                if (settings.homeRecentsCount > 5) {
                    SwitchRow(
                        "Split over two rows",
                        settings.homeRecentsTwoRows,
                        subtitle = stringResource(R.string.settings_screen_with_more_than_5_apps),
                    ) { v -> viewModel.update { it.copy(homeRecentsTwoRows = v) } }
                }
                SliderRow("Icon size", "${settings.homeRecentsIconDp} dp", settings.homeRecentsIconDp.toFloat(), 28f..64f) { v ->
                    viewModel.update { it.copy(homeRecentsIconDp = v.roundToInt()) }
                }
                if (settings.homeRecentsAlign != HomeRecentsAlign.SPREAD) {
                    SliderRow("Space between icons", "${settings.homeRecentsGapDp} dp", settings.homeRecentsGapDp.toFloat(), 0f..40f) { v ->
                        viewModel.update { it.copy(homeRecentsGapDp = v.roundToInt()) }
                    }
                }
                SliderRow("Height above the bottom", "${settings.homeRecentsBottomDp} dp", settings.homeRecentsBottomDp.toFloat(), 0f..160f) { v ->
                    viewModel.update { it.copy(homeRecentsBottomDp = v.roundToInt()) }
                }
                Hint("The row keeps clear of the search button.")
            }
        }
    }
}

@Composable
private fun AppearancePage(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val iconPacks = remember { viewModel.installedIconPacks() }
    Section("APPEARANCE/style") {
        Group("Presets") {
            ChoiceRow("Left-aligned, with icons", selected = !settings.alignEnd && settings.showIcons) {
                viewModel.update { it.copy(alignEnd = false, anchorBottom = false, showIcons = true, favouriteTextSp = 22) }
            }
            ChoiceRow("Right-aligned, large text", selected = settings.alignEnd && !settings.showIcons) {
                viewModel.update { it.copy(alignEnd = true, anchorBottom = true, showIcons = false, favouriteTextSp = 34) }
            }
        }
        Group("Accent colour") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentOptions.forEach { option ->
                    val selected = settings.accentColor == option.key
                    Box(
                        Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(option.color, CircleShape)
                            .clickable { viewModel.update { it.copy(accentColor = option.key) } },
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Text("✓", color = Color(0xFF14181B), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ChoiceRow("Match my wallpaper", selected = settings.accentColor == ACCENT_WALLPAPER) {
                    viewModel.update { it.copy(accentColor = ACCENT_WALLPAPER) }
                }
            }
            Hint("Used for links, ticks, switches and small buttons across the launcher.")
        }
        Group("Font") {
            FontOptions.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.update { it.copy(fontFamily = option.key) } }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(option.label, color = Color.White, fontSize = 17.sp, fontFamily = option.family, modifier = Modifier.weight(1f))
                    if (settings.fontFamily == option.key) Text("✓", color = Accent, fontSize = 18.sp)
                }
            }
        }
        Group("Icon pack") {
            ChoiceRow("System default", selected = settings.iconPack == null) {
                viewModel.update { it.copy(iconPack = null) }
            }
            iconPacks.forEach { pack ->
                ChoiceRow(pack.label, selected = settings.iconPack == pack.packageName) {
                    viewModel.update { it.copy(iconPack = pack.packageName) }
                }
            }
            if (iconPacks.isEmpty()) Hint("No ADW/Nova-compatible icon packs are installed.")
        }
    }
    Section("APPEARANCE/favourites") {
        Group("Favourites") {
            SwitchRow(stringResource(R.string.settings_screen_show_app_icons), settings.showIcons) { v -> viewModel.update { it.copy(showIcons = v) } }
            SliderRow(
                "Text size",
                "${settings.favouriteTextSp} sp",
                settings.favouriteTextSp.toFloat(),
                24f..48f,
            ) { v -> viewModel.update { it.copy(favouriteTextSp = v.toInt()) } }
            SwitchRow(
                "Adapt text colour to the wallpaper",
                settings.adaptiveText,
                subtitle = stringResource(R.string.settings_screen_dark_text_on_light_wallpapers),
            ) { v -> viewModel.update { it.copy(adaptiveText = v) } }
        }
    }
    Section("APPEARANCE/screen") {
        Group("Full screen") {
            ChoiceRow("Off", selected = settings.fullscreenMode == "off") { viewModel.update { it.copy(fullscreenMode = "off") } }
            ChoiceRow("Hide the status bar", selected = settings.fullscreenMode == "status") { viewModel.update { it.copy(fullscreenMode = "status") } }
            ChoiceRow("Hide the status and navigation bars", selected = settings.fullscreenMode == "both") { viewModel.update { it.copy(fullscreenMode = "both") } }
            SwitchRow(
                "Keep clear of the camera cut-out",
                settings.avoidCutout,
                subtitle = stringResource(R.string.settings_screen_pushes_content_away_from_a),
            ) { v -> viewModel.update { it.copy(avoidCutout = v) } }
            SliderRow("Extra top padding", "${settings.extraTopPaddingDp} dp", settings.extraTopPaddingDp.toFloat(), 0f..100f) { v ->
                viewModel.update { it.copy(extraTopPaddingDp = v.roundToInt()) }
            }
            Hint("Swipe in from the screen edge to show the bars for a moment. The extra padding is added on top of the cut-out and applies on every screen of the launcher. Other apps are not affected.")
        }
        Group("Motion") {
            SwitchRow(
                "Launch animation",
                settings.launchAnimation,
                subtitle = stringResource(R.string.settings_screen_the_screen_shrinks_slightly_while),
            ) { v -> viewModel.update { it.copy(launchAnimation = v) } }
        }
    }
}

@Composable
private fun GesturesPage(settings: LauncherSettings, apps: List<AppInfo>, profile: ContextProfile?, openChooser: (String) -> Unit) {
    if (profile?.gestures != null) {
        Group { Hint("Profile \"${profile.name}\" is on and has its own gestures: what you change here changes that profile, not the normal ones.") }
    }
    Section("GESTURES/swipes") {
        Group("Swipes on the home screen") {
            NavRow("Swipe up", labelFor(settings.swipeUp, apps)) { openChooser("up") }
            NavRow("Swipe down", labelFor(settings.swipeDown, apps)) { openChooser("down") }
            NavRow("Swipe left", labelFor(settings.swipeLeftApp, apps)) { openChooser("left") }
            NavRow("Swipe right", labelFor(settings.swipeRightApp, apps)) { openChooser("right") }
            Hint(
                "Each swipe can open the drawer, search, the notification shade, car mode or any app. " +
                    "A short label shows what it will do while you swipe."
            )
        }
        Group("Taps on the home screen") {
            NavRow("Double tap", labelFor(settings.doubleTapAction, apps)) { openChooser("doubleTap") }
            NavRow("Triple tap", labelFor(settings.tripleTapAction, apps)) { openChooser("tripleTap") }
            NavRow("Hold", labelFor(settings.holdAction, apps)) { openChooser("hold") }
            Hint(
                "On empty space on the home screen. With a triple tap set, a double tap waits a moment to be sure. " +
                    "Hold opens the home menu (with Settings in it) unless you change it; one gesture must always stay on " +
                    "Home menu or Launcher settings, so you can never lose the way in."
            )
        }
    }
    val context = LocalContext.current
    Section("GESTURES/system") {
        Group("System actions") {
            InfoRow("Lock, recents, quick settings…", if (GestureService.isEnabled) "Ready ✓" else "Needs accessibility access")
            NavRow("Open accessibility settings") {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Hint(
                "Lock phone, Recent apps, Quick settings, Power menu and Screenshot are done by Android itself and need an " +
                    "accessibility service: switch on \"Rups Launcher: system gestures\" there. It reads nothing from the screen. " +
                    "Lock phone and Screenshot need Android 9 or newer. Flashlight, Camera, Phone dialer and Launcher settings need nothing extra; Do not disturb asks for its own access the first time."
            )
        }
    }
}

@Composable
private fun DrawerPage(viewModel: LauncherViewModel, settings: LauncherSettings) {
    Section("DRAWER/order") {
        Group("Order of apps") {
            DrawerSort.options.forEach { (key, label) ->
                ChoiceRow(label, selected = settings.drawerSort == key) { viewModel.update { it.copy(drawerSort = key) } }
            }
            Hint("Most used and Recently used count apps opened from the launcher. The A–Z letter strip only shows for A–Z and Z–A.")
        }
        Group("What counts as most used") {
            UsageWindow.options.forEach { (key, label) ->
                ChoiceRow(label, selected = settings.mostUsedWindow == key) { viewModel.update { it.copy(mostUsedWindow = key) } }
            }
            Hint(
                "Used by every most-used list: the drawer order, and the home, drawer and car-mode recent-apps spots. " +
                    "A time window ignores older launches, and an app with none in the window drops out of the lists. " +
                    "Fading counts every launch, but one from two weeks ago counts half as much as one from today. " +
                    "The launcher only began recording days with this version, so the windowed modes fill up from now."
            )
        }
    }
    Section("DRAWER/layout") {
        Group("Layout") {
            ChoiceRow("List (icon and name)", selected = settings.drawerLayout == "list") { viewModel.update { it.copy(drawerLayout = "list") } }
            ChoiceRow("Icon grid", selected = settings.drawerLayout == "grid") { viewModel.update { it.copy(drawerLayout = "grid") } }
            if (settings.drawerLayout == "grid") {
                SliderRow("Icon size", "${settings.drawerIconDp} dp", settings.drawerIconDp.toFloat(), 32f..80f) { v ->
                    viewModel.update { it.copy(drawerIconDp = v.roundToInt()) }
                }
                SliderRow("Columns", "${settings.drawerGridColumns}", settings.drawerGridColumns.toFloat(), 3f..7f) { v ->
                    viewModel.update { it.copy(drawerGridColumns = v.roundToInt()) }
                }
                SwitchRow(stringResource(R.string.settings_screen_show_names_under_the_icons), settings.drawerGridLabels, subtitle = stringResource(R.string.settings_screen_off_icons_only)) { v ->
                    viewModel.update { it.copy(drawerGridLabels = v) }
                }
            }
        }
        Group("Look") {
            SwitchRow(
                "Attach below the home screen",
                settings.drawerAttached,
                subtitle = stringResource(R.string.settings_screen_one_tall_page_that_slides),
            ) { v -> viewModel.update { it.copy(drawerAttached = v) } }
            SliderRow(
                "Background",
                "${settings.drawerOpacity}% solid",
                settings.drawerOpacity.toFloat(),
                0f..100f,
            ) { v -> viewModel.update { it.copy(drawerOpacity = v.toInt()) } }
        }
    }
    Section("DRAWER/folders") {
        Group("Folders in the drawer") {
            DrawerSort.options.forEach { (key, label) ->
                ChoiceRow("Order: $label", selected = settings.drawerFolderSort == key) { viewModel.update { it.copy(drawerFolderSort = key) } }
            }
            DrawerSort.folderPositions.forEach { (key, label) ->
                ChoiceRow("Position: $label", selected = settings.drawerFoldersPosition == key) {
                    viewModel.update { it.copy(drawerFoldersPosition = key) }
                }
            }
            SwitchRow(
                "Open folders as a popup",
                settings.drawerFolderPopup,
                subtitle = stringResource(R.string.settings_screen_on_a_folder_opens_as),
            ) { v -> viewModel.update { it.copy(drawerFolderPopup = v) } }
            if (!settings.drawerFolderPopup) {
                SwitchRow(
                    "Folders always open",
                    settings.drawerInlineAlwaysOpen,
                    subtitle = stringResource(R.string.settings_screen_folder_contents_are_already_expanded),
                ) { v -> viewModel.update { it.copy(drawerInlineAlwaysOpen = v) } }
            }
            SwitchRow(
                "Show foldered apps in the list",
                settings.drawerShowFolderApps,
                subtitle = "Also list apps that are inside a folder as ordinary rows in the drawer, sorted with the other apps. They stay in their folder too",
            ) { v -> viewModel.update { it.copy(drawerShowFolderApps = v) } }
            Hint("A folder counts as used when any app inside it is. Mixed in, folders follow the apps' order above.")
        }
        Group("Folder popup in the drawer") {
            PopupLookRows(
                PopupLook(settings.drawerPopupGrid, settings.drawerPopupColumns, settings.drawerPopupTextSp, settings.drawerPopupOpacity, settings.drawerPopupDim),
            ) { look ->
                viewModel.update {
                    it.copy(
                        drawerPopupGrid = look.grid,
                        drawerPopupColumns = look.columns,
                        drawerPopupTextSp = look.textSp,
                        drawerPopupOpacity = look.opacity,
                        drawerPopupDim = look.dim,
                    )
                }
            }
        }
    }
    Section("DRAWER/search") {
        Group("Search ranking") {
            SwitchRow(
                "Learn from my searches",
                settings.learnSearches,
                subtitle = stringResource(R.string.settings_screen_for_each_text_you_type),
            ) { v -> viewModel.update { it.copy(learnSearches = v) } }
            NavRow("Forget what it learned", "${settings.searchPicks.size} searches") { viewModel.update { it.copy(searchPicks = emptyMap()) } }
            Hint("Kept on this phone. It is only in a backup if you include places and contacts.")
        }
        SearchExtrasGroup(viewModel, settings)
        Group("Web search when typing") {
            WebSearchEngine.entries.forEach { engine ->
                ChoiceRow(engine.label, selected = settings.webSearch == engine) {
                    viewModel.update { it.copy(webSearch = engine) }
                }
            }
        }
    }
    Section("DRAWER/recents") {
        Group("Content") {
            SwitchRow(stringResource(R.string.settings_screen_recent_apps), settings.showRecents) { v -> viewModel.update { it.copy(showRecents = v) } }
            if (settings.showRecents) {
                AppsSource.options.forEach { (key, label) ->
                    ChoiceRow("Show: $label", selected = settings.drawerRecentsSource == key) { viewModel.update { it.copy(drawerRecentsSource = key) } }
                }
            }
        }
    }
}

/** Switch for the parked-car card: asks for the location permission, which is only used while the launcher is on screen. */
@Composable
private fun ParkedCardGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) viewModel.update { it.copy(carParkedOn = true) }
    }
    Group("Parked car card") {
        SwitchRow(
            "Remember where I parked",
            settings.carParkedOn,
            subtitle = stringResource(R.string.settings_screen_shows_a_card_with_the),
        ) { on ->
            when {
                !on -> viewModel.update { it.copy(carParkedOn = false) }
                com.rubenrups.launcher.ui.hasLocationPermission(context) -> viewModel.update { it.copy(carParkedOn = true) }
                else -> ask.launch(com.rubenrups.launcher.ui.LOCATION_PERMISSIONS)
            }
        }
        if (settings.carParkedOn) {
            NavRow("Forget the saved spot", if (settings.parkedSpot != null) "saved" else "none") { viewModel.clearParked() }
        }
        Hint(
            "While car mode is open the launcher follows your position (location permission \"while using the app\"). " +
                "When one of your car Bluetooth devices disconnects, the last position becomes the parked spot. " +
                "It is kept on this phone only, and is not in backups. Choose the car devices under Car mode automation."
        )
    }
}

/** Switch for the speedometer card: asks for fine location (GPS speed) when it is switched on, plus unit and gauge. */
@Composable
private fun SpeedometerCardGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val ask = rememberPermissionAsk { granted ->
        if (granted) viewModel.update { it.copy(carSpeedoOn = true) }
    }
    Group("Speedometer card") {
        SwitchRow(
            "Show a speedometer",
            settings.carSpeedoOn,
            subtitle = stringResource(
                if (!settings.carSpeedoOn && ask.isPermanentlyDenied(android.Manifest.permission.ACCESS_FINE_LOCATION)) R.string.settings_screen_location_was_denied_switching_this_on
                else R.string.settings_screen_your_speed_from_the_gps,
            ),
        ) { on ->
            when {
                !on -> viewModel.update { it.copy(carSpeedoOn = false) }
                context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ->
                    viewModel.update { it.copy(carSpeedoOn = true) }
                else -> ask.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        if (settings.carSpeedoOn) {
            SwitchRow(stringResource(R.string.settings_screen_miles_per_hour), settings.carSpeedoMph, subtitle = stringResource(R.string.settings_screen_instead_of_km_h)) { v -> viewModel.update { it.copy(carSpeedoMph = v) } }
            SwitchRow(stringResource(R.string.settings_screen_arc_gauge), settings.carSpeedoGauge) { v -> viewModel.update { it.copy(carSpeedoGauge = v) } }
            if (settings.carSpeedoGauge) {
                SliderRow(
                    "Top of the scale", "${settings.carSpeedoMax} ${SpeedUnit.label(settings.carSpeedoMph)}",
                    settings.carSpeedoMax.toFloat(), SpeedoGauge.MAX_RANGE.first.toFloat()..SpeedoGauge.MAX_RANGE.last.toFloat(),
                ) { v -> viewModel.update { it.copy(carSpeedoMax = (v / 10f).roundToInt() * 10) } }
            }
        }
        Hint(
            "Needs precise location (\"while using the app\"). The GPS is only read while car mode is open, and switches " +
                "itself off after two minutes standing still; it wakes up when you move or come back to the launcher. " +
                "Top speed and average start over each time that happens."
        )
    }
}

/** The road-warning strip: on/off, above or below navigation, and the keywords that decide what counts as a warning. */
@Composable
private fun RoadWarningCardGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    Group("Road warning card") {
        SwitchRow(
            "Show Maps road warnings",
            settings.carWarnOn,
            subtitle = stringResource(R.string.settings_screen_a_highlighted_strip_while_google),
        ) { v -> viewModel.update { it.copy(carWarnOn = v) } }
        if (settings.carWarnOn) {
            ChoiceRow("Above the navigation card", !settings.carWarnBelow) { viewModel.setRoadWarningBelow(false) }
            ChoiceRow("Below the navigation card", settings.carWarnBelow) { viewModel.setRoadWarningBelow(true) }
            Field(settings.carWarnKeywords, "Keywords, comma separated (empty = defaults)") { v -> viewModel.update { it.copy(carWarnKeywords = v) } }
            Hint(
                "Maps has no fixed marker for road warnings and its wording depends on the app version and your language, so " +
                    "a notification from Maps counts as a warning when its title or text contains one of these keywords. " +
                    "Defaults: " + RoadWarning.DEFAULT_KEYWORDS.joinToString(", ") + ". It hides itself when the notification goes " +
                    "away or when the navigation card is hidden, and never makes a sound."
            )
        }
    }
}

@Composable
private fun DashboardPage(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    apps: List<AppInfo>,
    profile: ContextProfile?,
    openChooser: (String) -> Unit,
) {
    if (profile?.gestures != null || profile?.car != null) {
        Group {
            Hint(
                "Profile \"${profile.name}\" is on and has its own " +
                    listOfNotNull("car gestures".takeIf { profile.gestures != null }, "card layout".takeIf { profile.car != null }).joinToString(" and ") +
                    ": changes to those here go to that profile, not the normal ones."
            )
        }
    }
    Section("DASHBOARD/screen") {
        Group("Screen") {
            SwitchRow(
                "Keep the screen on",
                settings.keepScreenOn,
                subtitle = stringResource(R.string.settings_screen_while_car_mode_is_open),
            ) { v -> viewModel.update { it.copy(keepScreenOn = v) } }
            SwitchRow(
                "Scroll back to the top",
                settings.carAutoScrollTop,
                subtitle = stringResource(R.string.settings_screen_after_you_scroll_down_and),
            ) { v -> viewModel.update { it.copy(carAutoScrollTop = v) } }
            if (settings.carAutoScrollTop) {
                SliderRow("Wait", "${settings.carAutoScrollSeconds} s", settings.carAutoScrollSeconds.toFloat(), 3f..60f) { v ->
                    viewModel.update { it.copy(carAutoScrollSeconds = v.roundToInt()) }
                }
            }
            SwitchRow(
                "Remember car mode",
                settings.rememberCarMode,
                subtitle = stringResource(R.string.settings_screen_come_back_to_car_mode),
            ) { v -> viewModel.update { it.copy(rememberCarMode = v) } }
            SliderRow(
                "Background",
                "${settings.dashboardOpacity}% solid",
                settings.dashboardOpacity.toFloat(),
                0f..100f,
            ) { v -> viewModel.update { it.copy(dashboardOpacity = v.toInt()) } }
            Hint("Open car mode from the long-press menu, a swipe (see Gestures), or a favourites button (see Home screen).")
        }
        Group("Swipes in car mode") {
            NavRow("Double tap", labelFor(settings.carDoubleTapAction, apps)) { openChooser("carDouble") }
            NavRow("Triple tap", labelFor(settings.carTripleTapAction, apps)) { openChooser("carTriple") }
            NavRow("Swipe up", labelFor(settings.carSwipeUp, apps)) { openChooser("carUp") }
            NavRow("Swipe down", labelFor(settings.carSwipeDown, apps)) { openChooser("carDown") }
            NavRow("Swipe left", labelFor(settings.carSwipeLeft, apps)) { openChooser("carLeft") }
            NavRow("Swipe right", labelFor(settings.carSwipeRight, apps)) { openChooser("carRight") }
            Hint(
                "There is no close button in car mode: swipe (down by default), press back, or tap empty space. " +
                    "Swipes can skip tracks, close car mode or open an app."
            )
        }
    }
    Section("DASHBOARD/auto") {
        CarAutomationGroups(viewModel, settings)
    }
    Section("DASHBOARD/cards") {
        Group("Cards, in order") {
            val order = settings.dashboardOrder
            order.forEachIndexed { index, key ->
                val label = DashboardModules.all.firstOrNull { it.first == key }?.second ?: key
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        "▲",
                        color = if (index > 0) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 18.sp,
                        modifier = Modifier.accessibleButton("Move $label earlier", enabled = index > 0) { viewModel.swapDashboardCards(key, order[index - 1]) }.padding(12.dp),
                    )
                    Text(
                        "▼",
                        color = if (index < order.lastIndex) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 18.sp,
                        modifier = Modifier.accessibleButton("Move $label later", enabled = index < order.lastIndex) { viewModel.swapDashboardCards(key, order[index + 1]) }.padding(12.dp),
                    )
                    Text(
                        if (key in settings.dashboardHalf) "½" else "1",
                        color = if (key in settings.dashboardHalf) Accent else Color.White.copy(alpha = 0.6f),
                        fontSize = 18.sp,
                        modifier = Modifier
                            .accessibleButton(
                                if (key in settings.dashboardHalf) "$label is half width: make it full width" else "$label is full width: make it half width",
                            ) { viewModel.setDashboardCardHalf(key, key !in settings.dashboardHalf) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                    Switch(
                        checked = key !in settings.dashboardHidden,
                        onCheckedChange = { on -> viewModel.setDashboardCardHidden(key, !on) },
                        modifier = Modifier.padding(start = 4.dp, end = 12.dp),
                    )
                }
            }
            Hint(
                "Tap 1 / ½ to make a card half width: two half cards next to each other share a row (nice for the clock and glucose). You can also hold a card in car mode to move, resize or hide it. Navigation shows the next turn while a route is active, and Home / Work / Maps buttons otherwise, " +
                    "hourly weather needs the weather city (Home screen), and glucose is set up under its own category."
            )
        }
        // One block per car-mode card, generated from the card list, so a new card gets its display options automatically.
        Group("Card display") {
            DashboardModules.all.forEach { (key, label) ->
                Text(label, color = Accent, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
                SwitchRow(stringResource(R.string.settings_screen_show_card_title), CardDisplay.titleShown(key, settings.dashboardTitleHidden)) { v ->
                    viewModel.setDashboardCardTitleShown(key, v)
                }
                if (CardDisplay.hasEmptyState(key)) {
                    SwitchRow(
                        "Hide card when empty",
                        CardDisplay.hideWhenEmpty(key, settings.dashboardEmptyFlipped),
                        subtitle = stringResource(R.string.settings_screen_the_card_takes_no_space),
                    ) { v -> viewModel.setDashboardCardHideWhenEmpty(key, v) }
                }
            }
            Hint(
                "Applies to the car-mode profile you are editing. Hide card when empty is listed for cards that have an empty state; " +
                    "weather, recent apps, parked car, speedometer and road warning already hide themselves until they have something to show."
            )
        }
    }
    Section("DASHBOARD/places") {
        Group("Quick launch apps") {
            settings.carApps.forEachIndexed { index, key ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(labelFor(key, apps), color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        "▲",
                        color = if (index > 0) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 16.sp,
                        modifier = Modifier.clickable(enabled = index > 0) { viewModel.moveCarApp(index, -1) }.padding(12.dp),
                    )
                    Text(
                        "▼",
                        color = if (index < settings.carApps.lastIndex) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 16.sp,
                        modifier = Modifier.clickable(enabled = index < settings.carApps.lastIndex) { viewModel.moveCarApp(index, 1) }.padding(12.dp),
                    )
                    Text(stringResource(R.string.settings_screen_remove), color = Accent, fontSize = 13.sp, modifier = Modifier.clickable { viewModel.removeCarApp(index) }.padding(12.dp))
                }
            }
            NavRow("Add an app") { openChooser("carApp") }
            Hint("These show as big buttons on the Apps card in car mode, for maps, music, phone and so on.")
        }
        Group("Navigation places") {
            settings.destinations.forEachIndexed { index, place ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_screen_place, index + 1), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(
                        "▲",
                        color = if (index > 0) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 16.sp,
                        modifier = Modifier.clickable(enabled = index > 0) { viewModel.moveDestination(index, -1) }.padding(10.dp),
                    )
                    Text(
                        "▼",
                        color = if (index < settings.destinations.lastIndex) Color.White else Color.White.copy(alpha = 0.2f),
                        fontSize = 16.sp,
                        modifier = Modifier.clickable(enabled = index < settings.destinations.lastIndex) { viewModel.moveDestination(index, 1) }.padding(10.dp),
                    )
                    Text(stringResource(R.string.settings_screen_remove), color = Accent, fontSize = 13.sp, modifier = Modifier.clickable { viewModel.deleteDestination(index) }.padding(10.dp))
                }
                Field(place.name, "Name, e.g. Home or Gym") { v -> viewModel.updateDestination(index) { it.copy(name = v) } }
                Field(place.address, "Address") { v -> viewModel.updateDestination(index) { it.copy(address = v) } }
                Field(place.icon, "Icon (an emoji)") { v -> viewModel.updateDestination(index) { it.copy(icon = v.take(4)) } }
            }
            NavRow("Add a place") { viewModel.addDestination() }
            Hint(
                "While no route is active, the navigation card in car mode shows a button per place, plus Maps. Each " +
                    "starts Google Maps driving directions to its address. Places stay on this device and are not " +
                    "included in backups."
            )
        }
    }
    Section("DASHBOARD/perCard") {
        ParkedCardGroup(viewModel, settings)
        SpeedometerCardGroup(viewModel, settings)
        Group("Decider die card") {
            SwitchRow(stringResource(R.string.settings_screen_show_a_decider_die), settings.carDieOn, subtitle = stringResource(R.string.settings_screen_tap_to_roll_hold_to)) { v -> viewModel.update { it.copy(carDieOn = v) } }
        }
        RoadWarningCardGroup(viewModel, settings)
        Group("Volume card") {
            SwitchRow(stringResource(R.string.settings_screen_mute_button), settings.carVolumeMute, subtitle = stringResource(R.string.settings_screen_on_the_media_volume_row)) { v -> viewModel.update { it.copy(carVolumeMute = v) } }
            SwitchRow(stringResource(R.string.settings_screen_ringtone_volume_too), settings.carVolumeRing, subtitle = stringResource(R.string.settings_screen_a_second_slider_may_be)) { v ->
                viewModel.update { it.copy(carVolumeRing = v) }
            }
            Hint("The card follows the volume keys. Switch it on or off, move it and make it half width in the list further down.")
        }
        Group("Notifications card") {
            SliderRow("Notifications shown", "${settings.carNotificationCount}", settings.carNotificationCount.toFloat(), 2f..8f) { v ->
                viewModel.update { it.copy(carNotificationCount = v.roundToInt()) }
            }
            Hint("Lists your latest notifications in car mode: tap one to open it, ✕ to clear it. Needs notification access (see Notifications & media).")
        }
        Group("Media card") {
            SwitchRow(stringResource(R.string.settings_screen_album_art), settings.carMediaShowArt) { v -> viewModel.update { it.copy(carMediaShowArt = v) } }
            SwitchRow(stringResource(R.string.settings_screen_artist_name), settings.carMediaShowArtist) { v -> viewModel.update { it.copy(carMediaShowArtist = v) } }
            SwitchRow(stringResource(R.string.settings_screen_album_playlist), settings.carMediaShowAlbum, subtitle = stringResource(R.string.settings_screen_when_the_player_shares_it)) { v -> viewModel.update { it.copy(carMediaShowAlbum = v) } }
            SwitchRow(stringResource(R.string.settings_screen_the_player_s_extra_buttons), settings.carMediaShowExtras, subtitle = stringResource(R.string.settings_screen_like_shuffle_and_so_on)) { v ->
                viewModel.update { it.copy(carMediaShowExtras = v) }
            }
            SwitchRow(stringResource(R.string.settings_screen_seek_bar), settings.carMediaSeekBar, subtitle = stringResource(R.string.settings_screen_progress_and_drag_to_seek)) { v ->
                viewModel.update { it.copy(carMediaSeekBar = v) }
            }
        }
        Group("Recent apps card") {
            AppsSource.options.forEach { (key, label) ->
                ChoiceRow("Show: $label", selected = settings.carRecentsSource == key) { viewModel.update { it.copy(carRecentsSource = key) } }
            }
            Hint("Most used counts apps opened from the launcher. The card itself is switched on or off in the list below.")
        }
    }
}

@Composable
private fun GlucosePage(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    apps: List<AppInfo>,
    openChooser: (String) -> Unit,
) {
    Section("GLUCOSE/glucose") {
        Group("LibreLinkUp") {
            SwitchRow(stringResource(R.string.settings_screen_show_glucose), settings.glucoseEnabled) { v -> viewModel.update { it.copy(glucoseEnabled = v) } }
            if (settings.glucoseEnabled) {
                Field(settings.glucoseEmail, "LibreLinkUp email") { v -> viewModel.update { it.copy(glucoseEmail = v) } }
                Field(settings.glucosePassword, "LibreLinkUp password", password = true) { v ->
                    viewModel.update { it.copy(glucosePassword = v) }
                }
                NavRow(
                    "Tapping the value opens",
                    if (settings.glucoseApp.isBlank()) "LibreLink (automatic)" else labelFor(settings.glucoseApp, apps),
                ) { openChooser("glucose") }
                SwitchRow(stringResource(R.string.settings_screen_use_mmol_l_instead_of), settings.glucoseMmol) { v -> viewModel.update { it.copy(glucoseMmol = v) } }
                SliderRow(
                    "Low below",
                    "${formatGlucose(settings.glucoseLow, settings.glucoseMmol)} ${glucoseUnit(settings.glucoseMmol)}",
                    settings.glucoseLow.toFloat(),
                    50f..110f,
                ) { v -> viewModel.update { it.copy(glucoseLow = v.toInt()) } }
                SliderRow(
                    "High above",
                    "${formatGlucose(settings.glucoseHigh, settings.glucoseMmol)} ${glucoseUnit(settings.glucoseMmol)}",
                    settings.glucoseHigh.toFloat(),
                    120f..300f,
                ) { v -> viewModel.update { it.copy(glucoseHigh = v.toInt()) } }
            }
            Hint(
                "Use the login of a LibreLinkUp follower account your sensor is shared with (not the LibreLink account " +
                    "itself). It stays on this device and is never part of a backup. This uses an unofficial service that " +
                    "can change without notice. A reading older than 10 minutes is greyed out. Display only: never use it " +
                    "for treatment decisions."
            )
        }
    }
}

@Composable
private fun NotificationsPage(viewModel: LauncherViewModel, settings: LauncherSettings, listenerConnected: Boolean) {
    val context = LocalContext.current
    Section("NOTIFICATIONS/home") {
        Group("Show on the home screen") {
            SwitchRow(stringResource(R.string.settings_screen_notifications), settings.showNotifications) { v -> viewModel.update { it.copy(showNotifications = v) } }
            SwitchRow(stringResource(R.string.settings_screen_media_player), settings.showMedia) { v -> viewModel.update { it.copy(showMedia = v) } }
            SwitchRow(
                "Navigation",
                settings.showNavigation,
                subtitle = stringResource(R.string.settings_screen_next_turn_from_google_maps),
            ) { v -> viewModel.update { it.copy(showNavigation = v) } }
        }
        Group("Notifications on the home screen") {
            SwitchRow(stringResource(R.string.settings_screen_show_notifications), settings.showNotifications) { v -> viewModel.update { it.copy(showNotifications = v) } }
            if (settings.showNotifications) {
                listOf(
                    "top" to "Above the media player",
                    "below_media" to "Below the media player",
                    "below_widgets" to "Below the widgets",
                    "bottom" to "Under the favourites",
                ).forEach { (key, label) ->
                    ChoiceRow("Place: $label", selected = settings.notificationsPlacement == key) {
                        viewModel.update { it.copy(notificationsPlacement = key) }
                    }
                }
                listOf("card" to "Title and text on a panel", "compact" to "One line each on a panel", "plain" to "Plain text, no panel").forEach { (key, label) ->
                    ChoiceRow("Style: $label", selected = settings.notificationsStyle == key) { viewModel.update { it.copy(notificationsStyle = key) } }
                }
                SliderRow("Shown at once", "${settings.notificationsCount}", settings.notificationsCount.toFloat(), 1f..8f) { v ->
                    viewModel.update { it.copy(notificationsCount = v.roundToInt()) }
                }
                if (settings.notificationsStyle != "plain") {
                    SliderRow("Panel opacity", "${settings.notificationsOpacity}%", settings.notificationsOpacity.toFloat(), 0f..100f) { v ->
                        viewModel.update { it.copy(notificationsOpacity = v.roundToInt()) }
                    }
                }
                Hint("Swipe a notification sideways to dismiss it, tap it to open it. \"Under the favourites\" puts them at the bottom of the home screen.")
            }
        }
    }
    Section("NOTIFICATIONS/access") {
        Group("Access") {
            InfoRow("Notification access", if (listenerConnected) "Connected ✓" else "Not connected")
            NavRow("Open notification access settings") {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            NavRow("Open app info") {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            Hint(
                "The media player, notification list and navigation card need notification access. If the switch is " +
                    "greyed out (common for apps installed from a file), open App info → ⋮ menu → Allow restricted " +
                    "settings, then try again."
            )
        }
    }
}

@Composable
private fun AppsPage(viewModel: LauncherViewModel, settings: LauncherSettings, onAddWidget: () -> Unit) {
    val context = LocalContext.current
    val hidden by viewModel.hiddenApps.collectAsStateWithLifecycle()
    val userManager = remember { context.getSystemService(UserManager::class.java) }
    var profileVersion by remember { mutableIntStateOf(0) }
    val otherProfiles = remember(profileVersion) { userManager.userProfiles.filter { it != Process.myUserHandle() } }

    Section("APPS/widgets") {
        Group("Widgets") {
            settings.widgetIds.forEach { id ->
                val label = viewModel.widgets.info(id)?.loadLabel(context.packageManager)?.toString() ?: "Unavailable widget"
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.settings_screen_remove), color = Accent, fontSize = 14.sp, modifier = Modifier.clickable { viewModel.removeWidget(id) }.padding(8.dp))
                }
            }
            NavRow("Add widget", onClick = onAddWidget)
        }
    }
    Section("APPS/apps") {
        if (otherProfiles.isEmpty()) {
            Group("Work profile") {
                InfoRow("Status", "No work profile on this device")
                Hint(
                    "A work profile is a separate space for work apps (Android Enterprise, or apps like Shelter and Island). " +
                        "If you have one, its apps show in the drawer with a 💼 badge, and you can pause or resume them here. " +
                        "Without one there is nothing to set."
                )
            }
        }
        if (otherProfiles.isNotEmpty()) {
            Group("Work profile") {
                otherProfiles.forEach { user ->
                    val paused = remember(profileVersion, user) { userManager.isQuietModeEnabled(user) }
                    InfoRow("Work apps", if (paused) "Paused" else "Active")
                    NavRow(if (paused) "Resume work apps" else "Pause work apps") {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            runCatching { userManager.requestQuietModeEnabled(!paused, user) }
                        }
                        profileVersion++
                    }
                }
                Hint("Work apps appear in the drawer with a 💼 and a badge on their icon.")
            }
        }
        Group("Hidden apps") {
            if (hidden.isEmpty()) Hint("Long-press an app in the drawer and choose \"Hide app\".")
            hidden.forEach { app ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.settings_screen_unhide), color = Accent, fontSize = 14.sp, modifier = Modifier.clickable { viewModel.unhide(app) }.padding(8.dp))
                }
            }
        }
    }
}

@Composable
private fun BackupPage(viewModel: LauncherViewModel, settings: LauncherSettings, update: UpdateState) {
    val context = LocalContext.current
    var backupStatus by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(viewModel.backupJson().toByteArray()) }
            }.isSuccess
            backupStatus = when {
                !saved -> "Could not save the backup."
                settings.backupPassword.isNotEmpty() -> "Backup saved, with your logins protected by your backup password."
                else -> "Backup saved (without logins)."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }.getOrNull()
            val result = text?.let { viewModel.restoreBackup(it) }
            backupStatus = restoreMessage(result)
        }
    }
    val installedBuild = remember { UpdateChecker.installedBuild(context) }

    Section("BACKUP/backup") {
        Group("Backup") {
            SwitchRow(
                "Include places, contacts and car Bluetooth devices",
                settings.backupIncludePersonal,
                subtitle = stringResource(R.string.settings_screen_navigation_places_home_work_addresses),
            ) { v -> viewModel.update { it.copy(backupIncludePersonal = v) } }
            Field(settings.backupPassword, "Backup password for saved logins (optional)", password = true) { v ->
                viewModel.update { it.copy(backupPassword = v) }
            }
            NavRow("Save a backup file") { exportLauncher.launch("rups-launcher-backup.json") }
            NavRow("Restore from a backup file") { importLauncher.launch(arrayOf("*/*")) }
            backupStatus?.let { Hint(it) }
            Hint(
                "A backup holds favourites, folders, hidden apps and settings. Set a backup password once and every backup, " +
                    "automatic ones included, also carries your LibreLinkUp login and GitHub token, encrypted with it. The " +
                    "password is kept (encrypted) on this phone and is not in the file. Write it down somewhere safe: on a new " +
                    "phone you type it here before restoring, and it can't be recovered. Changing it only affects later backups."
            )
        }
        AutoBackupGroup(viewModel, settings)
    }
    Section("BACKUP/updates") {
        Group("Updates") {
            InfoRow("Installed", "build $installedBuild")
            SwitchRow(stringResource(R.string.settings_screen_check_automatically), settings.autoCheckUpdates) { v -> viewModel.update { it.copy(autoCheckUpdates = v) } }
            if (settings.autoCheckUpdates) {
                SwitchRow(stringResource(R.string.settings_screen_download_new_builds_on_wi), settings.autoDownloadUpdates) { v ->
                    viewModel.update { it.copy(autoDownloadUpdates = v) }
                }
            }
        }
        if (settings.autoCheckUpdates) {
            Group("Check every") {
                UpdateIntervals.forEach { (minutes, label) ->
                    ChoiceRow(label, selected = settings.updateCheckMinutes == minutes) {
                        viewModel.update { it.copy(updateCheckMinutes = minutes) }
                    }
                }
                Hint(
                    "Checks happen while the launcher is on screen. GitHub allows about 60 anonymous checks an hour, so " +
                        "1 minute is only safe with a token (Settings below); otherwise a check can fail until the hour is up."
                )
            }
        }
        Group("Install") {
            NavRow("Check for updates now") { viewModel.checkForUpdate(force = true) }
            when (update) {
                is UpdateState.Checking -> Hint("Checking…")
                is UpdateState.UpToDate -> Hint("You are up to date (build ${update.installed}).")
                is UpdateState.Available -> Hint("Build ${update.info.build} is available.")
                is UpdateState.Downloading -> Hint("Downloading build ${update.info.build}… ${update.percent}%")
                is UpdateState.Ready -> Hint("Build ${update.info.build} is downloaded and ready.")
                is UpdateState.Installing -> Hint("Installing build ${update.info.build}…")
                is UpdateState.Failed -> Hint(update.reason)
                UpdateState.Idle -> Unit
            }
            if (update is UpdateState.Available || update is UpdateState.Ready || (update is UpdateState.Failed && update.info != null)) {
                NavRow("Install update") { viewModel.installUpdate() }
            }
            Hint(
                "Android always asks you to confirm an install, and the first time asks you to allow " +
                    "\"Install unknown apps\" for this launcher."
            )
        }
        Group("GitHub token (optional)") {
            Field(settings.updateToken, "Read-only token", password = true) { v -> viewModel.update { it.copy(updateToken = v) } }
            Hint(
                "Only needed while the repository is private. Create a fine-grained token with read-only access to " +
                    "this repository's contents. It is stored on this device only."
            )
        }
    }
    Section("BACKUP/help") {
        Group("Setup") {
            NavRow("Open the setup guide") { viewModel.showOnboarding() }
            Hint("Home app, notification access, update permission and calendar, step by step.")
        }
        DiagnosticsGroup(installedBuild)
    }
}

/** The crash and gesture log: view the latest lines, copy them, share them, or clear them. */
@Composable
private fun DiagnosticsGroup(build: Int) {
    val context = LocalContext.current
    var log by remember { mutableStateOf(Diagnostics.read()) }
    val header = "Rups Launcher build $build · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MODEL}"
    Group("Diagnostics") {
        Text(
            if (log.isBlank()) "Nothing logged yet." else log.lines().filter { it.isNotBlank() }.takeLast(40).joinToString("\n"),
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        NavRow("Refresh") { log = Diagnostics.read() }
        NavRow("Copy log") {
            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Rups Launcher log", header + "\n" + log))
            android.widget.Toast.makeText(context, "Log copied", android.widget.Toast.LENGTH_SHORT).show()
        }
        NavRow("Share log") {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, header + "\n" + log)
            context.startActivity(Intent.createChooser(send, "Share log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        NavRow("Clear log") { Diagnostics.clear(); log = "" }
        Hint(
            "Crashes and what each gesture action did (for example when lock phone is not switched on). " +
                "It never contains settings values, logins or notifications. Paste it into the chat if something misbehaves."
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------

/** The look of a folder popup: list or grid, how many columns, text size, background opacity and dimming (percent). */
private data class PopupLook(val grid: Boolean, val columns: Int, val textSp: Int, val opacity: Int, val dim: Int)

/** The rows that edit one [PopupLook]; the home popup and the drawer popup each keep their own. */
@Composable
private fun PopupLookRows(look: PopupLook, onChange: (PopupLook) -> Unit) {
    ChoiceRow("List", selected = !look.grid) { onChange(look.copy(grid = false)) }
    ChoiceRow("Grid of icons", selected = look.grid) { onChange(look.copy(grid = true)) }
    if (look.grid) {
        SliderRow("Columns", "${look.columns}", look.columns.toFloat(), 2f..6f) { v -> onChange(look.copy(columns = v.roundToInt())) }
    }
    SliderRow("Text size", "${look.textSp} sp", look.textSp.toFloat(), 14f..28f) { v -> onChange(look.copy(textSp = v.toInt())) }
    SliderRow("Popup background", "${look.opacity}% solid", look.opacity.toFloat(), 0f..100f) { v -> onChange(look.copy(opacity = v.toInt())) }
    SliderRow("Dim the screen behind", "${look.dim}%", look.dim.toFloat(), 0f..80f) { v -> onChange(look.copy(dim = v.toInt())) }
}

/** The choices for how often to look for a new build: minutes to label. */
private val UpdateIntervals = listOf(
    1 to "Every minute",
    5 to "Every 5 minutes",
    15 to "Every 15 minutes",
    60 to "Every hour",
    180 to "Every 3 hours",
    360 to "Every 6 hours",
    1440 to "Once a day",
)

private fun labelFor(key: String, apps: List<AppInfo>): String =
    GestureActions.builtInLabel(key) ?: apps.firstOrNull { it.key == key }?.label ?: "Nothing"

/** Page title bar: an optional back chevron on the left, an optional action (Done) on the right. */
@Composable
private fun Header(
    title: String,
    backLabel: String? = null,
    onBack: () -> Unit = {},
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (backLabel != null) {
            Text(
                backLabel,
                color = Color.White,
                fontSize = 32.sp,
                modifier = Modifier.accessibleButton("Back", onClick = onBack).padding(end = 16.dp, top = 4.dp, bottom = 4.dp),
            )
        }
        Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
        if (actionLabel != null) {
            Text(actionLabel, color = Accent, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onAction).padding(8.dp))
        }
    }
}

/** A tappable card on the front page: icon, title, one line saying what is inside. */
@Composable
private fun CategoryRow(icon: String, title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .background(CardColor, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.09f), CircleShape), contentAlignment = Alignment.Center) {
            Text(icon, fontSize = 20.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text(summary, color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.4f), fontSize = 24.sp)
    }
}

/** A titled, rounded card holding related rows. */
/** The title of the group to scroll to when a page is opened from a shortcut (see LauncherViewModel.openSettings). */
internal val LocalSettingsSection = compositionLocalOf { "" }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val target = LocalSettingsSection.current
    val isTarget = title != null && target.isNotBlank() && title.equals(target, ignoreCase = true)
    val requester = remember { BringIntoViewRequester() }
    if (isTarget) {
        LaunchedEffect(Unit) {
            // Give the page a moment to lay out before scrolling to the group.
            delay(300)
            requester.bringIntoView()
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 20.dp).then(if (isTarget) Modifier.bringIntoViewRequester(requester) else Modifier)) {
        if (title != null && !LocalHideGroupTitle.current) {
            Text(
                title.uppercase(),
                color = Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            )
        }
        Column(Modifier.fillMaxWidth().background(CardColor, CardShape).padding(vertical = 6.dp), content = content)
    }
}

@Composable
internal fun Hint(text: String) =
    Text(text, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

@Composable
internal fun SwitchRow(label: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    // The whole row is one switch for a screen reader (label, subtitle and state together), not a row plus a second switch.
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = Color.White, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A row that does something or opens something; [value] shows the current choice on the right. */
@Composable
internal fun NavRow(label: String, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (value != null) Text(value, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
        // Decoration only: a screen reader should not read out the arrow.
        Text("›", color = Color.White.copy(alpha = 0.4f), fontSize = 20.sp, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics {})
    }
}

/** A read-only line: a label and its current state. */
@Composable
internal fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
    }
}

@Composable
internal fun SliderRow(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
internal fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    // One choice out of a group: announced as "selected" or "not selected".
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = Accent, fontSize = 18.sp, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
internal fun Field(value: String, placeholder: String, password: Boolean = false, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        placeholder = { Text(placeholder) },
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White.copy(alpha = 0.08f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** Automatic backups into a folder you choose, kept to the newest five. */
@Composable
private fun AutoBackupGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val status by viewModel.backupStatus.collectAsStateWithLifecycle()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            // Keep the right to write there after the picker closes (and after restarts).
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.update { it.copy(autoBackupFolder = uri.toString()) }
        }
    }
    Group("Automatic backup") {
        SwitchRow(stringResource(R.string.settings_screen_back_up_automatically), settings.autoBackup) { on -> viewModel.update { it.copy(autoBackup = on) } }
        NavRow(
            "Backup folder",
            settings.autoBackupFolder.takeIf { it.isNotBlank() }?.let { Uri.parse(it).lastPathSegment } ?: "Not chosen",
        ) { folderPicker.launch(null) }
        ChoiceRow("Every day", selected = settings.autoBackupDays == 1) { viewModel.update { it.copy(autoBackupDays = 1) } }
        ChoiceRow("Every week", selected = settings.autoBackupDays == 7) { viewModel.update { it.copy(autoBackupDays = 7) } }
        NavRow("Back up now") { scope.launch { viewModel.runBackup(force = true) } }
        status?.let { Hint(it) }
        if (settings.lastBackupMs > 0) {
            Hint("Last backup: " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(settings.lastBackupMs)))
        }
        Hint("Runs while the launcher is on screen and keeps the newest 5 files. Your logins are included, encrypted, only if you have set a backup password under Save a backup file.")
    }
}

/** Which extra answers the drawer's search box gives besides app names. */
@Composable
private fun SearchExtrasGroup(viewModel: LauncherViewModel, settings: LauncherSettings) {
    val contactsPermission = rememberPermissionAsk { granted ->
        viewModel.update { it.copy(searchContacts = granted) }
    }
    val context = LocalContext.current
    Group("Search extras") {
        SwitchRow(stringResource(R.string.settings_screen_calculator), settings.searchCalculator, subtitle = stringResource(R.string.settings_screen_type_12_7_or_3)) { on -> viewModel.update { it.copy(searchCalculator = on) } }
        SwitchRow(stringResource(R.string.settings_screen_unit_and_currency_conversion), settings.searchConversions, subtitle = stringResource(R.string.settings_screen_type_5_km_to_mi)) { on ->
            viewModel.update { it.copy(searchConversions = on) }
        }
        SwitchRow(stringResource(R.string.settings_screen_phone_settings_screens), settings.searchSystemScreens, subtitle = stringResource(R.string.settings_screen_type_wifi_battery_bluetooth)) { on ->
            viewModel.update { it.copy(searchSystemScreens = on) }
        }
        SwitchRow(stringResource(R.string.settings_screen_contacts), settings.searchContacts, subtitle = stringResource(R.string.settings_screen_finds_people_by_name_asks)) { on ->
            if (on && context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                contactsPermission.launch(Manifest.permission.READ_CONTACTS)
            } else {
                viewModel.update { it.copy(searchContacts = on) }
            }
        }
        Hint("Currency rates come from frankfurter.app (European Central Bank); only the amount and the two currency codes are sent.")
    }
}
