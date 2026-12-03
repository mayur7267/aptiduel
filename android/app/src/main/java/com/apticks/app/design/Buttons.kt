package com.apticks.app.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalContentColor = androidx.compose.runtime.compositionLocalOf { Theme.text }

// Arcade press (PressableStyle): pushes into its shadow when tapped.
@Composable
fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Theme.lime,
    foreground: Color = Theme.ink,
    pop: Color = Theme.pop,
    border: Color? = null,
    radius: Dp = 14.dp,
    height: Dp? = 48.dp,
    fullWidth: Boolean = true,
    enabled: Boolean = true,
    font: androidx.compose.ui.text.TextStyle = ui(15f, Bold),
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptics = rememberHaptics()
    LaunchedEffect(pressed) { if (pressed) haptics.impact(Haptics.Impact.Light, 0.6f) }
    val push by animateFloatAsState(if (pressed) 3f else 0f, easeOut(0.12), label = "press")
    val shape = Continuous(radius)
    Box(
        modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .drawBehind { val o = 4.dp.toPx(); drawContext.transform.translate(o, o); drawPath(continuousPath(size, radius.toPx()), pop); drawContext.transform.translate(-o, -o) }
            .clickable(source, indication = null, enabled = enabled, onClick = onClick),
    ) {
        Row(
            Modifier
                .graphicsLayer { translationX = push * density; translationY = push * density }
                .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                .defaultMinSize(minHeight = height ?: 0.dp)
                .background(fill, shape)
                .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalTextStyle provides font.copy(color = foreground), LocalContentColor provides foreground) { content() }
        }
    }
}

@Composable
fun PressButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = Theme.lime, foreground: Color = Theme.ink,
                pop: Color = Theme.pop, border: Color? = null, radius: Dp = 14.dp, height: Dp? = 48.dp, fullWidth: Boolean = true,
                enabled: Boolean = true, font: androidx.compose.ui.text.TextStyle = ui(15f, Bold)) =
    PressButton(onClick, modifier, fill, foreground, pop, border, radius, height, fullWidth, enabled, font) { Text(label, style = LocalTextStyle.current) }

// A whole card as one button (CardPressStyle): it pushes into its sticker
// shadow when tapped.
@Composable
fun CardPress(onClick: () -> Unit, modifier: Modifier = Modifier, radius: Dp = 22.dp, pop: Color = Theme.pop, enabled: Boolean = true, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptics = rememberHaptics()
    LaunchedEffect(pressed) { if (pressed) haptics.impact(Haptics.Impact.Light, 0.6f) }
    val push by animateFloatAsState(if (pressed) 3f else 0f, easeOut(0.12), label = "press")
    Box(
        modifier
            .drawBehind { val o = 4.dp.toPx(); drawContext.transform.translate(o, o); drawPath(continuousPath(size, radius.toPx()), pop); drawContext.transform.translate(-o, -o) }
            .clickable(source, indication = null, enabled = enabled, onClick = onClick),
    ) {
        Box(Modifier.graphicsLayer { translationX = push * density; translationY = push * density }) { content() }
    }
}

// Plain filled buttons (FilledStyle), for actions that don't need the arcade press.
@Composable
fun FilledButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Theme.lime,
    foreground: Color = Theme.ink,
    border: Color? = null,
    radius: Dp = 16.dp,
    height: Dp = 48.dp,
    enabled: Boolean = true,
    font: androidx.compose.ui.text.TextStyle = ui(15f, Bold),
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 1f else 0f, easeOut(0.12), label = "filled")
    val shape = Continuous(radius)
    Row(
        modifier
            .graphicsLayer { alpha = 1f - 0.2f * k; val s = 1f - 0.02f * k; scaleX = s; scaleY = s }
            .clickable(source, indication = null, enabled = enabled, onClick = onClick)
            .defaultMinSize(minHeight = height)
            .background(fill, shape)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalTextStyle provides font.copy(color = foreground), LocalContentColor provides foreground) { content() }
    }
}

@Composable
fun FilledButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = Theme.lime, foreground: Color = Theme.ink,
                 border: Color? = null, radius: Dp = 16.dp, height: Dp = 48.dp, enabled: Boolean = true) =
    FilledButton(onClick, modifier, fill, foreground, border, radius, height, enabled) { Text(label, style = LocalTextStyle.current) }

// .lime, .secondary and .outline.
@Composable fun LimeButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    FilledButton(label, onClick, modifier, Theme.lime, Theme.ink, enabled = enabled)
@Composable fun SecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    FilledButton(label, onClick, modifier, Theme.raised, Theme.text)
@Composable fun OutlineButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    FilledButton(label, onClick, modifier, Theme.surface, Theme.text, Theme.line)

// A plain tap target with no ripple, like SwiftUI's .buttonStyle(.plain).
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)
}

// .buttonStyle(.plain) dims while pressed.
fun Modifier.plainPress(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    this.alpha(if (pressed) 0.7f else 1f).clickable(source, indication = null, enabled = enabled, onClick = onClick)
}
