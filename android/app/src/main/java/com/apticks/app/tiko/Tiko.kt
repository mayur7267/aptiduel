package com.apticks.app.tiko

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Ease
import com.apticks.app.design.Haptics
import com.apticks.app.design.Inter
import com.apticks.app.design.KF
import com.apticks.app.design.Theme
import com.apticks.app.design.Track
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.svgPath
import com.apticks.app.design.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Tiko, the Apticks mascot (Tiko/TikoView.swift): a little lime alien whose
// antenna is the stopwatch button. Same shapes and motion as the website and
// iOS. Idle motion (hops, blinking, antenna wiggle) runs off one clock.
// Tapping Tiko gets a reaction: a physics jump, a flip or a giggle, with a
// burst of stars; five quick taps make it dizzy.

enum class TikoMood { Wave, Happy, Point, Think, Cheer, Sad, Confused, Sleep, Giggle }
enum class TikoMove { Boing, Flip, Giggle, Droop }

// A page asks for a move; a new key plays it again.
data class TikoPlay(val move: TikoMove, val key: Int)

private val INK = Theme.ink
private val LIME = Theme.lime
// Clay shading: a light top, the lime, a deep underside (same as iOS).
private val LIME_LIGHT = Color(0.918f, 1f, 0.604f)
private val LIME_DARK = Color(0.435f, 0.549f, 0.071f)
private val LIME_DEEP = Color(0.373f, 0.478f, 0.055f)
private val ORANGE_LIGHT = Color(1f, 0.824f, 0.71f)
private val ORANGE_DARK = Color(0.722f, 0.314f, 0.11f)
private val ORANGE = Theme.orange
private val VIOLET = Theme.violet

// Arm shapes, from shoulder to hand.
private enum class Arm(val d: String) {
    DownL("M30 80 Q19 86 20 97"), DownR("M90 80 Q101 86 100 97"),
    UpL("M30 74 Q16 62 15 46"), UpR("M90 74 Q104 62 105 46"),
    PointR("M90 77 Q104 74 114 70"), ChinR("M90 82 Q86 96 72 96");

    val hand: Offset get() = d.split(" ").takeLast(2).map { it.toFloat() }.let { Offset(it[0], it[1]) }
}

private data class Spark(val dx: Float, val dy: Float, val color: Color)

private val SPARKS = listOf(Spark(-42f, -30f, Theme.lime), Spark(40f, -34f, Theme.orange), Spark(-30f, -58f, Theme.violet), Spark(32f, -60f, Theme.text), Spark(2f, -72f, Theme.lime))
private const val STAR = "M10 0 L12.6 7.4 L20 10 L12.6 12.6 L10 20 L7.4 12.6 L0 10 L7.4 7.4 Z"
private val SPARK_EASE = Ease.bezier(0.22, 1.0, 0.36, 1.0)

private fun now() = System.nanoTime() / 1e9

// Tiko's drawing is 120 × 124.
fun tikoHeight(size: Float) = size * 124f / 120f

@Composable
fun Tiko(
    mood: TikoMood = TikoMood.Happy,
    size: Float = 96f,
    modifier: Modifier = Modifier,
    still: Boolean = false, // no idle motion, for when something else is moving Tiko
    interactive: Boolean = true, // false inside another button
    play: TikoPlay? = null,
    onTap: (() -> Unit)? = null,
) {
    var face by remember { mutableStateOf<TikoMood?>(null) }
    var moveKind by remember { mutableStateOf<TikoMove?>(null) }
    var moveStart by remember { mutableDoubleStateOf(0.0) }
    var burst by remember { mutableStateOf<Double?>(null) }
    var busy by remember { mutableStateOf(false) }
    val taps = remember { mutableStateListOf<Double>() }
    val born = remember { now() }
    var clock by remember { mutableDoubleStateOf(now()) }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()

    LaunchedEffect(Unit) { while (true) androidx.compose.runtime.withFrameNanos { clock = it / 1e9 } }
    LaunchedEffect(play) { if (play != null) { moveKind = play.move; moveStart = now() } }

    val shown = face ?: mood
    val idle = !still && face == null
    val h = tikoHeight(size)

    fun react() {
        if (busy) return
        busy = true
        onTap?.invoke()
        val t = now()
        taps.removeAll { t - it >= 3 }
        taps.add(t)
        val dizzy = taps.size >= 5
        if (dizzy) taps.clear()
        val pick = if (dizzy) TikoMove.Flip else listOf(TikoMove.Boing, TikoMove.Flip, TikoMove.Giggle).random()
        face = if (dizzy) TikoMood.Confused else TikoMood.Giggle
        haptics.impact(Haptics.Impact.Soft)
        burst = t
        moveKind = pick
        moveStart = t
        val wait = Moves.track(pick).second
        scope.launch {
            delay((wait * 1000).toLong())
            busy = false
            delay(if (dizzy) 900 else 250)
            face = null
        }
    }

    val m = moveKind?.let { k ->
        val (track, duration) = Moves.track(k)
        val p = (clock - moveStart) / duration
        if (p >= 1) doubleArrayOf(0.0, 0.0, 1.0, 1.0) else track.at(max(0.0, p))
    } ?: doubleArrayOf(0.0, 0.0, 1.0, 1.0)

    Box(
        modifier
            .size(size.dp, h.dp)
            .then(if (interactive) Modifier.tap { react() } else Modifier),
    ) {
        Canvas(
            Modifier.size(size.dp, h.dp).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = m[2].toFloat(); scaleY = m[3].toFloat()
                rotationZ = m[1].toFloat()
                translationY = (m[0] * h).toFloat() * density
            },
        ) {
            val k = density
            val sparkT = burst?.let { clock - it }
            if (sparkT != null && sparkT < 0.85) drawSparks(sparkT, size * k, h * k, k)
            scale(size * k / 120f, size * k / 120f, Offset.Zero) {
                TikoArt.draw(this, shown, clock - born, idle, measurer)
            }
        }
    }
}

private fun DrawScope.drawSparks(t: Double, w: Float, h: Float, k: Float) {
    val star = svgPath(STAR)
    SPARKS.forEachIndexed { i, s ->
        val p = min(1.0, max(0.0, (t - i * 0.025) / 0.7))
        val e = SPARK_EASE(p).toFloat()
        val opacity = if (p < 0.7) 1f else 1f - SPARK_EASE((p - 0.7) / 0.3).toFloat()
        withTransform({
            translate(w / 2 + s.dx * e * k, h * 0.3f + 7 * k + s.dy * e * k)
            rotate(140 * e, Offset.Zero)
            val sc = (0.3f + 0.7f * e) * 14f / 20f * k
            scale(sc, sc, Offset.Zero)
            translate(-10f, -10f)
        }) { drawPath(star, s.color, alpha = opacity.coerceIn(0f, 1f)) }
    }
}

// The drawing itself, in the website's 120 × 124 viewBox.
object TikoArt {
    private val ovals = HashMap<String, Path>()

    private fun DrawScope.ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) =
        drawOval(color, Offset(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(2 * rx, 2 * ry), alpha = alpha)

    private fun DrawScope.ellipseStroke(cx: Float, cy: Float, rx: Float, ry: Float, width: Float) =
        drawOval(INK, Offset(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(2 * rx, 2 * ry), style = Stroke(width))

    private fun DrawScope.line(d: String, width: Float, color: Color = INK) =
        drawPath(svgPath(d), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    private fun DrawScope.blob(cx: Float, cy: Float, rx: Float, ry: Float, fill: Color, stroke: Float) {
        ellipse(cx, cy, rx, ry, fill)
        ellipseStroke(cx, cy, rx, ry, stroke)
    }

    // A soft clay ball: lit from the top left.
    private fun DrawScope.ball(cx: Float, cy: Float, rx: Float, ry: Float, colors: List<Color> = listOf(LIME_LIGHT, LIME, LIME_DARK)) =
        drawOval(Brush.radialGradient(colors, Offset(cx - rx * 0.3f, cy - ry * 0.4f), maxOf(rx, ry) * 1.5f), Offset(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(2 * rx, 2 * ry))

    private fun DrawScope.shine(cx: Float, cy: Float, r: Float) =
        rotate(-30f, Offset(cx, cy)) { ellipse(cx, cy, r, r * 0.65f, Color.White, 0.8f) }

    // A soft-edged oval (a blurred shape, drawn as a fading gradient).
    private fun DrawScope.softOval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
        withTransform({ scale(1f, ry / rx, Offset(cx, cy)) }) {
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = alpha), color.copy(alpha = 0f)), Offset(cx, cy), rx + 2f), rx + 2f, Offset(cx, cy))
        }
    }

    private fun DrawScope.arm(a: Arm, rotate: Float = 0f) {
        val body: DrawScope.() -> Unit = {
            line(a.d, 9f, LIME_DARK)
            translate(-0.6f, -0.8f) { line(a.d, 5.5f, LIME) }
            val hnd = a.hand
            ball(hnd.x, hnd.y, 6.2f, 6.2f)
            shine(hnd.x - 1.8f, hnd.y - 2f, 1.8f)
        }
        if (rotate == 0f) body() else rotate(rotate, Offset(90f, 74f)) { body() }
    }

    // t is seconds since Tiko appeared.
    fun draw(s: DrawScope, mood: TikoMood, t: Double?, idle: Boolean, measurer: TextMeasurer) = with(s) {
        val v = if (t != null && idle) when (mood) {
            TikoMood.Wave, TikoMood.Happy, TikoMood.Point -> Idle.hop.loop(t, 3.6)
            TikoMood.Cheer, TikoMood.Giggle -> Idle.bounce.loop(t, 0.95)
            else -> Idle.breathe.loop(t, 3.4)
        } else doubleArrayOf(0.0, 1.0, 1.0)

        // A soft shadow on the floor (it stays put while Tiko hops).
        softOval(60f, 117f, 30f, 5f, Color.Black, 0.32f)
        withTransform({
            translate(0f, v[0].toFloat())
            scale(v[1].toFloat(), v[2].toFloat(), Offset(60f, 115f))
        }) {
            // Antenna: the stopwatch button.
            val tilt = t?.let { Idle.antenna.loop(it, 2.6)[0].toFloat() } ?: 0f
            rotate(tilt, Offset(60f, 36f)) {
                line("M60 36 Q57 22 64 12", 4f, LIME_DARK)
                ball(64f, 11f, 7f, 7f, listOf(ORANGE_LIGHT, ORANGE, ORANGE_DARK))
                shine(61.5f, 8.5f, 2.6f)
            }
            // Feet, then arms, behind the body.
            for (x in listOf(46f, 74f)) {
                ellipse(x, 111f, 10.5f, 6.5f, LIME_DARK)
                ball(x, 109f, 10f, 6.5f)
            }
            val waveAngle = t?.let { Idle.wave.loop(it, 1.2)[0].toFloat() } ?: 0f
            val arms: DrawScope.() -> Unit = {
                when (mood) {
                    TikoMood.Cheer, TikoMood.Giggle -> { arm(Arm.UpL); arm(Arm.UpR) }
                    TikoMood.Wave -> { arm(Arm.DownL); arm(Arm.UpR, waveAngle) }
                    TikoMood.Point -> { arm(Arm.DownL); arm(Arm.PointR) }
                    TikoMood.Think -> { arm(Arm.DownL); arm(Arm.ChinR) }
                    else -> { arm(Arm.DownL); arm(Arm.DownR) }
                }
            }
            if (mood != TikoMood.Think) arms()
            // Body: a soft underside, the shaded ball, a gloss highlight.
            ellipse(60f, 74f, 36f, 35f, LIME_DEEP)
            ball(60f, 71f, 36f, 35f)
            rotate(-25f, Offset(43f, 48f)) { softOval(43f, 48f, 13f, 7f, Color.White, 0.6f) }
            rotate(-25f, Offset(41f, 46f)) { ellipse(41f, 46f, 5f, 2.6f, Color.White, 0.8f) }
            val cheek = if (mood == TikoMood.Giggle) 0.9f else 0.55f
            ellipse(34f, 81f, 5.5f, 3.2f, ORANGE, cheek)
            ellipse(86f, 81f, 5.5f, 3.2f, ORANGE, cheek)
            eyes(mood, t)
            brows(mood)
            mouth(mood)
            if (mood == TikoMood.Think) arms()
        }
        // Floating marks sit outside the hop, like on the website.
        val float = t?.let { Idle.float.loop(it, 2.2) } ?: doubleArrayOf(0.0, 1.0)
        if (mood == TikoMood.Confused || mood == TikoMood.Sleep) {
            val (text, fontSize, x, y) = if (mood == TikoMood.Confused) Quad("?", 26f, 96f, 30f) else Quad("z z", 16f, 88f, 34f)
            val layout = measurer.measure(text, TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = (fontSize / density).sp, color = VIOLET))
            // Anchored at (0, 0.8) of the text: its left edge, near the baseline.
            drawText(layout, topLeft = Offset(x, y + float[0].toFloat() - layout.size.height * 0.8f), alpha = float[1].toFloat())
        }
    }

    private data class Quad(val a: String, val b: Float, val c: Float, val d: Float)

    private fun DrawScope.eyes(mood: TikoMood, t: Double?) {
        when (mood) {
            TikoMood.Sleep -> { line("M39 68 Q47 74 55 68", 3.5f); line("M65 68 Q73 74 81 68", 3.5f) }
            TikoMood.Giggle -> { line("M39 70 Q47 58 55 70", 3.5f); line("M65 70 Q73 58 81 70", 3.5f) }
            else -> {
                val look = when (mood) {
                    TikoMood.Think -> Offset(3f, -3f)
                    TikoMood.Sad -> Offset(0f, 3f)
                    TikoMood.Point -> Offset(3f, 0f)
                    else -> Offset(1f, 1f)
                }
                val blink = t?.let { Idle.blink.loop(it, 4.6)[0].toFloat() } ?: 1f
                scale(1f, blink, Offset(60f, 66f)) {
                    for (cx in floatArrayOf(47f, 73f)) {
                        blob(cx, 66f, 9.5f, 11.5f, Color.White, 2.5f)
                        ellipse(cx + look.x, 66f + look.y, 5f, 5f, INK)
                        ellipse(cx + look.x + 1.8f, 66f + look.y - 2f, 1.6f, 1.6f, Color.White)
                    }
                }
            }
        }
    }

    private fun DrawScope.brows(mood: TikoMood) {
        when (mood) {
            TikoMood.Sad -> { line("M39 52 L52 49", 3f); line("M68 49 L81 52", 3f) }
            TikoMood.Think, TikoMood.Confused -> line("M66 50 Q73 45 81 49", 3f)
            else -> Unit
        }
    }

    private fun DrawScope.mouth(mood: TikoMood) {
        when (mood) {
            TikoMood.Cheer, TikoMood.Giggle -> {
                val open = svgPath("M48 83 Q60 101 72 83 Z")
                drawPath(open, INK)
                drawPath(open, INK, style = Stroke(3f, join = StrokeJoin.Round))
                drawPath(svgPath("M53 92 Q60 97 67 92 Q60 89 53 92 Z"), ORANGE)
            }
            TikoMood.Sad -> line("M51 91 Q60 84 69 91", 3.5f)
            TikoMood.Think -> line("M54 89 Q60 87 66 89", 3.5f)
            TikoMood.Confused -> line("M49 89 q5.5 -5 11 0 t11 0", 3.5f)
            TikoMood.Sleep -> ellipse(60f, 88f, 3.5f, 4f, INK)
            else -> line("M49 84 Q60 95 71 84", 3.5f)
        }
    }
}

// Idle motion, from globals.css. Values are [translateY, scaleX, scaleY]
// in Tiko's 120-unit drawing, around the feet (60, 115).
object Idle {
    val hop = Track(
        KF(0.0, 0.0, 1.0, 1.0, ease = Ease.InOut),
        KF(0.05, 0.0, 1.1, 0.88, ease = Ease.rise),
        KF(0.15, -16.0, 0.97, 1.05, ease = Ease.fall),
        KF(0.24, 0.0, 0.94, 1.08, ease = Ease.Out),
        KF(0.28, 0.0, 1.12, 0.86, ease = Ease.Out),
        KF(0.33, 0.0, 0.98, 1.02, ease = Ease.Out),
        KF(0.38, 0.0, 1.0, 1.0, ease = Ease.Smooth),
        KF(1.0, 0.0, 1.0, 1.0),
    )
    val bounce = Track(
        KF(0.0, 0.0, 1.1, 0.88, ease = Ease.rise),
        KF(0.40, -14.0, 0.96, 1.06, ease = Ease.fall),
        KF(0.78, 0.0, 0.95, 1.06, ease = Ease.Out),
        KF(0.88, 0.0, 1.12, 0.86, ease = Ease.Out),
        KF(1.0, 0.0, 1.1, 0.88),
    )
    val breathe = Track(KF(0.0, 0.0, 1.0, 1.0, ease = Ease.InOut), KF(0.5, 0.0, 1.03, 0.97, ease = Ease.InOut), KF(1.0, 0.0, 1.0, 1.0))
    val blink = Track(KF(0.0, 1.0, ease = Ease.Smooth), KF(0.93, 1.0, ease = Ease.Smooth), KF(0.96, 0.1, ease = Ease.Smooth), KF(1.0, 1.0))
    val antenna = Track(KF(0.0, -6.0, ease = Ease.InOut), KF(0.5, 7.0, ease = Ease.InOut), KF(1.0, -6.0))
    val wave = Track(KF(0.0, 0.0, ease = Ease.InOut), KF(0.5, -24.0, ease = Ease.InOut), KF(1.0, 0.0))
    val float = Track(KF(0.0, 0.0, 1.0, ease = Ease.InOut), KF(0.5, -5.0, 0.7, ease = Ease.InOut), KF(1.0, 0.0, 1.0))
}

// Whole-body moves, from tiko.tsx: [translateY (fraction of height),
// rotation in degrees, scaleX, scaleY], around the bottom centre.
object Moves {
    fun track(move: TikoMove): Pair<Track, Double> = when (move) {
        TikoMove.Boing -> Track(
            KF(0.0, 0.0, 0.0, 1.0, 1.0, ease = Ease.Out),
            KF(0.14, 0.0, 0.0, 1.18, 0.78, ease = Ease.rise),
            KF(0.42, -0.46, 0.0, 0.9, 1.14, ease = Ease.fall),
            KF(0.70, 0.0, 0.0, 0.92, 1.1, ease = Ease.Out),
            KF(0.80, 0.0, 0.0, 1.2, 0.8, ease = Ease.Out),
            KF(0.90, 0.0, 0.0, 0.96, 1.04),
            KF(1.0, 0.0, 0.0, 1.0, 1.0),
        ) to 0.82
        TikoMove.Flip -> Track(
            KF(0.0, 0.0, 0.0, 1.0, 1.0, ease = Ease.Out),
            KF(0.12, 0.0, 0.0, 1.15, 0.82, ease = Ease.rise),
            KF(0.42, -0.52, -180.0, 1.0, 1.0, ease = Ease.fall),
            KF(0.72, 0.0, -360.0, 0.94, 1.08, ease = Ease.Out),
            KF(0.82, 0.0, -360.0, 1.16, 0.84, ease = Ease.Out),
            KF(1.0, 0.0, -360.0, 1.0, 1.0),
        ) to 0.95
        // A wrong answer: sag down, shake the head, perk back up.
        TikoMove.Droop -> Track(
            KF(0.0, 0.0, 0.0, 1.0, 1.0, ease = Ease.Out),
            KF(0.25, 0.06, 0.0, 1.08, 0.88),
            KF(0.45, 0.04, -6.0, 1.04, 0.92),
            KF(0.65, 0.04, 6.0, 1.04, 0.92),
            KF(0.82, 0.02, -2.0, 1.02, 0.97),
            KF(1.0, 0.0, 0.0, 1.0, 1.0),
        ) to 0.9
        TikoMove.Giggle -> Track(
            KF(0.0, 0.0, 0.0, 1.0, 1.0),
            KF(0.15, 0.0, -10.0, 1.06, 0.94),
            KF(0.32, 0.0, 9.0, 0.96, 1.04),
            KF(0.50, 0.0, -7.0, 1.04, 0.96),
            KF(0.68, 0.0, 5.0, 0.98, 1.02),
            KF(0.85, 0.0, -2.0, 1.0, 1.0),
            KF(1.0, 0.0, 0.0, 1.0, 1.0),
        ) to 0.72
    }
}

// A hop along a real arc: constant sideways speed, a parabola up and down,
// a crouch before take-off and a squash on landing (TikoHop.swift).
class TikoHop(from: Offset, val to: Offset, val start: Double = 0.0, height: Float? = null, duration: Double? = null) {
    private val track: Track
    val duration: Double

    init {
        val dist = sqrt((to.x - from.x) * (to.x - from.x) + (to.y - from.y) * (to.y - from.y))
        val hh = height ?: min(160f, 50f + dist * 0.22f)
        val frames = mutableListOf(KF(0.0, from.x.toDouble(), from.y.toDouble(), 1.0, 1.0), KF(0.12, from.x.toDouble(), from.y.toDouble(), 1.12, 0.86))
        val n = 14
        for (i in 1 until n) {
            val t = i.toDouble() / n
            val x = from.x + (to.x - from.x) * t
            val y = from.y + (to.y - from.y) * t - hh * 4 * t * (1 - t)
            frames += KF(0.12 + 0.7 * t, x, y, if (t < 0.5) 0.93 else 0.96, if (t < 0.5) 1.08 else 1.05)
        }
        frames += KF(0.88, to.x.toDouble(), to.y.toDouble(), 1.14, 0.84)
        frames += KF(0.95, to.x.toDouble(), to.y.toDouble(), 0.97, 1.03)
        frames += KF(1.0, to.x.toDouble(), to.y.toDouble(), 1.0, 1.0)
        track = Track(frames)
        this.duration = duration ?: min(1.1, 0.56 + dist * 0.00045)
    }

    val end get() = start + duration
    // Feet touch down a little before the end (the rest is the squash).
    val touchdown get() = start + duration * 0.86

    // [x, y, scaleX, scaleY] at time t.
    fun values(t: Double) = track.at(min(1.0, max(0.0, (t - start) / duration)))
}
