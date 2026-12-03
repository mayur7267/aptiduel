import AppCore
import DesignSystem
import Domain
import Networking
import SwiftUI
import Tiko

// Today's Daily Puzzle (port of web/src/components/daily-puzzle.tsx): one
// of the five games, seeded with the day so everyone gets the same
// puzzles, one try, and the end of the run posts your score to the day's
// board. Played from Games, the same game is the usual practice run.

// How a run reaches the server: set by DailyPuzzleHost, read by RunOver.
public struct DailyPuzzleLink {
    public let submit: (Int) async throws -> PuzzleInfo
    public let backToSheet: () -> Void
}

extension EnvironmentValues {
    @Entry var dailyPuzzle: DailyPuzzleLink? = nil
}

public struct DailyPuzzleHost<Game: View>: View {
    let game: MiniGame
    let api: any APIClient
    let router: AppRouter
    @ViewBuilder var content: Game
    @State private var info: PuzzleInfo?
    @State private var ready = false
    @State private var error: String?

    public init(game: MiniGame, api: any APIClient, router: AppRouter, @ViewBuilder content: () -> Game) {
        self.game = game
        self.api = api
        self.router = router
        self.content = content()
    }

    public var body: some View {
        Group {
            if ready {
                content.environment(\.dailyPuzzle, DailyPuzzleLink(
                    submit: { score in try await api.submitPuzzle(game.puzzle, score: score) },
                    backToSheet: { router.close(to: .daily) }))
            } else if let info, info.done {
                PuzzleDoneView(info: info) { router.close(to: .daily) }
            } else if let error {
                VStack(spacing: 12) {
                    ErrorNote(error) { Task { await load() } }
                    Button("Close") { router.close() }.buttonStyle(ClayButtonStyle(color: Theme.raised, foreground: Theme.text, height: 48, size: 16))
                }
                .padding(24)
            } else {
                Spinner("Opening today's puzzle")
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.ink.ignoresSafeArea())
        .task { await load() }
        .onDisappear { GameDice.seed(nil) }
    }

    private func load() async {
        do {
            let p = try await api.dailyPuzzle()
            info = p
            error = nil
            // Seed before the game makes its first puzzle.
            if !p.done, p.game == game.puzzle {
                GameDice.seed(p.seed, game: p.game)
                ready = true
            } else if p.game != game.puzzle {
                router.open(.dailyPuzzle(MiniGame(p.game)))
            }
        } catch {
            if !error.isCancellation { self.error = error.localizedDescription }
        }
    }
}

// Already played today: your score and the day's board.
struct PuzzleDoneView: View {
    let info: PuzzleInfo
    let back: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            TikoView(mood: .happy, size: 84)
            VStack(spacing: 4) {
                Text("TODAY'S PUZZLE · \(info.game.title.uppercased())").font(.mono(11, .bold)).tracking(1.4).foregroundStyle(Theme.sky)
                Text("You played this one.").font(.display(24, .heavy)).foregroundStyle(Theme.text)
                Text("One try a day. A new puzzle at midnight.").font(.ui(14)).foregroundStyle(Theme.muted)
            }
            PuzzleBoardView(info: info)
            Button("Back to Daily set", action: back).buttonStyle(ClayButtonStyle(height: 54))
        }
        .padding(24)
    }
}

// On the run's end card: post the score once, then show where it placed.
struct DailyRunResult: View {
    let score: Int
    let link: DailyPuzzleLink
    @State private var info: PuzzleInfo?
    @State private var error: String?

    var body: some View {
        Group {
            if let info {
                PuzzleBoardView(info: info)
            } else if let error {
                Text(error).font(.ui(13)).foregroundStyle(Theme.red)
            } else {
                Text("Posting your score…").font(.ui(13, .semibold)).foregroundStyle(Theme.muted)
            }
        }
        .task {
            do { info = try await link.submit(score) } catch { self.error = error.localizedDescription }
        }
    }
}

struct PuzzleBoardView: View {
    let info: PuzzleInfo

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("TODAY'S BOARD").font(.mono(11, .bold)).tracking(1.2).foregroundStyle(Theme.muted)
                Spacer()
                if let rank = info.rank {
                    Text("#\(rank) ").font(.mono(14, .heavy)).foregroundStyle(Theme.lime)
                        + Text("of \(info.players)").font(.mono(14, .heavy)).foregroundStyle(Theme.muted)
                }
            }
            ForEach(Array(info.top.prefix(5).enumerated()), id: \.offset) { i, r in
                HStack(spacing: 10) {
                    Text("\(i + 1)").font(.mono(12, .heavy)).frame(width: 18, alignment: .leading)
                        .foregroundStyle(r.isMe ? Theme.ink : i == 0 ? Theme.sun : Theme.muted)
                    Text(r.isMe ? "You" : r.name).font(.ui(14, .semibold)).lineLimit(1)
                    Spacer()
                    Text("\(r.score)").font(.mono(14, .heavy))
                }
                .foregroundStyle(r.isMe ? Theme.ink : Theme.text)
                .padding(.horizontal, 10).padding(.vertical, 7)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(r.isMe ? Theme.lime : Theme.ink.opacity(0.6)))
            }
        }
        .padding(16)
        .clay(Theme.surface, radius: 20, depth: 5, gloss: false)
    }
}
