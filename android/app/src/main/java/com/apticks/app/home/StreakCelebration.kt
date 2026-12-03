package com.apticks.app.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Continuous
import com.apticks.app.design.FilledButton
import com.apticks.app.design.PressButton
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.ui
import com.apticks.app.domain.Streak
import com.apticks.app.domain.StreakCelebration
import com.apticks.app.onboarding.position
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

// MARK: One day of the tower (StreakBlockView.swift)

private val FILLS = listOf(Theme.lime, Theme.violet, Theme.orange, hex("7fd3ff"))
fun streakFill(day: Int) = FILLS[Streak.colorIndex(day)]

// A chunky block in the day's colour, with the day number and the weekday.
@Composable
fun StreakBlock(day: Int, weekday: String, width: Float, height: Float, modifier: Modifier = Modifier, flash: Float = 0f) {
    val fs = height * 0.34f
    Box(
        modifier.size(width.dp, height.dp).drawBehind {
            val r = 14.dp.toPx()
            translate(0f, height * 0.12f * density) { drawPath(continuousPath(size, r), Theme.ink) }
            drawPath(continuousPath(size, r), streakFill(day))
            // Bricks: two seams, offset like a wall.
            clipPath(continuousPath(size, r)) {
                val c = Theme.ink.copy(alpha = 0.15f)
                val w = 3.dp.toPx()
                drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w)
                drawLine(c, Offset(size.width * 0.38f, 0f), Offset(size.width * 0.38f, size.height / 2), w)
                drawLine(c, Offset(size.width * 0.68f, size.height / 2), Offset(size.width * 0.68f, size.height), w)
            }
        },
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = (width * 0.08f).dp), verticalAlignment = Alignment.CenterVertically) {
            Text("DAY $day", style = display(fs, Theme.ink), maxLines = 1, softWrap = false)
            Spacer(Modifier.weight(1f).width(4.dp))
            Text(weekday, style = mono(fs * 0.8f, Theme.ink.copy(alpha = 0.7f)))
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = 3.5.dp.toPx()
            drawPath(continuousPath(Size(size.width - w, size.height - w), 14.dp.toPx() - w / 2, Offset(w / 2, w / 2)), Theme.ink, style = Stroke(w))
            if (flash > 0f) drawPath(continuousPath(size, 14.dp.toPx()), Color.White, alpha = flash * 0.85f)
        }
    }
}

// MARK: Timing

private fun clamp(v: Double, a: Double = 0.0, b: Double = 1.0) = min(b, max(a, v))
private fun seg(t: Double, a: Double, b: Double) = clamp((t - a) / (b - a))
private fun lerp(a: Double, b: Double, x: Double) = a + (b - a) * x
private fun out(x: Double) = 1 - (1 - x).pow(3)
private fun inOut(x: Double) = if (x < 0.5) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2
private fun back(x: Double) = 1 + 2.6 * (x - 1).pow(3) + 1.6 * (x - 1).pow(2)
// A damped wobble after an impact: 1 at the hit, settling to 0.
private fun wobble(tau: Double, freq: Double = 13.0, damp: Double = 7.0) = if (tau < 0) 0.0 else exp(-damp * tau) * cos(freq * tau)

// A small seeded random source (SplitMix64, as on iOS), so the confetti and
// the falling blocks are the same on every frame.
class Rand(seed: Long) {
    private var s: ULong = seed.toULong() * 0x9E3779B97F4A7C15uL
    fun next(): Double {
        s += 0x9E3779B97F4A7C15uL
        var z = s
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return ((z xor (z shr 31)) shr 11).toDouble() / (1L shl 53).toDouble()
    }
}

data class Bit(val x: Double, val y: Double, val vx: Double, val vy: Double, val spin: Double, val w: Double, val h: Double, val born: Double, val color: Color, val round: Boolean) {
    companion object {
        private val colors = listOf(Theme.lime, Theme.violet, Theme.orange, Color.White, hex("7fd3ff"))
        fun burst(x: Double, y: Double, n: Int, spread: Double, speed: ClosedFloatingPointRange<Double>, born: Double, seed: Long): List<Bit> {
            val r = Rand(seed)
            return List(n) { i ->
                val a = -PI / 2 + (r.next() - 0.5) * spread
                val s = speed.start + r.next() * (speed.endInclusive - speed.start)
                val round = r.next() < 0.3
                Bit(x, y, cos(a) * s, sin(a) * s, (r.next() - 0.5) * 14, if (round) 9.0 else 7 + r.next() * 7, if (round) 9.0 else 12 + r.next() * 10, born, colors[i % colors.size], round)
            }
        }
    }
}

// Confetti by formula (no state): gravity, a little drag, spin and flutter.
@Composable
fun Confetti(t: Double, bits: List<Bit>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val d = density
        for (b in bits) {
            val tau = t - b.born
            if (tau <= 0 || tau >= 2.8) continue
            val drag = 1 - min(tau, 1.6) * 0.32
            val x = b.x + b.vx * tau * drag
            val y = b.y + b.vy * tau * drag + 0.5 * 1700 * tau * tau
            val alpha = clamp(1 - (tau - 1.8) / 0.8).toFloat()
            translate((x * d).toFloat(), (y * d).toFloat()) {
                rotateRad((b.spin * tau).toFloat(), Offset.Zero) {
                    if (b.round) drawCircle(b.color, (b.w / 2 * d).toFloat(), Offset.Zero, alpha = alpha)
                    else scale(1f, cos(b.spin * tau * 1.7).toFloat(), Offset.Zero) {
                        drawRect(b.color, Offset((-b.w / 2 * d).toFloat(), (-b.h / 2 * d).toFloat()), Size((b.w * d).toFloat(), (b.h * d).toFloat()), alpha = alpha)
                    }
                }
            }
        }
    }
}

// A four-point star.
fun sparklePath(w: Float, h: Float): Path {
    val cx = w / 2
    val cy = h / 2
    val rw = w / 2
    val rh = h / 2
    return Path().apply {
        moveTo(cx, cy - rh)
        cubicTo(cx + rw * 0.1f, cy - rh * 0.2f, cx + rw * 0.2f, cy - rh * 0.1f, cx + rw, cy)
        cubicTo(cx + rw * 0.2f, cy + rh * 0.1f, cx + rw * 0.1f, cy + rh * 0.2f, cx, cy + rh)
        cubicTo(cx - rw * 0.1f, cy + rh * 0.2f, cx - rw * 0.2f, cy + rh * 0.1f, cx - rw, cy)
        cubicTo(cx - rw * 0.2f, cy - rh * 0.1f, cx - rw * 0.1f, cy - rh * 0.2f, cx, cy - rh)
    }
}

private class L(W: Float, H: Float, peak: Int, safeBottom: Float, safeTop: Float) {
    val W = W
    val H = H
    val cx = W / 2
    val bw = min(250f, max(160f, W * 0.46f))
    val bh = (bw * 0.34f).roundToInt().toFloat()
    val nf = min(140f, max(84f, W * 0.22f)).roundToInt().toFloat()
    val numberTop = max(36f, H * 0.06f) + safeTop * 0.6f
    val stickerTop = numberTop + nf * 1.02f
    val baseY = H - 190 - safeBottom
    val tikoSize = (bh * 1.55f).roundToInt().toFloat()
    val shown: Int
    val days: List<Int> // bottom → top
    val towerTop: Float

    init {
        val room = ((baseY - (stickerTop + 64 + tikoSize)) / bh).toInt()
        shown = max(1, min(room, min(max(peak, 1), 6)))
        days = List(shown) { peak - shown + 1 + it }
        towerTop = baseY - shown * bh
    }
}

// The Streak Tower moment, full screen (StreakCelebrationView.swift).
// Today's block drops onto your tower with a thud, a shake and a camera
// punch; the number rolls up; a sticker slams in; Tiko leaps onto the top
// and plants a flag; confetti bursts. Milestones light the floor and flip
// a badge in. A broken streak wobbles and falls, and Tiko starts a new one.
// One clock drives it all; a tap skips to the end.
@Composable
fun StreakCelebrationView(c: StreakCelebration, onClose: () -> Unit, onTower: () -> Unit, onPlay: () -> Unit) {
    val up = c is StreakCelebration.Up
    val from = when (c) { is StreakCelebration.Up -> c.from; is StreakCelebration.Fell -> c.from }
    val to = (c as? StreakCelebration.Up)?.to ?: 0
    val peak = if (up) to else from
    val milestone = up && Streak.isMilestone(to)
    val end = if (up) (if (milestone) 4.9 else 3.6) else 3.6
    val foot = if (up) (if (milestone) 4.3 else 3.0) else 2.9

    var start by remember { mutableDoubleStateOf(System.nanoTime() / 1e9) }
    var now by remember { mutableDoubleStateOf(start) }
    var skipped by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { while (true) withFrameNanos { now = it / 1e9 } }
    val t = min(end + 2, max(0.0, now - start))

    // Haptics, on the animation's beats.
    LaunchedEffect(c) {
        val beats = mutableListOf<Pair<Double, () -> Unit>>()
        if (up) beats += listOf(1.25 to { haptics.thud() }, 1.5 to { haptics.tick(0.4f) }, 1.8 to { haptics.slam() }, 2.55 to { haptics.tick(0.7f) })
        else beats += listOf(1.8 to { haptics.rumble() }, 2.6 to { haptics.tick(0.5f) })
        if (milestone) {
            for (i in 0 until 6) beats += (3.0 + i * 0.09) to { haptics.tick(0.3f + i * 0.1f) }
            beats += 3.9 to { haptics.fanfare() }
        }
        for ((at, fire) in beats.sortedBy { it.first }) {
            val wait = at - (System.nanoTime() / 1e9 - start)
            if (wait > 0) delay((wait * 1000).toLong())
            if (skipped) return@LaunchedEffect
            fire()
        }
    }

    val dens = LocalDensity.current
    val safeTop = WindowInsets.statusBars.getTop(dens) / dens.density
    val safeBottom = WindowInsets.navigationBars.getBottom(dens) / dens.density

    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {
            if (System.nanoTime() / 1e9 - start < end) { skipped = true; start = System.nanoTime() / 1e9 - end }
        },
    ) {
        val l = remember(maxWidth, maxHeight, peak) { L(maxWidth.value, maxHeight.value, peak, safeBottom, safeTop) }
        val diag = hypot(l.W.toDouble(), l.H.toDouble()).toFloat()
        // The screen shakes and the camera punches in when the block lands.
        val shakeP = seg(t, 1.25, 1.6)
        val amp = if (up && shakeP > 0 && shakeP < 1) 11 * (1 - shakeP) else 0.0
        val punch = if (up) max(0.0, wobble(t - 1.25, 9.0, 5.0)) * 0.045 else 0.0
        val dimStage = if (milestone) 1 - 0.55 * seg(t, 3.5, 3.8) else 1.0

        Canvas(Modifier.fillMaxSize()) {
            val d = density
            drawCircle(Theme.ink, diag * 1.05f * d * out(seg(t, 0.0, 0.45)).toFloat(), Offset(l.cx * d, l.H / 2 * d))
            // Flat rays turning behind the tower.
            val rays = (0.9 * seg(t, 0.3, 1.1)).toFloat()
            if (rays > 0f) translate(l.cx * d, l.towerTop * d) {
                rotateRad((t * 10 * PI / 180).toFloat(), Offset.Zero) {
                    val r = diag * d
                    for (i in 0 until 18) {
                        val a0 = i * 20 * PI / 180
                        val a1 = (i * 20 + 10) * PI / 180
                        val p = Path().apply { moveTo(0f, 0f); lineTo((r * cos(a0)).toFloat(), (r * sin(a0)).toFloat()); lineTo((r * cos(a1)).toFloat(), (r * sin(a1)).toFloat()); close() }
                        drawPath(p, (if (up) Theme.lime else Theme.violet).copy(alpha = 0.07f), alpha = rays)
                    }
                }
            }
        }

        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = (sin(t * 95) * amp).toFloat() * density
            translationY = (cos(t * 77) * amp * 0.6).toFloat() * density
            val s = (1 + punch).toFloat(); scaleX = s; scaleY = s
            alpha = dimStage.toFloat()
        }) {
            Number(t, l, up, from, to, peak)
            Sparkles(t, l, up)
            Sticker(t, l, up, to)
            l.days.forEachIndexed { i, day -> Block(i, day, t, l, up, from, to, peak, milestone) }
            Dust(t, l, up)
            if (up) Flag(t, l, to)
            TikoActor(t, l, up)
        }
        if (milestone) Badge(t, l, to)
        val bits = remember(l) {
            if (!up) emptyList() else Bit.burst((l.cx + l.bw * 0.04f + l.tikoSize / 2).toDouble(), l.towerTop.toDouble(), 110, 2.4, 700.0..1400.0, 2.6, 11) +
                if (milestone) Bit.burst(l.cx.toDouble(), l.H * 0.42, 160, PI * 2, 500.0..1300.0, 3.9, 29) else emptyList()
        }
        Confetti(t, bits, Modifier.fillMaxSize())
        Footer(t, l, up, from, to, milestone, foot, onClose, onTower, onPlay)
    }
}

// The tower's blocks: the new one drops and squashes, the old ones rise
// into place and take the hit (or wobble and fly off when it falls).
@Composable
private fun Block(i: Int, day: Int, t: Double, l: L, up: Boolean, from: Int, to: Int, peak: Int, milestone: Boolean) {
    val finalTop = l.baseY - (i + 1) * l.bh
    val isNew = up && i == l.shown - 1 && to > from
    val weekday = Streak.weekday(peak - day + if (up) 0 else 1)
    val flash = if (milestone) sin(PI * seg(t, 3.0 + i * 0.09, 3.3 + i * 0.09)).toFloat() else 0f
    when {
        isNew -> {
            val p = seg(t, 0.85, 1.25) * seg(t, 0.85, 1.25)
            val y = lerp((-finalTop - l.bh * 2).toDouble(), 0.0, p)
            val w = max(0.0, wobble(t - 1.25, 16.0, 7.0))
            StreakBlock(day, weekday, l.bw, l.bh, Modifier.position(l.cx, (finalTop + l.bh / 2 + y).toFloat()).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = (1 + 0.16 * w).toFloat(); scaleY = (1 - 0.24 * w).toFloat()
                alpha = if (t >= 0.85) 1f else 0f
            }, flash)
        }
        up || t < 1.8 -> {
            val p = back(seg(t, 0.25 + i * 0.07, 0.8 + i * 0.07))
            val hit = if (up) max(0.0, wobble(t - 1.25, 13.0, 8.0)) * 5 * (i + 1) / l.shown else 0.0
            val tilt = if (up) 0.0 else sin(t * 22 + i) * (i + 1) * 1.6 * seg(t, 0.9, 1.8)
            StreakBlock(day, weekday, l.bw, l.bh, Modifier.position(l.cx, (finalTop + l.bh / 2 + (1 - p) * (l.H - finalTop + 40) + hit).toFloat()).graphicsLayer {
                val s = 1 + 0.06f * flash; scaleX = s; scaleY = s
                transformOrigin = TransformOrigin(0.5f, 1f); rotationZ = tilt.toFloat()
            }, flash)
        }
        else -> {
            // Falls, top first: each block flies off with its own spin.
            val r = Rand((i + 1) * 7919L)
            val vx = (r.next() - 0.5) * 900
            val vy = -300 - r.next() * 500
            val vr = (r.next() - 0.5) * 9
            val tau = max(0.0, t - 1.8 - (l.shown - 1 - i) * 0.06)
            StreakBlock(day, weekday, l.bw, l.bh, Modifier.position((l.cx + vx * tau).toFloat(), (finalTop + l.bh / 2 + vy * tau + 0.5 * 2600 * tau * tau).toFloat()).graphicsLayer {
                rotationZ = (vr * tau * 180 / PI).toFloat(); alpha = (1 - seg(tau, 0.7, 1.1)).toFloat()
            })
        }
    }
}

// Dust puffs either side of the landing.
@Composable
private fun Dust(t: Double, l: L, up: Boolean) {
    val p = seg(t, 1.25, 1.85)
    if (!up || p <= 0 || p >= 1) return
    for (k in 0 until 6) {
        val side = if (k % 2 == 0) -1f else 1f
        val n = (k / 2).toFloat()
        val o = out(p).toFloat()
        Box(Modifier.position(l.cx + side * (l.bw / 2 + o * (30 + n * 22)), l.towerTop - o * (10 + n * 8)).size(18.dp).graphicsLayer {
            val s = 0.4f + o * (1 + n * 0.3f); scaleX = s; scaleY = s; alpha = ((1 - p) * 0.9).toFloat()
        }.background(hex("e7e2d4"), CircleShape))
    }
}

// The number rolls from yesterday's to today's, then pops.
@Composable
private fun Number(t: Double, l: L, up: Boolean, from: Int, to: Int, peak: Int) {
    val p = if (up) back(seg(t, 1.35, 1.85)) else 0.0
    val appear = seg(t, 0.4, 0.7)
    val pop = if (up) 1 + 0.16 * sin(PI * seg(t, 1.8, 2.15)) else 1.0
    val scale = (0.6 + 0.4 * back(seg(t, 0.4, 0.9))) * pop
    val digits = max(peak, from).toString().length
    Box(
        Modifier.position(l.cx, l.numberTop + l.nf * 0.51f).graphicsLayer {
            scaleX = scale.toFloat(); scaleY = scale.toFloat()
            rotationZ = if (up) 0f else (-8 * out(seg(t, 1.9, 2.2))).toFloat()
            alpha = (appear * if (up) 1.0 else 1 - 0.6 * seg(t, 1.9, 2.3)).toFloat()
        }.size((l.nf * (1.05f * digits + 0.4f)).dp, (l.nf * 1.1f).dp).clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Text("$from", style = display(l.nf, Color.White), softWrap = false, modifier = Modifier.graphicsLayer { translationY = (-1.15 * l.nf * p).toFloat() * density; alpha = (1 - p).toFloat().coerceIn(0f, 1f) })
        if (up) Text("$to", style = display(l.nf, Theme.lime), softWrap = false, modifier = Modifier.graphicsLayer { translationY = (1.15 * l.nf * (1 - p)).toFloat() * density })
    }
}

@Composable
private fun Sparkles(t: Double, l: L, up: Boolean) {
    val spots = listOf(-0.62f to 0.18f, 0.66f to 0.08f, -0.45f to 0.86f, 0.52f to 0.92f, 0.02f to -0.12f, 0.86f to 0.5f)
    val colors = listOf(Theme.lime, Theme.orange, Theme.violet, Color.White, hex("7fd3ff"), Theme.lime)
    spots.forEachIndexed { k, (sx, sy) ->
        val p = seg(t, 1.8 + k * 0.05, 2.5 + k * 0.05)
        if (!up || p <= 0 || p >= 1) return@forEachIndexed
        Canvas(Modifier.position(l.cx + sx * l.nf * 1.1f + l.nf * 0.13f, l.numberTop + sy * l.nf + l.nf * 0.13f).size((l.nf * 0.26f).dp).graphicsLayer {
            val s = back(min(1.0, p * 1.6)).toFloat(); scaleX = s; scaleY = s
            rotationZ = (p * 90).toFloat(); alpha = sin(PI * p).toFloat()
        }) {
            val path = sparklePath(size.width, size.height)
            drawPath(path, colors[k])
            drawPath(path, Theme.ink, style = Stroke(1.4f * density))
        }
    }
}

@Composable
private fun Sticker(t: Double, l: L, up: Boolean, to: Int) {
    val sp = out(seg(t, if (up) 1.75 else 2.15, if (up) 2.1 else 2.5))
    if (sp <= 0) return
    val label = if (up) (if (to == 1) "🔥 DAY 1!" else "🔥 DAY STREAK!") else "💥 TOWER DOWN"
    val shape = RoundedCornerShape(16.dp)
    Text(label, style = display(min(28f, max(18f, l.W * 0.05f)), Theme.ink), maxLines = 1, softWrap = false,
        modifier = Modifier.position(l.cx, l.stickerTop + 24).graphicsLayer {
            val s = lerp(2.6, 1.0, sp).toFloat(); scaleX = s; scaleY = s; rotationZ = lerp(-18.0, -4.0, sp).toFloat()
        }.drawBehind { drawRoundRect(Color.Black, Offset(6.dp.toPx(), 7.dp.toPx()), size, CornerRadius(16.dp.toPx())) }
            .background(if (up) Theme.orange else Theme.violet, shape).border(4.dp, Theme.ink, shape).padding(horizontal = 20.dp, vertical = 8.dp))
}

// The flag, planted on the top block.
@Composable
private fun Flag(t: Double, l: L, to: Int) {
    val poleH = l.bh * 1.75f
    val x = l.cx - l.bw * 0.32f
    Box(Modifier.position(x + l.bh * 0.6f, l.towerTop - poleH / 2).size((l.bh * 1.2f).dp, poleH.dp)) {
        Box(Modifier.align(Alignment.BottomStart).size(5.dp, poleH.dp).graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f); scaleY = back(seg(t, 2.55, 2.9)).toFloat()
        }.background(Color.White, CircleShape))
        // The cloth flutters: a gentle shear back and forth.
        val shear = tan(sin(t * 7) * 5 * PI / 180).toFloat()
        Box(Modifier.align(Alignment.TopStart).padding(start = 5.dp).size((l.bh * 1.05f).dp, (l.bh * 0.62f).dp).graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0.5f); scaleX = back(seg(t, 2.8, 3.05)).toFloat()
            rotationX = 0f
        }.drawWithContent {
            drawContext.transform.transform(androidx.compose.ui.graphics.Matrix().apply { values[androidx.compose.ui.graphics.Matrix.SkewY] = shear })
            drawRect(Theme.orange)
            val w = 3.dp.toPx()
            drawRect(Theme.ink, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
            drawContent()
        }, contentAlignment = Alignment.Center) {
            Text("$to", style = display(l.bh * 0.34f, Theme.ink))
        }
    }
}

// Tiko leaps onto the top block (or walks in sad and picks up a block).
@Composable
private fun TikoActor(t: Double, l: L, up: Boolean) {
    val tikoX = l.cx + l.bw * 0.04f
    val tikoY = l.towerTop - l.tikoSize * 0.9f
    if (up) {
        if (t < 1.95) return
        val p = inOut(seg(t, 1.95, 2.55))
        val land = max(0.0, wobble(t - 2.55, 14.0, 8.0))
        val x = lerp((l.W + 40).toDouble(), tikoX.toDouble(), p)
        val y = lerp((tikoY + 60).toDouble(), tikoY.toDouble(), p) - sin(PI * p) * l.H * 0.22
        Box(Modifier.position((x + l.tikoSize / 2).toFloat(), (y + l.tikoSize / 2).toFloat()).graphicsLayer { rotationZ = ((1 - p) * -25).toFloat() }) {
            Box(Modifier.graphicsLayer { transformOrigin = TransformOrigin(0.5f, 1f); scaleX = (1 + 0.12 * land).toFloat(); scaleY = (1 - 0.16 * land).toFloat() }) {
                Tiko(TikoMood.Cheer, l.tikoSize, still = true, interactive = false)
            }
        }
    } else {
        val p = back(seg(t, 2.1, 2.5))
        Column(
            Modifier.position(l.cx, l.baseY - l.tikoSize / 2 - l.bh * 0.3f).graphicsLayer { scaleX = p.toFloat(); scaleY = p.toFloat(); alpha = min(1.0, p * 3).toFloat().coerceAtLeast(0f) },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StreakBlock(1, Streak.weekday(-1), l.bw * 0.55f, l.bh * 0.55f, Modifier.graphicsLayer { val s = back(seg(t, 2.6, 2.9)).toFloat(); scaleX = s; scaleY = s })
            Tiko(if (t >= 2.6) TikoMood.Happy else TikoMood.Sad, l.tikoSize, still = true, interactive = false)
        }
    }
}

// A milestone's badge flips in over the tower.
@Composable
private fun Badge(t: Double, l: L, to: Int) {
    val p = back(seg(t, 3.55, 4.15))
    Column(
        Modifier.position(l.cx, l.H * 0.42f).graphicsLayer {
            rotationY = ((1 - p) * 100).toFloat(); cameraDistance = 9f * density
            val s = (0.6 + 0.4 * p).toFloat(); scaleX = s; scaleY = s
            translationY = (sin(t * 2.4) * 4).toFloat() * density
            alpha = seg(t, 3.55, 3.7).toFloat()
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            Modifier.size(168.dp).drawBehind { drawCircle(Color.Black, size.minDimension / 2, Offset(size.width / 2 + 10.dp.toPx(), size.height / 2 + 12.dp.toPx())) }
                .background(streakFill(to), CircleShape).border(6.dp, Theme.ink, CircleShape),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text("$to", style = display(64f, Theme.ink))
            Text("DAYS", style = mono(13f, Theme.ink).copy(letterSpacing = 2.4.sp))
        }
        val shape = RoundedCornerShape(12.dp)
        Text(Streak.title(to), style = display(18f, Theme.ink), modifier = Modifier.drawBehind { drawRoundRect(Color.Black, Offset(6.dp.toPx(), 7.dp.toPx()), size, CornerRadius(12.dp.toPx())) }
            .background(Color.White, shape).border(4.dp, Theme.ink, shape).padding(horizontal = 16.dp, vertical = 6.dp))
    }
}

@Composable
private fun Footer(t: Double, l: L, up: Boolean, from: Int, to: Int, milestone: Boolean, foot: Double, onClose: () -> Unit, onTower: () -> Unit, onPlay: () -> Unit) {
    val fp = out(seg(t, foot, foot + 0.45)).toFloat()
    val next = if (up) Streak.next(to) else null
    val (title, sub) = when {
        !up -> "Your $from-day tower fell" to "One duel starts a new one. Tiko's already stacking."
        milestone -> "$to-day streak!" to (next?.let { "Badge unlocked. The next one is at $it days. Come back tomorrow for day ${to + 1}." } ?: "The tallest tower on Apticks. Keep stacking.")
        to == 1 -> (if (from == 0) "A new tower begins!" else "Day 1 of your tower!") to "Play tomorrow to stack day 2 on top."
        else -> "$to-day streak!" to "Come back tomorrow to make it ${to + 1}."
    }
    val active = t >= foot + 0.2
    Column(
        Modifier.position(l.cx, l.H - 110).width(l.W.dp).graphicsLayer { alpha = fp; translationY = (1 - fp) * 30 * density }.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = display(22f, Color.White))
            Text(sub, style = ui(15f, color = Theme.muted), textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PressButton(if (up) "Keep going" else "Play a duel", { if (up) onClose() else onPlay() }, Modifier.weight(1f), Theme.lime, Theme.ink, hex("5f7710"), height = 56.dp, enabled = active)
            FilledButton(if (up) "See your tower" else "Not now", { if (up) onTower() else onClose() }, Modifier.weight(1f), Theme.surface, Theme.text, Theme.line, height = 56.dp, enabled = active)
        }
    }
}
