package com.neolauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neolauncher.HostActions
import com.neolauncher.LauncherViewModel
import com.neolauncher.data.AppEntry
import com.neolauncher.data.CalendarState
import com.neolauncher.data.LauncherSettings
import com.neolauncher.data.WeatherState
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.PressRow
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.components.grain
import com.neolauncher.ui.drawer.AppDrawer
import com.neolauncher.ui.home.HomeActions
import com.neolauncher.ui.home.HomeScreen
import com.neolauncher.ui.home.rememberNow
import com.neolauncher.ui.settings.SettingsScreen
import com.neolauncher.ui.settings.SettingsSub
import com.neolauncher.ui.theme.Crisp
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.NeoTheme
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import kotlinx.coroutines.delay
import java.util.Locale

private class LaunchRequest(val app: AppEntry, val bounds: Rect)

@Composable
fun LauncherRoot(vm: LauncherViewModel, host: HostActions) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings
    if (s == null) {
        Box(Modifier.fillMaxSize())
    } else {
        NeoTheme(s) { LauncherContent(vm, s, host) }
    }
}

@Composable
private fun LauncherContent(vm: LauncherViewModel, s: LauncherSettings, host: HostActions) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current

    val weather by vm.weather.collectAsStateWithLifecycle()
    val refreshing by vm.weatherRefreshing.collectAsStateWithLifecycle()
    val calendar by vm.calendar.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val dock by vm.dockApps.collectAsStateWithLifecycle()
    val apps by vm.visibleApps.collectAsStateWithLifecycle()
    val now by rememberNow(s.showSeconds)

    var drawerOpen by remember { mutableStateOf(false) }
    var drawerOrigin by remember { mutableStateOf(Rect.Zero) }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsSub by remember { mutableStateOf<SettingsSub?>(null) }
    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    var menuVisible by remember { mutableStateOf(false) }
    var homeMenu by remember { mutableStateOf(false) }
    var launchRequest by remember { mutableStateOf<LaunchRequest?>(null) }

    LaunchedEffect(neo.dark) { host.applySystemBars(neo.dark, neo.bg.toArgb()) }
    LaunchedEffect(Unit) {
        vm.homePressed.collect {
            drawerOpen = false
            settingsOpen = false
            settingsSub = null
            menuVisible = false
            homeMenu = false
        }
    }

    // One handler decides what "back" closes, topmost layer first. On bare home it does nothing.
    BackHandler {
        when {
            menuVisible -> menuVisible = false
            homeMenu -> homeMenu = false
            settingsOpen -> if (settingsSub != null) settingsSub = null else settingsOpen = false
            drawerOpen -> drawerOpen = false
        }
    }

    // Drawer reveal: a hard rectangle wipe that starts at the APPS button.
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(drawerOpen) { reveal.animateTo(if (drawerOpen) 1f else 0f, motion.spec(300)) }
    val drawerVisible by remember { derivedStateOf { drawerOpen || reveal.value > 0f } }

    val actions = remember {
        HomeActions(
            launchApp = { app, bounds -> launchRequest = LaunchRequest(app, bounds) },
            holdApp = { app, bounds -> menuApp = app; menuBounds = bounds; menuVisible = true },
            openDrawer = { origin -> drawerOrigin = origin; drawerOpen = true },
            openSettings = { settingsSub = null; settingsOpen = true },
            openDockEditor = { settingsSub = SettingsSub.DOCK; settingsOpen = true },
            holdHome = { homeMenu = true },
            clockTap = vm::openClock,
            weatherTap = {
                if (vm.weather.value is WeatherState.NeedsPermission) host.requestLocationPermission()
                else vm.refreshWeather()
            },
            calendarTap = vm::openCalendar,
            eventTap = vm::openEvent,
            allowCalendar = host::requestCalendarPermission,
        )
    }

    Box(Modifier.fillMaxSize().background(neo.bg).grain()) {
        HomeScreen(now, s, weather, refreshing, calendar, battery, dock, actions)

        if (drawerVisible) {
            AppDrawer(
                apps = apps,
                settings = s,
                progress = { reveal.value },
                origin = drawerOrigin,
                onClose = { drawerOpen = false },
                onLaunch = { app, bounds -> launchRequest = LaunchRequest(app, bounds) },
                onHold = { app, bounds -> menuApp = app; menuBounds = bounds; menuVisible = true },
            )
        }

        AnimatedVisibility(
            visible = settingsOpen,
            enter = slideInHorizontally(motion.spec(300)) { it },
            exit = slideOutHorizontally(motion.spec(260)) { it },
        ) {
            Box(Modifier.fillMaxSize().background(neo.bg).grain()) {
                SettingsScreen(
                    vm = vm,
                    settings = s,
                    sub = settingsSub,
                    onSub = { settingsSub = it },
                    onClose = { settingsOpen = false; settingsSub = null },
                    host = host,
                )
            }
        }

        Sheet(visible = menuVisible, onDismiss = { menuVisible = false }) {
            val app = menuApp
            if (app != null) {
                BText(app.label.uppercase(Locale.getDefault()), displayStyle(30f, 0.5f), Modifier.padding(14.dp))
                Rule()
                SheetRow("APP INFO") {
                    menuVisible = false
                    vm.showInfo(app, menuBounds.toAndroidRect())
                }
                SheetRow("HIDE") {
                    menuVisible = false
                    vm.toggleHidden(app.key)
                }
                SheetRow("UNINSTALL") {
                    menuVisible = false
                    vm.uninstall(app)
                }
            }
        }

        Sheet(visible = homeMenu, onDismiss = { homeMenu = false }) {
            SheetRow("SETTINGS") {
                homeMenu = false
                settingsSub = null
                settingsOpen = true
            }
            SheetRow("EDIT DOCK") {
                homeMenu = false
                settingsSub = SettingsSub.DOCK
                settingsOpen = true
            }
        }

        LaunchOverlay(
            request = launchRequest,
            onLaunch = {
                vm.launch(it.app, it.bounds.toAndroidRect())
                drawerOpen = false
            },
            onDone = { launchRequest = null },
        )
    }
}

/** Bottom sheet: a hard block that slides up over a dimmed scrim. */
@Composable
private fun Sheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = androidx.compose.animation.fadeIn(motion.spec(120)), exit = androidx.compose.animation.fadeOut(motion.spec(120))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(neo.fg.copy(alpha = 0.35f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(motion.spec(240)) { it },
            exit = slideOutVertically(motion.spec(200)) { it },
        ) {
            Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(start = 12.dp, end = 8.dp, bottom = 12.dp)) {
                BrutalBox(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) { content() }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(label: String, onTap: () -> Unit) {
    PressRow(Modifier.fillMaxWidth().height(54.dp), onTap = { onTap() }) {
        BText(label, monoStyle(15f, bold = true, tracking = 2f), Modifier.padding(horizontal = 14.dp))
    }
    Rule(color = LocalNeo.current.faint)
}

/**
 * Launch transition: an ink block grows from the pressed row to the full screen,
 * the app starts underneath it, then the block retracts when the user returns.
 */
@Composable
private fun LaunchOverlay(request: LaunchRequest?, onLaunch: (LaunchRequest) -> Unit, onDone: () -> Unit) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val progress = remember { Animatable(0f) }
    var current by remember { mutableStateOf<LaunchRequest?>(null) }

    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        if (!motion.enabled) {
            onLaunch(request)
            onDone()
            return@LaunchedEffect
        }
        current = request
        progress.snapTo(0f)
        progress.animateTo(1f, motion.spec(220, Crisp))
        onLaunch(request)
        delay(350)
        progress.animateTo(0f, motion.spec(200, Crisp))
        current = null
        onDone()
    }

    val c = current
    if (c != null) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val o = c.bounds
            val left = lerp(o.left, 0f, p)
            val top = lerp(o.top, 0f, p)
            val right = lerp(o.right, size.width, p)
            val bottom = lerp(o.bottom, size.height, p)
            drawRect(neo.fg, Offset(left, top), Size(right - left, bottom - top))
        }
    }
}
