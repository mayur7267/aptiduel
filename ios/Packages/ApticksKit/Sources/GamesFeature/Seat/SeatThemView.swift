import AppCore
import DesignSystem
import Tiko
import SwiftUI
import UIKit

// Seat Them: a 2-minute run of round-table puzzles. Tables grow from 4
// friends to 10 and the clues get trickier each time. Drag friends (or
// tap one, then a seat) until every clue turns green. Clues check
// themselves live; holding someone seated shows their left and right
// seats, facing the centre. One hint per run, and Tiko's score to beat.
public struct SeatThemView: View {
    @Environment(AppRouter.self) private var router

    static let runTime = RunLength.seconds(120)
    static let sizes = [4, 5, 6, 7, 8, 9, 10]
    static func size(_ round: Int) -> Int { sizes[min(round, sizes.count - 1)] }

    enum Phase { case intro, playing, cleared, over }

    private struct Drag: Equatable {
        let person: Int
        var point: CGPoint
    }

    @State private var phase = Phase.intro
    @State private var round = 0
    @State private var puzzle: SeatPuzzle?
    @State private var upcoming: SeatPuzzle?
    @State private var seatOf: [Int?] = []
    @State private var selected: Int?
    @State private var drag: Drag?
    @State private var hover: Int?
    @State private var runStart = Date()
    @State private var hints = 1
    @State private var cleared = 0
    @State private var biggest = 0
    @State private var confetti = 0
    @State private var newBest = false
    @State private var lastWarn = -1
    @State private var tiko = 3
    @State private var tikoLine = ""
    @State private var toast: String?

    static let colors: [Color] = [Theme.lime, Theme.violet, Theme.orange, Theme.cyan, Color(hex: "ff8ad1"), Color(hex: "ffd66b"),
                                  Color(hex: "6ea8ff"), Color(hex: "7ef0b5"), Color(hex: "e2b6ff"), Color(hex: "d9b38c")]

    public init() {}

    private var n: Int { puzzle?.seats ?? Self.size(round) }
    private var statuses: [Bool?] { puzzle?.clues.map { $0.check(seatOf, seats: n) } ?? [] }
    private func left(_ now: Date) -> Double { max(0, Self.runTime - now.timeIntervalSince(runStart)) }

    public var body: some View {
        VStack(spacing: 12) {
            GameTopBar(title: "Seat Them", onClose: { router.close() }) {
                TimelineView(.periodic(from: .now, by: 0.25)) { tl in
                    RunClock(seconds: phase == .intro ? Self.runTime : phase == .over ? 0 : left(tl.date), live: phase == .playing)
                }
            }
            HStack(spacing: 8) {
                Text("TABLE \(round + 1)").font(.mono(12, .heavy)).foregroundStyle(Theme.ink)
                    .padding(.horizontal, 8).padding(.vertical, 4)
                    .clay(Theme.lime, radius: 8, depth: 3, gloss: false)
                VStack(alignment: .leading, spacing: 1) {
                    Text("\(n) FRIENDS").font(.mono(10)).tracking(1).foregroundStyle(Theme.faint)
                    Text("CLEARED \(cleared)").font(.mono(11, .heavy)).foregroundStyle(Theme.text)
                }
                RivalChip(tiko: tiko, you: cleared)
                Spacer(minLength: 0)
                Button(action: hint) {
                    Label(hints > 0 ? "Hint" : "No hints", systemImage: "lightbulb.fill").font(.ui(13, .bold))
                }
                .buttonStyle(ClayButtonStyle(color: Theme.raised, foreground: hints > 0 ? Color(hex: "ffd66b") : Theme.faint,
                                             radius: 12, height: 34, fullWidth: false, size: 13))
                .disabled(hints == 0 || phase != .playing)
            }
            .padding(.horizontal, 16)
            if puzzle != nil {
                clues
                board
            } else {
                Spacer()
            }
        }
        .padding(.top, 8)
        .overlay { ConfettiBurst(trigger: confetti, count: 50, power: 1.1).frame(width: 2, height: 2).position(x: 200, y: 380) }
        .overlay { if phase == .cleared { clearedBanner.transition(.scale(scale: 0.5).combined(with: .opacity)) } }
        .overlay(alignment: .top) {
            if let toast { RunToast(text: toast).padding(.top, 96).transition(.move(edge: .top).combined(with: .opacity)) }
        }
        .overlay { if phase == .intro { intro.transition(.opacity) } }
        .overlay { if phase == .over { overCard.transition(.opacity) } }
        .task { await prepare() }
        .task(id: phase == .playing) { await runClock() }
        .onChange(of: statuses) { old, new in
            guard phase == .playing, old.count == new.count else { return }
            if zip(old, new).contains(where: { $0 != false && $1 == false }) { UINotificationFeedbackGenerator().notificationOccurred(.warning) }
            else if zip(old, new).contains(where: { $0 != true && $1 == true }) { Haptics.shared.tick(0.7) }
        }
    }

    // MARK: Clues

    private var clues: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 7) {
                ForEach(Array((puzzle?.clues ?? []).enumerated()), id: \.offset) { i, clue in
                    let s = i < statuses.count ? statuses[i] : nil
                    HStack(alignment: .top, spacing: 10) {
                        ZStack {
                            Circle().fill(s == true ? Theme.lime : s == false ? Theme.red : .clear)
                            Circle().strokeBorder(s == true ? Theme.lime : s == false ? Theme.red : Theme.lineStrong, lineWidth: 1.5)
                            Image(systemName: s == true ? "checkmark" : s == false ? "xmark" : "")
                                .font(.system(size: 10, weight: .black)).foregroundStyle(Theme.ink)
                        }
                        .frame(width: 20, height: 20)
                        .scaleEffect(s == nil ? 1 : 1.1)
                        .animation(.spring(response: 0.3, dampingFraction: 0.45), value: s)
                        clueText(clue.text(puzzle!.people))
                            .font(.ui(n >= 8 ? 13 : 14, .semibold))
                            .foregroundStyle(s == true ? Theme.muted : Theme.text)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .scrollBounceBehavior(.basedOnSize)
        .frame(maxHeight: n >= 8 ? 230 : 190)
        .fixedSize(horizontal: false, vertical: true)
        .chunky(Theme.surface, radius: 18, border: Theme.line)
        .padding(.horizontal, 16)
        .id(round)
    }

    // Names in each person's colour.
    private func clueText(_ s: String) -> Text {
        var out = Text("")
        for (i, word) in s.split(separator: " ").enumerated() {
            let piece = (i == 0 ? "" : " ") + word
            let core = word.trimmingCharacters(in: .punctuationCharacters)
            if let p = puzzle?.people.first(where: { $0.name == core }) {
                out = out + Text(piece).bold().foregroundColor(Self.colors[p.id % Self.colors.count])
            } else {
                out = out + Text(piece)
            }
        }
        return out
    }

    // MARK: Board

    private var token: CGFloat { n <= 6 ? 50 : n <= 8 ? 42 : 36 }
    private var perRow: Int { n <= 6 ? n : (n + 1) / 2 }
    private var trayH: CGFloat { n <= 6 ? 104 : 150 }

    private var board: some View {
        GeometryReader { geo in
            let w = geo.size.width, h = geo.size.height
            let tableH = h - trayH
            let center = CGPoint(x: w / 2, y: tableH / 2 + 4)
            let ring = min(w * 0.38, tableH * 0.42)
            let table = ring - token * 0.95
            ZStack {
                let wood = Color(hex: "b9773f")
                Circle().fill(wood.darker).frame(width: table * 2, height: table * 2).offset(y: 9).position(center)
                    .shadow(color: .black.opacity(0.45), radius: 14, y: 14)
                Circle().fill(RadialGradient(colors: [wood.mix(.white, 0.32), wood, wood.mix(.black, 0.22)],
                                             center: UnitPoint(x: 0.4, y: 0.3), startRadius: 0, endRadius: table * 1.2))
                    .frame(width: table * 2, height: table * 2)
                    .overlay(Circle().stroke(Color.white.opacity(0.18), lineWidth: 2).padding(table * 0.16))
                    .overlay(Circle().stroke(Color.black.opacity(0.25), lineWidth: 6).blur(radius: 4).mask(Circle()))
                    .position(center)
                VStack(spacing: 4) {
                    Text("☕️ 🍪").font(.system(size: n >= 8 ? 18 : 22))
                    Text("FACING\nCENTRE").font(.mono(10, .heavy)).multilineTextAlignment(.center).foregroundStyle(Color(hex: "f3d9bd"))
                }
                .position(center)
                ForEach(0..<n, id: \.self) { s in
                    let p = seatPoint(s, center, ring)
                    let lit = hover == s
                    Circle()
                        .fill(RadialGradient(colors: [Theme.ink.opacity(0.85), lit ? Theme.lime.opacity(0.3) : Theme.surface],
                                             center: UnitPoint(x: 0.5, y: 0.35), startRadius: 0, endRadius: token * 0.7))
                        .overlay(Circle().strokeBorder(lit ? Theme.lime : Color.white.opacity(0.08), lineWidth: lit ? 3 : 1.5))
                        .frame(width: token + 8, height: token + 8)
                        .scaleEffect(lit || selected != nil ? 1.06 : 1)
                        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: lit)
                        .position(p)
                        .onTapGesture { tapSeat(s) }
                        .accessibilityElement()
                        .accessibilityLabel("Seat \(s + 1)")
                        .accessibilityAddTraits(.isButton)
                    if let tag = sideTag(s) {
                        Text(tag).font(.display(11, .heavy)).foregroundStyle(Theme.ink)
                            .frame(width: 22, height: 22)
                            .background(Circle().fill(Color(hex: "ffd66b")))
                            .overlay(Circle().strokeBorder(Theme.ink, lineWidth: 2))
                            .position(x: p.x + (p.x - center.x) * 0.36, y: p.y + (p.y - center.y) * 0.36)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Theme.surface)
                    .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Theme.line, style: StrokeStyle(lineWidth: 1.5, dash: [6, 5])))
                    .frame(width: w - 32, height: trayH - 12)
                    .position(x: w / 2, y: tableH + trayH / 2)
                    .onTapGesture { if let sel = selected, seatOf[sel] != nil { unseat(sel) } }
                if seatOf.allSatisfy({ $0 != nil }) && phase == .playing {
                    Text("Everyone's seated. Fix the red clues.").font(.ui(13, .semibold)).foregroundStyle(Theme.muted)
                        .position(x: w / 2, y: tableH + trayH / 2)
                }
                ForEach(puzzle?.people ?? []) { person in
                    let dragging = drag?.person == person.id
                    personView(person)
                        .scaleEffect(dragging ? 1.18 : selected == person.id ? 1.12 : 1)
                        .position(dragging ? drag!.point : place(person.id, center: center, ring: ring, w: w, trayTop: tableH))
                        .zIndex(dragging ? 10 : selected == person.id ? 5 : 1)
                        .animation(dragging ? nil : .spring(response: 0.38, dampingFraction: 0.68), value: seatOf)
                        .animation(.spring(response: 0.25, dampingFraction: 0.6), value: selected)
                        .gesture(dragGesture(person.id, center: center, ring: ring, tableH: tableH))
                        .onTapGesture { tapPerson(person.id) }
                }
            }
            .coordinateSpace(.named("board"))
            .id(round)
            .transition(.asymmetric(insertion: .scale(scale: 0.85).combined(with: .opacity), removal: .opacity))
        }
        .padding(.bottom, 8)
    }

    private func personView(_ p: SeatPerson) -> some View {
        let color = Self.colors[p.id % Self.colors.count]
        return VStack(spacing: 2) {
            ZStack {
                ClayBall(color: color, size: token)
                Text(p.initial)
                    .font(.display(token * 0.4, .heavy)).foregroundStyle(Theme.ink.opacity(0.85))
                    .offset(y: token * 0.04)
            }
            .frame(width: token, height: token)
            .overlay(Circle().strokeBorder(Theme.text, lineWidth: selected == p.id ? 3 : 0).padding(-5))
            Text(p.name).font(.ui(n >= 8 ? 9.5 : 11, .heavy)).foregroundStyle(Theme.text)
                .padding(.horizontal, 5).padding(.vertical, 1)
                .background(Capsule().fill(Theme.ink.opacity(0.75)))
                .fixedSize()
        }
        .frame(width: token + 16, height: token + 24)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(p.name)
        .accessibilityAddTraits(.isButton)
    }

    private func seatPoint(_ s: Int, _ c: CGPoint, _ r: CGFloat) -> CGPoint {
        // Seat 0 at the top, numbered clockwise.
        let a = -CGFloat.pi / 2 + CGFloat(s) / CGFloat(n) * 2 * .pi
        return CGPoint(x: c.x + cos(a) * r, y: c.y + sin(a) * r)
    }

    private func place(_ person: Int, center: CGPoint, ring: CGFloat, w: CGFloat, trayTop: CGFloat) -> CGPoint {
        if let s = seatOf[person] {
            let p = seatPoint(s, center, ring)
            return CGPoint(x: p.x, y: p.y + 9) // the name hangs under the circle
        }
        let row = person / perRow, col = person % perRow
        let inRow = min(perRow, n - row * perRow)
        let slot = (w - 40) / CGFloat(perRow)
        let x0 = 20 + (w - 40 - slot * CGFloat(inRow)) / 2
        return CGPoint(x: x0 + slot * (CGFloat(col) + 0.5), y: trayTop + (n <= 6 ? trayH / 2 - 4 : 38 + CGFloat(row) * 66))
    }

    // "L" / "R" on the seats beside whoever you're holding, as they'd see it facing the centre.
    private func sideTag(_ s: Int) -> String? {
        guard phase == .playing, let who = drag?.person ?? selected, let mine = seatOf[who] else { return nil }
        if s == (mine + n - 1) % n { return "R" }
        if s == (mine + 1) % n { return "L" }
        return nil
    }

    // MARK: Interaction

    private func dragGesture(_ person: Int, center: CGPoint, ring: CGFloat, tableH: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 6, coordinateSpace: .named("board"))
            .onChanged { v in
                guard phase == .playing else { return }
                if drag == nil { Haptics.shared.tick(0.6); selected = nil }
                drag = Drag(person: person, point: CGPoint(x: v.location.x, y: v.location.y - 18))
                let near = (0..<n).min { a, b in dist(seatPoint(a, center, ring), v.location) < dist(seatPoint(b, center, ring), v.location) }
                let h = near.flatMap { dist(seatPoint($0, center, ring), v.location) < token + 2 ? $0 : nil }
                if h != hover { hover = h; if h != nil { Haptics.shared.tick(0.3) } }
            }
            .onEnded { v in
                defer { drag = nil; hover = nil }
                guard phase == .playing else { return }
                if let s = hover {
                    seat(person, at: s)
                } else if v.location.y > tableH - 10, seatOf[person] != nil {
                    unseat(person)
                } else {
                    Haptics.shared.tick(0.25)
                }
            }
    }

    private func tapPerson(_ p: Int) {
        guard phase == .playing else { return }
        if let sel = selected, sel != p, let s = seatOf[p] {
            seat(sel, at: s) // swap into their seat
            return
        }
        withAnimation { selected = selected == p ? nil : p }
        Haptics.shared.tick(0.5)
    }

    private func tapSeat(_ s: Int) {
        guard phase == .playing, let sel = selected else { return }
        seat(sel, at: s)
    }

    private func seat(_ person: Int, at s: Int) {
        var next = seatOf
        let from = next[person]
        if let other = next.firstIndex(where: { $0 == s }), other != person { next[other] = from } // swap, or back to the tray
        next[person] = s
        seatOf = next
        selected = nil
        Haptics.shared.tick(0.85)
        checkSolved()
    }

    private func unseat(_ person: Int) {
        seatOf[person] = nil
        selected = nil
        Haptics.shared.tick(0.4)
    }

    private func hint() {
        guard phase == .playing, hints > 0, let puzzle else { return }
        let solSeat = { (p: Int) in puzzle.solution.firstIndex(of: p)! }
        // Line the answer up with someone already seated, if anyone is.
        let anchor = (0..<n).first { seatOf[$0] != nil }
        let rot = anchor.map { (seatOf[$0]! - solSeat($0) + n) % n } ?? 0
        let want = { (p: Int) in (solSeat(p) + rot) % n }
        guard let p = (0..<n).first(where: { seatOf[$0] != want($0) }) else { return }
        var next = seatOf
        if let other = next.firstIndex(where: { $0 == want(p) }) { next[other] = nil }
        next[p] = want(p)
        withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { seatOf = next; selected = nil }
        hints -= 1
        Haptics.shared.tick(0.7)
        checkSolved()
    }

    // MARK: Run flow

    private static func generate(_ round: Int) async -> SeatPuzzle {
        let n = size(round)
        return await Task.detached(priority: .userInitiated) { SeatPuzzle.make(seats: n, level: round) }.value
    }

    private func prepare() async {
        guard puzzle == nil else { return }
        #if DEBUG
        // Testing big tables: launch with -SeatStartRound 6 to start at 10 friends.
        round = UserDefaults.standard.integer(forKey: "SeatStartRound")
        #endif
        tiko = TikoRival.target("seatRun", start: 3)
        tikoLine = "I cleared \(tiko) tables. Beat that! 😎"
        let first = await Self.generate(round)
        puzzle = first
        seatOf = Array(repeating: nil, count: first.seats)
        upcoming = await Self.generate(round + 1)
    }

    private func start() {
        guard let puzzle else { return }
        seatOf = Array(repeating: nil, count: puzzle.seats)
        runStart = Date()
        lastWarn = -1
        Haptics.shared.slam()
        withAnimation(.spring(duration: 0.35)) { phase = .playing }
    }

    private func runClock() async {
        while phase == .playing && !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(200))
            let l = left(Date())
            let whole = Int(l.rounded(.up))
            if whole <= 10 && whole > 0 && whole != lastWarn { lastWarn = whole; Haptics.shared.tick(0.45) }
            if l <= 0 { endRun(); return }
        }
    }

    private func checkSolved() {
        guard let puzzle, puzzle.solved(seatOf) else { return }
        cleared += 1
        biggest = max(biggest, puzzle.seats)
        if cleared == tiko + 1 { passTiko() }
        confetti += 1
        Haptics.shared.slam()
        withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { phase = .cleared }
        Task {
            try? await Task.sleep(for: .milliseconds(850))
            let nextRound = round + 1
            let next: SeatPuzzle
            if let u = upcoming, u.seats == Self.size(nextRound) { next = u } else { next = await Self.generate(nextRound) }
            upcoming = nil
            guard phase == .cleared else { return }
            if left(Date()) <= 0 { endRun(); return }
            withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) {
                round = nextRound
                self.puzzle = next
                seatOf = Array(repeating: nil, count: next.seats)
                selected = nil
                phase = .playing
            }
            upcoming = await Self.generate(nextRound + 1)
        }
    }

    private func passTiko() {
        withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { toast = "You passed Tiko! 😤" }
        Task {
            try? await Task.sleep(for: .seconds(1.8))
            withAnimation(.easeOut(duration: 0.3)) { toast = nil }
        }
    }

    private func endRun() {
        guard phase != .over else { return }
        newBest = GameRecords.submit("seatRun", cleared) && cleared > 0
        tikoLine = TikoRival.line(you: cleared, tiko: tiko, extra: ["Even the chairs were confused 🪑😂", "Seating is hard. For you 😂"])
        withAnimation(.spring(duration: 0.4)) { phase = .over }
        if cleared > tiko { Haptics.shared.fanfare(); confetti += 1 } else { Haptics.shared.rumble() }
    }

    private func restart() {
        withAnimation(.spring(duration: 0.35)) {
            round = 0; cleared = 0; biggest = 0; hints = 1; newBest = false; toast = nil
            puzzle = nil; upcoming = nil; selected = nil
            phase = .intro
        }
        Task { await prepare() }
    }

    // MARK: Overlays

    private var intro: some View {
        RunIntro(title: "Seat Them",
                 rules: [("⏱", "2 minutes. Clear as many tables as you can."), ("👥", "Starts with 4 friends, grows to 10."),
                         ("🧩", "Every table's clues get trickier."), ("💡", "Just 1 hint for the whole run."),
                         ("↺", "Facing the centre, your right is anticlockwise.")],
                 tiko: tiko, tikoLine: tikoLine,
                 best: GameRecords.best("seatRun").map { "Your best run: \($0) table\($0 == 1 ? "" : "s")" },
                 ready: puzzle != nil, start: start) {
            GameIcon(game: .seatThem, size: 96, color: Theme.violet)
        }
    }

    private var clearedBanner: some View {
        VStack(spacing: 10) {
            BurstSticker(text: "TABLE\nCLEARED!", fill: Theme.lime, size: 150)
            Text("Next: \(Self.size(round + 1)) friends").font(.display(16, .heavy)).foregroundStyle(Theme.text)
                .padding(.horizontal, 12).padding(.vertical, 6)
                .background(Capsule().fill(Theme.ink.opacity(0.85)))
        }
        .allowsHitTesting(false)
    }

    private var overCard: some View {
        RunOver(score: cleared, tiko: tiko, tikoLine: tikoLine,
                stats: [("Tables cleared", "\(cleared)", Theme.lime), ("Tiko", "\(tiko)", Theme.violet), ("Biggest", biggest > 0 ? "\(biggest)" : "–", Theme.cyan)],
                newBest: newBest,
                best: GameRecords.best("seatRun").map { "Best run: \($0) table\($0 == 1 ? "" : "s")" },
                again: restart, done: { router.close() })
    }

    private func dist(_ a: CGPoint, _ b: CGPoint) -> CGFloat { hypot(a.x - b.x, a.y - b.y) }
}
