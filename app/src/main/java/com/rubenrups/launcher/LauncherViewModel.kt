package com.rubenrups.launcher

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rubenrups.launcher.data.AppEntry
import com.rubenrups.launcher.data.AppUsage
import com.rubenrups.launcher.data.CallContact
import com.rubenrups.launcher.data.HomeCards
import com.rubenrups.launcher.data.AppFolder
import com.rubenrups.launcher.data.AppInfo
import com.rubenrups.launcher.data.Entry
import com.rubenrups.launcher.data.FolderEntry
import com.rubenrups.launcher.data.FolderSort
import com.rubenrups.launcher.data.resolve
import com.rubenrups.launcher.widgets.WidgetHostManager
import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import com.rubenrups.launcher.data.AppRepository
import com.rubenrups.launcher.data.IconPack
import com.rubenrups.launcher.data.LauncherPrefs
import com.rubenrups.launcher.data.LastFixStore
import com.rubenrups.launcher.data.LauncherPrefsHolder
import com.rubenrups.launcher.data.Destination
import com.rubenrups.launcher.data.BackupScheduler
import com.rubenrups.launcher.data.GestureActions
import com.rubenrups.launcher.data.CardDisplay
import com.rubenrups.launcher.data.CarLayout
import com.rubenrups.launcher.data.ContextProfile
import com.rubenrups.launcher.data.MindfulRule
import com.rubenrups.launcher.data.opensOnDayOf
import com.rubenrups.launcher.notifications.NotificationStore
import com.rubenrups.launcher.data.GestureSet
import com.rubenrups.launcher.data.DashboardModules
import com.rubenrups.launcher.data.carLayout
import com.rubenrups.launcher.data.gestureSet
import com.rubenrups.launcher.data.withCarLayout
import com.rubenrups.launcher.data.withGestures
import com.rubenrups.launcher.data.DrawerSort
import com.rubenrups.launcher.data.SearchLearning
import com.rubenrups.launcher.data.ProfileSignals
import com.rubenrups.launcher.data.activeProfile
import com.rubenrups.launcher.data.focusActive
import com.rubenrups.launcher.data.withProfile
import com.rubenrups.launcher.data.GlucoseState
import com.rubenrups.launcher.data.UpdateManager
import com.rubenrups.launcher.data.VirtualApps
import com.rubenrups.launcher.data.UpdateState
import com.rubenrups.launcher.data.GlucoseStore
import com.rubenrups.launcher.data.LauncherSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** Which screen edge the dashboard slides in from (and back out to); NONE = fade and scale. */
enum class DashboardEdge { NONE, LEFT, RIGHT, TOP, BOTTOM }

/** What the pause screen shows: the app, its rule, and how often it was opened today. */
data class MindfulPrompt(val app: AppInfo, val rule: MindfulRule, val opensToday: Int)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val repository = AppRepository(application)
    val widgets = WidgetHostManager(application)
    private val prefs = LauncherPrefsHolder.get(application)

    val settings: StateFlow<LauncherSettings> = prefs.settings
    val iconVersion: StateFlow<Int> = repository.iconVersion

    /** True while focus mode is hiding its apps. Re-checked every 30 s so a schedule starts and ends on time. */
    val focusActive: StateFlow<Boolean> =
        combine(settings, flow { while (true) { emit(Unit); delay(30_000) } }) { s, _ -> s.focusActive() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value.focusActive())

    /** The context profile that is on right now (by hand, or by its time, charger or Bluetooth trigger). */
    val activeProfile: StateFlow<ContextProfile?> =
        combine(
            settings,
            ProfileSignals.charging,
            ProfileSignals.devices,
            flow { while (true) { emit(Unit); delay(30_000) } },
        ) { s, charging, devices, _ -> s.activeProfile(charging, devices) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The settings as the home screen should see them: the normal ones with the active profile laid over them. */
    val effectiveSettings: StateFlow<LauncherSettings> =
        combine(settings, activeProfile) { s, profile -> s.withProfile(profile) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value)

    /** The installed apps under the names the user gave them (the installed name where they gave none). */
    private val namedApps: StateFlow<List<AppInfo>> =
        combine(repository.apps, settings.map { it.appLabels }.distinctUntilChanged()) { apps, labels ->
            if (labels.isEmpty()) apps else apps.map { app -> labels[app.key]?.let { app.copy(label = it) } ?: app }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.apps.value)

    /** Every installed app, including the ones focus mode is hiding (settings need to be able to untick them). */
    val installedApps: StateFlow<List<AppInfo>> = namedApps

    /** Installed apps plus the launcher's own buttons (App drawer, Dashboard), which behave like apps in lists. */
    private val appsWithButtons: StateFlow<List<AppInfo>> =
        namedApps.map { it + VirtualApps.all }.stateIn(viewModelScope, SharingStarted.Eagerly, VirtualApps.all)

    /** Apps the user hasn't hidden: what the drawer and search show. */
    val visibleApps: StateFlow<List<AppInfo>> =
        combine(
            appsWithButtons,
            effectiveSettings.map { it.hidden }.distinctUntilChanged(),
            focusActive,
            settings.map { it.focusApps }.distinctUntilChanged(),
        ) { apps, hidden, focus, focusApps ->
            apps.filter { it.key !in hidden && !(focus && it.key in focusApps) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hiddenApps: StateFlow<List<AppInfo>> =
        combine(appsWithButtons, settings.map { it.hidden }.distinctUntilChanged()) { apps, hidden ->
            apps.filter { it.key in hidden }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Favourites (apps and folders) in the user's order, silently dropping uninstalled apps. */
    val favourites: StateFlow<List<Entry>> =
        combine(namedApps, effectiveSettings, focusActive) { allApps, s, focus ->
            val apps = if (focus) allApps.filter { it.key !in s.focusApps } else allApps
            val byKey = apps.associateBy { it.key }
            val folders = s.folders.associateBy { it.key }
            val result = ArrayList<Entry>()
            for (key in s.favourites) {
                val folder = folders[key]
                val app = byKey[key] ?: VirtualApps.byKey(key)
                if (folder != null) {
                    result.add(folder.resolve(byKey, s.usage))
                } else if (app != null) {
                    result.add(AppEntry(app))
                }
            }
            result
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Top-level drawer rows: folders, plus every visible app that isn't inside a folder. */
    val drawerEntries: StateFlow<List<Entry>> =
        combine(
            visibleApps,
            settings.map { it.folders }.distinctUntilChanged(),
            settings.map { it.usage }.distinctUntilChanged(),
            settings.map { listOf(it.drawerSort, it.drawerFolderSort, it.drawerFoldersPosition, it.mostUsedWindow) }.distinctUntilChanged(),
            settings.map { it.drawerShowFolderApps }.distinctUntilChanged(),
        ) { apps, folders, usage, order, showFolderApps ->
            val byKey = apps.associateBy { it.key }
            val all = ArrayList<Entry>()
            folders.forEach { f -> all.add(f.resolve(byKey, usage)) }
            // The App drawer button can sit in a folder, but listing it loose inside the drawer itself would be silly.
            // With drawerShowFolderApps the apps inside folders get a plain row here too (like in search).
            DrawerSort.listedAppKeys(apps.map { it.key }, folders, showFolderApps, VirtualApps.drawer.key)
                .forEach { k -> byKey[k]?.let { all.add(AppEntry(it)) } }
            DrawerSort.arrange(all, appSort = order[0], folderSort = order[1], folderPosition = order[2], usage = usage, window = order[3])
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _drawerOpen = MutableStateFlow(false)
    val drawerOpen: StateFlow<Boolean> = _drawerOpen.asStateFlow()

    /** True when the drawer should open with the search field focused (search button, swipe-down action). */
    private val _focusSearch = MutableStateFlow(false)
    val focusSearch: StateFlow<Boolean> = _focusSearch.asStateFlow()

    /** Text typed on a hardware keyboard from the home screen, handed to the drawer's search field. */
    private val _initialQuery = MutableStateFlow("")
    val initialQuery: StateFlow<String> = _initialQuery.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    // Car mode comes back after the launcher restarts, if it was open and remembering is on.
    private val _dashboardOpen = MutableStateFlow(settings.value.rememberCarMode && settings.value.carModeWasOpen)
    val dashboardOpen: StateFlow<Boolean> = _dashboardOpen.asStateFlow()

    /** Counts up each time a real app is launched; the UI plays its launch animation on every change. */
    private val _launchPulse = MutableStateFlow(0)
    val launchPulse: StateFlow<Int> = _launchPulse.asStateFlow()

    // New installs start with the setup guide; anyone who already has favourites is an existing user and skips it.
    private val _onboardingOpen = MutableStateFlow(!settings.value.onboardingDone && settings.value.favourites.isEmpty())
    val onboardingOpen: StateFlow<Boolean> = _onboardingOpen.asStateFlow()

    private val _dashboardEdge = MutableStateFlow(DashboardEdge.NONE)
    val dashboardEdge: StateFlow<DashboardEdge> = _dashboardEdge.asStateFlow()

    val updateState: StateFlow<UpdateState> = UpdateManager.state

    private val glucoseStore = GlucoseStore()
    val glucose: StateFlow<GlucoseState> = glucoseStore.state

    init {
        ProfileSignals.start(application)
        // A profile that opens car mode does so when it switches on, and closes it again when it ends.
        viewModelScope.launch {
            var openedByProfile = false
            activeProfile.map { it?.id to (it?.openCar == true) }.distinctUntilChanged().drop(1).collect { (_, openCar) ->
                if (openCar) {
                    CarMode.autoOpen(getApplication())
                    openedByProfile = true
                } else if (openedByProfile) {
                    CarMode.autoClose(getApplication())
                    openedByProfile = false
                }
            }
        }
        if (!settings.value.onboardingDone && settings.value.favourites.isNotEmpty()) update { it.copy(onboardingDone = true) }
        // Bluetooth / charging triggers (see CarTriggerReceiver) open and close car mode while we are running.
        viewModelScope.launch {
            CarMode.requests.collect { open ->
                if (open) {
                    closeDrawer()
                    _dashboardEdge.value = DashboardEdge.NONE
                }
                _dashboardOpen.value = open
            }
        }
        viewModelScope.launch {
            settings.map { it.iconPack }.distinctUntilChanged().collect { repository.setIconPack(it) }
        }
    }

    fun openDrawer(focusSearch: Boolean = false, initialQuery: String = "") {
        _focusSearch.value = focusSearch
        _initialQuery.value = initialQuery
        _drawerOpen.value = true
    }

    fun closeDrawer() {
        _drawerOpen.value = false
        _focusSearch.value = false
        _initialQuery.value = ""
        searchQuery = ""
    }

    /** What is typed in the drawer's search field right now, so the app you then pick can be remembered for it. */
    @Volatile
    private var searchQuery: String = ""

    fun setSearchQuery(query: String) {
        searchQuery = query
    }

    /** True while nothing is covering the home screen, so a typed character should start a search. */
    fun canTypeToSearch() = !_drawerOpen.value && !_settingsOpen.value && !_dashboardOpen.value

    /**
     * Opens the Libre app: the one chosen in settings, else the first installed app that looks like LibreLink
     * (its package is com.freestylelibre… and varies by country; "LibreLinkUp" is the follower app, not it).
     * With none found, falls back to the dashboard so the tap still does something.
     */
    fun openGlucoseApp() {
        val apps = repository.apps.value
        val chosen = settings.value.glucoseApp
        val app = apps.firstOrNull { chosen.isNotBlank() && it.key == chosen }
            ?: apps.firstOrNull { it.packageName.startsWith("com.freestylelibre") }
            ?: apps.firstOrNull { it.label.contains("librelink", ignoreCase = true) && !it.label.contains("up", ignoreCase = true) }
        if (app != null) launch(app) else setDashboardOpen(true)
    }

    /** Background checks respect the on/off setting and the chosen interval; [force] is the user's own "check now". */
    fun checkForUpdate(force: Boolean = false) {
        val s = settings.value
        if (!force && !s.autoCheckUpdates) return
        viewModelScope.launch { UpdateManager.check(getApplication(), s.updateToken, force, s.autoDownloadUpdates, s.updateCheckMinutes * 60_000L) }
    }

    fun installUpdate() {
        viewModelScope.launch { UpdateManager.installNow(getApplication(), settings.value.updateToken) }
    }

    // ----- focus mode -----

    /** Starts focus mode by hand (and ends any pause), or turns the by-hand part off. */
    fun setFocusManual(on: Boolean) = update { it.copy(focusManual = on, focusSnoozeUntil = if (on) 0L else it.focusSnoozeUntil) }

    /** Pauses focus mode (by hand or scheduled) for [minutes]. */
    fun pauseFocus(minutes: Int) = update { it.copy(focusSnoozeUntil = System.currentTimeMillis() + minutes * 60_000L) }

    // ----- automatic backups -----

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    /** Writes a backup if one is due (or [force]d). Called from the launcher's periodic loop and the settings button. */
    suspend fun runBackup(force: Boolean = false) {
        val s = settings.value
        if (!force && !BackupScheduler.isDue(s)) return
        val problem = withContext(Dispatchers.IO) { BackupScheduler.write(getApplication(), prefs) }
        _backupStatus.value = problem ?: "Backed up just now."
    }

    fun showOnboarding() { _onboardingOpen.value = true }

    fun finishOnboarding() {
        _onboardingOpen.value = false
        update { it.copy(onboardingDone = true) }
    }

    fun addCallContact(name: String, number: String) = update { s ->
        if (number.isBlank() || s.callContacts.any { it.number == number }) s else s.copy(callContacts = s.callContacts + CallContact(name, number))
    }

    fun removeCallContact(index: Int) = update { s -> s.copy(callContacts = s.callContacts.filterIndexed { i, _ -> i != index }) }

    fun moveCallContact(index: Int, delta: Int) = update { s ->
        val to = index + delta
        if (index !in s.callContacts.indices || to !in s.callContacts.indices) {
            s
        } else {
            s.copy(callContacts = s.callContacts.toMutableList().apply { add(to, removeAt(index)) })
        }
    }

    /** Edits the car layout you can see: the active profile's own layout when it has one, otherwise the normal one. */
    private fun editCarLayout(transform: (CarLayout) -> CarLayout) = update { s ->
        val active = activeProfile.value
        val own = active?.car
        if (active != null && own != null) {
            s.copy(profiles = s.profiles.map { if (it.id == active.id) it.copy(car = transform(own)) else it })
        } else {
            s.withCarLayout(transform(s.carLayout()))
        }
    }

    /** Edits the gestures you can see: the active profile's own set when it has one, otherwise the normal ones. */
    fun updateGestures(transform: (GestureSet) -> GestureSet) = update { s ->
        val active = activeProfile.value
        val own = active?.gestures
        if (active != null && own != null) {
            s.copy(profiles = s.profiles.map { if (it.id == active.id) it.copy(gestures = transform(own)) else it })
        } else {
            s.withGestures(transform(s.gestureSet()))
        }
    }

    /** Sets where the road-warning strip sits and moves it next to the navigation card in the layout you can see. */
    fun setRoadWarningBelow(below: Boolean) {
        update { it.copy(carWarnBelow = below) }
        editCarLayout { c ->
            c.copy(order = com.rubenrups.launcher.notifications.RoadWarning.place(c.order, DashboardModules.WARNING, DashboardModules.NAVIGATION, below))
        }
    }

    /** Follows the drive: the newest position, kept so it can become the parked spot when the car's Bluetooth lets go. */
    fun recordFix(fix: com.rubenrups.launcher.data.GeoFix) = LastFixStore.put(getApplication(), fix)

    /** Persists the newest position when tracking stops. */
    fun flushFix() = LastFixStore.flush(getApplication())

    /** Saves the newest position as the parked spot; false when there is none recent enough (a few minutes) to trust. */
    fun parkHere(): Boolean {
        val fix = LastFixStore.recent(getApplication(), LastFixStore.PARK_NOW_MAX_AGE_MS) ?: return false
        update { it.copy(parkedSpot = fix) }
        return true
    }

    fun clearParked() = update { it.copy(parkedSpot = null) }

    fun addCarApp(key: String) = editCarLayout { c -> if (key.isBlank() || key in c.apps) c else c.copy(apps = c.apps + key) }

    fun removeCarApp(index: Int) = editCarLayout { c -> c.copy(apps = c.apps.filterIndexed { i, _ -> i != index }) }

    fun moveCarApp(index: Int, delta: Int) = editCarLayout { c ->
        val to = index + delta
        if (index !in c.apps.indices || to !in c.apps.indices) c else c.copy(apps = c.apps.toMutableList().apply { add(to, removeAt(index)) })
    }

    fun addDestination() = update { it.copy(destinations = it.destinations + Destination("", "")) }

    fun updateDestination(index: Int, transform: (Destination) -> Destination) = update { s ->
        s.copy(destinations = s.destinations.mapIndexed { i, d -> if (i == index) transform(d) else d })
    }

    fun deleteDestination(index: Int) = update { s -> s.copy(destinations = s.destinations.filterIndexed { i, _ -> i != index }) }

    fun moveDestination(index: Int, delta: Int) = update { s ->
        val to = index + delta
        if (index !in s.destinations.indices || to !in s.destinations.indices) {
            s
        } else {
            s.copy(destinations = s.destinations.toMutableList().apply { add(to, removeAt(index)) })
        }
    }

    /** Swaps two car-mode cards in the stored order. */
    fun swapDashboardCards(a: String, b: String) = editCarLayout { c ->
        val i = c.order.indexOf(a)
        val j = c.order.indexOf(b)
        if (i < 0 || j < 0) c else c.copy(order = c.order.toMutableList().apply { this[i] = b; this[j] = a })
    }

    fun setDashboardCardHidden(key: String, hidden: Boolean) = editCarLayout { c ->
        c.copy(hidden = if (hidden) c.hidden + key else c.hidden - key)
    }

    /** "Show card title" for one car-mode card: the title row is dropped while it is off. */
    fun setDashboardCardTitleShown(key: String, shown: Boolean) = editCarLayout { c ->
        c.copy(titleHidden = if (shown) c.titleHidden - key else c.titleHidden + key)
    }

    /** "Hide card when empty" for one car-mode card; stored only as a difference from the card's own default. */
    fun setDashboardCardHideWhenEmpty(key: String, hide: Boolean) = editCarLayout { c ->
        c.copy(emptyFlipped = CardDisplay.withHideWhenEmpty(key, hide, c.emptyFlipped))
    }

    fun moveHeaderItem(key: String, by: Int) = update { s ->
        val i = s.headerOrder.indexOf(key)
        val j = i + by
        if (i < 0 || j !in s.headerOrder.indices) s else s.copy(headerOrder = s.headerOrder.toMutableList().apply { add(j, removeAt(i)) })
    }

    fun setDashboardCardHalf(key: String, half: Boolean) = editCarLayout { c ->
        c.copy(half = if (half) c.half + key else c.half - key)
    }

    fun dismissUpdate(build: Int) = update { it.copy(dismissedUpdate = build) }

    /** Short text for what a swipe will do, shown while swiping; null when the swipe is set to do nothing. */
    fun actionHint(key: String): String? {
        if (key.isBlank()) return null
        GestureActions.builtInLabel(key)?.let { return it }
        return repository.apps.value.firstOrNull { it.key == key }?.let { "Open ${it.label}" }
    }

    fun launchByKey(key: String, from: DashboardEdge = DashboardEdge.NONE) {
        if (key.startsWith("action:")) com.rubenrups.launcher.data.Diagnostics.log("gesture $key")
        if (key == ACTION_DASHBOARD) {
            setDashboardOpen(true, from)
            return
        }
        when (key) {
            GestureActions.SETTINGS -> { setSettingsOpen(true); return }
            GestureActions.FLASHLIGHT -> { Flashlight.toggle(getApplication()); return }
            GestureActions.CAMERA -> { startExternal(android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); return }
            GestureActions.DIALER -> { startExternal(android.content.Intent(android.content.Intent.ACTION_DIAL)); return }
            GestureActions.DND -> { toggleDoNotDisturb(); return }
            GestureActions.PROFILE -> { cycleProfile(); return }
            GestureActions.NEXT, GestureActions.PREVIOUS, GestureActions.PLAY_PAUSE,
            GestureActions.SEEK_FORWARD, GestureActions.SEEK_BACK -> { mediaAction(key); return }
            in GestureActions.needsAccessibility -> { systemAction(key); return }
        }
        repository.apps.value.firstOrNull { it.key == key }?.let { launch(it) }
    }

    /** Controls the player that is showing on the media card; does nothing (and logs it) when nothing is playing. */
    private fun mediaAction(key: String) {
        val media = NotificationStore.media.value
        val controller = media?.controller
        val controls = controller?.transportControls
        if (controls == null) {
            com.rubenrups.launcher.data.Diagnostics.log("gesture $key not done: no active player")
            return
        }
        when (key) {
            GestureActions.NEXT -> controls.skipToNext()
            GestureActions.PREVIOUS -> controls.skipToPrevious()
            GestureActions.PLAY_PAUSE -> if (media?.isPlaying == true) controls.pause() else controls.play()
            GestureActions.SEEK_FORWARD, GestureActions.SEEK_BACK -> {
                val position = controller.playbackState?.position ?: return
                val step = if (key == GestureActions.SEEK_FORWARD) SEEK_STEP_MS else -SEEK_STEP_MS
                controls.seekTo((position + step).coerceAtLeast(0L))
            }
        }
    }

    private fun startExternal(intent: android.content.Intent) {
        runCatching { getApplication<Application>().startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Switches between everything allowed and priority-only; asks for the notification-policy grant the first time. */
    private fun toggleDoNotDisturb() {
        val context = getApplication<Application>()
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        if (!manager.isNotificationPolicyAccessGranted) {
            com.rubenrups.launcher.data.Diagnostics.log("gesture ${GestureActions.DND} not done: no do-not-disturb access")
            android.widget.Toast.makeText(context, "Allow Rups Launcher under Do Not Disturb access, then try again", android.widget.Toast.LENGTH_LONG).show()
            startExternal(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val quiet = manager.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        manager.setInterruptionFilter(
            if (quiet) android.app.NotificationManager.INTERRUPTION_FILTER_ALL else android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
        )
    }

    /** Runs an action through the accessibility service; if that is not switched on yet, opens its settings. */
    private fun systemAction(key: String) {
        if (GestureService.perform(key)) return
        com.rubenrups.launcher.data.Diagnostics.log("gesture $key not done: accessibility service on=${GestureService.isEnabled}")
        val context = getApplication<Application>()
        android.widget.Toast.makeText(context, "Switch on Rups Launcher: system gestures under Accessibility", android.widget.Toast.LENGTH_LONG).show()
        context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun backupJson(): String = prefs.exportJson()

    /** Null when the file is not one of our backups; otherwise what happened to its saved logins. */
    fun restoreBackup(json: String): LauncherPrefs.LoginsResult? = prefs.importJson(json, prefs.settings.value.backupPassword)

    fun setSettingsOpen(open: Boolean) { _settingsOpen.value = open }

    /** The settings page to show first the next time settings open ("" = the front page). Read once by the screen. */
    private var settingsStartPage: String = ""
    private var settingsStartSection: String = ""

    /**
     * Opens settings straight at a page (a name from the settings screen, such as "DASHBOARD" or "GLUCOSE"),
     * scrolled to the group with the given title.
     */
    fun openSettings(page: String, section: String = "") {
        settingsStartPage = page
        settingsStartSection = section
        _settingsOpen.value = true
    }

    fun takeSettingsStartPage(): String = settingsStartPage.also { settingsStartPage = "" }

    fun takeSettingsStartSection(): String = settingsStartSection.also { settingsStartSection = "" }

    fun setDashboardOpen(open: Boolean, from: DashboardEdge = DashboardEdge.NONE) {
        // Closing keeps the last edge, so the dashboard leaves the way it came.
        if (open) {
            closeDrawer()
            _dashboardEdge.value = from
        }
        _dashboardOpen.value = open
        update { it.copy(carModeWasOpen = open) }
        CarMode.noteManualChange(getApplication(), open)
    }

    /** One poll of LibreLinkUp; the caller decides the rhythm (see LauncherApp). No-op while the feature is off. */
    suspend fun refreshGlucose() {
        val s = settings.value
        if (!s.glucoseEnabled || s.glucoseEmail.isBlank() || s.glucosePassword.isBlank()) {
            glucoseStore.clear()
            return
        }
        glucoseStore.refresh(s.glucoseEmail.trim(), s.glucosePassword)
    }

    /** Back to the plain home screen (Home pressed). [fromAnotherApp]: the launcher was in the background. */
    fun closeAll(fromAnotherApp: Boolean = false) {
        closeDrawer()
        _settingsOpen.value = false
        // Coming back from another app, car mode stays up (if you asked for that); pressing Home on the launcher itself leaves it.
        if (!(fromAnotherApp && settings.value.rememberCarMode)) setDashboardOpen(false)
    }

    fun update(transform: (LauncherSettings) -> LauncherSettings) = prefs.update(transform)

    /** Edits the favourites you can see: the active profile's own list when it has one, otherwise the normal list. */
    private fun editFavourites(transform: (List<String>) -> List<String>) = update { s ->
        val active = activeProfile.value
        if (active != null && active.ownFavourites) {
            s.copy(profiles = s.profiles.map { if (it.id == active.id) it.copy(favourites = transform(it.favourites)) else it })
        } else {
            s.copy(favourites = transform(s.favourites))
        }
    }

    fun addFavouriteKey(key: String) = editFavourites { if (key in it) it else it + key }

    fun removeFavouriteKey(key: String) = editFavourites { it - key }

    fun addFavourite(app: AppInfo) = addFavouriteKey(app.key)

    fun removeFavourite(app: AppInfo) = removeFavouriteKey(app.key)

    fun moveFavourite(from: Int, to: Int) = editFavourites { list ->
        if (from !in list.indices || to !in list.indices || from == to) list else list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Hiding also drops the app from favourites and folders, so it can't linger anywhere visible. */
    fun hide(app: AppInfo) = update { s ->
        s.copy(
            hidden = s.hidden + app.key,
            favourites = s.favourites - app.key,
            profiles = s.profiles.map { it.copy(favourites = it.favourites - app.key) },
            folders = s.folders.map { it.copy(appKeys = it.appKeys - app.key) },
        )
    }

    fun unhide(app: AppInfo) = update { it.copy(hidden = it.hidden - app.key) }

    /** Gives an app a name of your own; a blank name goes back to the installed one. */
    fun renameApp(app: AppInfo, label: String) = update { s ->
        val name = label.trim()
        s.copy(appLabels = if (name.isEmpty()) s.appLabels - app.key else s.appLabels + (app.key to name))
    }

    fun toggleSearchHidden(app: AppInfo) = update { s ->
        s.copy(searchHidden = if (app.key in s.searchHidden) s.searchHidden - app.key else s.searchHidden + app.key)
    }

    /** Creates a folder, optionally seeded with [firstApp]. An app lives in at most one folder. */
    fun createFolder(name: String, firstApp: AppInfo? = null): String {
        val id = UUID.randomUUID().toString()
        update { s ->
            val cleaned = s.folders.map { f -> f.copy(appKeys = f.appKeys - firstApp?.key.orEmpty()) }
            s.copy(folders = cleaned + AppFolder(id, name, listOfNotNull(firstApp?.key)))
        }
        return id
    }

    fun addToFolder(app: AppInfo, folderId: String) = update { s ->
        s.copy(folders = s.folders.map { f ->
            when {
                f.id == folderId -> f.copy(appKeys = (f.appKeys - app.key) + app.key)
                else -> f.copy(appKeys = f.appKeys - app.key)
            }
        })
    }

    /** Whether the folder's apps also get a plain row in the drawer list (the per-folder counterpart of the global setting). */
    fun setFolderShowInDrawer(folderId: String, show: Boolean) = update { s ->
        s.copy(folders = s.folders.map { f -> if (f.id == folderId) f.copy(showInDrawer = show) else f })
    }

    fun removeFromFolder(app: AppInfo) = update { s ->
        s.copy(folders = s.folders.map { it.copy(appKeys = it.appKeys - app.key) })
    }

    /**
     * Switching to Manual freezes the order you currently see, so nothing jumps around;
     * from there [swapInFolder] moves apps one step at a time.
     */
    fun setFolderSort(entry: FolderEntry, sort: FolderSort) = update { s ->
        s.copy(folders = s.folders.map { f ->
            when {
                f.id != entry.folder.id -> f
                sort == FolderSort.MANUAL -> {
                    val shown = entry.apps.map { it.key }
                    f.copy(sort = sort, appKeys = shown + (f.appKeys - shown.toSet()))
                }
                else -> f.copy(sort = sort)
            }
        })
    }

    fun setFolderIcon(folderId: String, icon: String?) = update { s ->
        s.copy(folders = s.folders.map { if (it.id == folderId) it.copy(icon = icon) else it })
    }

    fun swapInFolder(folderId: String, keyA: String, keyB: String) = update { s ->
        s.copy(folders = s.folders.map { f ->
            val i = f.appKeys.indexOf(keyA)
            val j = f.appKeys.indexOf(keyB)
            if (f.id != folderId || i < 0 || j < 0) {
                f
            } else {
                f.copy(appKeys = f.appKeys.toMutableList().apply { this[i] = keyB; this[j] = keyA })
            }
        })
    }

    fun renameFolder(folderId: String, name: String) = update { s ->
        s.copy(folders = s.folders.map { if (it.id == folderId) it.copy(name = name) else it })
    }

    /** Deleting a folder returns its apps to the top-level list; nothing is uninstalled. */
    fun deleteFolder(folder: AppFolder) = update { s ->
        s.copy(
            folders = s.folders.filter { it.id != folder.id },
            favourites = s.favourites - folder.key,
            profiles = s.profiles.map { it.copy(favourites = it.favourites - folder.key) },
        )
    }

    /** Switches to the next profile by hand (none → first → … → none), and says which one is on. */
    fun cycleProfile() {
        val s = settings.value
        if (s.profiles.isEmpty()) {
            android.widget.Toast.makeText(getApplication(), "No profiles yet: add one in Settings → Profiles", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val index = s.profiles.indexOfFirst { it.id == s.profileManual }
        val next = s.profiles.getOrNull(index + 1)
        update { it.copy(profileManual = next?.id.orEmpty()) }
        android.widget.Toast.makeText(getApplication(), next?.let { "Profile: ${it.name}" } ?: "Profile: automatic", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun installedIconPacks(): List<IconPack> = repository.iconPacks.installedPacks()

    fun beginAddWidget(activity: Activity, provider: AppWidgetProviderInfo) {
        widgets.beginAdd(activity, provider) { id -> update { it.copy(widgetIds = it.widgetIds + id) } }
    }

    /** Moves a home-screen widget one step up (-1) or down (+1) in the list. */
    fun moveWidget(id: Int, delta: Int) = update { s ->
        val from = s.widgetIds.indexOf(id)
        val to = from + delta
        if (from < 0 || to !in s.widgetIds.indices) {
            s
        } else {
            s.copy(widgetIds = s.widgetIds.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    fun addHomeCard(key: String) = update { it.copy(homeCards = HomeCards.add(it.homeCards, key)) }

    fun moveHomeCard(key: String, delta: Int) = update { it.copy(homeCards = HomeCards.move(it.homeCards, key, delta)) }

    fun removeHomeCard(key: String) = update { it.copy(homeCards = HomeCards.remove(it.homeCards, key)) }

    fun removeWidget(id: Int) {
        widgets.delete(id)
        update { it.copy(widgetIds = it.widgetIds - id) }
    }

    fun webSearch(query: String) {
        repository.webSearch(query, settings.value.webSearch)
        closeDrawer()
    }

    /** The pause screen that is up right now, or null. */
    private val _mindful = MutableStateFlow<MindfulPrompt?>(null)
    val mindful: StateFlow<MindfulPrompt?> = _mindful.asStateFlow()

    fun dismissMindful() { _mindful.value = null }

    /** The pause screen was passed: open the app for real. */
    fun confirmMindful() {
        val prompt = _mindful.value ?: return
        _mindful.value = null
        launchNow(prompt.app)
    }

    /** Sets (or, with null, removes) the pause rule of an app. */
    fun setMindfulRule(app: AppInfo, rule: MindfulRule?) = update { s ->
        s.copy(mindful = if (rule == null) s.mindful - app.key else s.mindful + (app.key to rule))
    }

    /** Opens an app, or first shows its pause screen when it has a mindful rule. */
    fun launch(app: AppInfo) {
        val rule = settings.value.mindful[app.key]
        if (rule != null && !VirtualApps.isVirtual(app)) {
            val opensToday = settings.value.usage[app.key].opensOnDayOf(System.currentTimeMillis())
            _mindful.value = MindfulPrompt(app, rule, opensToday)
            return
        }
        launchNow(app)
    }

    private fun launchNow(app: AppInfo) {
        if (VirtualApps.isVirtual(app)) {
            // A launcher function in the favourites list rather than a real app: run it, record nothing.
            when (app.key) {
                VirtualApps.drawer.key -> openDrawer(false)
                VirtualApps.settingsButton.key -> { closeDrawer(); setSettingsOpen(true) }
                else -> setDashboardOpen(true)
            }
            return
        }
        val now = System.currentTimeMillis()
        val searched = searchQuery.takeIf { it.isNotBlank() && _drawerOpen.value && settings.value.learnSearches }
        update { s ->
            // Keep the table bounded: if it grows past the limit, forget the least recently used entries.
            val usage = (s.usage + (app.key to AppUsage.record(s.usage[app.key], now))).let { all ->
                if (all.size <= MAX_USAGE) all else all.entries.sortedByDescending { it.value.lastMs }.take(MAX_USAGE).associate { it.toPair() }
            }
            s.copy(
                recents = (listOf(app.key) + (s.recents - app.key)).take(MAX_RECENTS),
                usage = usage,
                searchPicks = if (searched != null) SearchLearning.record(s.searchPicks, searched, app.key) else s.searchPicks,
            )
        }
        if (settings.value.launchAnimation) _launchPulse.value += 1
        repository.launch(app)
        closeDrawer()
    }

    companion object {
        private const val SEEK_STEP_MS = 15_000L

        /** Swipe-gesture target that opens the dashboard instead of an app. */
        const val ACTION_DASHBOARD = GestureActions.DASHBOARD
        private const val MAX_RECENTS = 10
        private const val MAX_USAGE = 500
    }
}
