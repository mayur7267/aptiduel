package com.apticks.app.games.logic

// Light It Up: a small circuit of switches (1 or 0), empty gate boxes and
// round sockets on the wires, ending in a bulb. The tray holds the exact
// gates to use. AND and OR go in the boxes, NOT goes on a wire socket and
// flips it; an empty socket lets the signal straight through. Use every
// gate and light the bulb. Same rules as iOS (Logic/GatePuzzle.swift).
//
// Circuits grow with `level`: more boxes, more sockets, a second NOT. Each
// one is picked so only one way of placing the tray lights the bulb.

enum class GatePiece(val label: String) { And("AND"), Or("OR"), Not("NOT") }

sealed interface GateNode {
    data class Input(val on: Boolean) : GateNode
    data class Box(val l: Int, val r: Int) : GateNode
}

data class GatePuzzle(
    val nodes: List<GateNode>, // nodes[0] is the box that feeds the bulb
    val boxes: List<Int>, // slot i (< boxes.size) is the box at node boxes[i]
    val sockets: List<Int>, // slot boxes.size + j sits on the wire leaving node sockets[j]
    val pieces: List<GatePiece>, // the tray
    val solution: List<GatePiece?>, // per slot: boxes, then sockets (null = plain wire)
) {
    val slots get() = boxes.size + sockets.size

    // Each node's output after its socket (null while a box above it is empty).
    fun wires(place: List<GatePiece?>): List<Boolean?> {
        val out = MutableList<Boolean?>(nodes.size) { null }
        val box = boxes.withIndex().associate { (i, n) -> n to i }
        val sock = sockets.withIndex().associate { (j, n) -> n to boxes.size + j }
        fun visit(i: Int): Boolean? {
            var v: Boolean? = null
            when (val n = nodes[i]) {
                is GateNode.Input -> v = n.on
                is GateNode.Box -> {
                    val a = visit(n.l); val b = visit(n.r)
                    val g = place[box.getValue(i)]
                    if (a != null && b != null && g != null) v = if (g == GatePiece.And) a && b else a || b
                }
            }
            val s = sock[i]
            if (s != null && place[s] == GatePiece.Not && v != null) v = !v
            out[i] = v
            return v
        }
        visit(0)
        return out
    }

    fun lit(place: List<GatePiece?>) = wires(place)[0] == true

    // Where each node sits: x from 0 to 1; row 0 is the switches at the
    // top, the last row is the box feeding the bulb.
    data class Layout(val x: List<Float>, val row: List<Int>, val rows: Int, val parent: List<Int>, val side: List<Int>)

    fun layout(): Layout {
        val depth = IntArray(nodes.size)
        val order = mutableListOf<Int>()
        fun walk(i: Int, d: Int) {
            depth[i] = d
            val n = nodes[i]
            if (n is GateNode.Box) { walk(n.l, d + 1); walk(n.r, d + 1) } else order.add(i)
        }
        walk(0, 0)
        val deepest = boxes.maxOfOrNull { depth[it] } ?: 0
        val x = FloatArray(nodes.size)
        order.forEachIndexed { k, leaf -> x[leaf] = (k + 0.5f) / order.size }
        fun fill(i: Int): Float {
            val n = nodes[i]
            if (n is GateNode.Box) x[i] = (fill(n.l) + fill(n.r)) / 2
            return x[i]
        }
        fill(0)
        val parent = IntArray(nodes.size) { -1 }
        val side = IntArray(nodes.size)
        val row = IntArray(nodes.size)
        nodes.forEachIndexed { i, n ->
            if (n is GateNode.Box) {
                parent[n.l] = i; side[n.l] = -1; parent[n.r] = i; side[n.r] = 1
                row[i] = deepest - depth[i] + 1
            }
        }
        return Layout(x.toList(), row.toList(), deepest + 2, parent.toList(), side.toList())
    }

    // Every way to place the tray, counting the ones that light the bulb. Stops at 3.
    private fun solutions(ands: Int, nots: Int): Int {
        val b = boxes.size; val s = sockets.size
        var found = 0
        for (bm in 0 until (1 shl b)) {
            if (Integer.bitCount(bm) != ands) continue
            for (sm in 0 until (1 shl s)) {
                if (Integer.bitCount(sm) != nots) continue
                val place = (0 until b).map { if ((bm shr it) and 1 == 1) GatePiece.And else GatePiece.Or } +
                    (0 until s).map { if ((sm shr it) and 1 == 1) GatePiece.Not else null }
                if (lit(place)) { found++; if (found >= 3) return found }
            }
        }
        return found
    }

    companion object {
        data class Step(val boxes: Int, val sockets: Int, val nots: Int)
        val steps = listOf(Step(2, 0, 0), Step(2, 2, 1), Step(3, 2, 1), Step(3, 3, 1), Step(4, 3, 2), Step(4, 4, 2), Step(5, 4, 2))
        fun step(level: Int) = steps[minOf(level, steps.size - 1)]

        fun make(level: Int): GatePuzzle {
            val st = step(level)
            var attempt = 0
            while (true) {
                attempt++
                // Grow a tree of boxes, splitting a shallow loose end each time.
                class Raw(val isBox: Boolean) { var l = -1; var r = -1 }
                data class Open(val parent: Int, val left: Boolean, val depth: Int)
                val raw = mutableListOf(Raw(true))
                val open = mutableListOf(Open(0, true, 1), Open(0, false, 1))
                fun attach(o: Open, child: Int) { if (o.left) raw[o.parent].l = child else raw[o.parent].r = child }
                for (k in 1 until st.boxes) {
                    val shallow = open.minOf { it.depth }
                    val ok = open.filter { it.depth <= 2 && (it.depth == shallow || Dice.nextDouble() < 0.35) }
                    val o = (ok.ifEmpty { open.filter { it.depth <= 2 } }).random(Dice)
                    open.remove(o)
                    raw.add(Raw(true))
                    attach(o, raw.size - 1)
                    open += listOf(Open(raw.size - 1, true, o.depth + 1), Open(raw.size - 1, false, o.depth + 1))
                }
                for (o in open) { raw.add(Raw(false)); attach(o, raw.size - 1) }
                val nodes: List<GateNode> = raw.map { if (it.isBox) GateNode.Box(it.l, it.r) else GateNode.Input(Dice.nextDouble() < 0.5) }
                val ins = nodes.filterIsInstance<GateNode.Input>().map { it.on }
                if (ins.all { it == ins[0] }) continue // all 1s or all 0s is no puzzle
                val boxes = raw.indices.filter { raw[it].isBox }
                val sockets = nodes.indices.shuffled(Dice).take(st.sockets).sorted()
                val gates = if (st.boxes == 2) listOf(GatePiece.And, GatePiece.Or).shuffled(Dice) else boxes.map { if (Dice.nextDouble() < 0.5) GatePiece.And else GatePiece.Or }
                if (GatePiece.And !in gates || GatePiece.Or !in gates) continue
                val notAt = (0 until st.sockets).shuffled(Dice).take(st.nots).toSet()
                val solution: List<GatePiece?> = gates + (0 until st.sockets).map { if (it in notAt) GatePiece.Not else null }
                val p = GatePuzzle(nodes, boxes, sockets, emptyList(), solution)
                if (!p.lit(solution)) continue
                val ands = gates.count { it == GatePiece.And }
                val count = p.solutions(ands, st.nots)
                // Lit must mean every gate is in: no way to light it with a NOT left over.
                val fewer = (0 until st.nots).any { p.solutions(ands, it) > 0 }
                if (!fewer && (count == 1 || (attempt > 400 && count <= 2))) return p.copy(pieces = solution.filterNotNull().shuffled(Dice))
            }
        }
    }
}
