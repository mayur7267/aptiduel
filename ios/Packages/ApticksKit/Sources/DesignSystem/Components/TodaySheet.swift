import Domain
import SwiftUI

// Today's sheet: every Daily on one OMR-style answer sheet (port of
// web/src/components/daily-sheet.tsx). Each subject is a row of five
// bubbles that fill in once you've played it (right ones in the subject's
// colour, wrong ones crossed), with your rank; the Daily Puzzle is the
// sixth row. "Your Daily" (the subject you play most) comes first, so
// playing is still one tap. Fill all five rows for a clean sweep.
public struct TodaySheet: View {
    let today: DailyToday
    let resetsIn: String
    let big: Bool
    let busy: Subject?
    let puzzleBusy: Bool
    let week: (days: [Bool], today: Int)?
    let onSubject: (DailyRow) -> Void
    let onPuzzle: () -> Void
    let onCalendar: (() -> Void)?

    public init(today: DailyToday, resetsIn: String, big: Bool = false, busy: Subject? = nil, puzzleBusy: Bool = false,
                week: (days: [Bool], today: Int)? = nil, onSubject: @escaping (DailyRow) -> Void, onPuzzle: @escaping () -> Void,
                onCalendar: (() -> Void)? = nil) {
        self.today = today
        self.resetsIn = resetsIn
        self.big = big
        self.busy = busy
        self.puzzleBusy = puzzleBusy
        self.week = week
        self.onSubject = onSubject
        self.onPuzzle = onPuzzle
        self.onCalendar = onCalendar
    }

    private var rows: [DailyRow] {
        let order: [Subject] = [.aptitude, .coding, .english, .gk]
        return order.sorted { a, _ in a == today.main }.compactMap { today.row($0) }
    }

    public var body: some View {
        let filled = today.filled
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(filled == 5 ? "Clean sweep!" : "Daily set")
                        .font(.display(20)).foregroundStyle(Theme.text)
                        .contentTransition(.numericText())
                    Text("Pick a subject · 5 questions, same for everyone · new in \(resetsIn)")
                        .font(.ui(12)).foregroundStyle(Theme.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                if let onCalendar {
                    Button(action: onCalendar) {
                        Image(systemName: "calendar").font(.system(size: 16, weight: .semibold)).foregroundStyle(Theme.muted)
                            .frame(width: 40, height: 40)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Theme.ink.opacity(0.5)))
                            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Theme.line))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Daily calendar")
                }
                SheetMeter(today: today)
            }

            VStack(spacing: 8) {
                ForEach(Array(rows.enumerated()), id: \.element.subject) { i, row in
                    SubjectRowView(row: row, main: row.subject == today.main, big: big || row.subject == today.main,
                                   busy: busy == row.subject) { onSubject(row) }
                        .rise(0.15 + Double(i) * 0.06)
                }
                PuzzleRowView(p: today.puzzle, big: big, busy: puzzleBusy, action: onPuzzle)
                    .rise(0.15 + Double(rows.count) * 0.06)
            }

            if let week { WeekRow(days: week.days, today: week.today) }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            let shape = RoundedRectangle(cornerRadius: 22, style: .continuous)
            ZStack {
                shape.fill(LinearGradient(colors: [Color(hex: "1a2030"), Color(hex: "131824")], startPoint: .topLeading, endPoint: .bottomTrailing))
                // Faint ruled lines, like exam paper. A Canvas is
                // exactly the card's size, so the paper never spills out.
                Canvas { ctx, size in
                    var y: CGFloat = 32
                    while y < size.height {
                        ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: 1)), with: .color(.white.opacity(0.025)))
                        y += 32
                    }
                }
                .clipShape(shape)
            }
        }
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Theme.lineStrong, lineWidth: 2))
        .overlay(alignment: .topTrailing) {
            if filled == 5 { SweepStamp().padding(.top, 70).padding(.trailing, 18) }
        }
        .sticker(22, pop: Theme.ink)
        .tourTargetIfAvailable()
    }
}

// Five arcs round "2/5": one per row, in its colour once filled.
public struct SheetMeter: View {
    let today: DailyToday
    @State private var shown = false

    public init(today: DailyToday) { self.today = today }

    public var body: some View {
        let parts: [(Bool, Color)] = [Subject.aptitude, .coding, .english, .gk].map { (today.row($0)?.done ?? false, SubjectLook.of($0).fill) }
            + [(today.puzzle.done, Theme.sun)]
        ZStack {
            ForEach(0..<5, id: \.self) { i in
                let gap = 0.03
                Circle()
                    .trim(from: Double(i) / 5 + gap / 2, to: Double(i + 1) / 5 - gap / 2)
                    .stroke(parts[i].0 ? parts[i].1 : Color.white.opacity(0.1), style: StrokeStyle(lineWidth: 6, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .scaleEffect(parts[i].0 && !shown ? 0.6 : 1)
                    .opacity(parts[i].0 && !shown ? 0 : 1)
                    .animation(.spring(response: 0.5, dampingFraction: 0.6).delay(0.3 + Double(i) * 0.09), value: shown)
            }
            (Text("\(today.filled)").foregroundStyle(Theme.text) + Text("/5").foregroundStyle(Theme.faint))
                .font(.mono(13, .heavy))
        }
        .frame(width: 50, height: 50)
        .onAppear { shown = true }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(today.filled) of 5 filled today")
    }
}

// The answer bubbles: numbered until played, then filled (right) or crossed.
public struct AnswerBubbles: View {
    let grid: [Bool]?
    let subject: Subject
    var size: CGFloat = 18
    @State private var shown = false

    public init(grid: [Bool]?, subject: Subject, size: CGFloat = 18) {
        self.grid = grid
        self.subject = subject
        self.size = size
    }

    public var body: some View {
        let look = SubjectLook.of(subject)
        HStack(spacing: 4) {
            ForEach(0..<5, id: \.self) { i in
                let v: Bool? = grid.flatMap { $0.indices.contains(i) ? $0[i] : nil }
                ZStack {
                    switch v {
                    case true?:
                        Circle().fill(look.fill)
                        Image(systemName: "checkmark").font(.system(size: size * 0.5, weight: .black)).foregroundStyle(Theme.ink)
                    case false?:
                        Circle().strokeBorder(Theme.red.opacity(0.7), lineWidth: 2)
                        Image(systemName: "xmark").font(.system(size: size * 0.42, weight: .black)).foregroundStyle(Theme.red)
                    case nil:
                        Circle().strokeBorder(Color.white.opacity(0.15), lineWidth: 2)
                        Text("\(i + 1)").font(.mono(size * 0.5, .heavy)).foregroundStyle(Theme.faint)
                    }
                }
                .frame(width: size, height: size)
                .scaleEffect(v != nil && !shown ? 0.2 : 1)
                .animation(.spring(response: 0.4, dampingFraction: 0.55).delay(0.3 + Double(i) * 0.07), value: shown)
            }
        }
        .onAppear { shown = true }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(grid.map { "\($0.filter { $0 }.count) of 5 right" } ?? "Not played yet")
    }
}

struct SubjectRowView: View {
    let row: DailyRow
    let main: Bool
    let big: Bool
    let busy: Bool
    let action: () -> Void

    var body: some View {
        let look = SubjectLook.of(row.subject)
        let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)
        Button(action: action) {
            HStack(spacing: 12) {
                Text(look.glyph)
                    .font(.mono(row.subject == .coding ? 12 : big ? 16 : 14, .heavy))
                    .foregroundStyle(Theme.ink)
                    .frame(width: big ? 44 : 36, height: big ? 44 : 36)
                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(look.fill))
                    .sticker(12, pop: look.pop, offset: 3)
                // Three short lines, so nothing is cut short on a phone.
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text(row.subject.label).font(.display(big ? 16 : 14)).foregroundStyle(Theme.text)
                        if main {
                            Text("YOUR DAILY").font(.mono(9, .heavy)).tracking(0.8).foregroundStyle(look.fill)
                                .padding(.horizontal, 6).padding(.vertical, 2)
                                .background(RoundedRectangle(cornerRadius: 5).fill(Theme.ink))
                        }
                    }
                    AnswerBubbles(grid: row.done ? row.grid : nil, subject: row.subject, size: big ? 18 : 15)
                    Text(busy ? "Opening…" : sub)
                        .font(.ui(12, .semibold)).foregroundStyle(row.done ? look.fill : Theme.muted).lineLimit(1)
                }
                Spacer(minLength: 0)
                if row.done {
                    Image(systemName: "chevron.right").font(.system(size: 14, weight: .bold)).foregroundStyle(Theme.muted)
                } else {
                    Text(row.started ? "Go" : "Play").font(.ui(13, .bold)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 12).padding(.vertical, 7)
                        .background(Capsule().fill(Theme.text))
                }
            }
            .padding(.horizontal, 12).padding(.vertical, big ? 12 : 9)
            .background(shape.fill(LinearGradient(colors: [look.tint, Theme.surface], startPoint: .leading, endPoint: .trailing)))
            .overlay(shape.strokeBorder(look.strong, lineWidth: 2))
            .contentShape(shape)
        }
        .buttonStyle(CardPressStyle(radius: 16, pop: look.strong))
        .disabled(busy)
        .accessibilityLabel("\(row.subject.label) Daily")
        .accessibilityValue(sub)
        .accessibilityIdentifier("daily-\(row.subject.rawValue)")
    }

    private var sub: String {
        if row.done, let rank = row.rank { return "#\(rank) of \(row.players.formatted()) today" }
        if row.started { return "In progress · tap to carry on" }
        return row.players > 0 ? "\(row.players.formatted()) played today" : "Be the first today"
    }
}

struct PuzzleRowView: View {
    let p: PuzzleInfo
    let big: Bool
    let busy: Bool
    let action: () -> Void

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: Self.icon(p.game))
                    .font(.system(size: big ? 20 : 17, weight: .black))
                    .foregroundStyle(Theme.ink)
                    .frame(width: big ? 44 : 36, height: big ? 44 : 36)
                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Self.color(p.game)))
                    .sticker(12, pop: Color(hex: "4a3e14"), offset: 3)
                    .rotationEffect(.degrees(-6))
                VStack(alignment: .leading, spacing: 4) {
                    Text("Daily Puzzle").font(.display(big ? 16 : 14)).foregroundStyle(Theme.text)
                    Text(p.game.title.uppercased()).font(.mono(9, .heavy)).tracking(0.8).foregroundStyle(Theme.sun)
                        .padding(.horizontal, 6).padding(.vertical, 2)
                        .background(RoundedRectangle(cornerRadius: 5).fill(Theme.ink))
                    Text(busy ? "Opening…" : sub).font(.ui(12, .semibold)).foregroundStyle(p.done ? Theme.sun : Theme.muted).lineLimit(1)
                }
                Spacer(minLength: 0)
                if p.done {
                    Image(systemName: "trophy.fill").font(.system(size: 16, weight: .bold)).foregroundStyle(Theme.sun)
                } else {
                    Text("Play").font(.ui(13, .bold)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 12).padding(.vertical, 7)
                        .background(Capsule().fill(Theme.sun))
                }
            }
            .padding(.horizontal, 12).padding(.vertical, big ? 12 : 9)
            .background(shape.fill(LinearGradient(colors: [Color(hex: "2a2410"), Theme.surface], startPoint: .leading, endPoint: .trailing)))
            .overlay(shape.strokeBorder(Color(hex: "6b5a22"), style: StrokeStyle(lineWidth: 2, dash: [6, 4])))
            .contentShape(shape)
        }
        .buttonStyle(CardPressStyle(radius: 16, pop: Color(hex: "4a3e14")))
        .disabled(busy)
        .accessibilityLabel("Daily Puzzle, \(p.game.title)")
        .accessibilityValue(sub)
        .accessibilityIdentifier("daily-puzzle")
    }

    private var sub: String {
        if p.done, let rank = p.rank { return "#\(rank) of \(p.players) · \(p.score ?? 0) pts" }
        return p.players > 0 ? "\(p.players) played · one try" : "Same puzzle for all · one try"
    }

    static func icon(_ g: PuzzleGame) -> String {
        switch g {
        case .dart: "scope"
        case .code: "shippingbox.fill"
        case .words: "scissors"
        case .seat: "person.3.fill"
        case .lock: "lock.fill"
        }
    }

    static func color(_ g: PuzzleGame) -> Color {
        switch g {
        case .dart: Theme.lime
        case .code: Theme.cyan
        case .words: Color(hex: "ff8ad1")
        case .seat: Theme.violet
        case .lock: Theme.orange
        }
    }
}

// This week as a row of bubbles: a day is filled when you played any Daily.
struct WeekRow: View {
    let days: [Bool]
    let today: Int
    private let names = ["M", "T", "W", "T", "F", "S", "S"]

    var body: some View {
        HStack {
            Text("THIS WEEK").font(.mono(10, .bold)).tracking(1.2).foregroundStyle(Theme.faint)
            Spacer()
            HStack(spacing: 6) {
                ForEach(0..<7, id: \.self) { i in
                    let done = days.indices.contains(i) && days[i]
                    ZStack {
                        if done {
                            Circle().fill(Theme.lime)
                            Image(systemName: "checkmark").font(.system(size: 10, weight: .black)).foregroundStyle(Theme.ink)
                        } else {
                            Circle().strokeBorder(i == today ? Theme.lime : Color.white.opacity(0.15),
                                                  style: StrokeStyle(lineWidth: 2, dash: i == today ? [3, 2] : []))
                            Text(names[i]).font(.mono(9, .bold)).foregroundStyle(i == today ? Theme.lime : Theme.faint)
                        }
                    }
                    .frame(width: 24, height: 24)
                }
            }
        }
        .padding(.top, 10)
        .overlay(alignment: .top) {
            Rectangle().stroke(Theme.line, style: StrokeStyle(lineWidth: 1, dash: [4, 3])).frame(height: 1)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("This week: \(days.filter { $0 }.count) days played")
    }
}

// "CLEAN SWEEP", stamped on when every row is filled.
public struct SweepStamp: View {
    @State private var down = false
    public init() {}
    public var body: some View {
        Text("CLEAN SWEEP")
            .font(.display(17, .heavy)).tracking(0.5).foregroundStyle(Theme.lime)
            .padding(.horizontal, 10).padding(.vertical, 4)
            .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(Theme.lime, lineWidth: 3))
            .rotationEffect(.degrees(-14))
            .scaleEffect(down ? 1 : 2.2)
            .opacity(down ? 0.92 : 0)
            .onAppear { withAnimation(.spring(response: 0.4, dampingFraction: 0.55).delay(0.5)) { down = true } }
            .allowsHitTesting(false)
            .accessibilityLabel("Clean sweep")
    }
}

private extension View {
    // Home's tour points at the Daily card; the sheet takes its place.
    func tourTargetIfAvailable() -> some View { self }
}
