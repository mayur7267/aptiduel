import DesignSystem
import SwiftUI
import UIKit

// A gate circuit to solve: switches (1 or 0) at the top, empty boxes for
// AND / OR, round wire sockets for NOT, and a bulb. Drag gates from the
// tray (or tap a gate, then a spot). Wires glow live as 1s flow through.
// The parent owns `place` (slot -> tray piece) and decides what lit or
// all-placed-but-dark means. Same board as the web app (gate-board.tsx).
struct GateBoard: View {
    let puzzle: GatePuzzle
    @Binding var place: [Int?]
    var active: Bool
    var maxGap: CGFloat = 112
    var bulbShake: CGFloat = 0

    private struct Drag: Equatable {
        let piece: Int
        var point: CGPoint
    }

    @State private var selected: Int?
    @State private var drag: Drag?
    @State private var hover: Int?
    @State private var nudge: String?

    static let colors: [GatePiece: Color] = [.and: Theme.cyan, .or: Theme.orange, .not: Color(hex: "ff8ad1")]
    static let power = Color(hex: "ffd84a")

    private var gates: [GatePiece?] { place.map { $0.map { puzzle.pieces[$0] } } }
    private var values: [Bool?] { puzzle.wires(gates) }
    private var lit: Bool { values.first == true }
    private var allPlaced: Bool { puzzle.pieces.indices.allSatisfy { place.contains($0) } }
    private func slotOf(_ piece: Int) -> Int? { place.firstIndex(of: piece) }
    private func isBox(_ slot: Int) -> Bool { slot < puzzle.boxes.count }

    var body: some View { board(puzzle) }

    private struct Geo {
        let w, h, top, gap, trayTop: CGFloat
        let lay: GatePuzzle.Layout
        static let boxW: CGFloat = 66, boxH: CGFloat = 42, socket: CGFloat = 32, bulb: CGFloat = 92

        func x(_ f: CGFloat) -> CGFloat { 28 + f * (w - 56) }
        func y(_ row: Int) -> CGFloat { top + CGFloat(row) * gap }
        func center(_ i: Int) -> CGPoint { CGPoint(x: x(lay.x[i]), y: y(lay.row[i])) }
        func bottom(_ i: Int, _ p: GatePuzzle) -> CGFloat {
            if case .input = p.nodes[i] { return center(i).y + 17 }
            return center(i).y + Self.boxH / 2
        }
        var bulbCenter: CGPoint { CGPoint(x: x(lay.x[0]), y: y(lay.rows - 1) + Self.boxH / 2 + 60 + Self.bulb * 0.3) }
        var bulbTop: CGFloat { bulbCenter.y - Self.bulb * 0.36 }
        // Where the wire from `child` turns towards its parent's pin.
        func elbow(_ child: Int) -> CGFloat { y(lay.row[lay.parent[child]]) - Self.boxH / 2 - 16 }
        func pinX(_ child: Int) -> CGFloat { center(lay.parent[child]).x + CGFloat(lay.side[child]) * Self.boxW * 0.26 }
        func socketPoint(_ node: Int, _ p: GatePuzzle) -> CGPoint {
            let x0 = center(node).x, b = bottom(node, p)
            let end = node == 0 ? bulbTop : elbow(node)
            return CGPoint(x: x0, y: (b + end) / 2)
        }
        func slotPoint(_ slot: Int, _ p: GatePuzzle) -> CGPoint {
            slot < p.boxes.count ? center(p.boxes[slot]) : socketPoint(p.sockets[slot - p.boxes.count], p)
        }
    }

    private static let trayH: CGFloat = 90

    private func board(_ p: GatePuzzle) -> some View {
        GeometryReader { proxy in
            let w = proxy.size.width, h = proxy.size.height
            let lay = p.layout()
            let top: CGFloat = 26
            let room = h - Self.trayH - top - Geo.boxH / 2 - 60 - Geo.bulb * 0.75
            let gap = min(maxGap, room / CGFloat(max(1, lay.rows - 1)))
            let g = Geo(w: w, h: h, top: top, gap: gap, trayTop: h - Self.trayH, lay: lay)
            ZStack {
                wiresLayer(p, g)
                // Switches.
                ForEach(p.nodes.indices, id: \.self) { i in
                    if case let .input(v) = p.nodes[i] {
                        Text(v ? "1" : "0")
                            .font(.mono(17, .heavy)).foregroundStyle(v ? Theme.ink : Theme.muted)
                            .frame(width: 42, height: 34)
                            .clay(v ? Self.power : Theme.raised, radius: 11, depth: 4)
                            .shadow(color: v ? Self.power.opacity(0.55) : .clear, radius: 10)
                            .position(g.center(i))
                            .accessibilityLabel("Switch \(v ? "on, 1" : "off, 0")")
                    }
                }
                // Empty boxes and sockets.
                ForEach(0..<p.slots, id: \.self) { s in
                    slotView(s, p).position(g.slotPoint(s, p)).onTapGesture { tapSlot(s) }
                }
                // The bulb.
                ClayBulb(size: Geo.bulb, lit: lit)
                    .scaleEffect(lit ? 1.12 : 1)
                    .animation(.spring(response: 0.35, dampingFraction: 0.45), value: lit)
                    .modifier(ShakeEffect(travel: 8, animatableData: bulbShake))
                    .position(g.bulbCenter)
                    .accessibilityLabel(lit ? "Bulb lit" : "Bulb dark")
                if let nudge {
                    Text(nudge).font(.ui(13, .bold)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 12).padding(.vertical, 6)
                        .clay(Color(hex: "ffd66b"), radius: 12, depth: 3)
                        .position(x: w / 2, y: g.trayTop - 14)
                        .transition(.scale.combined(with: .opacity))
                } else if allPlaced && !lit && active {
                    Text("Still dark. Swap some gates.").font(.ui(13, .semibold)).foregroundStyle(Theme.muted)
                        .position(x: w / 2, y: g.trayTop - 12)
                }
                // Tray.
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .fill(Theme.surface)
                    .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(Color.black.opacity(0.35), lineWidth: 6).blur(radius: 4)
                        .mask(RoundedRectangle(cornerRadius: 22, style: .continuous)))
                    .frame(width: w - 32, height: Self.trayH - 14)
                    .position(x: w / 2, y: g.trayTop + Self.trayH / 2)
                    .onTapGesture { if let sel = selected, slotOf(sel) != nil { unplace(sel) } }
                ForEach(p.pieces.indices, id: \.self) { k in
                    let dragging = drag?.piece == k
                    let slot = slotOf(k)
                    pieceView(p.pieces[k], socket: slot.map { !isBox($0) } ?? false, count: p.pieces.count, w: w)
                        .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(Theme.text, lineWidth: selected == k ? 3 : 0).padding(-5))
                        .scaleEffect(dragging ? 1.15 : selected == k ? 1.08 : 1)
                        .position(dragging ? drag!.point : slot.map { g.slotPoint($0, p) } ?? trayPoint(k, p.pieces.count, g))
                        .zIndex(dragging ? 10 : 2)
                        .animation(dragging ? nil : .spring(response: 0.36, dampingFraction: 0.66), value: place)
                        .animation(.spring(response: 0.25, dampingFraction: 0.6), value: selected)
                        .gesture(dragGesture(k, p, g))
                        .onTapGesture { tapPiece(k) }
                        .accessibilityLabel("\(p.pieces[k].rawValue) gate")
                        .accessibilityAddTraits(.isButton)
                }
            }
            .coordinateSpace(.named("circuit"))
        }
        .padding(.bottom, 6)
    }

    private func chipW(_ count: Int, _ w: CGFloat) -> CGFloat { min(66, (w - 48) / CGFloat(count) - 8) }

    private func trayPoint(_ k: Int, _ count: Int, _ g: Geo) -> CGPoint {
        let slot = (g.w - 48) / CGFloat(count)
        return CGPoint(x: 24 + slot * (CGFloat(k) + 0.5), y: g.trayTop + Self.trayH / 2)
    }

    @ViewBuilder
    private func pieceView(_ gate: GatePiece, socket: Bool, count: Int, w: CGFloat) -> some View {
        let color = Self.colors[gate]!
        if gate == .not {
            ZStack {
                ClayBall(color: color, size: socket ? Geo.socket + 6 : 46, floor: !socket)
                Text("NOT").font(.mono(socket ? 9.5 : 11, .heavy)).foregroundStyle(Theme.ink.opacity(0.85))
            }
            .frame(width: socket ? Geo.socket + 6 : 50, height: socket ? Geo.socket + 6 : 50)
            .contentShape(Circle())
        } else {
            Text(gate.rawValue)
                .font(.display(chipW(count, w) < 56 ? 13 : 16, .heavy)).foregroundStyle(Theme.ink)
                .lineLimit(1).minimumScaleFactor(0.6)
                .padding(.horizontal, 3)
                .frame(width: chipW(count, w), height: Geo.boxH)
                .clay(color, radius: 13, depth: 5)
                .contentShape(Rectangle())
        }
    }

    @ViewBuilder
    private func slotView(_ s: Int, _ p: GatePuzzle) -> some View {
        let wanted = drag.map { p.pieces[$0.piece] } ?? selected.map { p.pieces[$0] }
        let fits = wanted.map { ($0 == .not) != isBox(s) } ?? false
        let glow = hover == s || (fits && place[s] == nil)
        if isBox(s) {
            RoundedRectangle(cornerRadius: 13, style: .continuous)
                .fill(RadialGradient(colors: [Theme.ink, Theme.surface], center: UnitPoint(x: 0.5, y: 0.3), startRadius: 0, endRadius: 50))
                .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous)
                    .strokeBorder(glow ? Theme.lime : Theme.lineStrong, style: StrokeStyle(lineWidth: glow ? 2.5 : 1.5, dash: [5, 4])))
                .overlay(Text("?").font(.display(18, .heavy)).foregroundStyle(glow ? Theme.lime : Theme.faint))
                .frame(width: Geo.boxW, height: Geo.boxH)
                .scaleEffect(hover == s ? 1.08 : 1)
                .accessibilityLabel("Gate box")
        } else {
            Circle()
                .fill(RadialGradient(colors: [Theme.ink, Theme.surface], center: UnitPoint(x: 0.5, y: 0.35), startRadius: 0, endRadius: 20))
                .overlay(Circle().strokeBorder(glow ? Color(hex: "ff8ad1") : Theme.lineStrong, style: StrokeStyle(lineWidth: glow ? 2.5 : 1.5, dash: [4, 3])))
                .frame(width: Geo.socket, height: Geo.socket)
                .scaleEffect(hover == s ? 1.15 : 1)
                .accessibilityLabel("Wire socket")
        }
    }

    // Wires: dark when 0, glowing with flowing current when 1, dashed while unknown.
    private func wiresLayer(_ p: GatePuzzle, _ g: Geo) -> some View {
        let vals = values
        let sockAt = Dictionary(uniqueKeysWithValues: p.sockets.enumerated().map { ($1, p.boxes.count + $0) })
        let gates = gates, power = Self.power, off = Color(hex: "4a5266"), unknown = Theme.lineStrong
        let lengths = p.nodes.indices.map { pathLength($0, g, p) }
        return TimelineView(.animation(paused: !values.contains(true))) { tl in
            Canvas { c, _ in
                let t = tl.date.timeIntervalSinceReferenceDate
                func stroke(_ path: Path, _ v: Bool?) {
                    c.stroke(path, with: .color(.black.opacity(0.45)), style: StrokeStyle(lineWidth: 10, lineCap: .round, lineJoin: .round))
                    switch v {
                    case .some(true):
                        var glow = c
                        glow.addFilter(.blur(radius: 5))
                        glow.stroke(path, with: .color(power.opacity(0.7)), style: StrokeStyle(lineWidth: 9, lineCap: .round, lineJoin: .round))
                        c.stroke(path, with: .color(power), style: StrokeStyle(lineWidth: 5.5, lineCap: .round, lineJoin: .round))
                        c.stroke(path, with: .color(.white.opacity(0.85)),
                                 style: StrokeStyle(lineWidth: 2.5, lineCap: .round, dash: [3, 14], dashPhase: CGFloat(-t * 46)))
                    case .some(false):
                        c.stroke(path, with: .color(off), style: StrokeStyle(lineWidth: 5.5, lineCap: .round, lineJoin: .round))
                    case .none:
                        c.stroke(path, with: .color(unknown), style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round, dash: [6, 7]))
                    }
                }
                for i in p.nodes.indices {
                    let post = vals.indices.contains(i) ? vals[i] : nil
                    let hasNot = sockAt[i].map { gates.indices.contains($0) && gates[$0] == .not } ?? false
                    let raw: Bool? = hasNot ? post.map { !$0 } : post
                    let x0 = g.center(i).x, b = g.bottom(i, p)
                    var full = Path()
                    full.move(to: CGPoint(x: x0, y: b))
                    if i == 0 {
                        full.addLine(to: CGPoint(x: x0, y: g.bulbTop))
                    } else {
                        let e = g.elbow(i), px = g.pinX(i)
                        full.addLine(to: CGPoint(x: x0, y: e))
                        full.addLine(to: CGPoint(x: px, y: e))
                        full.addLine(to: CGPoint(x: px, y: e + 16))
                    }
                    if sockAt[i] != nil {
                        // Before the socket: the node's own value. After: flipped if NOT sits there.
                        let sy = g.socketPoint(i, p).y
                        var before = Path()
                        before.move(to: CGPoint(x: x0, y: b))
                        before.addLine(to: CGPoint(x: x0, y: sy))
                        stroke(before, raw)
                        var after = full
                        after = after.trimmedPath(from: (sy - b) / max(1, lengths[i]), to: 1)
                        stroke(after, post)
                    } else {
                        stroke(full, post)
                    }
                }
            }
        }
        .allowsHitTesting(false)
    }

    private func pathLength(_ i: Int, _ g: Geo, _ p: GatePuzzle) -> CGFloat {
        let b = g.bottom(i, p)
        if i == 0 { return g.bulbTop - b }
        return (g.elbow(i) - b) + abs(g.pinX(i) - g.center(i).x) + 16
    }

    // MARK: Interaction

    private func nearestSlot(_ pt: CGPoint, _ p: GatePuzzle, _ g: Geo) -> Int? {
        let best = (0..<p.slots).min { dist(g.slotPoint($0, p), pt) < dist(g.slotPoint($1, p), pt) }
        return best.flatMap { dist(g.slotPoint($0, p), pt) < 46 ? $0 : nil }
    }

    private func dragGesture(_ k: Int, _ p: GatePuzzle, _ g: Geo) -> some Gesture {
        DragGesture(minimumDistance: 6, coordinateSpace: .named("circuit"))
            .onChanged { v in
                guard active else { return }
                if drag == nil { Haptics.shared.tick(0.6); selected = nil }
                drag = Drag(piece: k, point: CGPoint(x: v.location.x, y: v.location.y - 16))
                let h = nearestSlot(v.location, p, g)
                if h != hover { hover = h; if h != nil { Haptics.shared.tick(0.3) } }
            }
            .onEnded { v in
                defer { drag = nil; hover = nil }
                guard active else { return }
                if let s = hover {
                    put(k, s)
                } else if v.location.y > g.trayTop - 10, slotOf(k) != nil {
                    unplace(k)
                } else {
                    Haptics.shared.tick(0.25)
                }
            }
    }

    private func tapPiece(_ k: Int) {
        guard active else { return }
        if let sel = selected, sel != k, let s = slotOf(k) { put(sel, s); return }
        if slotOf(k) != nil && selected == nil { unplace(k); return }
        withAnimation { selected = selected == k ? nil : k }
        Haptics.shared.tick(0.5)
    }

    private func tapSlot(_ s: Int) {
        guard active, let sel = selected else { return }
        put(sel, s)
    }

    private func put(_ k: Int, _ s: Int) {
        let gate = puzzle.pieces[k]
        guard (gate == .not) != isBox(s) else {
            say(gate == .not ? "NOT goes on a round socket ⚪️" : "\(gate.rawValue) goes in a box 🔲")
            UINotificationFeedbackGenerator().notificationOccurred(.warning)
            selected = nil
            return
        }
        var next = place
        let from = next.firstIndex(of: k)
        if let from { next[from] = next[s] } // swap with whatever was there
        next[s] = k
        place = next
        selected = nil
        Haptics.shared.tick(0.85)
    }

    private func unplace(_ k: Int) {
        guard let s = slotOf(k) else { return }
        place[s] = nil
        selected = nil
        Haptics.shared.tick(0.4)
    }

    private func say(_ text: String) {
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { nudge = text }
        Task {
            try? await Task.sleep(for: .seconds(1.6))
            withAnimation { if nudge == text { nudge = nil } }
        }
    }

    private func dist(_ a: CGPoint, _ b: CGPoint) -> CGFloat { hypot(a.x - b.x, a.y - b.y) }
}
