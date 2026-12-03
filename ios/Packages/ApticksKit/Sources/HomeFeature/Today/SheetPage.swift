import DesignSystem
import Domain
import SwiftUI

// Home's Today deck, Daily page, once the server has a Daily per subject
// (0032): one row of five small tiles, each one tap, no taller than the
// old Daily page, so Quick Match stays in the middle of the screen. The
// whole set is on the Daily tab.
struct SheetPage: View {
    let today: DailyToday
    let now: Date
    let busy: Subject?
    let onSubject: (DailyRow) -> Void
    let onPuzzle: () -> Void
    let onOpenSheet: () -> Void

    var body: some View {
        let rows = [Subject.aptitude, .coding, .english, .gk].sorted { a, _ in a == today.main }.compactMap { today.row($0) }
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .center, spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(today.filled == 5 ? "Clean sweep!" : "Daily set").font(.display(18)).foregroundStyle(Theme.text)
                    Text("Pick one · new in \(untilIstMidnight(now))").font(.mono(11, .medium)).foregroundStyle(Theme.muted)
                }
                Spacer(minLength: 0)
                Button(action: onOpenSheet) {
                    HStack(spacing: 3) {
                        Text("\(today.filled)/5").font(.mono(12, .heavy)).foregroundStyle(Theme.lime)
                        Image(systemName: "chevron.right").font(.system(size: 10, weight: .bold)).foregroundStyle(Theme.muted)
                    }
                    .padding(.horizontal, 10).frame(height: 30)
                    .background(Capsule().fill(Theme.ink.opacity(0.5)))
                    .overlay(Capsule().strokeBorder(Theme.line))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("See all of Daily set, \(today.filled) of 5 done")
            }
            HStack(spacing: 8) {
                ForEach(rows) { row in tile(row, main: row.subject == today.main) }
                puzzleTile
            }
        }
        .deckPage(
            LinearGradient(colors: [Color(hex: "1a2030"), Theme.surface], startPoint: .topLeading, endPoint: .bottomTrailing),
            border: Theme.lineStrong, pop: Theme.ink)
    }

    private func tile(_ row: DailyRow, main: Bool) -> some View {
        let look = SubjectLook.of(row.subject)
        return Button { onSubject(row) } label: {
            VStack(spacing: 5) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).fill(row.done ? look.fill : look.tint)
                    if busy == row.subject {
                        ProgressView().controlSize(.small).tint(look.fill)
                    } else if row.done {
                        Image(systemName: "checkmark").font(.system(size: 15, weight: .black)).foregroundStyle(Theme.ink)
                    } else {
                        Text(look.glyph).font(.mono(row.subject == .coding ? 11 : 15, .heavy)).foregroundStyle(look.fill)
                    }
                }
                .frame(height: 38)
                .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(main ? look.fill : look.strong, lineWidth: main ? 2 : 1.5))
                Text(row.done ? "#\(row.rank ?? 0)" : Self.short(row.subject))
                    .font(.ui(11, .bold)).foregroundStyle(row.done ? look.fill : Theme.soft).lineLimit(1).minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(row.subject.label) Daily\(main ? ", your pick" : "")")
        .accessibilityValue(row.done ? "Done, rank \(row.rank ?? 0)" : "Not played")
        .accessibilityIdentifier("daily-\(row.subject.rawValue)")
    }

    private var puzzleTile: some View {
        let p = today.puzzle
        return Button(action: onPuzzle) {
            VStack(spacing: 5) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous).fill(p.done ? Theme.sun : Color(hex: "2a2410"))
                    Image(systemName: p.done ? "checkmark" : "star.fill")
                        .font(.system(size: 15, weight: .black)).foregroundStyle(p.done ? Theme.ink : Theme.sun)
                }
                .frame(height: 38)
                .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(Color(hex: "6b5a22"), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3])))
                Text(p.done ? "#\(p.rank ?? 0)" : "Puzzle").font(.ui(11, .bold)).foregroundStyle(p.done ? Theme.sun : Theme.soft).lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Daily Puzzle, \(p.game.title)")
        .accessibilityIdentifier("daily-puzzle")
    }

    private static func short(_ s: Subject) -> String {
        switch s {
        case .aptitude: "Aptitude"
        case .coding: "Coding"
        case .english: "English"
        case .gk: "GK"
        }
    }
}

// Sprint (0032): three minutes, as many as you can, combos, a weekly board.
struct SprintCard: View {
    let action: () -> Void

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 20, style: .continuous)
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: "flame.fill")
                    .font(.system(size: 24, weight: .black)).foregroundStyle(Theme.ink)
                    .symbolEffect(.pulse, options: .repeating.speed(0.4))
                    .frame(width: 50, height: 50)
                    .background(RoundedRectangle(cornerRadius: 15, style: .continuous).fill(Theme.orange))
                    .sticker(15, pop: Color(hex: "9c4a1f"), offset: 3)
                    .rotationEffect(.degrees(-6))
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 8) {
                        Text("Sprint").font(.display(18)).foregroundStyle(Theme.text)
                        Text("3 MIN · NEW").font(.mono(10, .heavy)).tracking(0.8).foregroundStyle(Theme.orange)
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(RoundedRectangle(cornerRadius: 5).fill(Theme.ink))
                    }
                    Text("As many as you can. Three in a row doubles it, six triples it.")
                        .font(.ui(12)).foregroundStyle(Theme.muted).fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 14, weight: .bold)).foregroundStyle(Theme.muted)
            }
            .padding(14)
            .background(shape.fill(LinearGradient(colors: [Theme.orangeTint, Theme.surface], startPoint: .leading, endPoint: .trailing)))
            .overlay(shape.strokeBorder(Color(hex: "5a3420"), lineWidth: 2))
            .contentShape(shape)
        }
        .buttonStyle(CardPressStyle(radius: 20, pop: Color(hex: "4a2612")))
        .accessibilityLabel("Sprint. Three minutes, as many questions as you can.")
        .accessibilityIdentifier("sprint-card")
    }
}
