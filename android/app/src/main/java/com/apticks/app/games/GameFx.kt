package com.apticks.app.games

import android.content.Context
import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Heavy
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.linear
import com.apticks.app.design.swiftSpring
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Effects shared by the mind games: confetti, a starburst sticker, points
// that float up, a screen shake and the soft 3D clay look. Same as iOS
// (GamesFeature/Shared/GameFX.swift).

val Sun = hex("ffd66b")
val Pink = hex("ff8ad1")

// Blends towards another colour (t from 0 to 1).
fun Color.mix(other: Color, t: Double): Color {
    val k = t.toFloat()
    return Color(red + (other.red - red) * k, green + (other.green - green) * k, blue + (other.blue - blue) * k, alpha)
}
val Color.lighter get() = mix(Color.White, 0.32)
val Color.darker get() = mix(Color.Black, 0.4)

// A path drawn with a soft (gaussian) edge, like SwiftUI's .blur and .shadow.
fun DrawScope.soft(path: Path, color: Color, blur: Float, stroke: Float = 0f) {
    drawIntoCanvas { c ->
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            if (stroke > 0f) { style = android.graphics.Paint.Style.STROKE; strokeWidth = stroke }
        }
        c.nativeCanvas.drawPath(path.asAndroidPath(), p)
    }
}

fun ovalPath(r: Rect) = Path().apply { addOval(r) }

// Soft 3D "clay" pieces: a glossy top, a gentle shade at the bottom, a
// thick rounded underside and a soft shadow. Every panel, chip and button
// in the games uses it, so they look like toys you could pick up.
fun DrawScope.drawClay(color: Color, radius: Float, depth: Float, gloss: Boolean) {
    val shape = continuousPath(size, radius)
    // The soft shadow under the whole piece.
    soft(continuousPath(Size(size.width, size.height + depth), radius, Offset(0f, depth + 5.dp.toPx())), Color.Black.copy(alpha = 0.38f), 10.dp.toPx())
    drawPath(continuousPath(size, radius, Offset(0f, depth)), color.darker)
    drawPath(shape, Brush.verticalGradient(listOf(color.lighter, color, color.mix(Color.Black, 0.1))))
    clipPath(shape) {
        // A soft shade pooling at the bottom edge.
        soft(continuousPath(size, radius, Offset(0f, -2.dp.toPx())), Color.Black.copy(alpha = 0.28f), 5.dp.toPx(), stroke = 8.dp.toPx())
        // Light catching the top rim.
        drawPath(shape, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0f)), endY = size.height / 2), style = Stroke(3.2.dp.toPx()))
    }
    if (gloss) {
        val gh = (radius * 0.7f).coerceIn(4.dp.toPx(), 14.dp.toPx())
        val inset = radius * 0.75f
        if (size.width - 2 * inset > 0) {
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.05f)), startY = 4.dp.toPx(), endY = 4.dp.toPx() + gh),
                topLeft = Offset(inset, 4.dp.toPx()), size = Size(size.width - 2 * inset, gh), cornerRadius = CornerRadius(gh / 2),
            )
        }
    }
}

fun Modifier.clay(color: Color, radius: Dp = 16.dp, depth: Dp = 6.dp, gloss: Boolean = true): Modifier =
    drawBehind { drawClay(color, radius.toPx(), depth.toPx(), gloss) }

// A clay button that squashes down when pressed.
@Composable
fun ClayButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Theme.lime,
    foreground: Color = Theme.ink,
    radius: Dp = 18.dp,
    height: Dp = 58.dp,
    fullWidth: Boolean = true,
    size: Float = 18f,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val p by animateFloatAsState(if (down && enabled) 1f else 0f, swiftSpring(0.18, 0.55), label = "press")
    Box(
        modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = height)
            .graphicsLayer { translationY = 4.dp.toPx() * p; val s = 1f - 0.02f * p; scaleX = s; scaleY = s; alpha = if (enabled) 1f else 0.6f }
            .drawBehind { drawClay(color, radius.toPx(), (6 - 4 * p).dp.toPx(), true) }
            .clickable(source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = if (fullWidth) 20.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = display(size, foreground, Heavy), maxLines = 1, softWrap = false)
    }
}

// A glossy clay sphere with a soft shadow on the floor.
@Composable
fun ClayBall(color: Color, size: Dp = 48.dp, floor: Boolean = true, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawClayBall(color, this.size.width, floor) }
}

fun DrawScope.drawClayBall(color: Color, s: Float, floor: Boolean, center: Offset = this.center) {
    translate(center.x - s / 2, center.y - s / 2) {
        if (floor) soft(ovalPath(Rect(Offset(s / 2 - s * 0.4f, s / 2 + s * 0.48f - s * 0.11f), Size(s * 0.8f, s * 0.22f))), Color.Black.copy(alpha = 0.4f), s * 0.06f)
        val circle = ovalPath(Rect(0f, 0f, s, s))
        drawPath(circle, Brush.radialGradient(listOf(color.mix(Color.White, 0.5), color, color.mix(Color.Black, 0.42)), Offset(s * 0.34f, s * 0.28f), s * 0.78f))
        clipPath(circle) { soft(circle, color.mix(Color.Black, 0.5).copy(alpha = 0.45f), s * 0.05f, stroke = s * 0.08f) }
        rotate(-28f, Offset(s / 2 - s * 0.16f, s / 2 - s * 0.24f)) {
            soft(ovalPath(Rect(Offset(s / 2 - s * 0.16f - s * 0.15f, s / 2 - s * 0.24f - s * 0.085f), Size(s * 0.3f, s * 0.17f))), Color.White.copy(alpha = 0.75f), s * 0.025f)
        }
    }
}

// Confetti that bursts from the middle of its box and falls. Fires each time `trigger` changes.
@Composable
fun ConfettiBurst(trigger: Int, modifier: Modifier = Modifier, count: Int = 34, power: Float = 1f) {
    class Piece(val vx: Float, val vy: Float, val spin: Float, val size: Float, val color: Color, val round: Boolean)
    val colors = listOf(Theme.lime, Theme.orange, Theme.violet, Theme.cyan, Sun, Pink)
    var pieces by remember { mutableStateOf<List<Piece>>(emptyList()) }
    var t by remember { mutableDoubleStateOf(-1.0) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        pieces = List(count) {
            val a = Random.nextDouble(-PI, 0.0)
            val v = Random.nextDouble(260.0, 620.0) * power
            Piece((cos(a) * v).toFloat(), (sin(a) * v - 120).toFloat(), Random.nextDouble(-720.0, 720.0).toFloat(), Random.nextDouble(6.0, 11.0).toFloat(), colors.random(), Random.nextBoolean())
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = (now - start) / 1e9
            if (t > 1.6) break
        }
        t = -1.0
    }
    Canvas(modifier) {
        val tt = t.toFloat()
        if (tt < 0) return@Canvas
        val d = density
        for (p in pieces) {
            val x = center.x + p.vx * tt * d; val y = center.y + (p.vy * tt + 900 * tt * tt) * d
            val a = (1 - maxOf(0f, tt - 0.9f) / 0.7f).coerceIn(0f, 1f)
            rotate(p.spin * tt, Offset(x, y)) {
                val w = p.size * d; val h = if (p.round) w else w * 1.8f
                if (p.round) drawOval(p.color.copy(alpha = a), Offset(x - w / 2, y - w / 2), Size(w, h))
                else drawRoundRect(p.color.copy(alpha = a), Offset(x - w / 2, y - w / 2), Size(w, h), CornerRadius(1.5f * d))
            }
        }
    }
}

// A comic starburst with a word on it.
fun starburst(rect: Rect, spikes: Int = 14) = Path().apply {
    val c = rect.center; val r = min(rect.width, rect.height) / 2
    for (i in 0 until spikes * 2) {
        val a = i.toFloat() / (spikes * 2) * 2 * PI.toFloat() - PI.toFloat() / 2
        val rr = if (i % 2 == 0) r else r * 0.74f
        val pt = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
        if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
    }
    close()
}

@Composable
fun BurstSticker(text: String, modifier: Modifier = Modifier, fill: Color = Sun, size: Float = 130f) {
    Box(modifier.size(size.dp).drawBehind {
        val s = this.size.width
        val r = Rect(0f, 0f, s, s)
        soft(starburst(r.translate(0f, 8.dp.toPx())), Color.Black.copy(alpha = 0.4f), 10.dp.toPx())
        drawPath(starburst(r.translate(0f, 6.dp.toPx())), fill.darker)
        val shape = starburst(r)
        drawPath(shape, Brush.radialGradient(listOf(fill.mix(Color.White, 0.45), fill, fill.mix(Color.Black, 0.18)), Offset(s * 0.4f, s * 0.3f), s * 0.6f))
        drawPath(shape, Color.White.copy(alpha = 0.35f), style = Stroke(1.5.dp.toPx()))
    }, contentAlignment = Alignment.Center) {
        Text(text, style = display(size * 0.14f, Theme.ink, Heavy).copy(textAlign = TextAlign.Center), modifier = Modifier.padding((size * 0.2f).dp))
    }
}

// Big outlined text, like a score popping out of a hit.
@Composable
fun PopText(text: String, modifier: Modifier = Modifier, color: Color = Theme.lime, size: Float = 28f) {
    Box(modifier) {
        Text(text, style = display(size, Theme.ink, Heavy), maxLines = 1, softWrap = false, modifier = Modifier.offset(3.dp, 3.dp))
        Text(text, style = display(size, color, Heavy), maxLines = 1, softWrap = false)
    }
}

// Shakes its content side to side; kick() starts it.
class Shake {
    val anim = Animatable(1f)
    suspend fun kick(seconds: Double = 0.35) { anim.snapTo(0f); anim.animateTo(1f, linear(seconds)) }
}
@Composable fun rememberShake() = remember { Shake() }
fun Modifier.shake(s: Shake, travel: Dp = 7.dp, amount: Float = 1f): Modifier = graphicsLayer {
    val v = s.anim.value
    translationX = travel.toPx() * amount * sin(v * PI.toFloat() * 6) * (1 - min(1f, v))
}

// The top bar every mind game shares: close, title, and a slot on the right.
@Composable
fun GameTopBar(title: String, onClose: () -> Unit, trailing: @Composable BoxScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        CloseButton(onClose)
        Spacer(Modifier.weight(1f))
        Text(title, style = display(17f, Theme.text, Heavy))
        Spacer(Modifier.weight(1f))
        Box(Modifier.widthIn(min = 44.dp), contentAlignment = Alignment.CenterEnd, content = trailing)
    }
}

// Remembers a game's best score on this device.
object GameRecords {
    private fun prefs(c: Context) = c.getSharedPreferences("games", Context.MODE_PRIVATE)
    fun best(c: Context, key: String): Int? = prefs(c).getInt("games.best.$key", 0).takeIf { it != 0 }

    // Saves when it beats the record. Higher is better unless `lowerWins`.
    fun submit(c: Context, key: String, value: Int, lowerWins: Boolean = false): Boolean {
        val old = best(c, key)
        val better = old?.let { if (lowerWins) value < it else value > it } ?: true
        if (better) prefs(c).edit().putInt("games.best.$key", value).apply()
        return better
    }
}

@Composable fun rememberContext(): Context = LocalContext.current
