package com.apticks.app.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

// iOS's continuous corners (RoundedRectangle(style: .continuous)): the curve
// eases into the straight edge instead of meeting it at an arc's tangent.
// These are the curves UIKit itself draws, corner by corner.
class Continuous(private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(continuousPath(size, with(density) { radius.toPx() }))

    override fun equals(other: Any?) = other is Continuous && other.radius == radius
    override fun hashCode() = radius.hashCode()
}

fun continuousPath(size: Size, radius: Float, offset: Offset = Offset.Zero): Path {
    val w = size.width
    val h = size.height
    val l = offset.x
    val t = offset.y
    val rr = l + w
    val b = t + h
    // The smooth corner needs 1.5286 radii of edge; small shapes keep it in bounds.
    val r = min(radius, min(w, h) / 2f / 1.52866483f)
    if (r <= 0f) return Path().apply { addRect(androidx.compose.ui.geometry.Rect(l, t, rr, b)) }
    val a = 1.52866483f * r
    val c1 = 1.08849323f * r
    val c2 = 0.86840689f * r
    val e1 = 0.63149399f * r
    val e2 = 0.07491100f * r
    val m1 = 0.37282392f * r
    val m2 = 0.16905899f * r
    return Path().apply {
        moveTo(l + a, t)
        lineTo(rr - a, t)
        cubicTo(rr - c1, t, rr - c2, t, rr - e1, t + e2)
        cubicTo(rr - m1, t + m2, rr - m2, t + m1, rr - e2, t + e1)
        cubicTo(rr, t + c2, rr, t + c1, rr, t + a)
        lineTo(rr, b - a)
        cubicTo(rr, b - c1, rr, b - c2, rr - e2, b - e1)
        cubicTo(rr - m2, b - m1, rr - m1, b - m2, rr - e1, b - e2)
        cubicTo(rr - c2, b, rr - c1, b, rr - a, b)
        lineTo(l + a, b)
        cubicTo(l + c1, b, l + c2, b, l + e1, b - e2)
        cubicTo(l + m1, b - m2, l + m2, b - m1, l + e2, b - e1)
        cubicTo(l, b - c2, l, b - c1, l, b - a)
        lineTo(l, t + a)
        cubicTo(l, t + c1, l, t + c2, l + e2, t + e1)
        cubicTo(l + m2, t + m1, l + m1, t + m2, l + e1, t + e2)
        cubicTo(l + c2, t, l + c1, t, l + a, t)
        close()
    }
}

fun rounded(radius: Dp) = Continuous(radius)
fun rounded(radius: Int) = Continuous(radius.dp)

// A rounded card: fill and border (strokeBorder: the line sits inside).
fun Modifier.card(radius: Dp = 20.dp, fill: Color = Theme.surface, border: Color = Theme.line, width: Dp = 1.dp): Modifier {
    val shape = Continuous(radius)
    return this.background(fill, shape).border(width, border, shape)
}

fun Modifier.card(radius: Int, fill: Color = Theme.surface, border: Color = Theme.line, width: Dp = 1.dp) = card(radius.dp, fill, border, width)

// Sticker depth: a solid offset shadow in `pop`, behind the content.
fun Modifier.sticker(radius: Dp, pop: Color = Theme.pop, offset: Dp = 4.dp): Modifier = drawBehind {
    val o = offset.toPx()
    translateBy(o) { drawPath(continuousPath(size, radius.toPx()), pop) }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.translateBy(o: Float, block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
    drawContext.transform.let { it.translate(o, o); block(); it.translate(-o, -o) }

// A shape's outline drawn inside its bounds, like strokeBorder.
fun Modifier.strokeBorder(color: Color, width: Dp, shape: Shape) = border(width, color, shape)

// Graph paper: a fine 28pt grid with a stronger line every 5 squares,
// fading out away from the top of the screen.
@Composable
fun GraphPaper(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().background(Theme.ink)) {
        val k = density
        fun grid(step: Float, alpha: Float) {
            val c = Color.White.copy(alpha = alpha)
            var x = 0f
            while (x <= size.width) { drawRect(c, Offset(x, 0f), Size(k, size.height)); x += step * k }
            var y = 0f
            while (y <= size.height) { drawRect(c, Offset(0f, y), Size(size.width, k)); y += step * k }
        }
        grid(28f, 0.035f)
        grid(140f, 0.07f)
        drawRect(
            Brush.radialGradient(
                0.35f to Theme.ink.copy(alpha = 0f), 1f to Theme.ink,
                center = Offset(size.width / 2, 0f), radius = max(size.width, size.height) * 1.1f,
            ),
        )
    }
}
