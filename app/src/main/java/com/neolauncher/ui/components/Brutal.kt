package com.neolauncher.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.neolauncher.data.AccentChoice
import com.neolauncher.ui.theme.LocalContent
import com.neolauncher.ui.theme.LocalHaptics
import com.neolauncher.ui.theme.LocalMotion
import com.neolauncher.ui.theme.LocalNeo
import com.neolauncher.ui.theme.monoStyle

/** Shared spacing and stroke constants. */
object Dim {
    val Border = 3.dp
    val Thin = 2.dp
    val Shadow = 4.dp
    val Gap = 10.dp
}

// ---------------------------------------------------------------------------------------------
// Text
// ---------------------------------------------------------------------------------------------

@Composable
fun BText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContent.current,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = textAlign),
        overflow = overflow,
        softWrap = maxLines > 1,
        maxLines = maxLines,
    )
}

@Composable
fun BText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContent.current,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color),
        overflow = overflow,
        softWrap = maxLines > 1,
        maxLines = maxLines,
    )
}

// ---------------------------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------------------------

/**
 * The core container: sharp corners, thick border and a hard offset shadow.
 * When tappable it presses down into its shadow and inverts while held.
 * Pass [filled] for a surface that is ink-on-paper inverted by default.
 */
@Composable
fun BrutalBox(
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    onHold: (() -> Unit)? = null,
    filled: Boolean = false,
    shadow: Dp = Dim.Shadow,
    description: String? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = motion.spec(if (pressed) 60 else 150),
        label = "press",
    )
    val inversion = if (filled) 1f - press else press
    val shadowPx = with(LocalDensity.current) { shadow.toPx() }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val interactive = onTap != null || onHold != null

    Box(
        modifier = modifier.drawBehind {
            if (shadowPx > 0f) {
                drawRect(neo.fg, Offset(shadowPx, shadowPx), Size(size.width - shadowPx, size.height - shadowPx))
            }
        },
        propagateMinConstraints = true,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalContent provides lerp(neo.fg, neo.bg, inversion)) {
            Box(
                modifier = Modifier
                    .padding(end = shadow, bottom = shadow)
                    .graphicsLayer {
                        translationX = shadowPx * press
                        translationY = shadowPx * press
                    }
                    .background(lerp(neo.bg, neo.fg, inversion))
                    .border(Dim.Border, neo.fg)
                    .then(
                        if (interactive) {
                            Modifier
                                .pointerInput(onHold != null) {
                                    val longPress: ((Offset) -> Unit)? = if (onHold == null) null else {
                                        { _: Offset ->
                                            haptics.tick()
                                            hold?.invoke()
                                        }
                                    }
                                    detectTapGestures(
                                        onPress = {
                                            pressed = true
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                pressed = false
                                            }
                                        },
                                        onLongPress = longPress,
                                        onTap = {
                                            haptics.press()
                                            tap?.invoke()
                                        },
                                    )
                                }
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    description?.let { this.contentDescription = it }
                                    onClick {
                                        tap?.invoke()
                                        true
                                    }
                                    if (onHold != null) {
                                        onLongClick {
                                            hold?.invoke()
                                            true
                                        }
                                    }
                                }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = contentAlignment,
                content = content,
            )
        }
    }
}

@Composable
fun BrutalButton(
    label: String,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    style: TextStyle = monoStyle(13f, bold = true, tracking = 1.5f),
) {
    BrutalBox(modifier, onTap = onTap, filled = filled, contentAlignment = Alignment.Center) {
        BText(label, style, Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
    }
}

/**
 * Flat, shadowless tappable row. Inverts to ink while pressed.
 * Reports its on-screen bounds so launches and reveals can originate from it.
 */
@Composable
fun PressRow(
    modifier: Modifier = Modifier,
    onTap: (Rect) -> Unit,
    onHold: ((Rect) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    var pressed by remember { mutableStateOf(false) }
    val t by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = motion.spec(if (pressed) 40 else 160),
        label = "row",
    )
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    fun bounds(): Rect = coords[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero

    androidx.compose.runtime.CompositionLocalProvider(LocalContent provides lerp(neo.fg, neo.bg, t)) {
        Box(
            modifier = modifier
                .onGloballyPositioned { coords[0] = it }
                .background(neo.fg.copy(alpha = t))
                .pointerInput(onHold != null) {
                    val longPress: ((Offset) -> Unit)? = if (onHold == null) null else {
                        { _: Offset ->
                            haptics.tick()
                            hold?.invoke(bounds())
                        }
                    }
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                pressed = false
                            }
                        },
                        onLongPress = longPress,
                        onTap = {
                            haptics.press()
                            tap(bounds())
                        },
                    )
                }
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick {
                        tap(bounds())
                        true
                    }
                    if (onHold != null) {
                        onLongClick {
                            hold?.invoke(bounds())
                            true
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
            content = content,
        )
    }
}

@Composable
fun Rule(
    modifier: Modifier = Modifier,
    thickness: Dp = Dim.Thin,
    color: Color = LocalNeo.current.fg,
) {
    Box(modifier.fillMaxWidth().height(thickness).background(color))
}

@Composable
fun VRule(
    modifier: Modifier = Modifier,
    thickness: Dp = Dim.Thin,
    color: Color = LocalNeo.current.fg,
) {
    Box(modifier.fillMaxHeight().width(thickness).background(color))
}

/** Static paper grain, tiled from one small bitmap generated once per theme. */
@Composable
fun Modifier.grain(): Modifier {
    val dark = LocalNeo.current.dark
    val brush = remember(dark) {
        val side = 192
        val random = java.util.Random(7)
        val pixels = IntArray(side * side)
        val base = if (dark) 0x00FFFFFF else 0x00000000
        for (i in pixels.indices) {
            if (random.nextInt(100) < 14) {
                val alpha = 10 + random.nextInt(26)
                pixels[i] = (alpha shl 24) or base
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    return this.drawBehind { drawRect(brush) }
}

// ---------------------------------------------------------------------------------------------
// Glyphs (simple geometric strokes, no icon fonts)
// ---------------------------------------------------------------------------------------------

enum class Glyph { ARROW_RIGHT, ARROW_LEFT, ARROW_UP, ARROW_DOWN, CLOSE, PLUS, CHECK }

@Composable
fun GlyphIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    stroke: Dp = Dim.Thin,
    color: Color = LocalContent.current,
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = stroke.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * w, y1 * h), Offset(x2 * w, y2 * h), sw, StrokeCap.Square)
        when (glyph) {
            Glyph.ARROW_RIGHT -> { line(0.1f, 0.5f, 0.9f, 0.5f); line(0.55f, 0.15f, 0.9f, 0.5f); line(0.55f, 0.85f, 0.9f, 0.5f) }
            Glyph.ARROW_LEFT -> { line(0.9f, 0.5f, 0.1f, 0.5f); line(0.45f, 0.15f, 0.1f, 0.5f); line(0.45f, 0.85f, 0.1f, 0.5f) }
            Glyph.ARROW_UP -> { line(0.5f, 0.9f, 0.5f, 0.1f); line(0.15f, 0.45f, 0.5f, 0.1f); line(0.85f, 0.45f, 0.5f, 0.1f) }
            Glyph.ARROW_DOWN -> { line(0.5f, 0.1f, 0.5f, 0.9f); line(0.15f, 0.55f, 0.5f, 0.9f); line(0.85f, 0.55f, 0.5f, 0.9f) }
            Glyph.CLOSE -> { line(0.15f, 0.15f, 0.85f, 0.85f); line(0.85f, 0.15f, 0.15f, 0.85f) }
            Glyph.PLUS -> { line(0.5f, 0.1f, 0.5f, 0.9f); line(0.1f, 0.5f, 0.9f, 0.5f) }
            Glyph.CHECK -> { line(0.12f, 0.55f, 0.4f, 0.85f); line(0.4f, 0.85f, 0.88f, 0.18f) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Controls
// ---------------------------------------------------------------------------------------------

@Composable
fun BrutalToggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    val t by animateFloatAsState(if (checked) 1f else 0f, motion.spec(140), label = "toggle")
    Box(
        modifier
            .size(width = 56.dp, height = 30.dp)
            .background(lerp(neo.bg, neo.fg, t))
            .border(Dim.Border, neo.fg)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = {
                    haptics.tick()
                    onChange(it)
                },
            )
            .semantics {
                this.contentDescription = description
                stateDescription = if (checked) "ON" else "OFF"
            },
    ) {
        Box(
            Modifier
                .offset { IntOffset((6.dp + 26.dp * t).roundToPx(), 6.dp.roundToPx()) }
                .size(18.dp)
                .background(lerp(neo.fg, neo.bg, t)),
        )
    }
}

@Composable
fun BrutalCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val t by animateFloatAsState(if (checked) 1f else 0f, motion.spec(120), label = "check")
    Box(
        modifier.size(26.dp).background(lerp(neo.bg, neo.fg, t)).border(Dim.Border, neo.fg),
        contentAlignment = Alignment.Center,
    ) {
        if (t > 0.05f) GlyphIcon(Glyph.CHECK, size = 16.dp, stroke = 3.dp, color = neo.bg)
    }
}

/** Radio-style segmented control. Exactly one option is selected. */
@Composable
fun <T> BrutalChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val neo = LocalNeo.current
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    Row(modifier.fillMaxWidth().height(40.dp).border(Dim.Border, neo.fg)) {
        options.forEachIndexed { index, (value, label) ->
            if (index > 0) VRule()
            val isSelected = value == selected
            val t by animateFloatAsState(if (isSelected) 1f else 0f, motion.spec(120), label = "choice")
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(lerp(neo.bg, neo.fg, t))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                    ) {
                        haptics.tick()
                        onSelect(value)
                    },
                contentAlignment = Alignment.Center,
            ) {
                BText(label, monoStyle(12f, bold = true, tracking = 1f), color = lerp(neo.fg, neo.bg, t))
            }
        }
    }
}

@Composable
fun AccentPicker(selected: AccentChoice, onSelect: (AccentChoice) -> Unit, modifier: Modifier = Modifier) {
    val neo = LocalNeo.current
    val haptics = LocalHaptics.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentChoice.entries.forEach { choice ->
            val color = choice.argb?.let { Color(it) }
            val isSelected = choice == selected
            val face = color ?: if (isSelected) neo.fg else neo.bg
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .background(face)
                    .border(Dim.Border, neo.fg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClickLabel = choice.name,
                    ) {
                        haptics.tick()
                        onSelect(choice)
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (color == null) {
                    BText("OFF", monoStyle(11f, bold = true), color = if (isSelected) neo.bg else neo.fg)
                } else if (isSelected) {
                    Box(Modifier.size(12.dp).background(Color(0xFF111111)))
                }
            }
        }
    }
}

/** Single-line sharp text field with a hard shadow. */
@Composable
fun BrutalField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Search,
    onDone: () -> Unit = {},
) {
    val neo = LocalNeo.current
    BrutalBox(modifier, shadow = 3.dp, contentAlignment = Alignment.CenterStart) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            singleLine = true,
            textStyle = monoStyle(15f, bold = true, tracking = 1f).copy(color = neo.fg),
            cursorBrush = SolidColor(neo.fg),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onDone() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) BText(placeholder, monoStyle(15f, tracking = 1f), color = neo.dim)
                    inner()
                }
            },
        )
    }
}
