package com.apticks.app.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Ease
import com.apticks.app.design.Haptics
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.ui
import com.apticks.app.design.Heavy
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoHop
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.TikoPlay
import com.apticks.app.tiko.tikoHeight
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// The pieces every onboarding scene is built from (Scenes/SceneKit.swift).
// A scene is a pure function of its time t (seconds since its page came up),
// so it can restart on every visit.

fun nowSeconds() = System.nanoTime() / 1e9

// Runs a scene's clock from `start` until `length` seconds have passed.
@Composable
fun SceneTimeline(start: Double?, length: Double, content: @Composable (Double) -> Unit) {
    var t by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(start) {
        if (start == null) { t = 0.0; return@LaunchedEffect }
        while (true) {
            val now = withFrameNanos { it / 1e9 }
            t = max(0.0, nowSeconds() - start)
            if (t >= length) break
        }
    }
    content(t)
}

// .position(x:y:): centres the child on a point of a full-size parent.
fun Modifier.position(x: Float, y: Float) = layout { measurable, constraints ->
    val p = measurable.measure(Constraints())
    layout(constraints.maxWidth, constraints.maxHeight) {
        p.place((x.dp.roundToPx() - p.width / 2), (y.dp.roundToPx() - p.height / 2))
    }
}

// Where Tiko is and how it looks at one instant.
data class TikoPose(
    val feet: Offset,
    val mood: TikoMood,
    val still: Boolean = true, // no idle hopping while a scene moves Tiko
    val sx: Double = 1.0,
    val sy: Double = 1.0,
    val rotation: Double = 0.0, // degrees, about the middle of the body
) {
    companion object {
        // Standing on a hop's path at time t.
        fun on(hop: TikoHop, t: Double, mood: TikoMood): TikoPose {
            val v = hop.values(t)
            return TikoPose(Offset(v[0].toFloat(), v[1].toFloat()), mood, true, v[2], v[3])
        }
    }
}

@Composable
fun TikoActor(pose: TikoPose, size: Float, play: TikoPlay? = null) {
    val h = tikoHeight(size)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.position(pose.feet.x, pose.feet.y - h / 2).graphicsLayer {
                rotationZ = pose.rotation.toFloat()
            },
        ) {
            Box(Modifier.graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = pose.sx.toFloat(); scaleY = pose.sy.toFloat()
            }) {
                Tiko(pose.mood, size, still = pose.still, play = play)
            }
        }
    }
}

// Squash and rebound after touching down at `landed`: [scaleX, scaleY].
object Landing {
    private val track = com.apticks.app.design.Track(
        com.apticks.app.design.KF(0.0, 1.2, 0.78, ease = Ease.Out), com.apticks.app.design.KF(0.32, 0.93, 1.08, ease = Ease.InOut),
        com.apticks.app.design.KF(0.68, 1.03, 0.98, ease = Ease.InOut), com.apticks.app.design.KF(1.0, 1.0, 1.0),
    )

    fun squash(t: Double, landed: Double, length: Double = 0.34): Pair<Double, Double> {
        val k = t - landed
        if (k < 0 || k >= length) return 1.0 to 1.0
        val v = track.at(k / length)
        return v[0] to v[1]
    }
}

// Little puffs kicked up on landing.
@Composable
fun Dust(t: Double, at: Offset) {
    if (t < 0 || t >= 0.5) return
    Canvas(Modifier.fillMaxSize()) {
        val d = density
        val k = Ease.easeOut(t / 0.5)
        for (side in doubleArrayOf(-1.0, 1.0)) for (i in 0 until 3) {
            val r = 3 + 7 * k + i
            val x = at.x + side * (10 + i * 9 + 34 * k)
            val y = at.y - 3 - i * 2 - 6 * k
            drawCircle(Theme.soft, (r * d).toFloat(), Offset((x * d).toFloat(), (y * d).toFloat()), alpha = (0.55 * (1 - k)).toFloat())
        }
    }
}

private val BURST_COLORS = listOf(Theme.lime, Theme.orange, Theme.violet, Theme.redSoft, Theme.text, Theme.cyan)

// A burst of confetti thrown up from a point, falling under gravity.
@Composable
fun Burst(t: Double, at: Offset, count: Int = 26, power: Double = 1.0) {
    if (t < 0 || t >= 1.7) return
    Canvas(Modifier.fillMaxSize()) {
        val d = density
        for (i in 0 until count) {
            val angle = (-165 + 150.0 * i / (count - 1) + ((i * 37) % 11) - 5) * PI / 180
            val speed = (260 + ((i * 73) % 240)) * power
            val x = at.x + cos(angle) * speed * t
            val y = at.y + sin(angle) * speed * t + 0.5 * 1_250 * t * t
            val alpha = if (t < 1.1) 1f else max(0.0, 1 - (t - 1.1) / 0.6).toFloat()
            translate((x * d).toFloat(), (y * d).toFloat()) {
                rotate((((i * 97) % 360) + t * (240 + (i * 53) % 400)).toFloat(), Offset.Zero) {
                    val w = if (i % 3 == 0) 5f else 8f
                    val h = if (i % 3 == 0) 12f else 8f
                    drawRoundRect(BURST_COLORS[i % BURST_COLORS.size], Offset(-w / 2 * d, -h / 2 * d), Size(w * d, h * d), CornerRadius(1.5f * d), alpha = alpha)
                }
            }
        }
    }
}

// A small speech bubble above a point.
@Composable
fun Speech(text: String, tone: Color = Theme.text, modifier: Modifier = Modifier) {
    Text(text, style = ui(13f, Heavy, tone), maxLines = 1, softWrap = false,
        modifier = modifier.background(Theme.surface, CircleShape).border(1.5.dp, Theme.line, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
}

// Haptic taps at set moments in a scene: landings, catches, stamps.
@Composable
fun SceneHaptics(start: Double?, beats: List<Pair<Double, Haptics.Impact>>) {
    val haptics = rememberHaptics()
    LaunchedEffect(start) {
        if (start == null) return@LaunchedEffect
        for ((time, style) in beats.sortedBy { it.first }) {
            val wait = time - (nowSeconds() - start)
            if (wait > 0) delay((wait * 1000).toLong())
            haptics.impact(style)
        }
    }
}

// 0 → 1 between two times, eased.
fun phase(t: Double, from: Double, to: Double, ease: Ease = Ease.InOut) = ease(min(1.0, max(0.0, (t - from) / (to - from))))

fun lerpF(a: Float, b: Float, k: Double) = (a + (b - a) * k).toFloat()

// A title that arrives word by word: each word springs up and sharpens.
@Composable
fun KineticText(text: String, start: Double?, size: Float = 28f, color: Color = Theme.text) {
    val words = text.split(" ")
    SceneTimeline(start, 0.25 + words.size * 0.07 + 0.6) { t ->
        WordFlow(spacing = 8f, lineSpacing = 2f) {
            words.forEachIndexed { i, word ->
                val p = phase(t, 0.12 + i * 0.07, 0.62 + i * 0.07, Ease.bezier(0.22, 1.0, 0.36, 1.0)).toFloat()
                Text(word, style = display(size, color), softWrap = false, modifier = Modifier.graphicsLayer {
                    alpha = p
                    translationY = (1 - p) * 22 * density
                    val s = 0.9f + 0.1f * p
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0f, 1f)
                    if (p < 1f && android.os.Build.VERSION.SDK_INT >= 31) {
                        val r = (1 - p) * 6 * density
                        if (r > 0.5f) renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r)
                    }
                })
            }
        }
    }
}

// Lays words out left to right, wrapping onto new lines, bottom-aligned per row.
@Composable
fun WordFlow(spacing: Float, lineSpacing: Float, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val gap = spacing.dp.roundToPx()
        val lineGap = lineSpacing.dp.roundToPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        val rows = mutableListOf(mutableListOf<Int>())
        var rowW = 0
        placeables.forEachIndexed { i, p ->
            if (rows.last().isNotEmpty() && rowW + gap + p.width > constraints.maxWidth) { rows += mutableListOf<Int>(); rowW = 0 }
            rowW += (if (rows.last().isEmpty()) 0 else gap) + p.width
            rows.last() += i
        }
        val heights = rows.map { r -> r.maxOfOrNull { placeables[it].height } ?: 0 }
        val total = heights.sum() + lineGap * max(0, rows.size - 1)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else rows.maxOf { r -> r.sumOf { placeables[it].width } + gap * (r.size - 1) }
        layout(width, total) {
            var y = 0
            rows.forEachIndexed { ri, r ->
                var x = 0
                for (i in r) {
                    val p = placeables[i]
                    p.place(x, y + heights[ri] - p.height)
                    x += p.width + gap
                }
                y += heights[ri] + lineGap
            }
        }
    }
}
