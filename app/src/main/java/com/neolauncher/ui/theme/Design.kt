package com.neolauncher.ui.theme

import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.neolauncher.R
import com.neolauncher.data.AnimMode
import com.neolauncher.data.LauncherSettings
import com.neolauncher.data.ThemeMode

/**
 * Palette: strictly two ink colours plus two fixed greys.
 * [accent] is the single optional signal colour; null means accent is switched off.
 */
@Immutable
class NeoColors(
    val bg: Color,
    val fg: Color,
    val dim: Color,
    val faint: Color,
    val accent: Color?,
    val dark: Boolean,
)

val LocalNeo = staticCompositionLocalOf<NeoColors> { error("NeoTheme is missing") }

/** Colour that text and glyphs should use here; flips when a surface is inverted. */
val LocalContent = compositionLocalOf { Color.Black }

val Crisp = CubicBezierEasing(0.2f, 0.9f, 0.1f, 1f)
val Mechanical = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)

/** Central place that decides how long, or whether, anything animates. */
@Immutable
class Motion(val mode: AnimMode) {
    val enabled: Boolean get() = mode != AnimMode.OFF
    val staggerMs: Int get() = if (mode == AnimMode.FULL) 18 else 0

    fun <T> spec(ms: Int, easing: Easing = Crisp): FiniteAnimationSpec<T> = when (mode) {
        AnimMode.OFF -> snap()
        AnimMode.REDUCED -> tween((ms * 0.5f).toInt(), easing = easing)
        AnimMode.FULL -> tween(ms, easing = easing)
    }
}

val LocalMotion = staticCompositionLocalOf { Motion(AnimMode.FULL) }

class Haptics(private val view: View, private val enabled: Boolean) {
    fun press() {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun tick() {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("NeoTheme is missing") }

val Display = FontFamily(Font(R.font.anton_regular))
val Mono = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold),
)

private val TightLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** Heavy condensed display type for numerals, headings and app names. */
fun displayStyle(size: Float, tracking: Float = -0.5f) = TextStyle(
    fontFamily = Display,
    fontSize = size.sp,
    lineHeight = (size * 1.1f).sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = TightLine,
)

/** Monospace for labels and secondary data, with wide tracking. */
fun monoStyle(size: Float, bold: Boolean = false, tracking: Float = 1f) = TextStyle(
    fontFamily = Mono,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = (size * 1.4f).sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = TightLine,
)

@Composable
fun NeoTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val accent = settings.accent.argb?.let { Color(it) }
    val colors = remember(dark, accent) {
        if (dark) {
            NeoColors(Color(0xFF111111), Color(0xFFEDE8DF), Color(0xFFA8A399), Color(0xFF2E2D2A), accent, true)
        } else {
            NeoColors(Color(0xFFEDE8DF), Color(0xFF111111), Color(0xFF5E5A52), Color(0xFFCFC9BC), accent, false)
        }
    }

    val context = LocalContext.current
    val view = LocalView.current
    // Respect the system "animator duration scale" developer/accessibility setting.
    val systemScale = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }
    val mode = if (systemScale == 0f) AnimMode.OFF else settings.anim
    val motion = remember(mode) { Motion(mode) }
    val haptics = remember(view, settings.haptics) { Haptics(view, settings.haptics) }

    CompositionLocalProvider(
        LocalNeo provides colors,
        LocalContent provides colors.fg,
        LocalMotion provides motion,
        LocalHaptics provides haptics,
    ) {
        content()
    }
}
