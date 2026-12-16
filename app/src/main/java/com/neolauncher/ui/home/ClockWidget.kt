package com.neolauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.neolauncher.data.DateFormat
import com.neolauncher.data.LauncherSettings
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.Mechanical
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Current local time, refreshed by system tick broadcasts (and every second when requested). */
@Composable
fun rememberNow(seconds: Boolean): State<LocalDateTime> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(LocalDateTime.now()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                state.value = LocalDateTime.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(seconds) {
        state.value = LocalDateTime.now()
        if (seconds) {
            while (true) {
                delay(1000L - System.currentTimeMillis() % 1000L + 5L)
                state.value = LocalDateTime.now()
            }
        }
    }
    return state
}

fun formatDate(date: LocalDate, format: DateFormat): String = when (format) {
    DateFormat.DAY_MON_DD ->
        date.format(DateTimeFormatter.ofPattern("EEE, MMM dd", Locale.getDefault())).uppercase(Locale.getDefault())
    DateFormat.DD_MM_YYYY -> date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    DateFormat.ISO -> date.toString()
}

/** One digit that rolls vertically like a mechanical counter when its value changes. */
@Composable
fun RollingDigit(digit: Char, style: TextStyle, modifier: Modifier = Modifier) {
    val motion = LocalMotion.current
    AnimatedContent(
        targetState = digit,
        modifier = modifier.clipToBounds(),
        transitionSpec = {
            slideInVertically(motion.spec(260, Mechanical)) { it } togetherWith
                slideOutVertically(motion.spec(260, Mechanical)) { -it }
        },
        contentAlignment = Alignment.Center,
        label = "digit",
    ) { d ->
        BText(d.toString(), style)
    }
}

@Composable
fun ClockWidget(
    now: LocalDateTime,
    settings: LauncherSettings,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val neo = LocalNeo.current
    val hour = if (settings.use24h) now.hour else (now.hour % 12).let { if (it == 0) 12 else it }
    val hh = String.format(Locale.US, "%02d", hour)
    val mm = String.format(Locale.US, "%02d", now.minute)
    val ss = String.format(Locale.US, "%02d", now.second)

    BrutalBox(modifier, onTap = onTap, description = "Clock") {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
            val byWidth = maxWidth.value / 2.45f
            val byHeight = (maxHeight - 30.dp).value / 1.12f
            val fontSize = minOf(byWidth, byHeight).coerceAtLeast(36f)
            val digitWidth = (fontSize * 0.5f).dp
            val digitHeight = (fontSize * 1.12f).dp
            val style = displayStyle(fontSize, tracking = 0f)

            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (c in hh) RollingDigit(c, style, Modifier.size(digitWidth, digitHeight))
                    Column(
                        Modifier.width((fontSize * 0.3f).dp).height(digitHeight),
                        verticalArrangement = Arrangement.spacedBy((fontSize * 0.16f).dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        repeat(2) { Box(Modifier.size((fontSize * 0.1f).dp).background(neo.fg)) }
                    }
                    for (c in mm) RollingDigit(c, style, Modifier.size(digitWidth, digitHeight))
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BText(formatDate(now.toLocalDate(), settings.dateFormat), monoStyle(14f, bold = true, tracking = 2f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (settings.showSeconds) {
                            Row {
                                for (c in ss) RollingDigit(c, monoStyle(14f, bold = true), Modifier.size(10.dp, 20.dp))
                            }
                        }
                        if (!settings.use24h) {
                            Box(Modifier.background(neo.fg).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                BText(if (now.hour < 12) "AM" else "PM", monoStyle(12f, bold = true), color = neo.bg)
                            }
                        }
                    }
                }
            }
        }
    }
}
