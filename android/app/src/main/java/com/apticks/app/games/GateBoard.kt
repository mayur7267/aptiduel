package com.apticks.app.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rememberWallClock
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.GateNode
import com.apticks.app.games.logic.GatePiece
import com.apticks.app.games.logic.GatePuzzle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// A gate circuit to solve: switches (1 or 0) at the top, empty boxes for
// AND / OR, round wire sockets for NOT, and a bulb. Drag gates from the
// tray (or tap a gate, then a spot). Wires glow live as 1s flow through.
// The parent owns `place` (slot -> tray piece) and decides what lit or
// all-placed-but-dark means. Same board as iOS (Code/GateBoard.swift).

val GateColors = mapOf(GatePiece.And to Theme.cyan, GatePiece.Or to Theme.orange, GatePiece.Not to Pink)
val Power = hex("ffd84a")

private const val BOX_W = 66f
private const val BOX_H = 42f
private const val SOCKET = 32f
private const val BULB = 92f
private const val TRAY_H = 90f

// Positions in dp, like the iOS layout.
private class Geo(val w: Float, val h: Float, val top: Float, val gap: Float, val lay: GatePuzzle.Layout) {
    val trayTop = h - TRAY_H
    fun x(f: Float) = 28 + f * (w - 56)
    fun y(row: Int) = top + row * gap
    fun center(i: Int) = Offset(x(lay.x[i]), y(lay.row[i]))
    fun bottom(i: Int, p: GatePuzzle) = if (p.nodes[i] is GateNode.Input) center(i).y + 17 else center(i).y + BOX_H / 2
    val bulbCenter get() = Offset(x(lay.x[0]), y(lay.rows - 1) + BOX_H / 2 + 60 + BULB * 0.3f)
    val bulbTop get() = bulbCenter.y - BULB * 0.36f
    // Where the wire from `child` turns towards its parent's pin.
    fun elbow(child: Int) = y(lay.row[lay.parent[child]]) - BOX_H / 2 - 16
    fun pinX(child: Int) = center(lay.parent[child]).x + lay.side[child] * BOX_W * 0.26f
    fun socketPoint(node: Int, p: GatePuzzle): Offset {
        val x0 = center(node).x; val b = bottom(node, p)
        val end = if (node == 0) bulbTop else elbow(node)
        return Offset(x0, (b + end) / 2)
    }
    fun slotPoint(slot: Int, p: GatePuzzle) = if (slot < p.boxes.size) center(p.boxes[slot]) else socketPoint(p.sockets[slot - p.boxes.size], p)
    fun trayPoint(k: Int, count: Int): Offset {
        val slot = (w - 48) / count
        return Offset(24 + slot * (k + 0.5f), trayTop + TRAY_H / 2)
    }
}

@Composable
fun GateBoard(puzzle: GatePuzzle, place: List<Int?>, onPlace: (List<Int?>) -> Unit, active: Boolean, modifier: Modifier = Modifier, maxGap: Float = 112f, bulbShake: Shake? = null) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var selected by remember(puzzle) { mutableStateOf<Int?>(null) }
    var drag by remember(puzzle) { mutableStateOf<Pair<Int, Offset>?>(null) }
    var hover by remember(puzzle) { mutableStateOf<Int?>(null) }
    var nudge by remember(puzzle) { mutableStateOf<String?>(null) }

    val gates = place.map { it?.let { k -> puzzle.pieces[k] } }
    val values = puzzle.wires(gates)
    val lit = values.firstOrNull() == true
    val allPlaced = puzzle.pieces.indices.all { it in place }
    fun slotOf(k: Int) = place.indexOf(k).takeIf { it >= 0 }
    fun isBox(s: Int) = s < puzzle.boxes.size

    fun say(text: String) {
        nudge = text
        scope.launch { delay(1600); if (nudge == text) nudge = null }
    }
    fun put(k: Int, s: Int) {
        val gate = puzzle.pieces[k]
        if ((gate == GatePiece.Not) == isBox(s)) {
            say(if (gate == GatePiece.Not) "NOT goes on a round socket ⚪️" else "${gate.label} goes in a box 🔲")
            haptics.warning()
            selected = null
            return
        }
        val next = place.toMutableList()
        val from = next.indexOf(k)
        if (from >= 0) next[from] = next[s] // swap with whatever was there
        next[s] = k
        selected = null
        haptics.tick(0.85f)
        onPlace(next)
    }
    fun unplace(k: Int) {
        val s = slotOf(k) ?: return
        selected = null
        haptics.tick(0.4f)
        onPlace(place.toMutableList().also { it[s] = null })
    }
    fun tapPiece(k: Int) {
        if (!active) return
        val sel = selected
        val s = slotOf(k)
        if (sel != null && sel != k && s != null) { put(sel, s); return }
        if (s != null && sel == null) { unplace(k); return }
        selected = if (sel == k) null else k
        haptics.tick(0.5f)
    }

    val bulbScale by animateFloatAsState(if (lit) 1.12f else 1f, swiftSpring(0.35, 0.45), label = "bulb")
    val clock by rememberWallClock(values.contains(true))

    BoxWithConstraints(modifier.fillMaxSize().padding(bottom = 6.dp)) {
        val w = maxWidth.value; val h = maxHeight.value
        val lay = remember(puzzle) { puzzle.layout() }
        val top = 26f
        val room = h - TRAY_H - top - BOX_H / 2 - 60 - BULB * 0.75f
        val gap = min(maxGap, room / max(1, lay.rows - 1))
        val g = Geo(w, h, top, gap, lay)
        val d = LocalDensity.current.density
        fun chipW(count: Int) = min(66f, (w - 48) / count - 8)
        fun pieceSize(k: Int): Size {
            val socket = slotOf(k)?.let { !isBox(it) } ?: false
            return if (puzzle.pieces[k] == GatePiece.Not) (if (socket) SOCKET + 6 else 50f).let { Size(it, it) } else Size(chipW(puzzle.pieces.size), BOX_H)
        }
        fun pieceTarget(k: Int) = slotOf(k)?.let { g.slotPoint(it, puzzle) } ?: g.trayPoint(k, puzzle.pieces.size)
        fun nearestSlot(pt: Offset): Int? {
            val best = (0 until puzzle.slots).minByOrNull { (g.slotPoint(it, puzzle) - pt).getDistance() } ?: return null
            return best.takeIf { (g.slotPoint(it, puzzle) - pt).getDistance() < 46 }
        }
        fun pieceAt(pt: Offset): Int? = puzzle.pieces.indices.lastOrNull { k ->
            val c = pieceTarget(k); val s = pieceSize(k)
            abs(pt.x - c.x) <= s.width / 2 + 4 && abs(pt.y - c.y) <= s.height / 2 + 4
        }
        fun slotAt(pt: Offset): Int? = (0 until puzzle.slots).firstOrNull { s ->
            val c = g.slotPoint(s, puzzle)
            if (isBox(s)) abs(pt.x - c.x) <= BOX_W / 2 && abs(pt.y - c.y) <= BOX_H / 2 else hypot(pt.x - c.x, pt.y - c.y) <= SOCKET / 2 + 4
        }

        // Wires: dark when 0, glowing with flowing current when 1, dashed while unknown.
        Canvas(Modifier.fillMaxSize()) { drawWires(puzzle, g, values, gates, clock) }

        @Composable fun at(c: Offset, content: @Composable () -> Unit) =
            Box(Modifier.offset { IntOffset(((c.x - 60) * d).roundToInt(), ((c.y - 60) * d).roundToInt()) }.size(120.dp), contentAlignment = Alignment.Center) { content() }

        // Switches.
        puzzle.nodes.forEachIndexed { i, n ->
            if (n is GateNode.Input) at(g.center(i)) {
                Box(Modifier.size(42.dp, 34.dp).clay(if (n.on) Power else Theme.raised, 11.dp, 4.dp), contentAlignment = Alignment.Center) {
                    Text(if (n.on) "1" else "0", style = mono(17f, if (n.on) Theme.ink else Theme.muted, Heavy))
                }
            }
        }
        // Empty boxes and sockets.
        val wanted = drag?.let { puzzle.pieces[it.first] } ?: selected?.let { puzzle.pieces[it] }
        for (s in 0 until puzzle.slots) at(g.slotPoint(s, puzzle)) {
            val fits = wanted?.let { (it == GatePiece.Not) != isBox(s) } ?: false
            val glow = hover == s || (fits && place[s] == null)
            if (isBox(s)) {
                Box(Modifier.size(BOX_W.dp, BOX_H.dp).graphicsLayer { val k = if (hover == s) 1.08f else 1f; scaleX = k; scaleY = k }.drawSlotBox(glow), contentAlignment = Alignment.Center) {
                    Text("?", style = display(18f, if (glow) Theme.lime else Theme.faint, Heavy))
                }
            } else {
                Box(Modifier.size(SOCKET.dp).graphicsLayer { val k = if (hover == s) 1.15f else 1f; scaleX = k; scaleY = k }.drawSocket(glow))
            }
        }
        // The bulb.
        at(g.bulbCenter) {
            ClayBulb(BULB.dp, lit, Modifier.graphicsLayer { scaleX = bulbScale; scaleY = bulbScale }.then(if (bulbShake != null) Modifier.shake(bulbShake, 8.dp) else Modifier))
        }
        val nd = nudge
        if (nd != null) {
            Box(Modifier.offset { IntOffset(0, ((g.trayTop - 14 - 16) * d).roundToInt()) }.size(w.dp, 32.dp), contentAlignment = Alignment.Center) {
                Text(nd, style = ui(13f, Bold, Theme.ink), modifier = Modifier.clay(Sun, 12.dp, 3.dp).padding(horizontal = 12.dp, vertical = 6.dp))
            }
        } else if (allPlaced && !lit && active) {
            Box(Modifier.offset { IntOffset(0, ((g.trayTop - 12 - 10) * d).roundToInt()) }.size(w.dp, 20.dp), contentAlignment = Alignment.Center) {
                Text("Still dark. Swap some gates.", style = ui(13f, Semibold, Theme.muted))
            }
        }
        // Tray.
        Canvas(Modifier.offset { IntOffset((16 * d).roundToInt(), ((g.trayTop + 7) * d).roundToInt()) }.size((w - 32).dp, (TRAY_H - 14).dp)) {
            val shape = continuousPath(size, 22.dp.toPx())
            drawPath(shape, Theme.surface)
            clipPath(shape) { soft(shape, Color.Black.copy(alpha = 0.35f), 4.dp.toPx(), stroke = 6.dp.toPx()) }
        }
        // Pieces.
        for (k in puzzle.pieces.indices) key(puzzle, k) {
            val pos = remember { Animatable(pieceTarget(k), Offset.VectorConverter) }
            val dragging = drag?.first == k
            val target = if (dragging) drag!!.second else pieceTarget(k)
            LaunchedEffect(target, dragging) { if (dragging) pos.snapTo(target) else pos.animateTo(target, swiftSpring(0.36, 0.66)) }
            val scale by animateFloatAsState(if (dragging) 1.15f else if (selected == k) 1.08f else 1f, swiftSpring(0.25, 0.6), label = "piece")
            val gate = puzzle.pieces[k]
            val socket = slotOf(k)?.let { !isBox(it) } ?: false
            val sz = pieceSize(k)
            Box(
                Modifier.offset { IntOffset(((pos.value.x - sz.width / 2) * d).roundToInt(), ((pos.value.y - sz.height / 2) * d).roundToInt()) }
                    .size(sz.width.dp, sz.height.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(if (selected == k) Modifier.border(3.dp, Theme.text, if (gate == GatePiece.Not) CircleShape else RoundedCornerShape(14.dp)) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                val color = GateColors.getValue(gate)
                if (gate == GatePiece.Not) {
                    ClayBall(color, (if (socket) SOCKET + 6 else 46f).dp, floor = !socket)
                    Text("NOT", style = mono(if (socket) 9.5f else 11f, Theme.ink.copy(alpha = 0.85f), Heavy))
                } else {
                    Box(Modifier.size(sz.width.dp, BOX_H.dp).clay(color, 13.dp, 5.dp).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                        Text(gate.label, style = display(if (chipW(puzzle.pieces.size) < 56) 13f else 16f, Theme.ink, Heavy), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        // One gesture layer over the board: drag a piece, or tap a piece, a spot or the tray.
        Box(Modifier.fillMaxSize().systemGestureExclusion().pointerInput(puzzle, active, place) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = down.position / d
                val k = pieceAt(start)
                var dragging = false
                var last = start
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull() ?: break
                    if (!c.pressed) break
                    last = c.position / d
                    if (k != null && active && (dragging || (last - start).getDistance() > 6)) {
                        if (!dragging) { dragging = true; haptics.tick(0.6f); selected = null }
                        drag = k to Offset(last.x, last.y - 16)
                        val hv = nearestSlot(last)
                        if (hv != hover) { hover = hv; if (hv != null) haptics.tick(0.3f) }
                        c.consume()
                    }
                }
                if (dragging && k != null) {
                    val s = hover
                    drag = null; hover = null
                    if (s != null) put(k, s)
                    else if (last.y > g.trayTop - 10 && slotOf(k) != null) unplace(k)
                    else haptics.tick(0.25f)
                } else {
                    val piece = pieceAt(start)
                    val slot = slotAt(start)
                    when {
                        piece != null -> tapPiece(piece)
                        slot != null -> { val sel = selected; if (active && sel != null) put(sel, slot) }
                        start.y > g.trayTop -> { val sel = selected; if (sel != null && slotOf(sel) != null) unplace(sel) }
                    }
                }
            }
        })
    }
}

private fun Modifier.drawSlotBox(glow: Boolean) = this.then(Modifier.drawBehindSafe { s ->
    val shape = continuousPath(s, 13.dp.toPx())
    drawPath(shape, Brush.radialGradient(listOf(Theme.ink, Theme.surface), Offset(s.width / 2, s.height * 0.3f), 50.dp.toPx()))
    val wpx = (if (glow) 2.5f else 1.5f).dp.toPx()
    drawPath(continuousPath(Size(s.width - wpx, s.height - wpx), 13.dp.toPx(), Offset(wpx / 2, wpx / 2)), if (glow) Theme.lime else Theme.lineStrong,
        style = Stroke(wpx, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
})

private fun Modifier.drawSocket(glow: Boolean) = this.then(Modifier.drawBehindSafe { s ->
    val r = s.width / 2
    drawCircle(Brush.radialGradient(listOf(Theme.ink, Theme.surface), Offset(r, s.height * 0.35f), 20.dp.toPx()), r)
    val wpx = (if (glow) 2.5f else 1.5f).dp.toPx()
    drawCircle(if (glow) Pink else Theme.lineStrong, r - wpx / 2, style = Stroke(wpx, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
})

private fun Modifier.drawBehindSafe(block: DrawScope.(Size) -> Unit) = drawBehind { block(this.size) }

private fun DrawScope.drawWires(p: GatePuzzle, g: Geo, vals: List<Boolean?>, gates: List<GatePiece?>, t: Double) {
    val d = density
    val sockAt = p.sockets.withIndex().associate { (j, n) -> n to p.boxes.size + j }
    val off = hex("4a5266")
    val round = Stroke(width = 0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun stroke(path: Path, v: Boolean?) {
        drawPath(path, Color.Black.copy(alpha = 0.45f), style = Stroke(10 * d, cap = round.cap, join = round.join))
        when (v) {
            true -> {
                soft(path, Power.copy(alpha = 0.7f), 5 * d, stroke = 9 * d)
                drawPath(path, Power, style = Stroke(5.5f * d, cap = round.cap, join = round.join))
                drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(2.5f * d, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * d, 14 * d), (-t * 46 * d).toFloat())))
            }
            false -> drawPath(path, off, style = Stroke(5.5f * d, cap = round.cap, join = round.join))
            null -> drawPath(path, Theme.lineStrong, style = Stroke(4 * d, cap = round.cap, join = round.join, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 7 * d))))
        }
    }
    fun pt(x: Float, y: Float) = Offset(x * d, y * d)
    for (i in p.nodes.indices) {
        val post = vals.getOrNull(i)
        val hasNot = sockAt[i]?.let { gates.getOrNull(it) == GatePiece.Not } ?: false
        val raw = if (hasNot) post?.let { !it } else post
        val x0 = g.center(i).x; val b = g.bottom(i, p)
        val full = Path().apply {
            moveTo(pt(x0, b).x, pt(x0, b).y)
            if (i == 0) lineTo(pt(x0, g.bulbTop).x, pt(x0, g.bulbTop).y)
            else {
                val e = g.elbow(i); val px = g.pinX(i)
                lineTo(pt(x0, e).x, pt(x0, e).y); lineTo(pt(px, e).x, pt(px, e).y); lineTo(pt(px, e + 16).x, pt(px, e + 16).y)
            }
        }
        if (sockAt[i] != null) {
            // Before the socket: the node's own value. After: flipped if NOT sits there.
            val sy = g.socketPoint(i, p).y
            stroke(Path().apply { moveTo(pt(x0, b).x, pt(x0, b).y); lineTo(pt(x0, sy).x, pt(x0, sy).y) }, raw)
            val m = PathMeasure().apply { setPath(full, false) }
            val after = Path()
            m.getSegment((sy - b) * d, m.length, after, true)
            stroke(after, post)
        } else stroke(full, post)
    }
}

@Suppress("unused") private val keepRect = Rect.Zero
@Suppress("unused") private val keepCorner = CornerRadius.Zero
