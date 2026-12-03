import Foundation

// Light It Up: a small circuit of switches (1 or 0), empty gate boxes and
// round sockets on the wires, ending in a bulb. The tray holds the exact
// gates to use. AND and OR go in the boxes, NOT goes on a wire socket and
// flips it; an empty socket lets the signal straight through. Use every
// gate and light the bulb. Same rules as the web app (lib/games/gates.ts).
//
// Circuits grow with `level`: more boxes, more sockets, a second NOT. Each
// one is picked so only one way of placing the tray lights the bulb.

nonisolated enum GatePiece: String, Sendable, Equatable {
    case and = "AND", or = "OR", not = "NOT"
}

nonisolated enum GateNode: Sendable, Equatable {
    case input(Bool)
    case box(l: Int, r: Int)
}

nonisolated struct GatePuzzle: Sendable, Equatable {
    let nodes: [GateNode] // nodes[0] is the box that feeds the bulb
    let boxes: [Int] // slot i (< boxes.count) is the box at node boxes[i]
    let sockets: [Int] // slot boxes.count + j sits on the wire leaving node sockets[j]
    var pieces: [GatePiece] // the tray
    let solution: [GatePiece?] // per slot: boxes, then sockets (nil = plain wire)

    var slots: Int { boxes.count + sockets.count }

    struct Step { let boxes, sockets, nots: Int }
    static let steps = [Step(boxes: 2, sockets: 0, nots: 0), Step(boxes: 2, sockets: 2, nots: 1), Step(boxes: 3, sockets: 2, nots: 1),
                        Step(boxes: 3, sockets: 3, nots: 1), Step(boxes: 4, sockets: 3, nots: 2), Step(boxes: 4, sockets: 4, nots: 2),
                        Step(boxes: 5, sockets: 4, nots: 2)]
    static func step(_ level: Int) -> Step { steps[min(level, steps.count - 1)] }

    // Each node's output after its socket (nil while a box above it is empty).
    // The bulb is lit when wires[0] is true.
    func wires(_ place: [GatePiece?]) -> [Bool?] {
        var out = [Bool?](repeating: nil, count: nodes.count)
        let box = Dictionary(uniqueKeysWithValues: boxes.enumerated().map { ($1, $0) })
        let sock = Dictionary(uniqueKeysWithValues: sockets.enumerated().map { ($1, boxes.count + $0) })
        func visit(_ i: Int) -> Bool? {
            var v: Bool?
            switch nodes[i] {
            case let .input(b): v = b
            case let .box(l, r):
                let a = visit(l), b = visit(r)
                if let a, let b, let g = place[box[i]!] { v = g == .and ? a && b : a || b }
            }
            if let s = sock[i], place[s] == .not, let x = v { v = !x }
            out[i] = v
            return v
        }
        _ = visit(0)
        return out
    }

    func lit(_ place: [GatePiece?]) -> Bool { wires(place)[0] == true }

    // Where each node sits: x from 0 to 1; row 0 is the switches at the
    // top, the last row is the box feeding the bulb.
    struct Layout { var x: [CGFloat]; var row: [Int]; var rows: Int; var parent: [Int]; var side: [Int] }

    func layout() -> Layout {
        var depth = [Int](repeating: 0, count: nodes.count)
        var order: [Int] = []
        func walk(_ i: Int, _ d: Int) {
            depth[i] = d
            if case let .box(l, r) = nodes[i] { walk(l, d + 1); walk(r, d + 1) } else { order.append(i) }
        }
        walk(0, 0)
        let deepest = boxes.map { depth[$0] }.max() ?? 0
        var x = [CGFloat](repeating: 0, count: nodes.count)
        for (k, leaf) in order.enumerated() { x[leaf] = (CGFloat(k) + 0.5) / CGFloat(order.count) }
        func fill(_ i: Int) -> CGFloat {
            if case let .box(l, r) = nodes[i] { x[i] = (fill(l) + fill(r)) / 2 }
            return x[i]
        }
        _ = fill(0)
        var parent = [Int](repeating: -1, count: nodes.count), side = [Int](repeating: 0, count: nodes.count)
        var row = [Int](repeating: 0, count: nodes.count)
        for (i, n) in nodes.enumerated() {
            if case let .box(l, r) = n {
                parent[l] = i; side[l] = -1; parent[r] = i; side[r] = 1
                row[i] = deepest - depth[i] + 1
            }
        }
        return Layout(x: x, row: row, rows: deepest + 2, parent: parent, side: side)
    }

    // Every way to place the tray, counting the ones that light the bulb. Stops at 3.
    private func solutions(ands: Int, nots: Int) -> Int {
        let b = boxes.count, s = sockets.count
        var found = 0
        for bm in 0..<(1 << b) where bm.nonzeroBitCount == ands {
            for sm in 0..<(1 << s) where sm.nonzeroBitCount == nots {
                let place: [GatePiece?] = (0..<b).map { (bm >> $0) & 1 == 1 ? .and : .or } + (0..<s).map { (sm >> $0) & 1 == 1 ? .not : nil }
                if lit(place) { found += 1; if found >= 3 { return found } }
            }
        }
        return found
    }

    static func make(level: Int) -> GatePuzzle {
        let st = step(level)
        var attempt = 0
        while true {
            attempt += 1
            // Grow a tree of boxes, splitting a shallow loose end each time.
            struct Raw { var isBox: Bool; var l = -1, r = -1 }
            struct Open: Equatable { let parent: Int; let left: Bool; let depth: Int }
            var raw = [Raw(isBox: true)]
            var open = [Open(parent: 0, left: true, depth: 1), Open(parent: 0, left: false, depth: 1)]
            func attach(_ o: Open, _ child: Int) { if o.left { raw[o.parent].l = child } else { raw[o.parent].r = child } }
            for _ in 1..<st.boxes {
                let shallow = open.map(\.depth).min()!
                let ok = open.filter { $0.depth <= 2 && ($0.depth == shallow || Double.random(in: 0..<1, using: &dice) < 0.35) }
                let o = (ok.isEmpty ? open.filter { $0.depth <= 2 } : ok).randomElement(using: &dice)!
                open.removeAll { $0 == o }
                raw.append(Raw(isBox: true))
                attach(o, raw.count - 1)
                open += [Open(parent: raw.count - 1, left: true, depth: o.depth + 1), Open(parent: raw.count - 1, left: false, depth: o.depth + 1)]
            }
            for o in open { raw.append(Raw(isBox: false)); attach(o, raw.count - 1) }
            let nodes: [GateNode] = raw.map { $0.isBox ? .box(l: $0.l, r: $0.r) : .input(Bool.random(using: &dice)) }
            let ins = nodes.compactMap { if case let .input(v) = $0 { v } else { nil } }
            if ins.allSatisfy({ $0 == ins[0] }) { continue } // all 1s or all 0s is no puzzle
            let boxes = raw.indices.filter { raw[$0].isBox }
            let sockets = Array(Array(nodes.indices).shuffled(using: &dice).prefix(st.sockets)).sorted()
            let gates: [GatePiece] = st.boxes == 2 ? [.and, .or].shuffled(using: &dice) : boxes.map { _ in Bool.random(using: &dice) ? .and : .or }
            if !gates.contains(.and) || !gates.contains(.or) { continue }
            let notAt = Set(Array(0..<st.sockets).shuffled(using: &dice).prefix(st.nots))
            let solution: [GatePiece?] = gates.map { $0 } + (0..<st.sockets).map { notAt.contains($0) ? .not : nil }
            var p = GatePuzzle(nodes: nodes, boxes: boxes, sockets: sockets, pieces: [], solution: solution)
            if !p.lit(solution) { continue }
            let ands = gates.filter { $0 == .and }.count
            let count = p.solutions(ands: ands, nots: st.nots)
            // Lit must mean every gate is in: no way to light it with a NOT left over.
            let fewer = (0..<st.nots).contains { p.solutions(ands: ands, nots: $0) > 0 }
            if !fewer && (count == 1 || (attempt > 400 && count <= 2)) {
                p.pieces = solution.compactMap { $0 }.shuffled(using: &dice)
                return p
            }
        }
    }
}
