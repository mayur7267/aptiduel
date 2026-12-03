import AppCore
import DesignSystem
import Tiko
import SwiftUI
import UIKit

// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints to open the chest. One
// 5-minute clock for the whole game: solve as many as you can against
// Tiko's score. A wrong gem costs 10 seconds. Some games slip in one or
// two gate puzzles (AND / OR / NOT) as surprise rounds. The clock only
// runs while a question is open, not while Tiko runs or explains.
public struct CodeRunnerView: View {
    @Environment(AppRouter.self) private var router

    enum Phase { case running, asking, answered, finished }

    static let runTime = RunLength.seconds(300), penalty = 10.0
    static let lineH: CGFloat = 34
    static let gems: [Color] = [Theme.cyan, Theme.lime, Color(hex: "ff8ad1"), Theme.violet]

    @State private var steps: [CodeStep] = []
    @State private var index = 0
    @State private var phase = Phase.running
    @State private var runLine = 0
    @State private var picked: Int?
    @State private var place: [Int?] = []
    @State private var right: Bool?
    @State private var timeLeft = runTime
    @State private var askedAt = Date()
    @State private var minus = false
    @State private var you = 0
    @State private var bot = 0
    @State private var combo = 0
    @State private var bestCombo = 0
    @State private var correct = 0
    @State private var gained = 0
    @State private var confetti = 0
    @State private var shake: CGFloat = 0
    @State private var bulbShake: CGFloat = 0
    @State private var newBest = false
    @State private var tikoLine = ""
    @State private var rise = false

    public init() {}

    private var step: CodeStep? { steps.indices.contains(index) ? steps[index] : nil }
    private var done: Bool { phase == .answered }

    public var body: some View {
        VStack(spacing: 10) {
            GameTopBar(title: "Code Runner", onClose: { router.close() }) {
                RunClock(seconds: timeLeft, live: phase == .asking)
                    .overlay(alignment: .bottom) {
                        if minus {
                            Text("−10s").font(.mono(13, .heavy)).foregroundStyle(Theme.red).fixedSize()
                                .offset(y: 20).transition(.move(edge: .top).combined(with: .opacity))
                        }
                    }
            }
            scoreRow
            hud
            if let step {
                switch step {
                case let .code(q): codeRound(q)
                case let .gates(p): gateRound(p)
                }
            }
            Spacer(minLength: 0)
            footer
        }
        .padding(.top, 8)
        .modifier(ShakeEffect(animatableData: shake))
        .overlay { ConfettiBurst(trigger: confetti, count: 40).frame(width: 2, height: 2).position(x: 200, y: 520) }
        .overlay { if phase == .finished { results.transition(.opacity.combined(with: .scale(scale: 0.94))) } }
        .task { start() }
        .task(id: "\(index)-\(phase == .running)") { await runCode() }
        .task(id: "\(index)-\(phase == .asking)") { await runClock() }
        .onChange(of: place) { _, next in checkGates(next) }
    }

    // MARK: Score and HUD

    private var scoreRow: some View {
        HStack(spacing: 10) {
            player("You", you, Theme.lime, leading: true)
            Spacer()
            Text("VS").font(.display(12, .heavy)).foregroundStyle(Theme.muted)
            Spacer()
            player("Tiko", bot, Theme.violet, leading: false)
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

    private func player(_ name: String, _ score: Int, _ color: Color, leading: Bool) -> some View {
        HStack(spacing: 8) {
            if !leading { Spacer(minLength: 0) }
            if leading {
                Text("★").font(.display(17, .heavy)).foregroundStyle(Theme.ink).frame(width: 40, height: 40).clay(color, radius: 12, depth: 3)
            }
            VStack(alignment: leading ? .leading : .trailing, spacing: 0) {
                Text(name).font(.ui(13, .bold)).foregroundStyle(Theme.text)
                Text("\(score)").font(.mono(20)).foregroundStyle(color).contentTransition(.numericText()).animation(.snappy, value: score)
            }
            if !leading {
                TikoView(mood: right == false ? .giggle : .happy, size: 34, still: true, interactive: false)
                    .frame(width: 40, height: 40).clay(color, radius: 12, depth: 3)
            }
        }
    }

    private var hud: some View {
        VStack(spacing: 8) {
            HStack {
                Text("✅ \(correct) solved").font(.ui(13, .heavy)).foregroundStyle(Theme.lime)
                Spacer()
                Group {
                    if combo >= 2 {
                        Text("🔥 COMBO ×\(combo)").foregroundStyle(Theme.orange)
                    } else if case .gates = step {
                        Text("⚡ GATE BREAK").foregroundStyle(Color(hex: "ffd66b"))
                    } else {
                        Text("QUESTION \(index + 1)").foregroundStyle(Theme.cyan)
                    }
                }
                .font(.ui(13, .heavy))
            }
            GeometryReader { geo in
                Capsule().fill(Theme.line).overlay(alignment: .leading) {
                    Capsule().fill(timeLeft <= 30 ? Theme.red : Theme.orange).frame(width: geo.size.width * max(0, timeLeft / Self.runTime))
                        .animation(.linear(duration: 0.1), value: timeLeft)
                }
            }
            .frame(height: 8)
            .opacity(phase == .asking ? 1 : 0.4)
        }
        .padding(.horizontal, 18)
    }

    // MARK: A code round

    private func codeRound(_ q: CodeQuestion) -> some View {
        VStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(Array(q.lines.enumerated()), id: \.offset) { i, line in
                    let at = i == q.ask && phase != .running
                    HStack(spacing: 8) {
                        HStack(spacing: 8) {
                            Text("\(i + 1)").foregroundStyle(Theme.faint)
                            highlighted(line)
                        }
                        .font(.mono(12.5, .medium))
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .foregroundStyle(i <= runLine ? Theme.text : Theme.faint)
                        .padding(.horizontal, 8)
                        .frame(height: 28)
                        .background(RoundedRectangle(cornerRadius: 9).fill(i <= runLine ? Theme.raised : .clear))
                        .overlay(RoundedRectangle(cornerRadius: 9).strokeBorder(Theme.lime, lineWidth: at ? 2 : 0))
                        if at {
                            Text(done ? q.label.replacingOccurrences(of: "?", with: "\(q.answer)") : q.label)
                                .font(.mono(12, .heavy)).foregroundStyle(Theme.ink).fixedSize()
                                .padding(.horizontal, 8).padding(.vertical, 3)
                                .clay(Color(hex: "ffd66b"), radius: 8, depth: 3)
                                .transition(.scale.combined(with: .opacity))
                        }
                    }
                    .frame(height: Self.lineH, alignment: .leading)
                }
            }
            .padding(.leading, 42).padding(.trailing, 10).padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .overlay(alignment: .topLeading) {
                TikoView(mood: phase == .running ? .happy : done ? (right == true ? .cheer : .sad) : .think, size: 30, still: true, interactive: false)
                    .offset(x: 6, y: 10 + CGFloat(runLine) * Self.lineH - 2)
                    .animation(.spring(response: 0.28, dampingFraction: 0.55), value: runLine)
            }
            .clay(Theme.surface, radius: 20, depth: 5, gloss: false)
            .padding(.horizontal, 16)
            .id(index)
            .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))

            HStack(spacing: 10) {
                Text(phase == .running ? "Tiko is running the code…" : "Tiko stops at line \(q.ask + 1). Pick the gem that opens the chest:")
                    .font(.ui(15, .bold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
                ClayChest(size: 60, open: done && right == true)
            }
            .padding(.horizontal, 18)

            HStack(spacing: 10) {
                ForEach(Array(q.options.enumerated()), id: \.offset) { i, v in
                    gem(v, i, q)
                }
            }
            .overlay(alignment: .top) {
                if done && right == true {
                    PopText(text: "+\(gained) · chest opens!", color: Color(hex: "ffd66b"), size: 20)
                        .offset(y: rise ? -34 : -10).opacity(rise ? 1 : 0)
                }
            }
        }
    }

    // Keywords violet, numbers orange, text in quotes yellow.
    private func highlighted(_ line: String) -> Text {
        let keywords: Set<String> = ["int", "for", "while", "if", "else", "return", "printf", "continue", "break", "char", "switch", "case", "default", "do", "void", "static", "double"]
        var out = Text("")
        var token = ""
        var inQuote = false
        func flush() {
            guard !token.isEmpty else { return }
            if keywords.contains(token) { out = out + Text(token).foregroundColor(Theme.violet) }
            else if Int(token) != nil { out = out + Text(token).foregroundColor(Theme.orange) }
            else { out = out + Text(token) }
            token = ""
        }
        for ch in line {
            if inQuote {
                token.append(ch)
                if ch == "\"" { out = out + Text(token).foregroundColor(Color(hex: "ffd66b")); token = ""; inQuote = false }
            } else if ch == "\"" {
                flush(); token = "\""; inQuote = true
            } else if ch.isLetter || ch.isNumber || ch == "_" {
                token.append(ch)
            } else {
                flush(); out = out + Text(String(ch))
            }
        }
        flush()
        return out
    }

    private func gem(_ value: Int, _ i: Int, _ q: CodeQuestion) -> some View {
        let color = Self.gems[i % Self.gems.count]
        let isAnswer = value == q.answer
        let wrong = done && picked == i && !isAnswer
        let dim = phase == .running || (done && !isAnswer && picked != i)
        return Button { pick(i, q) } label: {
            ZStack {
                GemShape(sides: i.isMultiple(of: 2) ? 6 : 5).fill(color.darker).offset(y: 5)
                GemShape(sides: i.isMultiple(of: 2) ? 6 : 5)
                    .fill(wrong ? AnyShapeStyle(Theme.red)
                          : AnyShapeStyle(RadialGradient(colors: [color.mix(.white, 0.55), color, color.mix(.black, 0.35)],
                                                         center: UnitPoint(x: 0.35, y: 0.28), startRadius: 0, endRadius: 60)))
                Ellipse().fill(Color.white.opacity(0.7)).frame(width: 18, height: 10).rotationEffect(.degrees(-30)).offset(x: -14, y: -20)
                Text("\(value)").font(.display(value >= 100 ? 20 : 26, .heavy)).foregroundStyle(Theme.ink).minimumScaleFactor(0.6)
            }
            .frame(width: 72, height: 72)
            .shadow(color: done && isAnswer ? Theme.lime : .black.opacity(0.4), radius: done && isAnswer ? 12 : 8, y: done && isAnswer ? 0 : 6)
            .scaleEffect(done && isAnswer ? 1.08 : 1)
            .opacity(dim ? 0.35 : 1)
            .modifier(ShakeEffect(animatableData: wrong ? 1 : 0))
            .animation(.spring(response: 0.35, dampingFraction: 0.5), value: done)
        }
        .buttonStyle(.plain)
        .disabled(phase != .asking)
        .accessibilityLabel("Answer \(value)")
    }

    // MARK: A gate round

    private func gateRound(_ p: GatePuzzle) -> some View {
        VStack(spacing: 8) {
            HStack(spacing: 12) {
                Text("⚡").font(.system(size: 26))
                VStack(alignment: .leading, spacing: 2) {
                    Text("GATE BREAK!").font(.display(16, .heavy)).foregroundStyle(Color(hex: "ffd66b"))
                    Text("Light the bulb. Use every gate in the tray.").font(.ui(13, .semibold)).foregroundStyle(Theme.soft)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .clay(Color(hex: "2a2440"), radius: 18, depth: 4, gloss: false)
            .padding(.horizontal, 16)
            GateBoard(puzzle: p, place: $place, active: phase == .asking, maxGap: 88, bulbShake: bulbShake)
                .frame(maxHeight: .infinity)
                .overlay {
                    if done && right == true { BurstSticker(text: "BULB\nLIT!", fill: Color(hex: "ffd84a"), size: 120).allowsHitTesting(false) }
                }
                .id(index)
        }
        .frame(maxHeight: .infinity)
    }

    // MARK: Footer

    @ViewBuilder
    private var footer: some View {
        VStack(spacing: 12) {
            if done {
                HStack(spacing: 12) {
                    TikoView(mood: right == true ? .cheer : .giggle, size: 48, interactive: false)
                    Text(right == true ? tip : "Wrong one 😂 −10s. \(tip)")
                        .font(.ui(14, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(12)
                .clay(Theme.surface, radius: 18, depth: 5, gloss: false)
                .transition(.move(edge: .bottom).combined(with: .opacity))
                Button(timeLeft <= 0 ? "SEE RESULTS" : "NEXT →") { next() }
                    .buttonStyle(ClayButtonStyle())
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 12)
        .animation(.spring(duration: 0.4), value: phase)
    }

    private var tip: String {
        if case let .code(q) = step { return q.tip }
        return "AND needs both inputs to be 1, OR needs at least one, and NOT flips a wire."
    }

    // MARK: Results

    private var results: some View {
        RunOver(score: you, tiko: bot, tikoLine: tikoLine,
                stats: [("You", "\(you)", Theme.lime), ("Tiko", "\(bot)", Theme.violet), ("Solved", "\(correct)", Color(hex: "ffd66b"))],
                newBest: newBest, best: "Best ever: \(GameRecords.best("code") ?? you) · best combo ×\(bestCombo)",
                again: restart, done: { router.close() })
    }

    // MARK: Game flow

    private func start() {
        guard steps.isEmpty else { return }
        var force = false
        #if DEBUG
        force = ProcessInfo.processInfo.arguments.contains("-CodeGateFirst")
        #endif
        load(CodeQuestions.run(forceGate: force))
    }

    private func load(_ run: [CodeStep]) {
        steps = run
        index = 0
        prepare(run[0])
    }

    private func prepare(_ s: CodeStep) {
        runLine = 0; picked = nil; right = nil; rise = false
        if case let .gates(p) = s { place = Array(repeating: nil, count: p.slots) } else { place = [] }
        phase = .running
    }

    // Tiko runs down the code a line at a time, then the question opens.
    private func runCode() async {
        guard phase == .running, let step else { return }
        if case let .code(q) = step {
            while runLine < q.ask {
                try? await Task.sleep(for: .milliseconds(300))
                guard !Task.isCancelled, phase == .running else { return }
                runLine += 1
                Haptics.shared.tick(0.25)
            }
        }
        try? await Task.sleep(for: .milliseconds(250))
        guard !Task.isCancelled, phase == .running else { return }
        askedAt = .now
        withAnimation(.spring(duration: 0.3)) { phase = .asking }
        Haptics.shared.tick(0.5)
    }

    // The run clock ticks only while a question is open. At zero the run ends.
    private func runClock() async {
        guard phase == .asking else { return }
        var lastWhole = Int(timeLeft.rounded(.up))
        while phase == .asking && !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(100))
            guard phase == .asking else { return }
            timeLeft = max(0, timeLeft - 0.1)
            let whole = Int(timeLeft.rounded(.up))
            if whole != lastWhole && whole <= 5 && whole > 0 { Haptics.shared.tick(0.4) }
            lastWhole = whole
            if timeLeft <= 0 { endRun(); return }
        }
    }

    private func pick(_ i: Int, _ q: CodeQuestion) {
        guard phase == .asking else { return }
        picked = i
        resolve(q.options[i] == q.answer)
    }

    private func checkGates(_ next: [Int?]) {
        guard phase == .asking, case let .gates(p) = step else { return }
        let g = next.map { $0.map { p.pieces[$0] } }
        if p.lit(g) { resolve(true) }
        else if next.compactMap({ $0 }).count == p.pieces.count {
            bulbShake = 0
            withAnimation(.linear(duration: 0.4)) { bulbShake = 1 }
            resolve(false)
        }
    }

    private func resolve(_ ok: Bool) {
        guard phase == .asking, let step else { return }
        let c = ok ? combo + 1 : 0
        // Speed bonus: up to 40 for an answer within a few seconds, gone by 20 s (40 s on gates).
        let slow: Double = if case .gates = step { 40 } else { 20 }
        let quick = max(0, 1 - Date().timeIntervalSince(askedAt) / slow)
        let pts = ok ? 100 + Int((40 * quick).rounded()) + (c >= 2 ? 10 * (c - 1) : 0) : 0
        combo = c
        bestCombo = max(bestCombo, c)
        gained = pts
        if Double.random(in: 0..<1) < 0.7 { bot += 100 + Int.random(in: 0...35) }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) {
            right = ok
            you += pts
            if !ok { timeLeft = max(0, timeLeft - Self.penalty); minus = true }
            phase = .answered
        }
        if ok {
            correct += 1
            confetti += 1
            Haptics.shared.slam()
            withAnimation(.easeOut(duration: 0.6).delay(0.1)) { rise = true }
        } else {
            UINotificationFeedbackGenerator().notificationOccurred(.error)
            Task {
                try? await Task.sleep(for: .milliseconds(1100))
                withAnimation { minus = false }
            }
            shake = 0
            withAnimation(.linear(duration: 0.35)) { shake = 1 }
            // Show the answer on a gate round.
            if case let .gates(p) = step {
                var used = Set<Int>()
                let answer: [Int?] = p.solution.map { g in
                    guard let g, let k = p.pieces.indices.first(where: { p.pieces[$0] == g && !used.contains($0) }) else { return nil }
                    used.insert(k)
                    return k
                }
                withAnimation(.spring(response: 0.45, dampingFraction: 0.7).delay(0.3)) { place = answer }
            }
        }
    }

    private func endRun() {
        guard phase != .finished else { return }
        newBest = you > 0 && GameRecords.submit("code", you)
        tikoLine = TikoRival.line(you: you, tiko: bot, extra: ["Wrong gem, right confidence 😂", "My code runs. Yours… crashed 💥😂"])
        withAnimation(.spring(duration: 0.45)) { phase = .finished }
        if you > bot { Haptics.shared.fanfare(); confetti += 1 } else { Haptics.shared.rumble() }
    }

    private func next() {
        if timeLeft <= 0 { endRun(); return }
        if index + 1 >= steps.count { steps += CodeQuestions.run() } // a very fast run
        withAnimation(.spring(duration: 0.4)) {
            index += 1
            prepare(steps[index])
        }
    }

    private func restart() {
        you = 0; bot = 0; timeLeft = Self.runTime; combo = 0; bestCombo = 0; correct = 0; newBest = false; minus = false
        withAnimation(.spring(duration: 0.4)) { load(CodeQuestions.run()) }
    }
}

// A cut gem: a pentagon or hexagon with rounded points.
nonisolated struct GemShape: Shape {
    var sides: Int

    func path(in r: CGRect) -> Path {
        var p = Path()
        let c = CGPoint(x: r.midX, y: r.midY), rad = min(r.width, r.height) / 2
        let start: CGFloat = sides == 5 ? -.pi / 2 : 0
        for i in 0..<sides {
            let a = start + CGFloat(i) / CGFloat(sides) * 2 * .pi
            let pt = CGPoint(x: c.x + cos(a) * rad, y: c.y + sin(a) * rad * (sides == 5 ? 1.02 : 0.92))
            i == 0 ? p.move(to: pt) : p.addLine(to: pt)
        }
        p.closeSubpath()
        return p
    }
}
