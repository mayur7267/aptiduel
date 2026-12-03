import AppCore
import DesignSystem
import Tiko
import SwiftUI

// Dart Range: estimate the answer by throwing a dart at a number line.
// One 5-minute clock: throw at as many questions as you can against Tiko,
// whose dart shows as a ghost. Tiko teases you when its dart lands closer,
// and at the end if it wins. The clock only runs while you aim.
// Closer throws score more; a fast throw adds a speed bonus, and great
// throws in a row build a combo.
public struct DartRangeView: View {
    @Environment(AppRouter.self) private var router

    enum Phase { case aiming, flying, landed, finished }

    static let runTime = RunLength.seconds(300)

    @State private var questions = DartQuestions.round()
    @State private var index = 0
    @State private var aim = 0.5 // 0...1 along the line
    @State private var phase = Phase.aiming
    @State private var timeLeft = runTime
    @State private var aimedAt = Date()
    @State private var you = 0
    @State private var bot = 0
    @State private var combo = 0
    @State private var bestCombo = 0
    @State private var bulls = 0
    @State private var hit: DartHit?
    @State private var gained = 0
    @State private var botGuess = 0.0
    @State private var flight: CGFloat = 0
    @State private var shake: CGFloat = 0
    @State private var confetti = 0
    @State private var lastStep = -1
    @State private var newBest = false
    @State private var pointsRise = false
    @State private var tikoCloser = false
    @State private var tikoLine = ""

    public init() {}

    private var q: DartQuestion { questions[index] }

    public var body: some View {
        VStack(spacing: 12) {
            GameTopBar(title: "Dart Range", onClose: { router.close() }) {
                RunClock(seconds: timeLeft, live: phase == .aiming)
            }
            scoreRow
            hud
            questionCard
            range
            footer
        }
        .padding(.top, 8)
        .modifier(ShakeEffect(animatableData: shake))
        .overlay { ConfettiBurst(trigger: confetti, count: 40).frame(width: 2, height: 2).position(x: 200, y: 330) }
        .overlay { if phase == .finished { results.transition(.opacity.combined(with: .scale(scale: 0.94))) } }
        .task(id: "\(index)-\(phase == .aiming)") { await runClock() }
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
            if leading { badge(name, color) }
            VStack(alignment: leading ? .leading : .trailing, spacing: 0) {
                Text(name).font(.ui(13, .bold)).foregroundStyle(Theme.text)
                Text("\(score)").font(.mono(20)).foregroundStyle(color).contentTransition(.numericText())
                    .animation(.snappy, value: score)
            }
            if !leading { badge(name, color) }
        }
    }

    @ViewBuilder
    private func badge(_ name: String, _ color: Color) -> some View {
        if name == "You" {
            Text("★").font(.display(17, .heavy)).foregroundStyle(Theme.ink)
                .frame(width: 40, height: 40)
                .clay(color, radius: 12, depth: 3)
        } else {
            TikoView(mood: tikoCloser && phase == .landed ? .giggle : .happy, size: 34, still: true, interactive: false)
                .frame(width: 40, height: 40)
                .clay(color, radius: 12, depth: 3)
        }
    }

    private var hud: some View {
        HStack {
            Text(combo >= 2 ? "🔥 COMBO ×\(combo)" : "🎯 Aim close")
                .font(.ui(13, .heavy))
                .foregroundStyle(combo >= 2 ? Theme.orange : Theme.faint)
                .scaleEffect(combo >= 2 ? 1.06 : 1)
                .animation(.spring(response: 0.3, dampingFraction: 0.5), value: combo)
            Spacer()
            Text("Bull's eyes \(bulls)").font(.ui(13, .heavy)).foregroundStyle(Color(hex: "ffd66b"))
        }
        .padding(.horizontal, 18)
    }

    private var questionCard: some View {
        VStack(spacing: 10) {
            Text(q.prompt)
                .font(.display(q.prompt.count > 18 ? 22 : 34, .heavy))
                .foregroundStyle(Theme.text)
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.6)
                .lineLimit(2)
                .contentTransition(.opacity)
            GeometryReader { geo in
                let f = max(0, timeLeft / Self.runTime)
                Capsule().fill(Theme.line)
                    .overlay(alignment: .leading) {
                        Capsule().fill(timeLeft <= 30 ? Theme.red : Theme.orange).frame(width: geo.size.width * f)
                            .animation(.linear(duration: 0.1), value: timeLeft)
                    }
            }
            .frame(width: 220, height: 8)
            .opacity(phase == .aiming ? 1 : 0.4)
        }
        .padding(.vertical, 16)
        .padding(.horizontal, 14)
        .frame(maxWidth: .infinity)
        .chunky(Theme.raised, radius: 20)
        .padding(.horizontal, 16)
        .id(index)
        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
    }

    // MARK: The range

    private var range: some View {
        GeometryReader { geo in
            let w = geo.size.width, pad: CGFloat = 26
            let boardY = geo.size.height * 0.58
            let x = { (f: Double) in pad + CGFloat(f) * (w - pad * 2) }
            let target = CGPoint(x: x(aim), y: boardY)
            ZStack(alignment: .topLeading) {
                Color.clear
                // Aim line while aiming.
                if phase == .aiming {
                    Path { p in p.move(to: CGPoint(x: target.x, y: 30)); p.addLine(to: CGPoint(x: target.x, y: boardY)) }
                        .stroke(Theme.lime.opacity(0.7), style: StrokeStyle(lineWidth: 2.5, dash: [4, 7]))
                    Text("≈ " + format(aim * q.lineMax) + (q.unit == "km" ? " km" : ""))
                        .font(.mono(15, .heavy)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 10).padding(.vertical, 5)
                        .chunky(Theme.lime, radius: 10, shadow: Theme.limePop, depth: 3)
                        .fixedSize()
                        .position(x: min(max(target.x, 50), w - 50), y: 14)
                }
                board(w: w, pad: pad, y: boardY, x: x)
                // The bull's-eye zone and the exact answer, once the dart lands.
                if phase == .landed || phase == .finished {
                    let ax = x(q.answer / q.lineMax)
                    Rectangle().fill(Theme.lime.opacity(0.45))
                        .frame(width: max(6, (w - pad * 2) * 0.03), height: 40)
                        .position(x: ax, y: boardY + 20)
                    VStack(spacing: 2) {
                        Text("exact " + format(q.answer)).font(.mono(12, .heavy)).foregroundStyle(Theme.ink)
                            .padding(.horizontal, 8).padding(.vertical, 4)
                            .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: "ffd66b")))
                        Triangle().fill(Color(hex: "ffd66b")).frame(width: 12, height: 8)
                    }
                    .fixedSize()
                    .position(x: min(max(ax, 50), w - 50), y: boardY + 88)
                    .transition(.scale(scale: 0.4).combined(with: .opacity))
                    DartShape(fins: Theme.violet).opacity(0.5)
                        .frame(width: 20, height: 64)
                        .rotationEffect(.degrees(14), anchor: .bottom)
                        .position(x: x(botGuess / q.lineMax), y: boardY - 28)
                    Text("Tiko").font(.mono(10, .heavy)).foregroundStyle(Theme.violet)
                        .fixedSize()
                        .position(x: min(max(x(botGuess / q.lineMax) + 10, 50), w - 50), y: boardY - 70)
                }
                // Your dart: hovering over the aim, then thrown from below and stuck.
                if phase == .aiming {
                    DartShape(fins: Theme.lime)
                        .frame(width: 24, height: 76)
                        .position(x: target.x, y: boardY - 78)
                        .opacity(0.85)
                } else {
                    DartShape(fins: Theme.lime)
                        .frame(width: 24, height: 76)
                        .modifier(FlightEffect(progress: flight,
                                               from: CGPoint(x: w * 0.12 - target.x, y: geo.size.height + 40 - boardY),
                                               peak: CGPoint(x: (w * 0.12 - target.x) / 2, y: -geo.size.height * 0.55)))
                        .position(x: target.x, y: boardY - 34)
                }
                // Result sticker and points.
                if let hit, phase == .landed {
                    Group {
                        if hit == .bullseye {
                            BurstSticker(text: "BULL'S\nEYE!", size: 120)
                                .rotationEffect(.degrees(-8))
                        } else {
                            PopText(text: hit.label, color: hit == .miss ? Theme.red : hit == .great ? Theme.lime : Theme.orange, size: 26)
                                .rotationEffect(.degrees(-5))
                        }
                    }
                    .position(x: min(max(target.x, 80), w - 80), y: boardY - 95)
                    .transition(.scale(scale: 2.2).combined(with: .opacity))
                    if gained > 0 {
                        PopText(text: "+\(gained)", color: Theme.lime, size: 24)
                            .position(x: min(max(target.x + 56, 60), w - 50), y: boardY - 50)
                            .offset(y: pointsRise ? -20 : 10)
                            .opacity(pointsRise ? 1 : 0)
                    }
                }
            }
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0).onChanged { v in
                guard phase == .aiming else { return }
                let f = DartAim.snap(min(max((v.location.x - pad) / (w - pad * 2), 0), 1), q.lineMax)
                aim = f
                let step = Int(f * 40)
                if step != lastStep { lastStep = step; Haptics.shared.tick(step % 10 == 0 ? 0.55 : 0.22) }
            })
        }
        .frame(maxHeight: .infinity)
        .padding(.horizontal, 6)
    }

    private func board(w: CGFloat, pad: CGFloat, y: CGFloat, x: @escaping (Double) -> CGFloat) -> some View {
        return ZStack(alignment: .topLeading) {
            HStack(spacing: 0) {
                ForEach(0..<6, id: \.self) { i in Rectangle().fill(Color.white.opacity(i.isMultiple(of: 2) ? 0.06 : 0)) }
            }
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .clay(Color(hex: "d39558"), radius: 14, depth: 7)
            .frame(width: w - 12, height: 40)
            .position(x: w / 2, y: y + 20)
            ForEach(0...20, id: \.self) { i in
                Rectangle().fill(Theme.ink.opacity(i % 5 == 0 ? 0.55 : 0.25))
                    .frame(width: i % 5 == 0 ? 3 : 2, height: i % 5 == 0 ? 30 : 14)
                    .position(x: x(Double(i) / 20), y: y + (i % 5 == 0 ? 20 : 13))
            }
            // Quarter marks only when they're whole numbers (no "62.5").
            ForEach(Array(stride(from: 0, through: 4, by: q.lineMax.truncatingRemainder(dividingBy: 4) == 0 ? 1 : 2)), id: \.self) { i in
                Text(format(q.lineMax * Double(i) / 4)).font(.mono(12, .bold)).foregroundStyle(Theme.muted)
                    .fixedSize()
                    .position(x: x(Double(i) / 4), y: y + 56)
            }
        }
    }

    // MARK: Footer

    @ViewBuilder
    private var footer: some View {
        VStack(spacing: 12) {
            if phase == .landed, let hit {
                HStack(spacing: 12) {
                    TikoView(mood: tikoCloser ? .giggle : hit.keepsCombo ? .cheer : hit == .miss ? .sad : .happy, size: 50, interactive: false)
                    Text(tikoCloser ? "Mine's closer 😏 " + q.tip : q.tip).font(.ui(14, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(12)
                .chunky(Theme.surface, radius: 18, border: Theme.line)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
            // Fine aim: drag to get close, then step to the exact number. Hold to repeat.
            if phase == .aiming {
                HStack(spacing: 10) {
                    nudgeButton("−", -1)
                    Text("≈ " + format(aim * q.lineMax) + (q.unit == "km" ? " km" : ""))
                        .font(.mono(20, .heavy)).foregroundStyle(Theme.lime)
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .clay(Theme.surface, radius: 16, depth: 4, gloss: false)
                    nudgeButton("+", 1)
                }
            }
            Button {
                phase == .aiming ? throwDart() : next()
            } label: {
                Text(phase == .aiming ? "THROW 🎯" : timeLeft <= 0 ? "SEE RESULTS" : "NEXT →")
                    .font(.display(18, .heavy))
            }
            .buttonStyle(ClayButtonStyle())
            .disabled(phase == .flying)
        }
        .padding(.horizontal, 16)
        .padding(.bottom, 12)
        .animation(.spring(duration: 0.4), value: phase)
    }

    private func nudgeButton(_ label: String, _ dir: Int) -> some View {
        Button {
            guard phase == .aiming else { return }
            let next = DartAim.snap(aim + Double(dir) * DartAim.step(q.lineMax) / q.lineMax, q.lineMax)
            if next != aim { aim = next; Haptics.shared.tick(0.35) }
        } label: {
            Text(label).font(.display(26, .heavy))
        }
        .buttonStyle(ClayButtonStyle(color: Theme.raised, foreground: Theme.text, radius: 16, height: 52, fullWidth: false, size: 26))
        .frame(width: 52)
        .buttonRepeatBehavior(.enabled)
        .accessibilityLabel(dir < 0 ? "Aim lower" : "Aim higher")
    }

    // MARK: Results

    private var results: some View {
        RunOver(score: you, tiko: bot, tikoLine: tikoLine,
                stats: [("You", "\(you)", Theme.lime), ("Tiko", "\(bot)", Theme.violet), ("Bull's eyes", "\(bulls)", Color(hex: "ffd66b"))],
                newBest: newBest, best: "Best ever: \(GameRecords.best("dart") ?? you) · best combo ×\(bestCombo)",
                again: restart, done: { router.close() })
    }

    // MARK: Game flow

    // The run clock ticks only while you aim. At zero the run ends.
    private func runClock() async {
        guard phase == .aiming else { return }
        aimedAt = .now
        var lastWhole = Int(timeLeft.rounded(.up))
        while phase == .aiming && !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(100))
            guard phase == .aiming else { return }
            timeLeft = max(0, timeLeft - 0.1)
            let whole = Int(timeLeft.rounded(.up))
            if whole != lastWhole && whole <= 5 && whole > 0 { Haptics.shared.tick(0.4) }
            lastWhole = whole
            if timeLeft <= 0 { endRun(); return }
        }
    }

    private func throwDart() {
        guard phase == .aiming else { return }
        // The dart appears back at the thrower, then flies in.
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) { flight = 0; phase = .flying }
        Haptics.shared.tick(0.5)
        Task {
            try? await Task.sleep(for: .milliseconds(30))
            withAnimation(.easeIn(duration: 0.42)) { flight = 1 }
            try? await Task.sleep(for: .milliseconds(440))
            land()
        }
    }

    private func land() {
        let guess = aim * q.lineMax
        let h = DartHit(error: guess - q.answer, lineMax: q.lineMax)
        combo = h.keepsCombo ? combo + 1 : 0
        bestCombo = max(bestCombo, combo)
        if h == .bullseye { bulls += 1 }
        // Speed bonus: up to 30 for a quick throw, gone after 12 s.
        let speed = h == .miss ? 0 : Int((30 * max(0, 1 - Date().timeIntervalSince(aimedAt) / 12)).rounded())
        gained = h.points + speed + (combo >= 2 ? 10 * (combo - 1) : 0)
        botGuess = DartBot.guess(q)
        let bh = DartHit(error: botGuess - q.answer, lineMax: q.lineMax)
        tikoCloser = abs(botGuess - q.answer) < abs(guess - q.answer) && h != .bullseye
        pointsRise = false
        withAnimation(.spring(response: 0.35, dampingFraction: 0.55)) {
            hit = h
            phase = .landed
            you += gained
            bot += bh.points + (bh == .miss ? 0 : Int.random(in: 5...22))
        }
        withAnimation(.easeOut(duration: 0.6).delay(0.15)) { pointsRise = true }
        shake = 0
        withAnimation(.linear(duration: 0.35)) { shake = h == .miss ? 0.5 : 1 }
        switch h {
        case .bullseye: Haptics.shared.slam(); confetti += 1
        case .great: Haptics.shared.slam()
        case .good, .close: Haptics.shared.thud()
        case .miss: Haptics.shared.tick(0.35)
        }
    }

    private func endRun() {
        guard phase != .finished else { return }
        newBest = you > 0 && GameRecords.submit("dart", you)
        tikoLine = TikoRival.line(you: you, tiko: bot, extra: ["My ghost dart says hi 👻🎯", "Maybe estimate before you throw? 😂"])
        withAnimation(.spring(duration: 0.45)) { phase = .finished }
        if you > bot { Haptics.shared.fanfare(); confetti += 1 } else { Haptics.shared.rumble() }
    }

    private func next() {
        if timeLeft <= 0 { endRun(); return }
        if index + 2 >= questions.count { questions += DartQuestions.more(after: questions) }
        withAnimation(.spring(duration: 0.4)) {
            hit = nil
            tikoCloser = false
            phase = .aiming
            aim = 0.5
            index += 1
        }
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) { flight = 0 }
    }

    private func restart() {
        withAnimation(.spring(duration: 0.4)) {
            questions = DartQuestions.round()
            index = 0; you = 0; bot = 0; combo = 0; bestCombo = 0; bulls = 0; timeLeft = Self.runTime
            hit = nil; aim = 0.5; phase = .aiming; newBest = false; tikoCloser = false
        }
        flight = 0 // the clock restarts with the new index
    }

    private func format(_ v: Double) -> String {
        if q.lineMax >= 100 || v.rounded() == v { return String(Int(v.rounded())) }
        return String(format: "%.1f", v)
    }
}

// A dart pointing down: glossy fins at the top, a steel shaft and tip.
struct DartShape: View {
    var fins: Color

    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            var fin = Path()
            fin.move(to: CGPoint(x: w / 2, y: h * 0.06))
            fin.addLine(to: CGPoint(x: w, y: 0))
            fin.addLine(to: CGPoint(x: w / 2, y: h * 0.32))
            fin.addLine(to: CGPoint(x: 0, y: 0))
            fin.closeSubpath()
            c.fill(fin.offsetBy(dx: 0, dy: 2), with: .color(fins.darker))
            c.fill(fin, with: .linearGradient(Gradient(colors: [fins.mix(.white, 0.45), fins, fins.mix(.black, 0.25)]),
                                              startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: w, y: h * 0.3)))
            let shaft = Path(roundedRect: CGRect(x: w / 2 - 3, y: h * 0.18, width: 6, height: h * 0.58), cornerRadius: 3)
            c.fill(shaft, with: .linearGradient(Gradient(colors: [Color(hex: "ffffff"), Color(hex: "c3cad8"), Color(hex: "7e889e")]),
                                                startPoint: CGPoint(x: w / 2 - 3, y: 0), endPoint: CGPoint(x: w / 2 + 3, y: 0)))
            var tip = Path()
            tip.move(to: CGPoint(x: w / 2 - 4, y: h * 0.74))
            tip.addLine(to: CGPoint(x: w / 2 + 4, y: h * 0.74))
            tip.addLine(to: CGPoint(x: w / 2, y: h))
            tip.closeSubpath()
            c.fill(tip, with: .linearGradient(Gradient(colors: [Color(hex: "eef1f7"), Color(hex: "8a93a8")]),
                                              startPoint: CGPoint(x: w / 2 - 4, y: 0), endPoint: CGPoint(x: w / 2 + 4, y: 0)))
        }
        .shadow(color: .black.opacity(0.35), radius: 3, x: 2, y: 4)
    }
}

nonisolated struct Triangle: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.midX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

// Moves a view along a curve from `from` (an offset from where it ends)
// through `peak`, to its own place, turning it to follow the path. At
// progress 0 it sits at the thrower; at 1 it's stuck in the board.
nonisolated struct FlightEffect: GeometryEffect {
    var progress: CGFloat
    var from: CGPoint
    var peak: CGPoint

    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    func effectValue(size: CGSize) -> ProjectionTransform {
        let t = progress, u = 1 - t
        // Quadratic Bézier from `from` via `peak` to the origin.
        let x = u * u * from.x + 2 * u * t * peak.x
        let y = u * u * from.y + 2 * u * t * peak.y
        let dx = 2 * u * (peak.x - from.x) + 2 * t * (0 - peak.x)
        let dy = 2 * u * (peak.y - from.y) + 2 * t * (0 - peak.y)
        // The dart is drawn pointing down (+y); turn it to face its direction.
        let angle = atan2(dy, dx) - .pi / 2
        let lean = t >= 1 ? CGFloat(0.28) : angle
        var tr = CGAffineTransform(translationX: x, y: y)
        tr = tr.translatedBy(x: size.width / 2, y: size.height)
        tr = tr.rotated(by: progress == 0 ? 0 : lean)
        tr = tr.translatedBy(x: -size.width / 2, y: -size.height)
        return ProjectionTransform(tr)
    }
}
