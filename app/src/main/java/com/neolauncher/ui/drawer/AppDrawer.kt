package com.neolauncher.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.neolauncher.data.AppEntry
import com.neolauncher.data.DrawerSort
import com.neolauncher.data.LauncherSettings
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.BrutalButton
import com.neolauncher.ui.components.BrutalField
import com.neolauncher.ui.components.PressRow
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.components.grain
import com.neolauncher.ui.theme.LocalHaptics
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** A rectangle that grows from the APPS button to the full screen. */
private class RevealShape(private val origin: Rect, private val progress: Float) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = progress.coerceIn(0f, 1f)
        return Outline.Rectangle(
            Rect(
                lerp(origin.left, 0f, p),
                lerp(origin.top, 0f, p),
                lerp(origin.right, size.width, p),
                lerp(origin.bottom, size.height, p),
            ),
        )
    }
}

private sealed interface DrawerItem {
    val key: String
    val type: Int

    data class Header(val letter: Char) : DrawerItem {
        override val key = "header_$letter"
        override val type = 0
    }

    data class App(val app: AppEntry) : DrawerItem {
        override val key get() = app.key
        override val type = 1
    }
}

private fun letterOf(label: String): Char =
    label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

private fun buildItems(apps: List<AppEntry>, grouped: Boolean): List<DrawerItem> {
    if (!grouped) return apps.map { DrawerItem.App(it) }
    val out = ArrayList<DrawerItem>(apps.size + 27)
    var current: Char? = null
    for (app in apps) {
        val letter = letterOf(app.label)
        if (letter != current) {
            out += DrawerItem.Header(letter)
            current = letter
        }
        out += DrawerItem.App(app)
    }
    return out
}

@Composable
fun AppDrawer(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    progress: () -> Float,
    origin: Rect,
    onClose: () -> Unit,
    onLaunch: (AppEntry, Rect) -> Unit,
    onHold: (AppEntry, Rect) -> Unit,
) {
    val neo = LocalNeo.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val grouped = settings.drawerSort != DrawerSort.NEWEST
    val filtered = remember(apps, q) {
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    val items = remember(filtered, grouped) { buildItems(filtered, grouped) }
    val letters = remember(items) { items.filterIsInstance<DrawerItem.Header>().map { it.letter } }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showRail = settings.showRail && grouped && q.isEmpty() && letters.size > 1

    // The staggered name cascade only plays right after opening.
    var cascade by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1000)
        cascade = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                shape = RevealShape(origin, progress())
                clip = true
            }
            .background(neo.bg)
            .grain(),
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrutalField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "SEARCH",
                    modifier = Modifier.weight(1f).height(48.dp),
                    onDone = {
                        if (settings.searchAutoLaunch && filtered.size == 1) {
                            onLaunch(filtered.first(), Rect.Zero)
                        }
                        focus.clearFocus()
                    },
                )
                BrutalButton("CLOSE", onClose, Modifier.height(48.dp))
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = if (showRail) 44.dp else 12.dp, bottom = 16.dp),
                ) {
                    itemsIndexed(items, key = { _, item -> item.key }, contentType = { _, item -> item.type }) { index, item ->
                        when (item) {
                            is DrawerItem.Header -> HeaderBlock(item.letter, Modifier.animateItem())
                            is DrawerItem.App -> AppRow(
                                app = item.app,
                                query = q,
                                cascadeIndex = if (cascade && index < 12) index else -1,
                                onLaunch = onLaunch,
                                onHold = onHold,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
                if (items.isEmpty()) {
                    BText("NO MATCH", monoStyle(14f, bold = true, tracking = 2f), Modifier.padding(16.dp), color = neo.dim)
                }
                if (showRail) {
                    LetterRail(letters, listState, items, Modifier.align(Alignment.CenterEnd), scope)
                }
            }
        }
    }
}

@Composable
private fun HeaderBlock(letter: Char, modifier: Modifier) {
    val neo = LocalNeo.current
    Row(modifier.padding(top = 12.dp, bottom = 4.dp)) {
        Box(Modifier.background(neo.fg).padding(horizontal = 12.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
            BText(letter.toString(), displayStyle(22f, 1f), color = neo.bg)
        }
    }
}

private fun highlight(label: String, query: String, fg: Color, bg: Color): AnnotatedString {
    val index = if (query.isEmpty()) -1 else label.indexOf(query, ignoreCase = true)
    val locale = Locale.getDefault()
    if (index < 0) return AnnotatedString(label.uppercase(locale))
    return buildAnnotatedString {
        append(label.substring(0, index).uppercase(locale))
        withStyle(SpanStyle(background = fg, color = bg)) {
            append(label.substring(index, index + query.length).uppercase(locale))
        }
        append(label.substring(index + query.length).uppercase(locale))
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    query: String,
    cascadeIndex: Int,
    onLaunch: (AppEntry, Rect) -> Unit,
    onHold: (AppEntry, Rect) -> Unit,
    modifier: Modifier,
) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val enter = remember { Animatable(if (cascadeIndex >= 0 && motion.enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            delay(80L + cascadeIndex * motion.staggerMs)
            enter.animateTo(1f, motion.spec(260))
        }
    }
    Column(modifier.graphicsLayer { translationX = (1f - enter.value) * -160f }) {
        PressRow(
            Modifier.fillMaxWidth().height(54.dp),
            onTap = { onLaunch(app, it) },
            onHold = { onHold(app, it) },
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BText(
                    highlight(app.label, query, neo.fg, neo.bg),
                    displayStyle(34f, 0.5f),
                    Modifier.weight(1f, fill = false),
                    overflow = TextOverflow.Ellipsis,
                )
                if (app.isWork) {
                    Box(Modifier.padding(start = 8.dp).border(2.dp, neo.fg).padding(horizontal = 4.dp, vertical = 1.dp)) {
                        BText("W", monoStyle(10f, bold = true, tracking = 0f))
                    }
                }
            }
        }
        Rule()
    }
}

/** Vertical A-Z rail. Drag or tap to jump; a block previews the active letter. */
@Composable
private fun LetterRail(
    letters: List<Char>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    items: List<DrawerItem>,
    modifier: Modifier,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val neo = LocalNeo.current
    val haptics = LocalHaptics.current
    var active by remember { mutableStateOf<Char?>(null) }
    var lastShown by remember { mutableStateOf(' ') }

    Box(modifier.fillMaxHeight()) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(36.dp)
                .padding(vertical = 8.dp)
                .pointerInput(letters, items) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var last = -1
                        fun pick(y: Float) {
                            val i = (y / size.height * letters.size).toInt().coerceIn(0, letters.lastIndex)
                            if (i != last) {
                                last = i
                                haptics.tick()
                                val letter = letters[i]
                                active = letter
                                lastShown = letter
                                val target = items.indexOfFirst { it is DrawerItem.Header && it.letter == letter }
                                if (target >= 0) scope.launch { listState.scrollToItem(target) }
                            }
                        }
                        pick(down.position.y)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach {
                                if (it.pressed) {
                                    pick(it.position.y)
                                    it.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        active = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                BText(
                    letter.toString(),
                    monoStyle(11f, bold = true, tracking = 0f),
                    color = if (letter == active) neo.accent ?: neo.fg else neo.fg,
                )
            }
        }

        AnimatedVisibility(
            visible = active != null,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 48.dp),
            enter = scaleIn(LocalMotion.current.spec(120), initialScale = 0.6f),
            exit = scaleOut(LocalMotion.current.spec(120), targetScale = 0.6f),
        ) {
            val face = neo.accent ?: neo.fg
            val ink = if (neo.accent != null) Color(0xFF111111) else neo.bg
            Box(
                Modifier.size(88.dp).background(face).border(3.dp, neo.fg),
                contentAlignment = Alignment.Center,
            ) {
                BText(lastShown.toString(), displayStyle(60f, 0f), color = ink)
            }
        }
    }
}
