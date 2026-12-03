import AppCore
import DesignSystem
import Domain
import SwiftUI
import Tiko

// Sprint's screens: pick a subject, 3-2-1, the run (one fuse for the whole
// three minutes, a score that pops, flames for the combo), and the end
// card with the week's board.
public struct SprintView: View {
    @Bindable var model: SprintViewModel

    public init(model: SprintViewModel) { self.model = model }

    public var body: some View {
        ZStack {
            Theme.ink.ignoresSafeArea()
            switch model.stage {
            case .pick: pick
            case let .count(n): countdown(n)
            case .run: run
            case .done: done
            }
        }
        .task { await model.loadBoard() }
    }

    // MARK: Pick

    private var pick: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                HStack {
                    CloseButton { model.close() }
                    Spacer()
                    Text("WEEKLY BOARD").font(.mono(11, .bold)).tracking(1.2).foregroundStyle(Theme.muted)
                        .padding(.horizontal, 12).frame(height: 32)
                        .background(Capsule().fill(Theme.surface)).overlay(Capsule().strokeBorder(Theme.line))
                }
                HStack(alignment: .bottom, spacing: 12) {
                    TikoView(mood: .point, size: 66)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("3 MINUTES").font(.mono(10, .heavy)).tracking(1).foregroundStyle(Theme.ink)
                            .padding(.horizontal, 6).padding(.vertical, 3)
                            .background(RoundedRectangle(cornerRadius: 5).fill(Theme.orange))
                            .rotationEffect(.degrees(-2))
                        Text("Sprint").font(.display(30)).foregroundStyle(Theme.text)
                        Text("As many as you can. Three right in a row doubles your points.")
                            .font(.ui(14)).foregroundStyle(Theme.muted).fixedSize(horizontal: false, vertical: true)
                    }
                }
                if let error = model.error { ErrorNote(error) { model.again() } }
                HStack(spacing: 8) {
                    ForEach(SprintSubject.allCases) { s in subjectButton(s) }
                }
                HStack(spacing: 8) {
                    multiplierTile("×1", "1-2 in a row", Theme.soft, flame: false)
                    multiplierTile("×2", "3-5 in a row", Theme.orange, flame: true)
                    multiplierTile("×3", "6+ in a row", Theme.red, flame: true)
                }
                Button {
                    model.again()
                } label: {
                    Label("Start \(model.subject.subject.label) sprint", systemImage: "bolt.fill").font(.ui(17, .bold))
                }
                .buttonStyle(PressableStyle(fill: Theme.text, foreground: Theme.ink, pop: SubjectLook.of(model.subject.subject).pop, radius: 16, height: 56))
                .accessibilityIdentifier("sprint-start")
                WeekBoardView(board: model.board, subject: model.subject)
            }
            .padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 32)
        }
    }

    private func subjectButton(_ s: SprintSubject) -> some View {
        let look = SubjectLook.of(s.subject)
        let on = model.subject == s
        let blurb = switch s {
        case .aptitude: "Quick quant and reasoning"
        case .english: "Words, grammar, idioms"
        case .gk: "India, science, the world"
        }
        return Button {
            withAnimation(.snappy) { model.subject = s }
        } label: {
            VStack(alignment: .leading, spacing: 4) {
                Text(look.glyph).font(.mono(17, .heavy)).foregroundStyle(on ? Theme.ink : look.fill)
                Text(s.subject.label).font(.display(15)).foregroundStyle(on ? Theme.ink : Theme.text)
                Text(blurb).font(.ui(11, .semibold)).foregroundStyle(on ? Theme.ink.opacity(0.75) : Theme.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(12)
            .frame(maxWidth: .infinity, minHeight: 112, alignment: .topLeading)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(on ? look.fill : Theme.surface))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(on ? look.edge : Theme.line, lineWidth: 2))
        }
        .buttonStyle(CardPressStyle(radius: 16, pop: on ? look.pop : Theme.ink))
        .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
        .accessibilityIdentifier("sprint-\(s.rawValue)")
    }

    private func multiplierTile(_ m: String, _ note: String, _ color: Color, flame: Bool) -> some View {
        VStack(spacing: 2) {
            HStack(spacing: 2) {
                if flame { Image(systemName: "flame.fill").font(.system(size: 14, weight: .bold)) }
                Text(m).font(.display(18, .heavy))
            }
            .foregroundStyle(color)
            Text(note).font(.ui(11)).foregroundStyle(Theme.muted)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Theme.surface))
        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Theme.line))
    }

    // MARK: Countdown

    private func countdown(_ n: Int) -> some View {
        VStack(spacing: 14) {
            Text("\(model.subject.subject.label.uppercased()) SPRINT").font(.mono(12, .bold)).tracking(2)
                .foregroundStyle(SubjectLook.of(model.subject.subject).fill)
            Text(n > 0 ? "\(n)" : "GO!")
                .font(.display(104, .heavy)).foregroundStyle(Theme.text)
                .id(n)
                .transition(.scale(scale: 2.2).combined(with: .opacity))
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.6), value: n)
        .sensoryFeedback(.impact(weight: .medium), trigger: n)
    }

    // MARK: Run

    private var run: some View {
        TimelineView(.periodic(from: .now, by: 0.1)) { ctx in
            let left = max(0, model.deadline.timeIntervalSince(ctx.date))
            runBody(left: left)
                .onChange(of: left <= 0) { _, out in if out { Task { await model.finish() } } }
        }
    }

    private func runBody(left: TimeInterval) -> some View {
        let s = model.state
        let look = SubjectLook.of(model.subject.subject)
        let urgent = left < 15
        let secs = Int(left.rounded(.up))
        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                CloseButton { Task { await model.finish() } }.accessibilityLabel("End sprint")
                Spacer()
                Text(String(format: "%d:%02d", secs / 60, secs % 60))
                    .font(.mono(24, .heavy)).monospacedDigit()
                    .foregroundStyle(urgent ? Theme.orange : Theme.text)
                    .scaleEffect(urgent && Int(left * 2) % 2 == 0 ? 1.08 : 1)
                    .animation(.easeOut(duration: 0.2), value: Int(left * 2))
                Spacer()
                ZStack(alignment: .topTrailing) {
                    Text("\(s?.score ?? 0)").font(.display(30, .heavy)).monospacedDigit().foregroundStyle(look.fill)
                        .contentTransition(.numericText(value: Double(s?.score ?? 0)))
                        .animation(.snappy, value: s?.score)
                    if let pop = model.pop {
                        PopUp(text: pop.text, good: pop.good).id(pop.id).offset(y: -26)
                    }
                }
            }
            // The fuse: one bar for the whole run.
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(Theme.line)
                    Capsule().fill(urgent ? Theme.orange : Theme.lime)
                        .frame(width: max(0, geo.size.width * left / model.total))
                }
            }
            .frame(height: 12)
            .accessibilityElement().accessibilityLabel("Time left").accessibilityValue("\(secs) seconds")
            comboMeter
            if let q = s?.question {
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 8) {
                        Text(q.topic).font(.ui(12, .semibold)).foregroundStyle(Theme.soft)
                            .padding(.horizontal, 10).padding(.vertical, 5)
                            .background(RoundedRectangle(cornerRadius: 8).fill(Theme.raised))
                        Text("#\(q.idx + 1)").font(.mono(12, .semibold)).foregroundStyle(Theme.faint)
                    }
                    Text(q.body).font(.ui(18, .semibold)).foregroundStyle(Theme.text).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 8)
                    VStack(spacing: 10) {
                        ForEach(Array(q.options.enumerated()), id: \.offset) { i, text in
                            SprintOption(index: i, text: text, phase: model.phase, chosen: model.chosen, reveal: model.reveal) {
                                Task { await model.answer(i) }
                            }
                        }
                        Button("Skip (resets the combo)") { Task { await model.answer(nil) } }
                            .font(.ui(14, .semibold)).foregroundStyle(Theme.muted)
                            .frame(height: 40)
                            .disabled(model.phase != .question)
                    }
                }
                .id(q.idx)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
            } else {
                Spinner("Next question")
            }
        }
        .padding(.horizontal, 16).padding(.top, 8).padding(.bottom, 12)
        .animation(.snappy(duration: 0.28), value: s?.question?.idx)
    }

    private var comboMeter: some View {
        let mult = model.multiplier
        let combo = model.combo
        let toNext = combo >= 6 ? 0 : combo >= 3 ? 6 - combo : 3 - combo
        return HStack {
            HStack(spacing: 6) {
                ForEach(1...3, id: \.self) { m in
                    Image(systemName: "flame.fill")
                        .font(.system(size: m <= mult ? 19 : 15, weight: .bold))
                        .foregroundStyle(m <= mult ? (m == 3 ? Theme.red : m == 2 ? Theme.orange : Theme.soft) : Theme.lineStrong)
                        .symbolEffect(.bounce, value: mult >= m && m > 1)
                }
                Text("×\(mult)").font(.display(18, .heavy))
                    .foregroundStyle(mult == 3 ? Theme.red : mult == 2 ? Theme.orange : Theme.soft)
                    .contentTransition(.numericText())
            }
            Spacer()
            Text(combo > 0 ? "\(combo) in a row" + (toNext > 0 ? " · \(toNext) to ×\(mult + 1)" : "") : "Get 3 in a row for ×2")
                .font(.ui(12, .semibold)).foregroundStyle(Theme.muted)
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Theme.surface))
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(Theme.line))
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: mult)
        .sensoryFeedback(.success, trigger: mult) { old, new in new > old }
    }

    // MARK: Done

    private var done: some View {
        let s = model.state
        let look = SubjectLook.of(model.subject.subject)
        let score = s?.score ?? 0
        let pb = score > 0 && (s?.bestBefore == nil || score > (s?.bestBefore ?? 0))
        let acc = (s?.answered ?? 0) > 0 ? Int((100 * Double(s?.correct ?? 0) / Double(s?.answered ?? 1)).rounded()) : 0
        return ScrollView {
            VStack(spacing: 16) {
                Stamp(text: "TIME!")
                VStack(spacing: 2) {
                    Text("\(model.subject.subject.label.uppercased()) SPRINT").font(.mono(11, .bold)).tracking(2).foregroundStyle(look.fill)
                    Text("\(score)").font(.display(72, .heavy)).foregroundStyle(look.fill)
                    if pb {
                        Text("NEW BEST").font(.mono(12, .heavy)).foregroundStyle(Theme.ink)
                            .padding(.horizontal, 8).padding(.vertical, 3)
                            .background(RoundedRectangle(cornerRadius: 6).fill(Theme.sun))
                            .rotationEffect(.degrees(-3))
                            .popIn(0.4)
                    }
                }
                HStack(spacing: 8) {
                    stat("Right", "\(s?.correct ?? 0)/\(s?.answered ?? 0)")
                    stat("Accuracy", "\(acc)%")
                    stat("Best combo", "\(s?.bestCombo ?? 0)")
                }
                if let rank = s?.weekRank, let players = s?.weekPlayers {
                    Label("#\(rank) of \(players) this week", systemImage: "trophy.fill")
                        .font(.ui(14, .semibold)).foregroundStyle(Theme.soft)
                }
                HStack(spacing: 10) {
                    Button { model.again() } label: { Label("Again", systemImage: "bolt.fill") }
                        .buttonStyle(PressableStyle(fill: Theme.text, foreground: Theme.ink, pop: look.pop, radius: 16, height: 56))
                    Button("Subject") { model.pick() }
                        .buttonStyle(PressableStyle(fill: Theme.surface, foreground: Theme.text, pop: Theme.ink, border: Theme.line, radius: 16, height: 56, fullWidth: false))
                }
                WeekBoardView(board: model.board, subject: model.subject)
                Button("Done") { model.close() }.font(.ui(15, .semibold)).foregroundStyle(Theme.muted).frame(height: 44)
            }
            .padding(.horizontal, 16).padding(.top, 28).padding(.bottom, 32)
        }
        .sensoryFeedback(.success, trigger: model.stage)
    }

    private func stat(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(label).font(.ui(12, .semibold)).foregroundStyle(Theme.muted)
            Text(value).font(.mono(22, .heavy)).foregroundStyle(Theme.text)
        }
        .frame(maxWidth: .infinity).padding(.vertical, 12)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Theme.surface))
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(Theme.line))
    }
}

// An answer, like an OMR bubble that fills in.
private struct SprintOption: View {
    let index: Int
    let text: String
    let phase: SprintViewModel.Phase
    let chosen: Int?
    let reveal: SprintAnswerResult?
    let action: () -> Void

    var body: some View {
        let isRight = phase == .reveal && reveal?.correctIdx == index
        let isWrongPick = phase == .reveal && chosen == index && reveal?.correct == false
        let pending = phase == .submitting && chosen == index
        let border = isRight ? Theme.lime : isWrongPick ? Theme.red : pending ? Theme.lineStrong : Theme.line
        let fill = isRight ? Theme.limeTint : isWrongPick ? Theme.redTint : Theme.surface
        Button(action: action) {
            HStack(spacing: 12) {
                Text(["A", "B", "C", "D"][index])
                    .font(.mono(13, .heavy))
                    .foregroundStyle(isRight || isWrongPick ? Theme.ink : Theme.muted)
                    .frame(width: 30, height: 30)
                    .background(Circle().fill(isRight ? Theme.lime : isWrongPick ? Theme.red : Color.clear))
                    .overlay(Circle().strokeBorder(isRight ? Theme.lime : isWrongPick ? Theme.red : Theme.lineStrong, lineWidth: 2))
                Text(text).font(.ui(16, .semibold)).foregroundStyle(Theme.text).multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 14).frame(minHeight: 56)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(fill))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(border, lineWidth: 2))
            .modifier(Shake(on: isWrongPick))
        }
        .buttonStyle(CardPressStyle(radius: 16, pop: Theme.ink))
        .disabled(phase != .question)
        .sensoryFeedback(.success, trigger: isRight && chosen == index)
        .sensoryFeedback(.error, trigger: isWrongPick)
        .accessibilityIdentifier("sprint-option-\(index)")
    }
}

private struct Shake: ViewModifier {
    let on: Bool
    @State private var x: CGFloat = 0
    func body(content: Content) -> some View {
        content.offset(x: x).onChange(of: on) { _, now in
            guard now else { return }
            withAnimation(.easeInOut(duration: 0.06).repeatCount(5, autoreverses: true)) { x = 6 }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.32) { x = 0 }
        }
    }
}

// "+20" floating up from the score.
private struct PopUp: View {
    let text: String
    let good: Bool
    @State private var up = false
    var body: some View {
        Text(text).font(.display(18, .heavy)).foregroundStyle(good ? Theme.lime : Theme.red)
            .offset(y: up ? -18 : 0).opacity(up ? 0 : 1)
            .onAppear { withAnimation(.easeOut(duration: 0.7)) { up = true } }
            .allowsHitTesting(false)
    }
}

private struct Stamp: View {
    let text: String
    @State private var down = false
    var body: some View {
        Text(text).font(.display(32, .heavy)).foregroundStyle(Theme.ink)
            .padding(.horizontal, 18).padding(.vertical, 8)
            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Theme.orange))
            .rotationEffect(.degrees(-6))
            .scaleEffect(down ? 1 : 2.2).opacity(down ? 1 : 0)
            .onAppear { withAnimation(.spring(response: 0.35, dampingFraction: 0.5).delay(0.1)) { down = true } }
    }
}

struct WeekBoardView: View {
    let board: SprintBoard?
    let subject: SprintSubject

    var body: some View {
        if let board {
            let look = SubjectLook.of(subject.subject)
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("THIS WEEK · \(subject.subject.label.uppercased())").font(.mono(11, .bold)).tracking(1.2).foregroundStyle(Theme.faint)
                    Spacer()
                    if let best = board.bestEver { Text("Your best ever: \(best)").font(.ui(12)).foregroundStyle(Theme.muted) }
                }
                if board.top.isEmpty {
                    Text("No one yet this week. Set the score to beat.").font(.ui(14)).foregroundStyle(Theme.muted)
                } else {
                    ForEach(board.top, id: \.rank) { r in
                        HStack(spacing: 10) {
                            Text("\(r.rank)").font(.mono(12, .heavy)).frame(width: 20, alignment: .leading)
                            Text(r.isMe ? "You" : r.name).font(.ui(14, .semibold)).lineLimit(1)
                            Spacer()
                            Text("\(r.score)").font(.mono(14, .heavy))
                        }
                        .foregroundStyle(r.isMe ? Theme.ink : Theme.text)
                        .padding(.horizontal, 12).padding(.vertical, 8)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(r.isMe ? look.fill : Theme.ink.opacity(0.6)))
                    }
                }
                if let me = board.me, !board.top.contains(where: \.isMe) {
                    Text("You: #\(me.rank) with \(me.score)").font(.ui(12)).foregroundStyle(Theme.muted)
                }
            }
            .padding(16)
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Theme.surface))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Theme.line, lineWidth: 2))
        }
    }
}
