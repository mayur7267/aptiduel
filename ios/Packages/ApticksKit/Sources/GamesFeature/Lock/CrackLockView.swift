import AppCore
import DesignSystem
import Tiko
import SwiftUI
import UIKit

// Crack the Lock: a 3-minute run of code locks. Roll the dials to the code
// the clues point to and tap UNLOCK. A wrong try costs 5 seconds, then the
// clues show which ones your code breaks. Locks go from 3 digits to 4 and
// the clues get sneakier. One hint per run; Tiko posts a score to beat.
public struct CrackLockView: View {
    @Environment(AppRouter.self) private var router

    static let runTime = RunLength.seconds(180)
    static let penalty: Double = 5
    static let gold = Color(hex: "ffc23d")
    enum Phase { case intro, playing, cleared, over }

    @State private var phase = Phase.intro
    @State private var level = 0
    @State private var puzzle: LockPuzzle?
    @State private var upcoming: LockPuzzle?
    @State private var dials: [Int] = [0, 1, 2]
    @State private var fixed: Set<Int> = [] // dials the hint set
    @State private var tried = false
    @State private var open = false
    @State private var runStart = Date()
    static let hintsPerRun = 2
    @State private var hints = hintsPerRun
    @State private var crossed: Set<Int> = [] // the notepad (clue digits)
    @State private var cleared = 0
    @State private var confetti = 0
    @State private var newBest = false
    @State private var lastWarn = -1
    @State private var tiko = 3
    @State private var tikoLine = ""
    @State private var toast: String?
    @State private var nudge: String?
    @State private var shake: CGFloat = 0
    @State private var minus = false

    public init() {}

    private func left(_ now: Date) -> Double { max(0, Self.runTime - now.timeIntervalSince(runStart)) }

    public var body: some View {
        VStack(spacing: 12) {
            GameTopBar(title: "Crack the Lock", onClose: { router.close() }) {
                TimelineView(.periodic(from: .now, by: 0.25)) { tl in
                    RunClock(seconds: phase == .intro ? Self.runTime : phase == .over ? 0 : left(tl.date), live: phase == .playing)
                        .overlay(alignment: .bottom) {
                            if minus {
                                Text("−5s").font(.mono(13, .heavy)).foregroundStyle(Theme.red).fixedSize()
                                    .offset(y: 20).transition(.move(edge: .top).combined(with: .opacity))
                            }
                        }
                }
            }
            hud
            if let puzzle {
                lock(puzzle)
                notepad(puzzle)
                clues(puzzle)
                Button(open ? "OPEN! 🔓" : "UNLOCK 🔑", action: unlock)
                    .buttonStyle(ClayButtonStyle(color: Theme.lime))
                    .disabled(phase != .playing)
                    .padding(.horizontal, 16)
                    .padding(.bottom, 12)
            } else {
                Spacer()
            }
        }
        .padding(.top, 8)
        .overlay { ConfettiBurst(trigger: confetti, count: 50, power: 1.1).frame(width: 2, height: 2).position(x: 200, y: 260) }
        .overlay { if phase == .cleared { clearedBanner.transition(.scale(scale: 0.5).combined(with: .opacity)) } }
        .overlay(alignment: .top) {
            if let toast { RunToast(text: toast).padding(.top, 96).transition(.move(edge: .top).combined(with: .opacity)) }
        }
        .overlay { if phase == .intro { intro.transition(.opacity) } }
        .overlay { if phase == .over { over.transition(.opacity) } }
        .task { await prepare() }
        .task(id: phase == .playing) { await runClock() }
    }

    private var hud: some View {
        HStack(spacing: 8) {
            Text("LOCK \(level + 1)").font(.mono(12, .heavy)).foregroundStyle(Theme.ink)
                .padding(.horizontal, 8).padding(.vertical, 4)
                .clay(Self.gold, radius: 8, depth: 3, gloss: false)
            VStack(alignment: .leading, spacing: 1) {
                Text("OPENED").font(.mono(10)).tracking(1).foregroundStyle(Theme.faint)
                Text("\(cleared)").font(.mono(13, .heavy)).foregroundStyle(Theme.text)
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
    }

    // MARK: The lock

    private func lock(_ p: LockPuzzle) -> some View {
        let dialW: CGFloat = p.digits == 3 ? 64 : 56
        return VStack(spacing: -16) {
            ShackleView(width: 150, height: 86, thickness: 22)
                .offset(y: open ? -26 : 0)
                .rotationEffect(.degrees(open ? -12 : 0), anchor: .bottomTrailing)
                .animation(.spring(response: 0.4, dampingFraction: 0.45), value: open)
                .zIndex(0)
            VStack(spacing: 8) {
                HStack(spacing: 10) {
                    ForEach(0..<p.digits, id: \.self) { i in dial(i, p, width: dialW) }
                }
                Text(nudge ?? "Only numbers from the clues · no repeats").font(.mono(11, .heavy))
                    .foregroundStyle(nudge == nil ? Color(hex: "6b4a0e") : Theme.red)
            }
            .padding(.vertical, 16)
            .padding(.horizontal, 18)
            .clay(Self.gold, radius: 30, depth: 9)
            .zIndex(1)
        }
        .modifier(ShakeEffect(travel: 10, animatableData: shake))
        .padding(.top, 4)
        .id(level)
        .transition(.asymmetric(insertion: .scale(scale: 0.8).combined(with: .opacity), removal: .opacity))
    }

    private func dial(_ i: Int, _ p: LockPuzzle, width: CGFloat) -> some View {
        let d = dials[i], locked = fixed.contains(i)
        return VStack(spacing: 2) {
            Text("\(p.step(d, -1))").font(.mono(16, .bold)).foregroundStyle(Theme.faint.opacity(0.7))
            Text("\(d)")
                .font(.display(40, .heavy)).foregroundStyle(locked ? Self.gold : Theme.text)
                .contentTransition(.numericText())
                .frame(height: 46)
            Text("\(p.step(d, 1))").font(.mono(16, .bold)).foregroundStyle(Theme.faint.opacity(0.7))
        }
        .frame(width: width, height: 116)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(LinearGradient(colors: [Color(hex: "07090f"), Color(hex: "2a3142"), Color(hex: "394154"), Color(hex: "2a3142"), Color(hex: "07090f")],
                                     startPoint: .top, endPoint: .bottom))
        )
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(locked ? Self.gold : Color(hex: "6b4a0e"), lineWidth: locked ? 3 : 2))
        .overlay(alignment: .top) {
            Capsule().fill(Color.white.opacity(0.18)).frame(height: 5).padding(.horizontal, 10).padding(.top, 5)
        }
        .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .onEnded { v in
                    guard !locked, phase == .playing else { return }
                    let dy = v.translation.height
                    if abs(dy) < 8 {
                        roll(i, v.location.y < 58 ? -1 : 1) // tap the number you want
                    } else {
                        roll(i, dy < 0 ? max(1, Int(-dy / 26)) : -max(1, Int(dy / 26))) // swipe up to count up
                    }
                }
        )
        .accessibilityElement()
        .accessibilityLabel("Dial \(i + 1): \(d)")
        .accessibilityAdjustableAction { dir in roll(i, dir == .increment ? 1 : -1) }
    }

    private func roll(_ i: Int, _ by: Int) {
        // The dials turn through the clue digits only.
        guard let p = puzzle else { return }
        withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { dials[i] = p.step(dials[i], by) }
        Haptics.shared.tick(0.55)
        if nudge != nil { nudge = nil }
    }

    // MARK: Clues

    // The notepad (the clue digits): tap one to cross it out once a clue
    // rules it out.
    private func notepad(_ p: LockPuzzle) -> some View {
        HStack(spacing: 4) {
            ForEach(p.keys, id: \.self) { n in
                let out = crossed.contains(n)
                Button {
                    if out { crossed.remove(n) } else { crossed.insert(n) }
                    Haptics.shared.tick(0.3)
                } label: {
                    Text("\(n)").font(.mono(16, .heavy)).foregroundStyle(out ? Color(hex: "4a5266") : Theme.text)
                        .frame(maxWidth: .infinity, minHeight: 36)
                        .clay(out ? Theme.surface : Color(hex: "2a3142"), radius: 10, depth: 3, gloss: false)
                        .overlay {
                            if out { Capsule().fill(Theme.red.opacity(0.8)).frame(height: 2.5).padding(.horizontal, 6).rotationEffect(.degrees(-12)) }
                        }
                }
                .buttonStyle(.plain)
                .accessibilityLabel("\(n)\(out ? ", crossed out" : "")")
            }
        }
        .padding(.horizontal, 16)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Notepad: tap a digit to cross it out")
    }

    private func clues(_ p: LockPuzzle) -> some View {
        ScrollView {
            VStack(spacing: 8) {
                // Tiko's first step on the early locks, until those digits are crossed out.
                if level <= 1, phase == .playing, !p.ruledOut.isEmpty, !p.ruledOut.allSatisfy({ crossed.contains($0) }) {
                    TikoSays(text: "Start here: \(p.ruledOut.map(String.init).joined(separator: ", ")) aren't in the code. Cross them out ✂️", mood: .point, size: 44)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .transition(.opacity)
                }
                HStack(spacing: 14) {
                    HStack(spacing: 4) { ClayBall(color: Theme.lime, size: 10, floor: false); Text("right digit, right place") }
                    HStack(spacing: 4) { ClayBall(color: Color(hex: "ffd66b"), size: 10, floor: false); Text("right digit, wrong place") }
                    Spacer(minLength: 0)
                }
                .font(.ui(12, .semibold)).foregroundStyle(Theme.muted)
                .padding(.horizontal, 4)
                ForEach(Array(p.clues.enumerated()), id: \.offset) { _, c in
                    let ok = c.fits(dials)
                    HStack(spacing: 10) {
                        HStack(spacing: 4) {
                            ForEach(Array(c.guess.enumerated()), id: \.offset) { _, g in
                                Text("\(g)").font(.display(18, .heavy)).foregroundStyle(Theme.ink)
                                    .frame(width: 28, height: 34)
                                    .clay(Color(hex: "f4f1ff"), radius: 8, depth: 3, gloss: false)
                            }
                        }
                        VStack(alignment: .leading, spacing: 4) {
                            Text(c.line).font(.ui(13, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                            HStack(spacing: 4) {
                                ForEach(0..<c.right, id: \.self) { _ in ClayBall(color: Theme.lime, size: 11, floor: false) }
                                ForEach(0..<c.moved, id: \.self) { _ in ClayBall(color: Color(hex: "ffd66b"), size: 11, floor: false) }
                                if c.right + c.moved == 0 { ClayBall(color: Theme.lineStrong, size: 11, floor: false) }
                            }
                        }
                        Spacer(minLength: 0)
                        if tried {
                            Image(systemName: ok ? "checkmark" : "xmark").font(.system(size: 11, weight: .black)).foregroundStyle(Theme.ink)
                                .frame(width: 22, height: 22)
                                .background(Circle().fill(ok ? Theme.lime : Theme.red))
                                .transition(.scale.combined(with: .opacity))
                                .animation(.spring(response: 0.3, dampingFraction: 0.45), value: ok)
                        }
                    }
                    .padding(.horizontal, 12).padding(.vertical, 9)
                    .clay(Theme.surface, radius: 16, depth: 4, gloss: false)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .padding(.bottom, 10)
        }
        .scrollIndicators(.hidden)
        .id(level)
    }

    // MARK: Actions

    private func unlock() {
        guard phase == .playing, let p = puzzle else { return }
        if Set(dials).count < dials.count {
            withAnimation { nudge = "No digit repeats in this lock" }
            UINotificationFeedbackGenerator().notificationOccurred(.warning)
            return
        }
        if dials == p.code {
            open = true
            cleared += 1
            if cleared == tiko + 1 { passTiko() }
            confetti += 1
            Haptics.shared.slam()
            withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { phase = .cleared }
            Task { await nextLock() }
        } else {
            Haptics.shared.rumble()
            runStart = runStart.addingTimeInterval(-Self.penalty)
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { tried = true; minus = true }
            shake = 0
            withAnimation(.linear(duration: 0.45)) { shake = 1 }
            Task {
                try? await Task.sleep(for: .seconds(1))
                withAnimation { minus = false }
            }
        }
    }

    private func hint() {
        guard phase == .playing, hints > 0, let p = puzzle else { return }
        guard let i = (0..<p.digits).first(where: { !fixed.contains($0) && dials[$0] != p.code[$0] })
            ?? (0..<p.digits).first(where: { !fixed.contains($0) }) else { return }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { dials[i] = p.code[i]; fixed.insert(i) }
        hints -= 1
        Haptics.shared.tick(0.7)
    }

    // MARK: Run flow

    private static func generate(_ level: Int) async -> LockPuzzle {
        await Task.detached(priority: .userInitiated) { LockPuzzle.make(level: level) }.value
    }

    private func reset(for p: LockPuzzle) {
        dials = Array(p.keys.prefix(p.digits))
        fixed = []
        crossed = []
        tried = false
        open = false
        nudge = nil
    }

    private func prepare() async {
        guard puzzle == nil else { return }
        tiko = TikoRival.target("lockRun", start: 2)
        tikoLine = "I cracked \(tiko) locks. Bet you can't 😎"
        #if DEBUG
        level = UserDefaults.standard.integer(forKey: "LockStartLevel")
        #endif
        let first = await Self.generate(level)
        puzzle = first
        reset(for: first)
        upcoming = await Self.generate(level + 1)
    }

    private func start() {
        guard let puzzle else { return }
        reset(for: puzzle)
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

    private func nextLock() async {
        try? await Task.sleep(for: .milliseconds(1000))
        let nextLevel = level + 1
        let next: LockPuzzle
        if let u = upcoming { next = u } else { next = await Self.generate(nextLevel) }
        upcoming = nil
        guard phase == .cleared else { return }
        if left(Date()) <= 0 { endRun(); return }
        withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) {
            level = nextLevel
            puzzle = next
            reset(for: next)
            phase = .playing
        }
        upcoming = await Self.generate(nextLevel + 1)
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
        newBest = GameRecords.submit("lockRun", cleared) && cleared > 0
        tikoLine = TikoRival.line(you: cleared, tiko: tiko, extra: ["The lock's laughing too 🔒😂", "Have you tried 1234? Kidding 😂"])
        withAnimation(.spring(duration: 0.4)) { phase = .over }
        if cleared > tiko { Haptics.shared.fanfare(); confetti += 1 } else { Haptics.shared.rumble() }
    }

    private func restart() {
        withAnimation(.spring(duration: 0.35)) {
            level = 0; cleared = 0; hints = Self.hintsPerRun; newBest = false; toast = nil
            puzzle = nil; upcoming = nil
            phase = .intro
        }
        Task { await prepare() }
    }

    // MARK: Overlays

    private var intro: some View {
        RunIntro(title: "Crack the Lock",
                 rules: [("⏱", "3 minutes. Open as many locks as you can."),
                         ("🔢", "Each clue checks a guess. Green dot: right number, right place. Yellow: right number, wrong place."),
                         ("✍️", "Tap a number under the lock to cross it out once a clue rules it out."),
                         ("🚫", "The code only uses numbers shown in the clues, never twice. Locks grow from 3 digits to 4."),
                         ("⏳", "A wrong try costs 5 seconds."),
                         ("💡", "2 hints for the whole run.")],
                 tiko: tiko, tikoLine: tikoLine,
                 best: GameRecords.best("lockRun").map { "Your best run: \($0) lock\($0 == 1 ? "" : "s")" },
                 ready: puzzle != nil, start: start) {
            GameIcon(game: .crackLock, size: 96, color: Theme.orange)
        }
    }

    private var clearedBanner: some View {
        VStack(spacing: 10) {
            BurstSticker(text: "CRACKED!", fill: Theme.lime, size: 150)
            Text("Next: \(LockPuzzle.size(level + 1)) digits").font(.display(16, .heavy)).foregroundStyle(Theme.text)
                .padding(.horizontal, 12).padding(.vertical, 6)
                .background(Capsule().fill(Theme.ink.opacity(0.85)))
        }
        .allowsHitTesting(false)
    }

    private var over: some View {
        RunOver(score: cleared, tiko: tiko, tikoLine: tikoLine,
                stats: [("Locks opened", "\(cleared)", Self.gold), ("Tiko", "\(tiko)", Theme.violet)],
                newBest: newBest,
                best: GameRecords.best("lockRun").map { "Best run: \($0) lock\($0 == 1 ? "" : "s")" },
                again: restart, done: { router.close() })
    }
}
