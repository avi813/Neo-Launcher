package com.neolauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.neolauncher.data.BatteryState
import com.neolauncher.ui.components.BText
import com.neolauncher.ui.components.BrutalBox
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.displayStyle
import com.neolauncher.ui.theme.monoStyle

private const val SEGMENTS = 10
private const val LOW_LEVEL = 15

@Composable
fun BatteryWidget(battery: BatteryState, modifier: Modifier = Modifier) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val low = battery.level <= LOW_LEVEL && !battery.charging
    val shown by animateIntAsState(battery.level, motion.spec(500), label = "battery-level")

    BrutalBox(modifier, description = "Battery ${battery.level} percent") {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // The accent appears here only: charging or low.
                if ((battery.charging || low) && neo.accent != null) {
                    Box(Modifier.size(9.dp).background(neo.accent))
                }
                BText(
                    when {
                        battery.charging -> "CHARGING"
                        low -> "LOW"
                        else -> "BATTERY"
                    },
                    monoStyle(11f, bold = true, tracking = 1.5f),
                )
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BText("$shown", displayStyle(44f, 0f))
                BText("%", monoStyle(14f, bold = true), Modifier.padding(bottom = 6.dp))
            }
            Row(Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until SEGMENTS) {
                    val filled = battery.level >= (i + 1) * 10 || (i == 0 && battery.level > 0)
                    // Fill left to right, empty right to left, one segment after another.
                    val delay = if (filled) i * 35 else (SEGMENTS - 1 - i) * 35
                    val t by animateFloatAsState(
                        targetValue = if (filled) 1f else 0f,
                        animationSpec = if (motion.enabled) tween<Float>(110, delayMillis = if (motion.staggerMs > 0) delay else 0) else motion.spec<Float>(0),
                        label = "segment$i",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(lerp(neo.bg, neo.fg, t))
                            .border(2.dp, neo.fg),
                    )
                }
            }
        }
    }
}
