package com.rubenrups.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One foldout section on a settings page: a title and the titles of the [groups] it holds.
 * [scope] is the page ("HOME") or a sub-page ("PROFILES/edit"); the first section of a scope starts open.
 */
internal data class SectionDef(val id: String, val scope: String, val title: String, val groups: List<String>, val defaultOpen: Boolean = false) {
    val page: String get() = scope.substringBefore('/')
}

/** Every page's sections, in display order. This is the one place that says which setting group lives where. */
internal object SettingsTaxonomy {
    private fun page(scope: String, vararg sections: Triple<String, String, List<String>>): List<SectionDef> =
        sections.mapIndexed { i, (key, title, groups) -> SectionDef("$scope/$key", scope, title, groups, defaultOpen = i == 0) }

    private fun s(key: String, title: String, vararg groups: String) = Triple(key, title, groups.toList())

    val all: List<SectionDef> =
        page(
            "HOME",
            s("header", "Clock and header", "Header", "Header layout", "Header text", "Header order"),
            s("cards", "Cards", "Home cards", "Agenda", "Media player"),
            s("favourites", "Favourites", "Favourites list", "Folder popup"),
            s("buttons", "Buttons and recent apps", "Buttons", "Recent apps row"),
        ) + page(
            "APPEARANCE",
            s("style", "Style", "Presets", "Accent colour", "Font", "Icon pack"),
            s("favourites", "Favourites", "Favourites"),
            s("screen", "Screen", "Full screen", "Motion"),
        ) + page(
            "GESTURES",
            s("swipes", "Swipes and taps", "Swipes on the home screen", "Taps on the home screen"),
            s("system", "System actions", "System actions"),
        ) + page(
            "DRAWER",
            s("order", "Order", "Order of apps", "What counts as most used"),
            s("layout", "Layout and look", "Layout", "Look"),
            s("folders", "Folders", "Folders in the drawer", "Folder popup in the drawer"),
            s("search", "Search", "Search ranking", "Search extras", "Web search when typing"),
            s("recents", "Recent apps", "Content"),
        ) + page(
            "FOCUS",
            s("on", "Turn it on", "Turn it on"),
            s("apps", "Apps to hide", "Apps to hide"),
            s("mindful", "Mindful launch", "Mindful launch"),
        ) + page("PROFILES", s("list", "Profiles", "Profiles")) + page(
            "PROFILES/edit",
            s("name", "Name and trigger", "Name", "Switches on"),
            s("content", "Favourites and apps", "Favourites", "Apps to hide"),
            s("while", "While it is on", "Gestures and car mode", "Home screen while it is on"),
        ) + page("GLUCOSE", s("glucose", "LibreLinkUp", "LibreLinkUp")) + page(
            "DASHBOARD",
            s("screen", "Screen and gestures", "Screen", "Swipes in car mode"),
            s("auto", "Automatic and hands-free", "Open car mode automatically", "While car mode is open", "Call buttons"),
            s("cards", "Cards", "Cards, in order", "Card display"),
            s("places", "Buttons and places", "Quick launch apps", "Navigation places"),
            s(
                "perCard", "Settings per card",
                "Parked car card", "Speedometer card", "Road warning card", "Defrost countdown card", "Volume card", "Notifications card", "Media card", "Recent apps card",
                "Parked car card", "Speedometer card", "Decider die card", "Road warning card", "Volume card", "Notifications card", "Media card", "Recent apps card",
            ),
        ) + page(
            "NOTIFICATIONS",
            s("home", "On the home screen", "Show on the home screen", "Notifications on the home screen"),
            s("access", "Access", "Access"),
        ) + page(
            "APPS",
            s("widgets", "Widgets", "Widgets"),
            s("apps", "Work profile and hidden apps", "Work profile", "Hidden apps"),
        ) + page(
            "BACKUP",
            s("backup", "Backup", "Backup", "Automatic backup"),
            s("updates", "Updates", "Updates", "Check every", "Install", "GitHub token (optional)"),
            s("help", "Setup and diagnostics", "Setup", "Diagnostics"),
        )

    fun get(id: String): SectionDef? = all.firstOrNull { it.id == id }

    /** How many sections share this section's scope; a scope with one section shows no foldout header. */
    fun collapsible(def: SectionDef): Boolean = all.count { it.scope == def.scope } > 1

    /** The section on [page] that holds the group (or is titled) [target], or null when there is none. */
    fun sectionFor(page: String, target: String): SectionDef? {
        if (target.isBlank()) return null
        return all.firstOrNull { it.page == page && it.groups.any { g -> g.equals(target, ignoreCase = true) } }
            ?: all.firstOrNull { it.page == page && it.title.equals(target, ignoreCase = true) }
    }
}

/**
 * Which sections the user has opened or folded this session. A section with no entry follows its default
 * (first section of a page open, the rest folded). Kept in memory only; nothing here is a launcher setting.
 */
internal data class SectionState(val opened: Set<String> = emptySet(), val closed: Set<String> = emptySet()) {
    fun isOpen(def: SectionDef): Boolean = def.id in opened || (def.defaultOpen && def.id !in closed)

    fun toggle(def: SectionDef): SectionState =
        if (isOpen(def)) copy(opened = opened - def.id, closed = closed + def.id)
        else copy(opened = opened + def.id, closed = closed - def.id)

    /** Open a section (search jump, shortcut); a no-op when it is already open. */
    fun reveal(def: SectionDef?): SectionState =
        if (def == null || isOpen(def)) this else copy(opened = opened + def.id, closed = closed - def.id)

    companion object {
        val Saver: Saver<SectionState, ArrayList<String>> = Saver(
            save = { s -> ArrayList(s.opened.map { "o:$it" } + s.closed.map { "c:$it" }) },
            restore = { list ->
                SectionState(
                    opened = list.filter { it.startsWith("o:") }.map { it.drop(2) }.toSet(),
                    closed = list.filter { it.startsWith("c:") }.map { it.drop(2) }.toSet(),
                )
            },
        )
    }
}

/** The page-wide section state and how to change it, provided by the settings screen. */
internal class SectionHost(val state: SectionState, val onChange: (SectionState) -> Unit)

internal val LocalSectionHost = compositionLocalOf { SectionHost(SectionState()) {} }

/** True inside a section that holds a single group: the section header already names it, so the group drops its own title. */
internal val LocalHideGroupTitle = compositionLocalOf { false }

/**
 * A foldout section: a header row (title and an accent chevron, tap to fold or unfold) over its groups.
 * [id] must exist in [SettingsTaxonomy]. A page with a single section shows its content with no header.
 */
@Composable
internal fun Section(id: String, content: @Composable ColumnScope.() -> Unit) {
    val def = SettingsTaxonomy.get(id) ?: error("Unknown settings section $id")
    val host = LocalSectionHost.current
    val foldable = SettingsTaxonomy.collapsible(def)
    val open = !foldable || host.state.isOpen(def)
    CompositionLocalProvider(LocalHideGroupTitle provides (foldable && def.groups.size == 1)) {
        Column(Modifier.fillMaxWidth().padding(top = if (foldable) 12.dp else 0.dp)) {
            if (foldable) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                        .clickable(role = Role.Button) { host.onChange(host.state.toggle(def)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(def.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(if (open) "▾" else "▸", color = Accent, fontSize = 24.sp)
                }
            }
            if (open) content()
        }
    }
}
