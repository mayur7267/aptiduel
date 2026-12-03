import AppCore
import DesignSystem
import Tiko
import SwiftUI
import UIKit

// Word Slice: a sentence drops in as word tiles. Swipe through the words
// that add nothing (returned back, free gift, 9 pm in the night) and
// leave the rest standing. One 3-minute clock for the whole game: clean
// as many sentences as you can against Tiko. Slicing a word the sentence
// needs costs 5 seconds. The clock pauses while Tiko explains.
public struct WordSliceView: View {
    @Environment(AppRouter.self) private var router

    enum Phase { case playing, answered, finished }

    static let runTime = RunLength.seconds(180), penalty = 5.0
    static let coral = Color(hex: "ff7a8a")

    @State private var round: [WordSlice] = []
    @State private var index = 0
    @State private var phase = Phase.playing
    @State private var sliced: [Bool] = []
    @State private var gone: [Bool] = []
    @State private var bad: Int?
    @State private var clean: Bool?
    @State private var timeLeft = runTime
    @State private var shownAt = Date()
    @State private var minus = false
    @State private var you = 0
    @State private var bot = 0
    @State private var combo = 0
    @State private var bestCombo = 0
    @State private var cleanCount = 0
    @State private var frames: [Int: CGRect] = [:]
    @State private var trail: [CGPoint] = []
    @State private var hitThisStroke: Set<Int> = []
    @State private var strokeHurt = false // one penalty at most per swipe
    @State private var pop: (id: Int, point: CGPoint, text: String)?
    @State private var confetti = 0
    @State private var shake: CGFloat = 0
    @State private var newBest = false
    @State private var tikoLine = ""
    @State private var tease: String?

    public init() {}

    private var s: WordSlice? { round.indices.contains(index) ? round[index] : nil }
    private var done: Bool { phase == .answered }

    public var body: some View {
        VStack(spacing: 10) {
            GameTopBar(title: "Word Slice", onClose: { router.close() }) {
                RunClock(seconds: timeLeft, live: phase == .playing)
                    .overlay(alignment: .bottom) {
                        if minus {
                            Text("−5s").font(.mono(13, .heavy)).foregroundStyle(Theme.red).fixedSize()
                                .offset(y: 20).transition(.move(edge: .top).combined(with: .opacity))
                        }
                    }
            }
            scoreRow
            hud
            Text("Swipe through the words that add nothing").font(.ui(14, .bold)).foregroundStyle(Theme.soft)
            if let s {
                board(s)
                sentenceCard(s)
            }
            Spacer(minLength: 0)
            footer
        }
        .padding(.top, 8)
        .modifier(ShakeEffect(animatableData: shake))
        .overlay { ConfettiBurst(trigger: confetti, count: 40).frame(width: 2, height: 2).position(x: 200, y: 330) }
        .overlay { if phase == .finished { results.transition(.opacity.combined(with: .scale(scale: 0.94))) } }
        .task { if round.isEmpty { load(WordSlice.round()) } }
        .task(id: "\(index)-\(phase == .playing)") { await runClock() }
    }

    // MARK: Score and HUD

    private var scoreRow: some View {
        HStack(spacing: 10) {
            HStack(spacing: 8) {
                Text("★").font(.display(17, .heavy)).foregroundStyle(Theme.ink).frame(width: 40, height: 40).clay(Theme.lime, radius: 12, depth: 3)
                VStack(alignment: .leading, spacing: 0) {
                    Text("You").font(.ui(13, .bold)).foregroundStyle(Theme.text)
                    Text("\(you)").font(.mono(20)).foregroundStyle(Theme.lime).contentTransition(.numericText()).animation(.snappy, value: you)
                }
            }
            Spacer()
            Text("VS").font(.display(12, .heavy)).foregroundStyle(Theme.muted)
            Spacer()
            HStack(spacing: 8) {
                VStack(alignment: .trailing, spacing: 0) {
                    Text("Tiko").font(.ui(13, .bold)).foregroundStyle(Theme.text)
                    Text("\(bot)").font(.mono(20)).foregroundStyle(Theme.violet).contentTransition(.numericText()).animation(.snappy, value: bot)
                }
                TikoView(mood: tease != nil ? .giggle : .happy, size: 34, still: true, interactive: false)
                    .frame(width: 40, height: 40).clay(Theme.violet, radius: 12, depth: 3)
            }
        }
        .padding(.horizontal, 16)
        .overlay(alignment: .bottom) {
            GeometryReader { geo in
                let share = you + bot == 0 ? 0.5 : Double(you) / Double(you + bot)
                HStack(spacing: 0) {
                    Rectangle().fill(Theme.lime).frame(width: geo.size.width * share)
                    Rectangle().fill(Theme.violet)
                }
                .clipShape(Capsule())
                .animation(.spring(duration: 0.5), value: share)
            }
            .frame(height: 6)
            .padding(.horizontal, 16)
            .offset(y: 12)
        }
        .padding(.bottom, 10)
    }

    private var hud: some View {
        VStack(spacing: 8) {
            HStack {
                Text(combo >= 2 ? "✂️ SLICE ×\(combo)" : "✂️ Slice the extra words")
                    .font(.ui(13, .heavy)).foregroundStyle(combo >= 2 ? Theme.orange : Theme.faint)
                    .scaleEffect(combo >= 2 ? 1.06 : 1)
                    .animation(.spring(response: 0.3, dampingFraction: 0.5), value: combo)
                Spacer()
                Text("✨ \(cleanCount) clean").font(.ui(13, .heavy)).foregroundStyle(Theme.lime)
            }
            GeometryReader { geo in
                Capsule().fill(Theme.line).overlay(alignment: .leading) {
                    Capsule().fill(timeLeft <= 20 ? Theme.red : Theme.orange).frame(width: geo.size.width * max(0, timeLeft / Self.runTime))
                        .animation(.linear(duration: 0.1), value: timeLeft)
                }
            }
            .frame(height: 8)
            .opacity(phase == .playing ? 1 : 0.4)
        }
        .padding(.horizontal, 18)
    }

    // MARK: The board

    private func board(_ s: WordSlice) -> some View {
        let reveal = done && clean != true
        return FlowLayout(spacing: 10, lineSpacing: 14) {
            ForEach(s.chunks.indices.filter { !gone[$0] }, id: \.self) { i in
                tileView(s.chunks[i], i, s, reveal: reveal)
                    .onGeometryChange(for: CGRect.self) { $0.frame(in: .named("slice")) } action: { frames[i] = $0 }
                    .transition(.scale(scale: 0.3).combined(with: .opacity))
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.75), value: gone)
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 210, alignment: .topLeading)
        .overlay {
            // The blade trail.
            Canvas { c, _ in
                guard trail.count > 1 else { return }
                var p = Path()
                p.addLines(trail)
                var glow = c
                glow.addFilter(.blur(radius: 4))
                glow.stroke(p, with: .color(.white.opacity(0.4)), style: StrokeStyle(lineWidth: 12, lineCap: .round, lineJoin: .round))
                c.stroke(p, with: .color(.white), style: StrokeStyle(lineWidth: 3.5, lineCap: .round, lineJoin: .round))
            }
            .allowsHitTesting(false)
        }
        .overlay(alignment: .topLeading) {
            if let pop {
                PopText(text: pop.text, color: Color(hex: "ffd66b"), size: 24)
                    .position(x: pop.point.x, y: pop.point.y - 40)
                    .transition(.asymmetric(insertion: .scale(scale: 0.4).combined(with: .opacity), removal: .opacity))
                    .id(pop.id)
            }
        }
        .overlay(alignment: .bottomTrailing) {
            if done && clean == true {
                BurstSticker(text: "CLEAN\nCUT!", fill: Theme.lime, size: 120).rotationEffect(.degrees(-10)).padding(6)
                    .transition(.scale(scale: 2.2).combined(with: .opacity))
            }
        }
        .contentShape(Rectangle())
        .coordinateSpace(.named("slice"))
        .gesture(swipe)
        .clay(Color(hex: "1a2030"), radius: 24, depth: 6, gloss: false)
        .padding(.horizontal, 16)
        .id(index)
        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
    }

    @ViewBuilder
    private func tileView(_ word: String, _ i: Int, _ s: WordSlice, reveal: Bool) -> some View {
        let cut = sliced[i]
        let color = cut ? Self.coral : bad == i ? Theme.red : reveal && s.cut[i] ? Color(hex: "5a2a36") : Color(hex: "2a3142")
        let tile = Text(word)
            .font(.ui(17, .heavy))
            .foregroundStyle(cut ? Theme.ink : Theme.text)
            .underline(reveal && s.cut[i], pattern: .dot, color: Theme.red)
            .lineLimit(1).fixedSize()
            .padding(.horizontal, 14).padding(.vertical, 10)
            .clay(color, radius: 14, depth: 5)
        if cut {
            ZStack {
                tile.opacity(0)
                tile.mask(SliceHalf(left: true)).modifier(FlyApart(left: true))
                tile.mask(SliceHalf(left: false)).modifier(FlyApart(left: false))
            }
        } else {
            tile.modifier(ShakeEffect(animatableData: bad == i ? 1 : 0))
                .animation(.linear(duration: 0.35), value: bad)
                .accessibilityAddTraits(.isButton)
                .accessibilityLabel(word)
                .accessibilityAction { slice(i, at: frames[i].map { CGPoint(x: $0.midX, y: $0.midY) } ?? .zero) }
        }
    }

    private var swipe: some Gesture {
        DragGesture(minimumDistance: 0, coordinateSpace: .named("slice"))
            .onChanged { v in
                guard phase == .playing else { return }
                trail = Array((trail + [v.location]).suffix(10))
                guard hypot(v.translation.width, v.translation.height) > 8 else { return }
                if let i = tile(at: v.location), !hitThisStroke.contains(i) {
                    hitThisStroke.insert(i)
                    slice(i, at: v.location)
                }
            }
            .onEnded { v in
                if hypot(v.translation.width, v.translation.height) <= 8, let i = tile(at: v.location) {
                    slice(i, at: v.location) // a tap slices too
                }
                hitThisStroke = []
                strokeHurt = false
                Task {
                    try? await Task.sleep(for: .milliseconds(120))
                    trail = []
                }
            }
    }

    private func tile(at p: CGPoint) -> Int? {
        frames.first { i, f in gone.indices.contains(i) && !gone[i] && f.insetBy(dx: -2, dy: -2).contains(p) }?.key
    }

    private func sentenceCard(_ s: WordSlice) -> some View {
        let reveal = done && clean != true
        return VStack(alignment: .leading, spacing: 4) {
            Text("YOUR SENTENCE").font(.mono(11, .heavy)).tracking(1.2).foregroundStyle(Theme.lime)
            Text(s.sentence(without: reveal ? s.cut : sliced)).font(.ui(16, .bold)).foregroundStyle(Theme.text)
                .fixedSize(horizontal: false, vertical: true)
                .contentTransition(.opacity)
                .animation(.easeOut(duration: 0.25), value: sliced)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16).padding(.vertical, 12)
        .clay(Color(hex: "1d2410"), radius: 18, depth: 4, gloss: false)
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Theme.lime, lineWidth: 2))
        .padding(.horizontal, 16)
    }

    // MARK: Footer and results

    @ViewBuilder
    private var footer: some View {
        VStack(spacing: 12) {
            if let s, done || tease != nil {
                HStack(spacing: 12) {
                    TikoView(mood: done && clean == true ? .cheer : .giggle, size: 48, interactive: false)
                    Text(done ? (clean == true ? s.why : "Cut: \(s.chunks.indices.filter { s.cut[$0] }.map { "“\(s.chunks[$0])”" }.joined(separator: ", ")). \(s.why)") : tease ?? "")
                        .font(.ui(14, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(12)
                .clay(Theme.surface, radius: 18, depth: 5, gloss: false)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
            if done {
                Button(timeLeft <= 0 ? "SEE RESULTS" : "NEXT →") { next() }
                    .buttonStyle(ClayButtonStyle())
            } else if phase == .playing {
                // Stuck? Show the answer and move on (no points for it).
                Button("Skip →") { combo = 0; finish(false) }
                    .buttonStyle(ClayButtonStyle(color: Theme.raised, foreground: Theme.soft, height: 44, fullWidth: false, size: 15))
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 12)
        .animation(.spring(duration: 0.4), value: phase)
    }

    private var results: some View {
        RunOver(score: you, tiko: bot, tikoLine: tikoLine,
                stats: [("You", "\(you)", Theme.lime), ("Tiko", "\(bot)", Theme.violet), ("Clean", "\(cleanCount)", Color(hex: "ffd66b"))],
                newBest: newBest, best: "Best ever: \(GameRecords.best("words") ?? you) · best combo ×\(bestCombo)",
                again: restart, done: { router.close() })
    }

    // MARK: Game flow

    private func load(_ r: [WordSlice]) {
        round = r
        index = 0
        prepare(r[0])
    }

    private func prepare(_ s: WordSlice) {
        sliced = s.chunks.map { _ in false }
        gone = sliced
        frames = [:]
        clean = nil; tease = nil; pop = nil; bad = nil
        shownAt = .now
        phase = .playing
    }

    // The run clock ticks while a sentence is open. At zero the run ends.
    private func runClock() async {
        guard phase == .playing else { return }
        var lastWhole = Int(timeLeft.rounded(.up))
        while phase == .playing && !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(100))
            guard phase == .playing else { return }
            timeLeft = max(0, timeLeft - 0.1)
            let whole = Int(timeLeft.rounded(.up))
            if whole != lastWhole && whole <= 5 && whole > 0 { Haptics.shared.tick(0.4) }
            lastWhole = whole
            if timeLeft <= 0 { endRun(); return }
        }
    }

    private func slice(_ i: Int, at p: CGPoint) {
        guard let s, phase == .playing, !sliced[i] else { return }
        guard s.cut[i] else {
            // That word was needed. One swipe costs 5 seconds at most.
            bad = i
            Task {
                try? await Task.sleep(for: .milliseconds(500))
                if bad == i { bad = nil }
            }
            if strokeHurt { return }
            strokeHurt = true
            timeLeft = max(0, timeLeft - Self.penalty)
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { minus = true }
            Task {
                try? await Task.sleep(for: .milliseconds(1100))
                withAnimation { minus = false }
            }
            combo = 0
            tease = ["Hey, that word was working! 😂", "Ouch. The sentence needed that 😬", "Not that one! 🙈"].randomElement()
            UINotificationFeedbackGenerator().notificationOccurred(.error)
            shake = 0
            withAnimation(.linear(duration: 0.35)) { shake = 1 }
            if timeLeft <= 0 { endRun() }
            return
        }
        sliced[i] = true
        Task {
            try? await Task.sleep(for: .milliseconds(450))
            gone[i] = true
        }
        combo += 1
        bestCombo = max(bestCombo, combo)
        let pts = 60 + (combo >= 2 ? 10 * (combo - 1) : 0)
        you += pts
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { pop = (Int.random(in: 0...Int.max), p, "+\(pts)") }
        Haptics.shared.slam()
        if s.cut.indices.allSatisfy({ !s.cut[$0] || sliced[$0] }) {
            you += Int((30 * max(0, 1 - Date().timeIntervalSince(shownAt) / 15)).rounded()) // speed bonus
            cleanCount += 1
            confetti += 1
            Haptics.shared.fanfare()
            Task {
                try? await Task.sleep(for: .milliseconds(380))
                finish(true)
            }
        }
    }

    private func finish(_ ok: Bool) {
        guard phase == .playing, let s else { return }
        if Double.random(in: 0..<1) < 0.7 { bot += 60 * s.cut.filter { $0 }.count + 20 + Int.random(in: 0...30) }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { clean = ok; phase = .answered }
    }

    private func endRun() {
        guard phase != .finished else { return }
        newBest = you > 0 && GameRecords.submit("words", you)
        tikoLine = TikoRival.line(you: you, tiko: bot, extra: ["Your sentences need a diet 😂✂️", "Too many words, not enough slicing 😂"])
        withAnimation(.spring(duration: 0.45)) { phase = .finished }
        if you > bot { Haptics.shared.fanfare(); confetti += 1 } else { Haptics.shared.rumble() }
    }

    private func next() {
        if timeLeft <= 0 { endRun(); return }
        if index + 1 >= round.count { round += WordSlice.round() } // the whole bank done: go round again
        withAnimation(.spring(duration: 0.4)) {
            index += 1
            prepare(round[index])
        }
    }

    private func restart() {
        you = 0; bot = 0; timeLeft = Self.runTime; combo = 0; bestCombo = 0; cleanCount = 0; newBest = false; minus = false
        withAnimation(.spring(duration: 0.4)) { load(WordSlice.round()) }
    }
}

// One half of a sliced tile, cut on a slant.
nonisolated struct SliceHalf: Shape {
    let left: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        let top = r.width * 0.58, bottom = r.width * 0.42
        if left {
            p.move(to: CGPoint(x: -20, y: -20)); p.addLine(to: CGPoint(x: top, y: -20))
            p.addLine(to: CGPoint(x: bottom, y: r.height + 20)); p.addLine(to: CGPoint(x: -20, y: r.height + 20))
        } else {
            p.move(to: CGPoint(x: top, y: -20)); p.addLine(to: CGPoint(x: r.width + 20, y: -20))
            p.addLine(to: CGPoint(x: r.width + 20, y: r.height + 20)); p.addLine(to: CGPoint(x: bottom, y: r.height + 20))
        }
        p.closeSubpath()
        return p
    }
}

// The halves fly apart and fall once they appear.
private struct FlyApart: ViewModifier {
    let left: Bool
    @State private var go = false

    func body(content: Content) -> some View {
        content
            .rotationEffect(.degrees(go ? (left ? -30 : 26) : 0))
            .offset(x: go ? (left ? -22 : 22) : 0, y: go ? (left ? 70 : 80) : 0)
            .opacity(go ? 0 : 1)
            .onAppear { withAnimation(.easeIn(duration: 0.5)) { go = true } }
    }
}

// Lays tiles out left to right, wrapping like words in a paragraph.
struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    var lineSpacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 340
        var x: CGFloat = 0, y: CGFloat = 0, line: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > 0 && x + s.width > width { x = 0; y += line + lineSpacing; line = 0 }
            x += s.width + spacing
            line = max(line, s.height)
        }
        return CGSize(width: width, height: y + line)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, line: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > bounds.minX && x + s.width > bounds.maxX { x = bounds.minX; y += line + lineSpacing; line = 0 }
            v.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(s))
            x += s.width + spacing
            line = max(line, s.height)
        }
    }
}
