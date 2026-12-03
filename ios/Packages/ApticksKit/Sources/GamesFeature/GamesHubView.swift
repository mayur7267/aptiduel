import AppCore
import DesignSystem
import Tiko
import SwiftUI

// The Games tab: quick brain games beside the duels. Each card shows the
// game, what it trains and your best on this phone.
public struct GamesHubView: View {
    @Environment(AppRouter.self) private var router
    @State private var bests: [String: Int] = [:]

    public init() {}

    private struct Game {
        let id: MiniGame
        let title: String
        let pitch: String
        let color: Color
        let pop: Color
        let tags: [String]
        let record: String
        let unit: String
    }

    private let games: [Game] = [
        Game(id: .dartRange, title: "Dart Range", pitch: "Estimate fast and throw. Closer darts score more.",
             color: Theme.lime, pop: Theme.limePop, tags: ["APTITUDE", "5-MIN RUN"], record: "dart", unit: "PTS"),
        Game(id: .codeRunner, title: "Code Runner", pitch: "Tiko runs the code. Pick the gem with the right value. Watch out for gate puzzles!",
             color: Theme.cyan, pop: Color(hex: "1f6f73"), tags: ["CODING", "5-MIN RUN"], record: "code", unit: "PTS"),
        Game(id: .wordSlice, title: "Word Slice", pitch: "Swipe through the words that add nothing. Keep the sentence clean.",
             color: Color(hex: "ff8ad1"), pop: Color(hex: "7a2a55"), tags: ["ENGLISH", "3-MIN RUN"], record: "words", unit: "PTS"),
        Game(id: .seatThem, title: "Seat Them", pitch: "Seat 4 to 10 friends as the clues get trickier.",
             color: Theme.violet, pop: Theme.violetStrong, tags: ["REASONING", "2-MIN RUN"], record: "seatRun", unit: "TABLE"),
        Game(id: .crackLock, title: "Crack the Lock", pitch: "Read the clues, roll the dials, open the lock.",
             color: Theme.orange, pop: Color(hex: "7a3a18"), tags: ["LOGIC", "3-MIN RUN"], record: "lockRun", unit: "LOCK"),
    ]

    public var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                HStack(alignment: .center) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Games").font(.display(30, .heavy)).foregroundStyle(Theme.text)
                        Text("Quick brain games. Beat Tiko, then beat your best.").font(.ui(14)).foregroundStyle(Theme.muted)
                    }
                    Spacer()
                    TikoView(mood: .wave, size: 64)
                }
                ForEach(Array(games.enumerated()), id: \.offset) { i, g in
                    card(g, i)
                }
                soon
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 24)
        }
        .scrollIndicators(.hidden)
        .onAppear {
            bests = Dictionary(uniqueKeysWithValues: games.map { ($0.record, GameRecords.best($0.record) ?? 0) })
        }
    }

    private func card(_ g: Game, _ i: Int) -> some View {
        Button { router.open(.game(g.id)) } label: {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .top, spacing: 14) {
                    GameIcon(game: g.id, size: 76, color: g.color)
                        .rotationEffect(.degrees(i.isMultiple(of: 2) ? -6 : 5))
                    VStack(alignment: .leading, spacing: 6) {
                        Text(g.title).font(.display(21, .heavy)).foregroundStyle(Theme.text)
                        Text(g.pitch).font(.ui(13.5)).foregroundStyle(Theme.muted).fixedSize(horizontal: false, vertical: true)
                        HStack(spacing: 6) {
                            ForEach(g.tags, id: \.self) { t in
                                Text(t).font(.mono(10, .heavy)).foregroundStyle(g.color)
                                    .padding(.horizontal, 6).padding(.vertical, 3)
                                    .overlay(RoundedRectangle(cornerRadius: 6).strokeBorder(g.color.opacity(0.6), lineWidth: 1.5))
                            }
                        }
                    }
                }
                HStack {
                    Text(bestLine(g)).font(.mono(12, .bold)).foregroundStyle(Theme.faint)
                    Spacer()
                    Text("PLAY ▶").font(.display(14, .heavy)).foregroundStyle(Theme.ink)
                        .padding(.horizontal, 16).padding(.vertical, 9)
                        .clay(g.color, radius: 12, depth: 4)
                }
            }
            .padding(16)
            .clay(Theme.surface, radius: 24, depth: 5, gloss: false)
            .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(g.color.opacity(0.35), lineWidth: 1.5))
        }
        .buttonStyle(CardPressStyle(radius: 24))
        .accessibilityLabel("\(g.title). \(g.pitch)")
    }

    private func bestLine(_ g: Game) -> String {
        let b = bests[g.record] ?? 0
        if g.unit == "PTS" { return b > 0 ? "BEST \(b) PTS" : "NO SCORE YET" }
        return b > 0 ? "BEST RUN \(b) \(g.unit)\(b == 1 ? "" : "S")" : "NO RUN YET"
    }

    private var soon: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("COMING NEXT").font(.mono(12)).tracking(1.6).foregroundStyle(Theme.faint)
            ForEach([("⚔️", "Duel a friend in Dart Range", "Same 10 throws, higher score wins"),
                     ("📅", "Daily Seat Them", "One puzzle for everyone, fastest time on top"),
                     ("🏆", "Weekly game leaderboard", "Your college against the rest")], id: \.1) { icon, title, sub in
                HStack(spacing: 12) {
                    Text(icon).font(.system(size: 22)).frame(width: 40, height: 40).background(Circle().fill(Theme.raised))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title).font(.ui(14, .bold)).foregroundStyle(Theme.text)
                        Text(sub).font(.ui(12)).foregroundStyle(Theme.muted)
                    }
                    Spacer(minLength: 0)
                }
            }
        }
        .padding(16)
        .card(20, fill: Theme.surface.opacity(0.6), border: Theme.line)
    }
}
