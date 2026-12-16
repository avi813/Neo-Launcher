package com.neolauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.neolauncher.data.AppEntry
import com.neolauncher.data.BatteryState
import com.neolauncher.data.CalEvent
import com.neolauncher.data.CalendarState
import com.neolauncher.data.LauncherSettings
import com.neolauncher.data.WeatherState
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.Glyph
import com.neolauncher.ui.components.GlyphIcon
import com.neolauncher.ui.components.PressRow
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import java.time.LocalDateTime
import java.util.Locale

/** Everything the home screen can ask the outside world to do. */
class HomeActions(
    val launchApp: (AppEntry, Rect) -> Unit,
    val holdApp: (AppEntry, Rect) -> Unit,
    val openDrawer: (Rect) -> Unit,
    val openSettings: () -> Unit,
    val openDockEditor: () -> Unit,
    val holdHome: () -> Unit,
    val clockTap: () -> Unit,
    val weatherTap: () -> Unit,
    val calendarTap: () -> Unit,
    val eventTap: (CalEvent) -> Unit,
    val allowCalendar: () -> Unit,
)

@Composable
fun HomeScreen(
    now: LocalDateTime,
    settings: LauncherSettings,
    weather: WeatherState,
    weatherRefreshing: Boolean,
    calendar: CalendarState,
    battery: BatteryState,
    dock: List<AppEntry>,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val appsCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val hold = rememberUpdatedState(actions.holdHome)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onLongPress = { hold.value() }) },
    ) {
        val maxEvents = if (maxHeight >= 780.dp) 3 else 2
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClockWidget(now, settings, actions.clockTap, Modifier.fillMaxWidth().weight(1f))

            Row(Modifier.fillMaxWidth().height(128.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WeatherWidget(
                    weather, settings.unit, weatherRefreshing, actions.weatherTap,
                    Modifier.weight(1f).fillMaxHeight(),
                )
                BatteryWidget(battery, Modifier.weight(1f).fillMaxHeight())
            }

            CalendarWidget(
                today = now.toLocalDate(),
                state = calendar,
                use24h = settings.use24h,
                maxEvents = maxEvents,
                onOpenCalendar = actions.calendarTap,
                onEvent = actions.eventTap,
                onAllow = actions.allowCalendar,
                modifier = Modifier.fillMaxWidth(),
            )

            DockWidget(dock, actions)

            Row(Modifier.fillMaxWidth().height(60.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppsButton(
                    accent = LocalNeo.current.accent,
                    modifier = Modifier
                        .weight(2f)
                        .fillMaxHeight()
                        .onGloballyPositioned { appsCoords[0] = it },
                    onTap = {
                        val bounds = appsCoords[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
                        actions.openDrawer(bounds)
                    },
                )
                BrutalBox(
                    Modifier.weight(1f).fillMaxHeight(),
                    onTap = actions.openSettings,
                    description = "Settings",
                    contentAlignment = Alignment.Center,
                ) {
                    BText("SETTINGS", monoStyle(11f, bold = true, tracking = 1.5f))
                }
            }
        }
    }
}

@Composable
private fun AppsButton(accent: androidx.compose.ui.graphics.Color?, modifier: Modifier, onTap: () -> Unit) {
    BrutalBox(modifier, onTap = onTap, filled = true, description = "Apps", contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BText("APPS", displayStyle(30f, 1f))
            GlyphIcon(Glyph.ARROW_UP, size = 22.dp, stroke = 3.dp)
        }
        // Single small accent mark on the home screen's primary control.
        if (accent != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(8.dp).background(accent))
        }
    }
}

@Composable
private fun DockWidget(dock: List<AppEntry>, actions: HomeActions) {
    BrutalBox(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            if (dock.isEmpty()) {
                PressRow(Modifier.fillMaxWidth().height(44.dp), onTap = { actions.openDockEditor() }) {
                    BText("ADD DOCK APPS", monoStyle(13f, bold = true, tracking = 1.5f), Modifier.padding(horizontal = 12.dp))
                }
            }
            dock.forEachIndexed { index, app ->
                if (index > 0) Rule()
                PressRow(
                    Modifier.fillMaxWidth().height(40.dp),
                    onTap = { actions.launchApp(app, it) },
                    onHold = { actions.holdApp(app, it) },
                ) {
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        BText(app.label.uppercase(Locale.getDefault()), displayStyle(22f, 0.5f), Modifier.weight(1f))
                        GlyphIcon(Glyph.ARROW_RIGHT, size = 18.dp)
                    }
                }
            }
        }
    }
}
