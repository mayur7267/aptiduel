package com.apticks.app.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The launch animation (DesignSystem/Components/BrandSplash.swift). The
// stopwatch is built from its own pieces: the lime half and the orange half
// fly in from either side like two duellists and clash in the middle (a
// flash and a shockwave), the bolt cracks down between them, the button
// drops on top with a bounce, the watch ticks once and the name types itself
// out. Then the logo rushes at you while a growing circle opens onto the
// app underneath.

private const val CLASH = 0.62
private const val CROWN = 0.82
private const val CROWN_LANDS = 1.12
private const val TICK = 1.3
private const val REVEAL = 1.75
private const val END = 2.3

private val ORANGE_D = "M35.66 16.31L27.5 35.5L37 35.5L28.45 58.71A21.5 21.5 0 0 0 35.66 16.31Z"
private val BOLT_D = "M35.66 16.31L27.5 35.5L37 35.5L28.45 58.71"

private val limeHalf: Path by lazy {
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(10.5f, 16f, 53.5f, 59f)) }
    Path().apply { op(disc, svgPath(ORANGE_D), PathOperation.Difference) }
}

// 0 → 1 between two times along a cubic-bezier.
private fun stage(t: Double, from: Double, to: Double, x1: Double, y1: Double, x2: Double, y2: Double) =
    Ease.cubic(x1, y1, x2, y2, min(1.0, max(0.0, (t - from) / (to - from))))

@Composable
fun BrandSplash(onFinish: () -> Unit) {
    val t by rememberClock()
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) {
        sleep(CLASH)
        haptics.impact(Haptics.Impact.Rigid)
        sleep(CROWN_LANDS - CLASH)
        haptics.impact(Haptics.Impact.Light)
        sleep(END - CROWN_LANDS)
        onFinish()
    }
    val open = stage(t, REVEAL, END, 0.5, 0.0, 0.2, 1.0)
    // Blocks taps until the reveal starts.
    val blocking = if (t < REVEAL) Modifier.clickable(remember { MutableInteractionSource() }, null) {} else Modifier
    Box(
        Modifier.fillMaxSize().then(blocking).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Theme.ink) }
        Shockwave(t)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.graphicsLayer {
                val s = (1 + 7 * stage(t, REVEAL, END, 0.55, 0.0, 0.75, 1.0).pow(2.2)).toFloat()
                scaleX = s; scaleY = s
                alpha = (1 - stage(t, REVEAL + 0.2, END, 0.4, 0.0, 1.0, 1.0)).toFloat()
            },
        ) {
            Canvas(Modifier.size(132.dp)) { drawMark(t) }
            Row {
                "Apticks".forEachIndexed { i, ch ->
                    val p = stage(t, 0.95 + i * 0.05, 1.4 + i * 0.05, 0.22, 1.0, 0.36, 1.0).toFloat()
                    Text(ch.toString(), style = display(38f, if (i < 2) Theme.text else Theme.lime), modifier = Modifier.graphicsLayer {
                        alpha = p
                        translationY = (1 - p) * 18 * density
                        if (p < 1f && android.os.Build.VERSION.SDK_INT >= 31) {
                            val r = (1 - p) * 5 * density
                            if (r > 0.5f) renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r)
                        }
                    })
                }
            }
        }
        // The hole that opens onto the app.
        Canvas(Modifier.fillMaxSize()) {
            val r = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * open.toFloat()
            if (r > 0f) drawCircle(Color.Black, r, center, blendMode = BlendMode.Clear)
        }
    }
}

@Composable
private fun Shockwave(t: Double) {
    val k = if (t > CLASH) min(1.0, (t - CLASH) / 0.6) else 0.0
    if (k <= 0 || k >= 1) return
    val d = 60 + 360 * Ease.easeOut(k)
    Canvas(Modifier.offset(y = (-34).dp).size(d.dp)) {
        val w = ((3 * (1 - k) + 1) * density).toFloat()
        drawCircle(Theme.lime.copy(alpha = (0.7 * (1 - k)).toFloat()), size.minDimension / 2 - w / 2, style = Stroke(w))
    }
}

// Height above its seat (in logo units): a fall, then two small bounces.
private fun crownDrop(k: Double): Double {
    val fall = CROWN_LANDS - CROWN
    if (k < fall) return 26 * (1 - (k / fall).pow(2))
    val b = k - fall
    if (b < 0.16) return 4 * sin(b / 0.16 * PI)
    if (b < 0.26) return 1.2 * sin((b - 0.16) / 0.1 * PI)
    return 0.0
}

private fun DrawScope.drawCrown(drop: Double) {
    translate(0f, -drop.toFloat()) {
        drawRoundRect(Theme.text, Offset(26f, 5f), Size(12f, 6f), CornerRadius(2.5f))
        drawRect(Theme.text, Offset(30f, 10f), Size(4f, 6f))
    }
}

private fun DrawScope.drawMark(t: Double) {
    val s = size.width / 64f
    // The two halves fly in and overshoot a touch into each other.
    val fly = stage(t, 0.08, CLASH, 0.3, 0.0, 0.25, 1.0)
    val settle = if (t > CLASH) sin(min(1.0, (t - CLASH) / 0.35) * PI) * exp(-(t - CLASH) * 6) else 0.0
    // The squash of the impact, and the tick later on.
    val squash = if (t > CLASH) exp(-(t - CLASH) * 9) * cos((t - CLASH) * 28) else 0.0
    val tick = if (t > TICK) exp(-(t - TICK) * 7) * sin((t - TICK) * 26) else 0.0
    val pivot = Offset(size.width / 2, size.height * 37.5f / 64f)
    withTransform({
        rotate((-9 * tick).toFloat(), pivot)
        scale((1 + 0.12 * squash).toFloat(), (1 - 0.1 * squash).toFloat(), pivot)
        scale(s, s, Offset.Zero)
    }) {
        val gap = 70 * (1 - fly) - 1.5 * settle
        // Each half spins about the watch's centre as it flies in.
        fun half(path: Path, color: Color, side: Double) {
            withTransform({
                translate((side * gap).toFloat(), 0f)
                rotate((side * 25 * (1 - fly)).toFloat(), Offset(32f, 37.5f))
            }) { drawPath(path, color) }
        }
        half(limeHalf, Theme.lime, -1.0)
        half(svgPath(ORANGE_D), Theme.orange, 1.0)
        // The crack, drawn down the seam after the clash.
        val crack = stage(t, CLASH, CLASH + 0.22, 0.2, 0.0, 0.2, 1.0)
        if (crack > 0) drawPath(trimPath(svgPath(BOLT_D), 0f, crack.toFloat()), Theme.ink, style = Stroke(3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // A flash where they meet.
        val flash = if (t > CLASH) max(0.0, 1 - (t - CLASH) / 0.25) else 0.0
        if (flash > 0) {
            val r = (30 * flash).toFloat()
            drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), Offset(32f, 37.5f), 30f), r, Offset(32f, 37.5f), alpha = flash.toFloat())
        }
        // The button falls on top and bounces.
        if (t > CROWN) drawCrown(crownDrop(t - CROWN))
    }
}
