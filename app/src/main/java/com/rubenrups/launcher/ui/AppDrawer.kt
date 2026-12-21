package com.rubenrups.launcher.ui

import com.rubenrups.launcher.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.rubenrups.launcher.data.LauncherSettings
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rubenrups.launcher.LauncherViewModel
import com.rubenrups.launcher.data.AppEntry
import com.rubenrups.launcher.data.AppFolder
import com.rubenrups.launcher.data.AppInfo
import com.rubenrups.launcher.data.VirtualApps
import com.rubenrups.launcher.data.DrawerSort
import com.rubenrups.launcher.data.Entry
import com.rubenrups.launcher.data.SearchLearning
import com.rubenrups.launcher.data.appSections
import com.rubenrups.launcher.data.FolderEntry
import com.rubenrups.launcher.data.WebSearchEngine
import com.rubenrups.launcher.notifications.NotificationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val RECENTS_SHOWN = 5

private val SCRUBBER_LETTERS = listOf('#') + ('A'..'Z').toList()

/** Pulling down this far (dp) from the top of the list, or flicking down this fast (px/s), closes the drawer. */
private const val CLOSE_DRAG_DP = 72
private const val CLOSE_FLING_VELOCITY = 1200f

@Composable
fun AppDrawer(
    viewModel: LauncherViewModel,
    onPull: (pulledPx: Float) -> Unit,
    onPullEnd: (close: Boolean) -> Unit,
) {
    val allApps by viewModel.visibleApps.collectAsStateWithLifecycle()
    val drawerEntries by viewModel.drawerEntries.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val focusSearch by viewModel.focusSearch.collectAsStateWithLifecycle()
    val favouriteKeys = remember(favourites) { favourites.mapTo(HashSet()) { it.key } }
    val initialQuery by viewModel.initialQuery.collectAsStateWithLifecycle()
    // A character typed on a hardware keyboard from the home screen arrives pre-filled, cursor after it.
    var queryValue by remember { mutableStateOf(TextFieldValue(initialQuery, TextRange(initialQuery.length))) }
    val query = queryValue.text
    val notifications by NotificationStore.notifications.collectAsStateWithLifecycle()
    val badgeCounts = remember(notifications) { notifications.groupingBy { it.packageName }.eachCount() }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentPull by rememberUpdatedState(onPull)
    val currentPullEnd by rememberUpdatedState(onPullEnd)
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var newFolder by remember { mutableStateOf(false) }
    var pickerFolderId by remember { mutableStateOf<String?>(null) }
    // Inline folders (list layout only): keys the user tapped this session. With "always open" every
    // folder starts expanded, so a tap there means "collapsed" instead; the set is the flip from the default.
    var toggledKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val alwaysOpen = !settings.drawerFolderPopup && settings.drawerInlineAlwaysOpen
    fun isExpanded(key: String) = (key in toggledKeys) != alwaysOpen

    // Search button / swipe-down-to-search: open with the field focused and the keyboard up.
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            // The field can be mid-attach during the open animation; a missed focus is harmless.
            runCatching { searchFocus.requestFocus() }
            keyboard?.show()
        }
    }

    // Tell the view model what is typed, so a pick from the results can be remembered for it.
    LaunchedEffect(query) { viewModel.setSearchQuery(query) }

    // Warm the icon cache off the main thread so scrolling and letter jumps never wait on icon decoding.
    LaunchedEffect(allApps) {
        withContext(Dispatchers.Default) { allApps.forEach { viewModel.repository.loadIcon(it) } }
    }

    // While searching, results are flat apps (including ones inside folders); otherwise folders + loose apps.
    val entries: List<Entry> = remember(drawerEntries, allApps, query, settings.searchHidden, settings.learnSearches, settings.searchPicks) {
        if (query.isBlank()) {
            drawerEntries
        } else {
            val matches = allApps.filter { it.key !in settings.searchHidden && it.label.contains(query, ignoreCase = true) }
            // The apps you usually pick for this exact text come first; the rest keep their order.
            val ordered = if (settings.learnSearches) SearchLearning.rank(matches, { it.key }, settings.searchPicks, query) else matches
            ordered.map { AppEntry(it) }
        }
    }

    // Rows above the entries when not searching: an optional recents row, then 'New folder'.
    val recentSections = remember(allApps, settings.recents, settings.usage, settings.showRecents, settings.drawerRecentsSource, settings.mostUsedWindow) {
        if (!settings.showRecents) {
            emptyList()
        } else {
            val byKey = allApps.associateBy { it.key }
            settings.appSections(settings.drawerRecentsSource, RECENTS_SHOWN) { it in byKey }
                .map { (title, keys) -> title to keys.mapNotNull { byKey[it] } }
        }
    }
    val showRecentsRow = query.isBlank() && recentSections.isNotEmpty()
    val headerRows = (if (query.isBlank()) 1 else 0) + (if (showRecentsRow) recentSections.size else 0)

    // In the grid layout one list item is a whole row of icons.
    val grid = settings.drawerLayout == "grid"
    val perRow = if (grid) settings.drawerGridColumns else 1
    // The grid has no row to expand into, so it keeps the popup whatever the setting says.
    val inlineFolders = !grid && !settings.drawerFolderPopup && query.isBlank()

    /** Extra list rows an expanded folder adds below itself (its apps, or one 'empty' row). */
    fun childRows(entry: Entry): Int =
        if (inlineFolders && entry is FolderEntry && isExpanded(entry.key)) maxOf(entry.apps.size, 1) else 0

    fun jumpTo(letter: Char) {
        activeLetter = letter
        // '#' means "top" (folders live there). Otherwise jump to the first app at or after the letter,
        // so empty letters still land somewhere sensible.
        val index = if (letter == '#') {
            0
        } else {
            val reversed = settings.drawerSort == DrawerSort.Z_A
            // Folders sit at the top, so only apps count there; mixed in, they are part of the alphabet.
            val mixed = settings.drawerFoldersPosition == DrawerSort.FOLDERS_MIXED
            val appIndex = entries.indexOfFirst {
                (mixed || it is AppEntry) && it.letter != '#' && (if (reversed) it.letter <= letter else it.letter >= letter)
            }
            val target = if (appIndex >= 0) appIndex else entries.lastIndex
            // Expanded folders above the target push it further down the list.
            target / perRow + headerRows + entries.take(maxOf(target, 0)).sumOf { childRows(it) }
        }
        if (index >= 0) scope.launch { listState.scrollToItem(index) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = settings.drawerOpacity / 100f))
            .windowInsetsPadding(launcherInsets())
            .imePadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).pullDownToClose(
                        listState = listState,
                        closeDistance = CLOSE_DRAG_DP.dp,
                        closeVelocity = CLOSE_FLING_VELOCITY,
                        onPull = { currentPull(it) },
                        onEnd = { currentPullEnd(it) },
                    ),
                ) {
                    if (showRecentsRow) {
                        recentSections.forEachIndexed { index, (title, apps) ->
                            // With two rows, say which is which.
                            item(key = "recents-$index") { RecentsRow(apps, viewModel, title.takeIf { recentSections.size > 1 }) }
                        }
                    }
                    if (query.isBlank()) {
                        item(key = "new-folder") { NewFolderRow(onClick = { newFolder = true }) }
                    }
                    if (query.isNotBlank()) {
                        item(key = "search-extras") { SearchExtras(query, settings) { viewModel.closeDrawer() } }
                    }
                    val entryContent: @Composable (Entry) -> Unit = { entry ->
                        when (entry) {
                            is AppEntry -> DrawerRow(
                                app = entry.app,
                                badge = badgeCounts[entry.app.packageName] ?: 0,
                                isFavourite = entry.key in favouriteKeys,
                                folders = settings.folders,
                                viewModel = viewModel,
                                tile = grid,
                                settings = settings,
                            )
                            is FolderEntry -> FolderRow(
                                entry = entry,
                                badge = entry.apps.sumOf { badgeCounts[it.packageName] ?: 0 },
                                isFavourite = entry.key in favouriteKeys,
                                viewModel = viewModel,
                                tile = grid,
                                settings = settings,
                                inline = inlineFolders,
                                onToggle = {
                                    toggledKeys = if (entry.key in toggledKeys) toggledKeys - entry.key else toggledKeys + entry.key
                                },
                            )
                        }
                    }
                    if (grid) {
                        items(entries.chunked(perRow), key = { row -> row.first().key }) { row ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                row.forEach { entry -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { entryContent(entry) } }
                                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    } else {
                        entries.forEach { entry ->
                            item(key = entry.key) { entryContent(entry) }
                            if (entry is FolderEntry && inlineFolders && isExpanded(entry.key)) {
                                if (entry.apps.isEmpty()) {
                                    item(key = "empty-${entry.key}") {
                                        Text(
                                            stringResource(R.string.app_drawer_this_folder_is_empty),
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(start = 52.dp, top = 8.dp, bottom = 8.dp),
                                        )
                                    }
                                } else {
                                    items(entry.apps, key = { "child-${entry.key}-${it.key}" }) { app ->
                                        FolderChildRow(app, app.key in favouriteKeys, settings, 36.dp, 56.dp, viewModel)
                                    }
                                }
                            }
                        }
                    }
                    if (query.isNotBlank() && settings.webSearch != WebSearchEngine.OFF) {
                        item(key = "web-search") { WebSearchRow(query) { viewModel.webSearch(query) } }
                    }
                }
                if (query.isBlank() && DrawerSort.isAlphabetical(settings.drawerSort)) {
                    AlphabetScrubber(
                        letters = SCRUBBER_LETTERS,
                        activeLetter = activeLetter,
                        onLetter = ::jumpTo,
                        onRelease = { activeLetter = null },
                        modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                    )
                }
            }
            TextField(
                value = queryValue,
                onValueChange = { queryValue = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.app_drawer_search_apps), color = Color.White.copy(alpha = 0.5f)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    val firstApp = entries.filterIsInstance<AppEntry>().firstOrNull()
                    // Nothing matched: hand the query to web search instead of doing nothing.
                    if (firstApp != null) {
                        viewModel.launch(firstApp.app)
                    } else if (query.isNotBlank() && settings.webSearch != WebSearchEngine.OFF) {
                        viewModel.webSearch(query)
                    }
                }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.12f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(searchFocus),
            )
        }

        if (newFolder) {
            NameDialog(
                title = stringResource(R.string.app_drawer_new_folder_2),
                initial = "",
                confirmLabel = "Create",
                onConfirm = {
                    // Straight on to picking its apps; that is the whole point of making a folder.
                    pickerFolderId = viewModel.createFolder(it)
                    newFolder = false
                },
                onDismiss = { newFolder = false },
            )
        }
        pickerFolderId?.let { id ->
            AppPickerDialog(id, viewModel, onDismiss = { pickerFolderId = null })
        }

        activeLetter?.let { letter ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter.toString(), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Light)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerRow(
    app: AppInfo,
    badge: Int,
    isFavourite: Boolean,
    folders: List<AppFolder>,
    viewModel: LauncherViewModel,
    tile: Boolean = false,
    settings: LauncherSettings? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var pickFolder by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val live by viewModel.settings.collectAsStateWithLifecycle()
    val currentFolder = folders.firstOrNull { app.key in it.appKeys }

    Box {
        if (tile && settings != null) {
            DrawerTile(
                badge = badge,
                label = app.label + if (app.isMainProfile) "" else " 💼",
                settings = settings,
                onClick = { viewModel.launch(app) },
                onLongClick = { menuOpen = true },
            ) { AppIcon(app, viewModel, settings.drawerIconDp.dp) }
        } else Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .pressable(
                    onClick = { viewModel.launch(app) },
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            AppIcon(app, viewModel)
            Text(
                app.label + if (app.isMainProfile) "" else "  💼",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
            )
            if (badge > 0) Badge(badge)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            AppShortcutItems(app, viewModel) { menuOpen = false }
            DropdownMenuItem(
                text = { Text(if (isFavourite) "Remove from favourites" else "Add to favourites") },
                onClick = {
                    menuOpen = false
                    if (isFavourite) viewModel.removeFavourite(app) else viewModel.addFavourite(app)
                },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_add_to_folder)) }, onClick = {
                menuOpen = false
                pickFolder = true
            })
            if (currentFolder != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_remove_from, currentFolder.name)) }, onClick = {
                    menuOpen = false
                    viewModel.removeFromFolder(app)
                })
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_hide_app)) }, onClick = {
                menuOpen = false
                viewModel.hide(app)
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_rename)) }, onClick = {
                menuOpen = false
                renaming = true
            })
            DropdownMenuItem(text = { Text(if (app.key in live.searchHidden) "Show in search" else "Hide from search") }, onClick = {
                menuOpen = false
                viewModel.toggleSearchHidden(app)
            })
            // The launcher's own buttons (App drawer, Dashboard) are not installed apps: no app info, nothing to uninstall.
            if (!VirtualApps.isVirtual(app)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_app_info)) }, onClick = {
                    menuOpen = false
                    viewModel.repository.openAppInfo(app)
                })
                if (app.shortcutId != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_remove_shortcut)) }, onClick = {
                        menuOpen = false
                        viewModel.repository.unpinShortcut(app)
                    })
                } else if (app.isMainProfile) {
                    // Uninstalling a work-profile app would hit the personal copy, so only offer it for the main profile.
                    DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_uninstall)) }, onClick = {
                        menuOpen = false
                        viewModel.repository.uninstall(app)
                    })
                }
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = stringResource(R.string.app_drawer_rename_app_empty_original_name),
            allowBlank = true,
            initial = app.label,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.renameApp(app, it)
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }
    if (pickFolder) {
        FolderPickerDialog(
            app = app,
            folders = folders,
            onPick = {
                viewModel.addToFolder(app, it.id)
                pickFolder = false
            },
            onNew = {
                pickFolder = false
                newFolder = true
            },
            onDismiss = { pickFolder = false },
        )
    }
    if (newFolder) {
        NameDialog(
            title = stringResource(R.string.app_drawer_new_folder_2),
            initial = "",
            confirmLabel = "Create",
            onConfirm = {
                viewModel.createFolder(it, app)
                newFolder = false
            },
            onDismiss = { newFolder = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    entry: FolderEntry,
    badge: Int,
    isFavourite: Boolean,
    viewModel: LauncherViewModel,
    tile: Boolean = false,
    settings: LauncherSettings? = null,
    inline: Boolean = false,
    onToggle: () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var addApps by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    var pickingIcon by remember { mutableStateOf(false) }

    Box {
        if (tile && settings != null) {
            DrawerTile(
                badge = badge,
                label = entry.label,
                settings = settings,
                onClick = { open = true },
                onLongClick = { menuOpen = true },
            ) { FolderGlyph(entry.apps.size, entry.folder.icon, size = settings.drawerIconDp.dp) }
        } else Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .pressable(
                    onClick = { if (inline) onToggle() else open = true },
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            FolderGlyph(entry.apps.size, entry.folder.icon)
            Text(entry.label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Light, maxLines = 1)
            if (badge > 0) Badge(badge)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(if (isFavourite) "Remove from favourites" else "Add to favourites") },
                onClick = {
                    menuOpen = false
                    if (isFavourite) viewModel.removeFavouriteKey(entry.key) else viewModel.addFavouriteKey(entry.key)
                },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_add_apps)) }, onClick = {
                menuOpen = false
                addApps = true
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_sort_apps)) }, onClick = {
                menuOpen = false
                sorting = true
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_change_icon)) }, onClick = {
                menuOpen = false
                pickingIcon = true
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_rename_2)) }, onClick = {
                menuOpen = false
                rename = true
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.app_drawer_delete_folder)) }, onClick = {
                menuOpen = false
                viewModel.deleteFolder(entry.folder)
            })
        }
    }

    if (open) FolderDialog(entry, viewModel, onDismiss = { open = false })
    if (addApps) AppPickerDialog(entry.folder.id, viewModel, onDismiss = { addApps = false })
    if (sorting) FolderSortDialog(entry, viewModel, onDismiss = { sorting = false })
    if (pickingIcon) FolderIconDialog(entry, viewModel, onDismiss = { pickingIcon = false })
    if (rename) {
        NameDialog(
            title = stringResource(R.string.app_drawer_rename_folder),
            initial = entry.label,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.renameFolder(entry.folder.id, it)
                rename = false
            },
            onDismiss = { rename = false },
        )
    }
}

/** One icon (with an optional name) of the drawer's grid layout. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerTile(
    badge: Int,
    label: String,
    settings: LauncherSettings,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(settings.drawerIconDp.dp + 20.dp)
            .pressable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp),
    ) {
        Box {
            icon()
            if (badge > 0) Box(Modifier.align(Alignment.TopEnd)) { Badge(badge) }
        }
        if (settings.drawerGridLabels) {
            Text(
                label,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun AppIcon(app: AppInfo, viewModel: LauncherViewModel, size: Dp = 36.dp) {
    val iconVersion by viewModel.iconVersion.collectAsStateWithLifecycle()
    val icon by produceState<ImageBitmap?>(null, app.key, iconVersion) {
        value = withContext(Dispatchers.Default) { viewModel.repository.loadIcon(app) }
    }
    Box(Modifier.size(size)) {
        icon?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

/** The last few launched apps as a row of icons at the top of the drawer. */
@Composable
private fun RecentsRow(apps: List<AppInfo>, viewModel: LauncherViewModel, title: String? = null) {
    title?.let {
        Text(it, color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { app ->
            Column(
                Modifier.weight(1f).clickable { viewModel.launch(app) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppIcon(app, viewModel, 44.dp)
                Text(
                    app.label,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Keep the icons the same width when fewer than five apps have been launched yet.
        repeat(RECENTS_SHOWN - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Last row while typing: send the query to web search. */
@Composable
private fun WebSearchRow(query: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { Text("🔍", fontSize = 20.sp) }
        Text(
            stringResource(R.string.app_drawer_search_the_web_for, query),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Folders live above the A-Z rows; this is the always-visible shortcut for making a new one. */
@Composable
private fun NewFolderRow(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Text("+", color = Color.White.copy(alpha = 0.7f), fontSize = 26.sp, fontWeight = FontWeight.Light)
        }
        Text(stringResource(R.string.app_drawer_new_folder), color = Color.White.copy(alpha = 0.7f), fontSize = 18.sp, fontWeight = FontWeight.Light)
    }
}

/**
 * A–Z strip along the right edge: touch or drag to jump through the list.
 * Reacts the instant a finger lands (no touch-slop wait), letters near the finger bulge out and grow,
 * and each new letter gives a haptic tick.
 */
@Composable
private fun AlphabetScrubber(
    letters: List<Char>,
    activeLetter: Char?,
    onLetter: (Char) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var lastLetter by remember { mutableStateOf<Char?>(null) }
    // The gesture block below is created once; these keep it pointed at the latest callbacks.
    val currentOnLetter by rememberUpdatedState(onLetter)
    val currentOnRelease by rememberUpdatedState(onRelease)

    fun pick(y: Float, height: Int) {
        val letter = letters[((y / height) * letters.size).toInt().coerceIn(0, letters.lastIndex)]
        if (letter != lastLetter) {
            lastLetter = letter
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnLetter(letter)
        }
    }

    val activeIndex = activeLetter?.let { letters.indexOf(it) } ?: -1

    Column(
        modifier = modifier
            .width(44.dp)
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pick(down.position.y, size.height)
                    down.consume()
                    var pressed = true
                    while (pressed) {
                        val change = awaitPointerEvent().changes.firstOrNull() ?: break
                        pressed = change.pressed
                        if (pressed) {
                            pick(change.position.y, size.height)
                            change.consume()
                        }
                    }
                    lastLetter = null
                    currentOnRelease()
                }
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEachIndexed { index, letter ->
            val distance = if (activeIndex < 0) Int.MAX_VALUE else abs(index - activeIndex)
            val bulge = if (distance <= 3) (4 - distance) * 8 else 0
            Text(
                letter.toString(),
                color = Color.White.copy(alpha = if (distance <= 3) 1f else 0.7f),
                fontSize = (11 + (if (distance <= 3) (4 - distance) * 2 else 0)).sp,
                modifier = Modifier.offset(x = (-bulge).dp),
            )
        }
    }
}
