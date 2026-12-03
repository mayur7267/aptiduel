package com.apticks.app.games

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Heavy
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.swiftSpring

// Soft 3D toy icons for the games, drawn in code so they stay sharp at
// any size: a dartboard, a round table with friends, a light bulb, a
// padlock, a treasure chest and a sliced word tile. Shading is radial
// gradients plus a white highlight, like clay. Same as iOS
// (GamesFeature/Shared/ClayIcons.swift).

enum class MiniGame { DartRange, SeatThem, CodeRunner, WordSlice, CrackLock }

private fun sphere(c: Color, center: Offset, diameter: Float, rect: Rect) =
    Brush.radialGradient(listOf(c.mix(Color.White, 0.5), c, c.mix(Color.Black, 0.38)), Offset(rect.left + rect.width * 0.35f, rect.top + rect.height * 0.28f), diameter * 0.75f)

private fun DrawScope.shine(c: Offset, s: Float) = rotate(-28f, c) {
    soft(ovalPath(Rect(Offset(c.x - s * 0.14f, c.y - s * 0.075f), Size(s * 0.28f, s * 0.15f))), Color.White.copy(alpha = 0.7f), s * 0.02f)
}

private fun DrawScope.floorShadow(c: Offset, width: Float) =
    soft(ovalPath(Rect(Offset(c.x - width / 2, c.y - width * 0.11f), Size(width, width * 0.22f))), Color.Black.copy(alpha = 0.42f), width * 0.07f)

private fun circleRect(c: Offset, d: Float) = Rect(Offset(c.x - d / 2, c.y - d / 2), Size(d, d))

// A triangle with its point down (iOS's Triangle shape), centred on c.
private fun triangleDown(c: Offset, w: Float, h: Float) = Path().apply {
    moveTo(c.x - w / 2, c.y - h / 2); lineTo(c.x + w / 2, c.y - h / 2); lineTo(c.x, c.y + h / 2); close()
}
private fun triangleUp(c: Offset, w: Float, h: Float) = Path().apply {
    moveTo(c.x - w / 2, c.y + h / 2); lineTo(c.x + w / 2, c.y + h / 2); lineTo(c.x, c.y - h / 2); close()
}

@Composable
fun ClayDartboard(size: Dp = 76.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        val c = center
        floorShadow(c + Offset(0f, s * 0.42f), s * 0.7f)
        drawCircle(hex("9e2a3a"), s * 0.42f, c + Offset(0f, s * 0.05f))
        val rings = listOf(1f to hex("ff5a6e"), 0.74f to hex("fff1dc"), 0.5f to hex("ff5a6e"), 0.24f to hex("ffd66b"))
        for ((k, col) in rings) {
            val d = s * 0.84f * k
            val r = circleRect(c, d)
            drawOval(sphere(col, c, d, r), r.topLeft, r.size)
        }
        shine(c + Offset(-s * 0.17f, -s * 0.24f), s)
        // The dart, stuck in the middle from the top right.
        val at = c + Offset(s * 0.13f, -s * 0.16f)
        rotate(40f, at) {
            val shaft = RoundRect(Rect(Offset(at.x - s * 0.035f, at.y - s * 0.21f), Size(s * 0.07f, s * 0.42f)), CornerRadius(s * 0.035f))
            val fins = triangleUp(at + Offset(0f, -s * 0.21f), s * 0.22f, s * 0.16f)
            val shadow = Path().apply { addRoundRect(shaft); addPath(fins) }
            translate(-2.dp.toPx(), 3.dp.toPx()) { soft(shadow, Color.Black.copy(alpha = 0.3f), 3.dp.toPx()) }
            drawPath(Path().apply { addRoundRect(shaft) }, Brush.verticalGradient(listOf(hex("f4f6fb"), hex("9aa3b8")), shaft.top, shaft.bottom))
            drawPath(fins, Brush.horizontalGradient(listOf(Theme.lime.lighter, Theme.lime, Theme.limePop), at.x - s * 0.11f, at.x + s * 0.11f))
        }
    }
}

@Composable
fun ClayTable(size: Dp = 76.dp) {
    val wood = hex("c98a55")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width; val c = center
            floorShadow(c + Offset(0f, s * 0.3f), s * 0.86f)
            drawClayBall(Theme.violet, s * 0.26f, false, c + Offset(-s * 0.2f, -s * 0.2f))
            drawClayBall(Theme.cyan, s * 0.26f, false, c + Offset(s * 0.2f, -s * 0.2f))
            drawOval(wood.darker, Offset(c.x - s * 0.39f, c.y + s * 0.07f - s * 0.21f), Size(s * 0.78f, s * 0.42f))
            drawOval(Brush.verticalGradient(listOf(wood.mix(Color.White, 0.35), wood), c.y - s * 0.2f, c.y + s * 0.2f), Offset(c.x - s * 0.39f, c.y - s * 0.2f), Size(s * 0.78f, s * 0.4f))
            drawOval(Color.White.copy(alpha = 0.4f), Offset(c.x - s * 0.33f, c.y - s * 0.15f), Size(s * 0.66f, s * 0.3f), style = Stroke(1.5.dp.toPx()))
        }
        Text("☕️", fontSize = (size.value * 0.16f).sp, modifier = Modifier.offset(y = size * -0.02f))
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width; val c = center
            drawClayBall(Theme.lime, s * 0.3f, false, c + Offset(-s * 0.3f, s * 0.16f))
            drawClayBall(Theme.orange, s * 0.3f, false, c + Offset(s * 0.3f, s * 0.16f))
        }
    }
}

@Composable
fun ClayBulb(size: Dp = 76.dp, lit: Boolean = true, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawBulb(lit) }
}

fun DrawScope.drawBulb(lit: Boolean) {
    val s = size.width; val c = center
    val glass = if (lit) hex("ffd84a") else hex("4a5266")
    val g = c + Offset(0f, -s * 0.1f)
    if (lit) {
        drawCircle(Brush.radialGradient(listOf(hex("ffe680").copy(alpha = 0.75f), Color.Transparent), g, s * 0.6f), s * 0.65f, g)
        for (i in 0 until 8) rotate(i * 45f, g) {
            drawRoundRect(hex("ffe680"), Offset(g.x - s * 0.02f, g.y - s * 0.5f - s * 0.05f), Size(s * 0.04f, s * 0.1f), CornerRadius(s * 0.02f))
        }
    }
    // Screw base.
    val stackH = 3 * s * 0.075f + 3 * s * 0.012f + s * 0.06f
    var y = c.y + s * 0.34f - stackH / 2
    for (i in 0 until 3) {
        val w = s * (0.3f - i * 0.02f); val h = s * 0.075f
        drawRoundRect(Brush.verticalGradient(listOf(hex("e6eaf2"), hex("8d96aa")), y, y + h), Offset(c.x - w / 2, y), Size(w, h), CornerRadius(h / 2))
        y += h + s * 0.012f
    }
    drawRoundRect(hex("3a4256"), Offset(c.x - s * 0.06f, y), Size(s * 0.12f, s * 0.06f), CornerRadius(s * 0.03f))
    // Glass.
    val r = circleRect(g, s * 0.66f)
    drawOval(sphere(glass, g, s * 0.66f, r), r.topLeft, r.size)
    val o = Offset(c.x, c.y - s * 0.12f)
    val w = s * 0.2f; val fy = s * 0.02f
    val fil = Path().apply {
        moveTo(o.x - w / 2, o.y + fy + s * 0.12f)
        lineTo(o.x - w / 2, o.y + fy)
        for (k in 0 until 4) lineTo(o.x - w / 2 + w * (k + 0.5f) / 4, o.y + fy + if (k % 2 == 0) -s * 0.06f else 0f)
        lineTo(o.x + w / 2, o.y + fy)
        lineTo(o.x + w / 2, o.y + fy + s * 0.12f)
    }
    drawPath(fil, if (lit) hex("ff8a1f") else hex("2a3040"), style = Stroke(s * 0.03f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    shine(c + Offset(-s * 0.13f, -s * 0.28f), s * 0.9f)
}

// The padlock's U-shaped shackle, in a w × h box at topLeft.
private fun shackle(topLeft: Offset, w: Float, h: Float) = Path().apply {
    moveTo(topLeft.x, topLeft.y + h)
    lineTo(topLeft.x, topLeft.y + w / 2)
    arcTo(Rect(topLeft, Size(w, w)), 180f, 180f, false)
    lineTo(topLeft.x + w, topLeft.y + h)
}

fun DrawScope.drawShackle(topLeft: Offset, w: Float, h: Float, t: Float) {
    drawPath(shackle(topLeft + Offset(0f, t * 0.2f), w, h), hex("5d6578"), style = Stroke(t, cap = StrokeCap.Round))
    drawPath(shackle(topLeft, w, h), Brush.horizontalGradient(listOf(hex("f4f6fb"), hex("b3bccd"), hex("8a93a8")), topLeft.x - t / 2, topLeft.x + w + t / 2), style = Stroke(t, cap = StrokeCap.Round))
    soft(shackle(topLeft + Offset(-t * 0.18f - t * 0.15f, -t * 0.1f), w + t * 0.36f, h), Color.White.copy(alpha = 0.55f), 0.5.dp.toPx(), stroke = t * 0.22f)
}

@Composable
fun ClayLock(size: Dp = 76.dp, open: Boolean = false, modifier: Modifier = Modifier) {
    val lift by animateFloatAsState(if (open) 1f else 0f, swiftSpring(0.4, 0.55), label = "shackle")
    Canvas(modifier.size(size)) {
        val s = this.size.width; val c = center
        val gold = hex("ffc23d")
        floorShadow(c + Offset(0f, s * 0.44f), s * 0.7f)
        val sw = s * 0.44f; val sh = s * 0.42f
        val sc = c + Offset(0f, -s * 0.2f - s * 0.12f * lift)
        rotate(-14f * lift, Offset(sc.x + sw / 2, sc.y + sh / 2)) { drawShackle(Offset(sc.x - sw / 2, sc.y - sh / 2), sw, sh, s * 0.1f) }
        val bw = s * 0.7f; val bh = s * 0.5f
        val bc = c + Offset(0f, s * 0.14f)
        val tl = Offset(bc.x - bw / 2, bc.y - bh / 2)
        translate(tl.x, tl.y) {
            drawPath(continuousPath(Size(bw, bh), s * 0.16f, Offset(0f, s * 0.05f)), gold.darker)
            drawPath(continuousPath(Size(bw, bh), s * 0.16f), Brush.linearGradient(listOf(gold.mix(Color.White, 0.4), gold, gold.mix(Color.Black, 0.15)), Offset.Zero, Offset(bw, bh)))
            soft(Path().apply { addRoundRect(RoundRect(Rect(Offset(bw / 2 - s * 0.22f, bh / 2 - s * 0.17f - s * 0.035f), Size(s * 0.44f, s * 0.07f)), CornerRadius(s * 0.035f))) }, Color.White.copy(alpha = 0.45f), 0.6.dp.toPx())
            val kc = Offset(bw / 2, bh / 2 + s * 0.03f)
            val total = s * 0.13f + s * 0.12f - s * 0.01f
            drawCircle(hex("5a3a10"), s * 0.065f, Offset(kc.x, kc.y - total / 2 + s * 0.065f))
            drawPath(triangleUp(Offset(kc.x, kc.y + total / 2 - s * 0.06f), s * 0.09f, s * 0.12f), hex("5a3a10"))
        }
    }
}

// A treasure chest; `open` lifts the lid and lets the gold glow out.
@Composable
fun ClayChest(size: Dp = 76.dp, open: Boolean = false, modifier: Modifier = Modifier) {
    val lid by animateFloatAsState(if (open) 1f else 0f, swiftSpring(0.4, 0.5), label = "lid")
    Canvas(modifier.size(size)) {
        val s = this.size.width; val c = center
        val wood = hex("b8703a"); val gold = hex("ffc23d")
        fun woodFill(top: Float, h: Float) = Brush.verticalGradient(listOf(wood.mix(Color.White, 0.3), wood.mix(Color.Black, 0.15)), top, top + h)
        fun band(tl: Offset, sz: Size) = Brush.linearGradient(listOf(gold.mix(Color.White, 0.45), gold.mix(Color.Black, 0.15)), tl, tl + Offset(sz.width, sz.height))
        floorShadow(c + Offset(0f, s * 0.44f), s * 0.76f)
        if (open) drawCircle(Brush.radialGradient(listOf(hex("fff3a0"), hex("ffd84a").copy(alpha = 0f)), c + Offset(0f, -s * 0.06f), s * 0.42f), s * 0.42f, c + Offset(0f, -s * 0.06f))
        // Box.
        val bw = s * 0.76f; val bh = s * 0.44f
        drawRoundRect(wood.darker, Offset(c.x - bw / 2, c.y + s * 0.2f - bh / 2), Size(bw, bh), CornerRadius(s * 0.1f))
        val boxTop = c.y + s * 0.16f - bh / 2
        drawRoundRect(woodFill(boxTop, bh), Offset(c.x - bw / 2, boxTop), Size(bw, bh), CornerRadius(s * 0.1f))
        val bandTl = Offset(c.x - s * 0.06f, boxTop)
        drawRect(band(bandTl, Size(s * 0.12f, bh)), bandTl, Size(s * 0.12f, bh))
        if (open) for (i in 0 until 4) {
            val cc = c + Offset(s * (-0.2f + i * 0.13f), -s * (0.08f + if (i % 2 == 0) 0f else 0.05f))
            drawCircle(band(cc - Offset(s * 0.07f, s * 0.07f), Size(s * 0.14f, s * 0.14f)), s * 0.07f, cc)
        }
        // Lid.
        val lw = s * 0.76f; val lh = s * 0.3f
        val lidTl = Offset(c.x - lw / 2, c.y - s * 0.19f - lh / 2)
        fun lidPath(dy: Float) = Path().apply {
            addRoundRect(RoundRect(Rect(lidTl + Offset(0f, dy), Size(lw, lh)), CornerRadius(s * 0.3f), CornerRadius(s * 0.3f), CornerRadius(2f), CornerRadius(2f)))
        }
        rotate(-24f * lid, Offset(lidTl.x, lidTl.y + lh)) {
            drawPath(lidPath(s * 0.03f), wood.darker)
            val lp = lidPath(0f)
            drawPath(lp, woodFill(lidTl.y, lh))
            clipPath(lp) {
                val btl = Offset(c.x - s * 0.06f, lidTl.y)
                drawRect(band(btl, Size(s * 0.12f, lh)), btl, Size(s * 0.12f, lh))
            }
            drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(c.x - s * 0.26f, lidTl.y + lh / 2 - s * 0.07f - s * 0.025f), Size(s * 0.52f, s * 0.05f), CornerRadius(s * 0.025f))
        }
        // Lock plate.
        val pTl = Offset(c.x - s * 0.09f, c.y - s * 0.02f - s * 0.08f)
        drawRoundRect(band(pTl, Size(s * 0.18f, s * 0.16f)), pTl, Size(s * 0.18f, s * 0.16f), CornerRadius(s * 0.04f))
        drawCircle(hex("5a3a10"), s * 0.025f, c + Offset(0f, -s * 0.03f))
    }
}

// A word tile sliced in two by a blade.
@Composable
fun ClaySlice(size: Dp = 76.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { floorShadow(center + Offset(0f, this.size.width * 0.42f), this.size.width * 0.72f) }
        SliceHalf(size, left = true, Modifier.graphicsLayer { rotationZ = -6f; translationX = -size.toPx() * 0.05f; translationY = size.toPx() * 0.04f })
        SliceHalf(size, left = false, Modifier.graphicsLayer { rotationZ = 7f; translationX = size.toPx() * 0.06f; translationY = -size.toPx() * 0.03f })
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width; val c = center
            rotate(35f, c) {
                val r = Rect(Offset(c.x - s * 0.025f, c.y - s * 0.525f), Size(s * 0.05f, s * 1.05f))
                soft(Path().apply { addRoundRect(RoundRect(r, CornerRadius(s * 0.025f))) }, Color.White.copy(alpha = 0.7f), 4.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), r.top, r.bottom), r.topLeft, r.size, CornerRadius(s * 0.025f))
            }
        }
    }
}

@Composable
private fun SliceHalf(size: Dp, left: Boolean, modifier: Modifier) {
    Box(
        modifier
            .drawWithContent {
                val w = this.size.width; val h = this.size.height; val pad = size.toPx() * 0.2f
                val p = Path().apply {
                    if (left) { moveTo(-pad, -pad); lineTo(w * 0.62f, -pad); lineTo(w * 0.38f, h + pad); lineTo(-pad, h + pad) }
                    else { moveTo(w * 0.62f, -pad); lineTo(w + pad, -pad); lineTo(w + pad, h + pad); lineTo(w * 0.38f, h + pad) }
                    close()
                }
                clipPath(p) { this@drawWithContent.drawContent() }
            }
            .size(size * 0.8f, size * 0.42f)
            .clay(Pink, size * 0.13f, size * 0.05f),
        contentAlignment = Alignment.Center,
    ) { Text("Aa", style = display(size.value * 0.24f, Theme.ink, Heavy)) }
}

// The icon for each game, on a soft clay tile.
@Composable
fun GameIcon(game: MiniGame, size: Dp = 76.dp, color: Color) {
    Box(Modifier.size(size).clay(color, size * 0.29f, size * 0.07f), contentAlignment = Alignment.Center) {
        when (game) {
            MiniGame.DartRange -> ClayDartboard(size * 0.82f)
            MiniGame.SeatThem -> ClayTable(size * 0.86f)
            MiniGame.CodeRunner -> ClayChest(size * 0.84f)
            MiniGame.WordSlice -> ClaySlice(size * 0.84f)
            MiniGame.CrackLock -> ClayLock(size * 0.84f)
        }
    }
}
