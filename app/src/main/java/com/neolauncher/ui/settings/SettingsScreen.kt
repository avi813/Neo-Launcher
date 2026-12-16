package com.neolauncher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neolauncher.HostActions
import com.neolauncher.LauncherViewModel
import com.neolauncher.data.AnimMode
import com.neolauncher.data.AppEntry
import com.neolauncher.data.CalendarInfo
import com.neolauncher.data.CityStatus
import com.neolauncher.data.DateFormat
import com.neolauncher.data.DrawerSort
import com.neolauncher.data.Keys
import com.neolauncher.data.LauncherSettings
import com.neolauncher.data.LocationMode
import com.neolauncher.data.MAX_DOCK
import com.neolauncher.data.TempUnit
import com.neolauncher.data.ThemeMode
import com.neolauncher.ui.components.AccentPicker
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.BrutalButton
import com.neolauncher.ui.components.BrutalCheck
import com.neolauncher.ui.components.BrutalChoice
import com.neolauncher.ui.components.BrutalField
import com.neolauncher.ui.components.BrutalToggle
import com.neolauncher.ui.components.Glyph
import com.neolauncher.ui.components.GlyphIcon
import com.neolauncher.ui.components.PressRow
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.components.grain
import com.neolauncher.ui.theme.LocalContent
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import kotlinx.coroutines.delay

enum class SettingsSub { DOCK, HIDDEN, CALENDARS }

@Composable
fun SettingsScreen(
    vm: LauncherViewModel,
    settings: LauncherSettings,
    sub: SettingsSub?,
    onSub: (SettingsSub?) -> Unit,
    onClose: () -> Unit,
    host: HostActions,
) {
    val motion = LocalMotion.current
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        AnimatedContent(
            targetState = sub,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val forward = targetState != null
                slideInHorizontally(motion.spec(300)) { if (forward) it else -it / 3 } togetherWith
                    slideOutHorizontally(motion.spec(300)) { if (forward) -it / 3 else it }
            },
            label = "settings-page",
        ) { page ->
            when (page) {
                null -> MainPage(vm, settings, onSub, onClose, host)
                SettingsSub.DOCK -> DockPage(vm) { onSub(null) }
                SettingsSub.HIDDEN -> HiddenPage(vm, settings) { onSub(null) }
                SettingsSub.CALENDARS -> CalendarsPage(vm, settings, host) { onSub(null) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun PageShell(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val neo = LocalNeo.current
    Column(Modifier.fillMaxSize().background(neo.bg).grain()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BrutalBox(Modifier.size(48.dp), onTap = onBack, description = "Back", contentAlignment = Alignment.Center) {
                GlyphIcon(Glyph.ARROW_LEFT, size = 22.dp, stroke = 3.dp)
            }
            BText(title, displayStyle(38f, 1f))
        }
        content()
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val neo = LocalNeo.current
    BrutalBox(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().background(neo.fg).padding(horizontal = 12.dp, vertical = 7.dp)) {
                BText(title, monoStyle(12f, bold = true, tracking = 3f), color = neo.bg)
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BText(label, monoStyle(13f, bold = true, tracking = 1f), Modifier.weight(1f))
            BrutalToggle(checked, onChange, label)
        }
        Rule(color = LocalNeo.current.faint)
    }
}

@Composable
private fun <T> ChoiceRow(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BText(label, monoStyle(13f, bold = true, tracking = 1f))
            BrutalChoice(options, selected, onSelect)
        }
        Rule(color = LocalNeo.current.faint)
    }
}

@Composable
private fun LinkRow(label: String, value: String, onTap: () -> Unit) {
    Column {
        PressRow(Modifier.fillMaxWidth().height(52.dp), onTap = { onTap() }) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BText(label, monoStyle(13f, bold = true, tracking = 1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BText(value, monoStyle(13f, bold = true, tracking = 1f))
                    GlyphIcon(Glyph.ARROW_RIGHT, size = 18.dp)
                }
            }
        }
        Rule(color = LocalNeo.current.faint)
    }
}

// ---------------------------------------------------------------------------------------------
// Main page
// ---------------------------------------------------------------------------------------------

@Composable
private fun MainPage(
    vm: LauncherViewModel,
    s: LauncherSettings,
    onSub: (SettingsSub?) -> Unit,
    onClose: () -> Unit,
    host: HostActions,
) {
    val dock by vm.dockApps.collectAsStateWithLifecycle()
    val cityStatus by vm.cityStatus.collectAsStateWithLifecycle()
    var city by remember { mutableStateOf(s.manualCity) }
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(confirmReset) {
        if (confirmReset) {
            delay(3000)
            confirmReset = false
        }
    }

    PageShell("SETTINGS", onClose) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("THEME") {
                ChoiceRow(
                    "MODE",
                    listOf(ThemeMode.SYSTEM to "SYSTEM", ThemeMode.LIGHT to "LIGHT", ThemeMode.DARK to "DARK"),
                    s.theme,
                ) { vm.setEnum(Keys.THEME, it) }
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BText("ACCENT", monoStyle(13f, bold = true, tracking = 1f))
                    AccentPicker(s.accent) { vm.setEnum(Keys.ACCENT, it) }
                }
            }

            Section("CLOCK") {
                ToggleRow("24 HOUR", s.use24h) { vm.set(Keys.H24, it) }
                ToggleRow("SECONDS", s.showSeconds) { vm.set(Keys.SECONDS, it) }
                ChoiceRow(
                    "DATE",
                    listOf(DateFormat.DAY_MON_DD to "MON, DEC 15", DateFormat.DD_MM_YYYY to "15.12.26", DateFormat.ISO to "ISO"),
                    s.dateFormat,
                ) { vm.setEnum(Keys.DATE_FORMAT, it) }
            }

            Section("WEATHER") {
                ChoiceRow("UNIT", listOf(TempUnit.C to "\u00B0C", TempUnit.F to "\u00B0F"), s.unit) {
                    vm.setEnum(Keys.UNIT, it)
                }
                ChoiceRow(
                    "LOCATION",
                    listOf(LocationMode.AUTO to "AUTO", LocationMode.MANUAL to "MANUAL"),
                    s.locationMode,
                ) {
                    vm.setEnum(Keys.LOCATION_MODE, it)
                    if (it == LocationMode.AUTO) host.requestLocationPermission()
                }
                if (s.locationMode == LocationMode.MANUAL) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            BrutalField(city, { city = it }, "CITY", Modifier.weight(1f).height(48.dp), onDone = { vm.setManualCity(city) })
                            BrutalButton("SET", { vm.setManualCity(city) }, Modifier.height(48.dp))
                        }
                        val status = when (cityStatus) {
                            CityStatus.IDLE -> if (s.manualCity.isNotEmpty()) s.manualCity else null
                            CityStatus.SEARCHING -> "SEARCHING"
                            CityStatus.NOT_FOUND -> "NOT FOUND"
                            CityStatus.SAVED -> "SAVED: ${s.manualCity}"
                        }
                        if (status != null) BText(status, monoStyle(11f, bold = true, tracking = 1f), color = LocalNeo.current.dim)
                    }
                    Rule(color = LocalNeo.current.faint)
                }
                ChoiceRow(
                    "REFRESH",
                    listOf(15 to "15 MIN", 30 to "30 MIN", 60 to "60 MIN"),
                    s.weatherRefreshMin,
                ) { vm.set(Keys.REFRESH, it) }
            }

            Section("CALENDAR") {
                LinkRow("CALENDARS", if (s.calendarIds.isEmpty()) "ALL" else s.calendarIds.size.toString()) {
                    onSub(SettingsSub.CALENDARS)
                }
            }

            Section("DOCK") {
                LinkRow("DOCK APPS", "${dock.size}/$MAX_DOCK") { onSub(SettingsSub.DOCK) }
            }

            Section("APP DRAWER") {
                ChoiceRow(
                    "SORT",
                    listOf(DrawerSort.A_Z to "A-Z", DrawerSort.Z_A to "Z-A", DrawerSort.NEWEST to "NEWEST"),
                    s.drawerSort,
                ) { vm.setEnum(Keys.SORT, it) }
                ToggleRow("A-Z RAIL", s.showRail) { vm.set(Keys.RAIL, it) }
                ToggleRow("AUTO-LAUNCH SEARCH", s.searchAutoLaunch) { vm.set(Keys.AUTO_LAUNCH, it) }
                LinkRow("HIDDEN APPS", s.hidden.size.toString()) { onSub(SettingsSub.HIDDEN) }
            }

            Section("MOTION") {
                ChoiceRow(
                    "ANIMATIONS",
                    listOf(AnimMode.FULL to "FULL", AnimMode.REDUCED to "REDUCED", AnimMode.OFF to "OFF"),
                    s.anim,
                ) { vm.setEnum(Keys.ANIM, it) }
                ToggleRow("HAPTICS", s.haptics) { vm.set(Keys.HAPTICS, it) }
            }

            Section("SYSTEM") {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrutalButton("DEFAULT LAUNCHER", host::setDefaultLauncher, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    BrutalButton(
                        if (confirmReset) "CONFIRM RESET" else "RESET",
                        onTap = {
                            if (confirmReset) {
                                vm.resetSettings()
                                confirmReset = false
                            } else {
                                confirmReset = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                        filled = confirmReset,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Sub pages
// ---------------------------------------------------------------------------------------------

@Composable
private fun SmallButton(glyph: Glyph, description: String, enabled: Boolean = true, onTap: () -> Unit) {
    BrutalBox(
        Modifier.size(40.dp),
        onTap = if (enabled) onTap else null,
        shadow = 3.dp,
        description = description,
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size = 18.dp, stroke = 3.dp, color = if (enabled) LocalContent.current else LocalNeo.current.faint)
    }
}

@Composable
private fun DockPage(vm: LauncherViewModel, onBack: () -> Unit) {
    val neo = LocalNeo.current
    val dock by vm.dockApps.collectAsStateWithLifecycle()
    val all by vm.allApps.collectAsStateWithLifecycle()
    val available = remember(all, dock) { all.filter { a -> dock.none { it.key == a.key } } }
    val keys = dock.map { it.key }

    PageShell("DOCK", onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
            item(key = "label_selected") {
                BText("SELECTED ${dock.size}/$MAX_DOCK", monoStyle(12f, bold = true, tracking = 2f), Modifier.padding(vertical = 8.dp), color = neo.dim)
            }
            itemsIndexed(dock, key = { _, app -> "dock_${app.key}" }) { index, app ->
                Column(Modifier.animateItem()) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BText(app.label.uppercase(), displayStyle(24f, 0.5f), Modifier.weight(1f))
                        SmallButton(Glyph.ARROW_UP, "Move up", index > 0) {
                            vm.setDock(keys.toMutableList().also { java.util.Collections.swap(it, index, index - 1) })
                        }
                        SmallButton(Glyph.ARROW_DOWN, "Move down", index < dock.lastIndex) {
                            vm.setDock(keys.toMutableList().also { java.util.Collections.swap(it, index, index + 1) })
                        }
                        SmallButton(Glyph.CLOSE, "Remove") { vm.setDock(keys - app.key) }
                    }
                    Rule()
                }
            }
            item(key = "label_add") {
                BText("ADD", monoStyle(12f, bold = true, tracking = 2f), Modifier.padding(top = 20.dp, bottom = 8.dp), color = neo.dim)
            }
            items(available, key = { "add_${it.key}" }) { app ->
                val full = dock.size >= MAX_DOCK
                Column(Modifier.animateItem()) {
                    PressRow(Modifier.fillMaxWidth().height(48.dp), onTap = { if (!full) vm.setDock(keys + app.key) }) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BText(app.label.uppercase(), displayStyle(24f, 0.5f), Modifier.weight(1f), color = if (full) neo.dim else LocalContent.current)
                            if (!full) GlyphIcon(Glyph.PLUS, size = 18.dp, stroke = 3.dp)
                        }
                    }
                    Rule(color = neo.faint)
                }
            }
        }
    }
}

@Composable
private fun HiddenPage(vm: LauncherViewModel, s: LauncherSettings, onBack: () -> Unit) {
    val all by vm.allApps.collectAsStateWithLifecycle()
    PageShell("HIDDEN", onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
            items(all, key = { it.key }) { app ->
                Column(Modifier.animateItem()) {
                    PressRow(Modifier.fillMaxWidth().height(52.dp), onTap = { vm.toggleHidden(app.key) }) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BText(app.label.uppercase(), displayStyle(24f, 0.5f), Modifier.weight(1f))
                            BrutalCheck(app.key in s.hidden)
                        }
                    }
                    Rule(color = LocalNeo.current.faint)
                }
            }
        }
    }
}

@Composable
private fun CalendarsPage(vm: LauncherViewModel, s: LauncherSettings, host: HostActions, onBack: () -> Unit) {
    val neo = LocalNeo.current
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadCalendars() }
    val allIds = calendars.map { it.id }.toSet()
    val effective = if (s.calendarIds.isEmpty()) allIds else s.calendarIds

    PageShell("CALENDARS", onBack) {
        if (calendars.isEmpty()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BText("NO CALENDARS", monoStyle(13f, bold = true, tracking = 2f), color = neo.dim)
                BrutalButton("ALLOW CALENDAR ACCESS", host::requestCalendarPermission)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
                items(calendars, key = { it.id }) { cal: CalendarInfo ->
                    Column(Modifier.animateItem()) {
                        PressRow(Modifier.fillMaxWidth().height(52.dp), onTap = {
                            val next = if (cal.id in effective) effective - cal.id else effective + cal.id
                            // Keep at least one calendar; "all selected" is stored as the empty set.
                            if (next.isNotEmpty()) vm.setCalendars(if (next == allIds) emptySet() else next)
                        }) {
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                BText(cal.name.uppercase(), monoStyle(14f, bold = true, tracking = 1f), Modifier.weight(1f))
                                BrutalCheck(cal.id in effective)
                            }
                        }
                        Rule(color = neo.faint)
                    }
                }
            }
        }
    }
}
