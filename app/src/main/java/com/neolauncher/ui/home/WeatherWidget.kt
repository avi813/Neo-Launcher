package com.neolauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.neolauncher.data.TempUnit
import com.neolauncher.data.WeatherState
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.components.Rule
import com.neolauncher.ui.theme.LocalContent
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.Mechanical
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

enum class WeatherKind { CLEAR, CLOUD, RAIN, SNOW, STORM, FOG }

fun weatherKind(code: Int): WeatherKind = when (code) {
    0, 1 -> WeatherKind.CLEAR
    2, 3 -> WeatherKind.CLOUD
    45, 48 -> WeatherKind.FOG
    in 51..67, in 80..82 -> WeatherKind.RAIN
    in 71..77, 85, 86 -> WeatherKind.SNOW
    in 95..99 -> WeatherKind.STORM
    else -> WeatherKind.CLOUD
}

fun weatherWord(code: Int): String = when (code) {
    0 -> "CLEAR"
    1 -> "MOSTLY CLEAR"
    2 -> "PARTLY CLOUDY"
    3 -> "OVERCAST"
    45, 48 -> "FOG"
    51, 53, 55 -> "DRIZZLE"
    56, 57, 66, 67 -> "FREEZING RAIN"
    61, 63, 65 -> "RAIN"
    71, 73, 75, 77 -> "SNOW"
    80, 81, 82 -> "SHOWERS"
    85, 86 -> "SNOW SHOWERS"
    95 -> "THUNDERSTORM"
    96, 99 -> "HAIL STORM"
    else -> "CLOUDY"
}

private fun DrawScope.cloud(color: Color, dx: Float, dy: Float) {
    val w = size.width
    val h = size.height
    drawRect(color, Offset(0.08f * w + dx, 0.50f * h + dy), Size(0.84f * w, 0.22f * h))
    drawRect(color, Offset(0.22f * w + dx, 0.34f * h + dy), Size(0.32f * w, 0.18f * h))
    drawRect(color, Offset(0.46f * w + dx, 0.22f * h + dy), Size(0.26f * w, 0.30f * h))
}

/**
 * Blocky geometric weather glyph. Idle motion is a short burst every few seconds
 * (not continuous) so the home screen stays cheap. [spinning] turns it in 90 degree steps.
 */
@Composable
fun WeatherGlyph(kind: WeatherKind, spinning: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val motion = LocalMotion.current
    val color = LocalContent.current
    val phase = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }

    LaunchedEffect(motion.enabled, kind) {
        if (motion.enabled) {
            while (true) {
                delay(2200)
                phase.snapTo(0f)
                phase.animateTo(1f, tween(900, easing = Mechanical))
            }
        }
    }
    LaunchedEffect(spinning, motion.enabled) {
        if (spinning && motion.enabled) {
            while (true) spin.animateTo(spin.value + 90f, tween(220, easing = Mechanical))
        } else if (spin.value != 0f) {
            spin.animateTo(ceil(spin.value / 360f) * 360f, motion.spec(200))
            spin.snapTo(0f)
        }
    }

    Canvas(modifier.size(size).graphicsLayer { rotationZ = spin.value }) {
        val w = this.size.width
        val h = this.size.height
        val p = phase.value
        when (kind) {
            WeatherKind.CLEAR -> {
                drawRect(color, Offset(0.33f * w, 0.33f * h), Size(0.34f * w, 0.34f * h))
                for (i in 0 until 8) {
                    rotate(i * 45f + 45f * p, pivot = center) {
                        drawRect(color, Offset(0.46f * w, 0.04f * h), Size(0.08f * w, 0.16f * h))
                    }
                }
            }
            WeatherKind.CLOUD -> cloud(color, sin(p * 2f * PI.toFloat()) * 0.04f * w, 0f)
            WeatherKind.RAIN -> {
                cloud(color, 0f, -0.08f * h)
                for (i in 0 until 3) {
                    val x = (0.28f + i * 0.22f) * w
                    val y = (0.72f + 0.1f * p) * h
                    drawLine(color, Offset(x, y), Offset(x - 0.05f * w, y + 0.14f * h), 0.06f * w, StrokeCap.Butt)
                }
            }
            WeatherKind.SNOW -> {
                cloud(color, 0f, -0.08f * h)
                for (i in 0 until 3) {
                    val x = (0.24f + i * 0.22f) * w + sin(p * 2f * PI.toFloat() + i) * 0.02f * w
                    drawRect(color, Offset(x, (0.74f + 0.1f * p) * h), Size(0.09f * w, 0.09f * h))
                }
            }
            WeatherKind.STORM -> {
                cloud(color, 0f, -0.1f * h)
                val flash = if ((p > 0.15f && p < 0.3f) || (p > 0.5f && p < 0.6f)) 0.25f else 1f
                val bolt = Path().apply {
                    moveTo(0.54f * w, 0.58f * h)
                    lineTo(0.36f * w, 0.84f * h)
                    lineTo(0.5f * w, 0.84f * h)
                    lineTo(0.42f * w, 1.0f * h)
                    lineTo(0.68f * w, 0.72f * h)
                    lineTo(0.54f * w, 0.72f * h)
                    close()
                }
                drawPath(bolt, color.copy(alpha = flash))
            }
            WeatherKind.FOG -> {
                for (i in 0 until 4) {
                    val shift = (if (i % 2 == 0) 1 else -1) * p * 0.08f * w
                    drawRect(color, Offset(0.1f * w + shift, (0.14f + i * 0.2f) * h), Size(0.8f * w - 0.1f * w, 0.1f * h))
                }
            }
        }
    }
}

@Composable
fun WeatherWidget(
    state: WeatherState,
    unit: TempUnit,
    refreshing: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val neo = LocalNeo.current
    BrutalBox(modifier, onTap = onTap, description = "Weather. Tap to refresh") {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            when (state) {
                is WeatherState.Ready -> {
                    val shown = if (unit == TempUnit.F) state.tempC * 9.0 / 5.0 + 32.0 else state.tempC
                    val text = "${shown.roundToInt()}\u00B0${unit.name}"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        WeatherGlyph(weatherKind(state.code), refreshing, size = 40.dp)
                        AnimatedContent(
                            targetState = text,
                            modifier = Modifier.clipToBounds(),
                            transitionSpec = {
                                slideInVertically { it } togetherWith slideOutVertically { -it }
                            },
                            label = "temp",
                        ) { t -> BText(t, displayStyle(38f, 0f)) }
                    }
                    Column {
                        Rule(Modifier.padding(bottom = 6.dp))
                        BText(weatherWord(state.code), monoStyle(11f, bold = true, tracking = 1f))
                        BText(state.place, monoStyle(11f, tracking = 1f), color = neo.dim)
                    }
                }
                WeatherState.Loading -> StatusBlock("LOADING", refreshing = true)
                WeatherState.Offline -> StatusBlock("OFFLINE", sub = "TAP TO RETRY")
                WeatherState.NeedsPermission -> StatusBlock("LOCATION", sub = "TAP TO ALLOW")
                WeatherState.NoLocation -> StatusBlock("NO LOCATION", sub = "SET CITY IN SETTINGS")
            }
        }
    }
}

@Composable
private fun StatusBlock(title: String, sub: String? = null, refreshing: Boolean = false) {
    val neo = LocalNeo.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WeatherGlyph(WeatherKind.CLOUD, refreshing, size = 40.dp)
    }
    Column {
        Rule(Modifier.padding(bottom = 6.dp))
        BText(title, monoStyle(12f, bold = true, tracking = 1.5f))
        if (sub != null) BText(sub, monoStyle(10f, tracking = 1f), color = neo.dim, maxLines = 2)
        else Spacer(Modifier.height(0.dp))
    }
}
