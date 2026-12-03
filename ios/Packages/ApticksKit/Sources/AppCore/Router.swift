import Domain
import SwiftUI

public enum AppTab: Hashable, Sendable {
    case home, daily, games, ranks, profile
}

// Full-screen flows over the tabs, like the website's /play and /duel pages.
public enum Screen: Hashable, Sendable {
    case matchmaking(Company?)
    case subjectMatch(Subject) // a Quick Match in Coding or English
    case duel(String)
    case result(String)
    case challenge(String) // a link: a live room's lobby, or a recorded challenge
    case newRoom // open a live room (signing in first if you're a guest)
    case live(String) // a live friend duel in play
    case player(String) // someone's public profile
    case campus(Int) // a college's campus link: join its board
    case streak // your Streak Tower
    case game(MiniGame) // a solo mind game against Tiko
    case dailyPuzzle(MiniGame) // today's Daily Puzzle: seeded, one try
    case sprint // three minutes, as many as you can
}

// The mind games: quick solo games on top of the subject duels.
public enum MiniGame: String, Hashable, Sendable, CaseIterable {
    case dartRange // aptitude: estimate on a number line
    case seatThem // reasoning: circular seating puzzles
    case codeRunner // coding: what does this code print? (plus surprise gate puzzles)
    case wordSlice // english: slice the words that add nothing
    case crackLock // logic: find a lock's code from clues

    // The website's name for it (the Daily Puzzle's game).
    public var puzzle: PuzzleGame {
        switch self {
        case .dartRange: .dart
        case .seatThem: .seat
        case .codeRunner: .code
        case .wordSlice: .words
        case .crackLock: .lock
        }
    }

    public init(_ puzzle: PuzzleGame) {
        switch puzzle {
        case .dart: self = .dartRange
        case .seat: self = .seatThem
        case .code: self = .codeRunner
        case .words: self = .wordSlice
        case .lock: self = .crackLock
        }
    }
}

// One presented flow. Its screen changes in place (matchmaking → duel →
// result) without dismissing and re-presenting the cover.
@MainActor
@Observable
public final class FlowSession: Identifiable {
    public let id = UUID()
    public var screen: Screen
    init(_ screen: Screen) { self.screen = screen }
}

// Navigation for the whole app: which tab is showing and which flow, if
// any, is presented over it. View models navigate through it, so they can
// be tested without views.
@MainActor
@Observable
public final class AppRouter {
    public var tab: AppTab = .home
    public var flow: FlowSession?
    // Bumped when tab data should reload: after a flow closes, or the
    // account changing.
    public private(set) var refresh = 0

    public init() {}

    public func open(_ screen: Screen) {
        if let flow {
            withAnimation(.easeInOut(duration: 0.25)) { flow.screen = screen }
        } else {
            flow = FlowSession(screen)
        }
    }

    public func close(to tab: AppTab? = nil) {
        flow = nil
        if let tab { self.tab = tab }
        refresh += 1
    }

    public func reload() { refresh += 1 }

    public func accountChanged() {
        tab = .home
        refresh += 1
    }

    // A link opened the app: a challenge, a duel or its result, or a match.
    // Ignored during a duel, whose clock keeps running on the server.
    public func handle(_ url: URL) {
        if case .duel = flow?.screen { return }
        if case .live = flow?.screen { return }
        switch Links.route(from: url) {
        case let .challenge(code): open(.challenge(code))
        case let .duel(id): open(.duel(id))
        case let .result(id): open(.result(id))
        case let .play(company): open(.matchmaking(company))
        case let .campus(id): open(.campus(id))
        case nil: break
        }
    }
}
