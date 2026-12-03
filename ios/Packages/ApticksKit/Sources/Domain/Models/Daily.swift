import Foundation

// Today's Dailies, one per subject, and the Daily Puzzle (daily_today in
// supabase/migrations/0032_daily_subjects.sql; web/src/lib/api.ts).

public struct DailyToday: Decodable, Sendable, Hashable {
    public let day: String
    public let main: Subject // "Your Daily": the subject you play most
    public let subjects: [DailyRow]
    public let puzzle: PuzzleInfo

    public init(day: String, main: Subject, subjects: [DailyRow], puzzle: PuzzleInfo) {
        self.day = day
        self.main = main
        self.subjects = subjects
        self.puzzle = puzzle
    }

    // Rows filled today, out of five (four subjects and the puzzle).
    public var filled: Int { subjects.filter(\.done).count + (puzzle.done ? 1 : 0) }

    public func row(_ s: Subject) -> DailyRow? { subjects.first { $0.subject == s } }
}

public struct DailyRow: Decodable, Sendable, Hashable, Identifiable {
    public let subject: Subject
    public let started: Bool
    public let done: Bool
    public let duelId: String?
    public let correct: Int?
    public let score: Int?
    public let totalMs: Int?
    public let grid: [Bool]?
    public let players: Int
    public let rank: Int?

    public var id: Subject { subject }

    public init(subject: Subject, started: Bool, done: Bool, duelId: String?, correct: Int?, score: Int?, totalMs: Int?,
                grid: [Bool]?, players: Int, rank: Int?) {
        self.subject = subject
        self.started = started
        self.done = done
        self.duelId = duelId
        self.correct = correct
        self.score = score
        self.totalMs = totalMs
        self.grid = grid
        self.players = players
        self.rank = rank
    }
}

// The Daily Puzzle's game (the website's names).
public enum PuzzleGame: String, Codable, Sendable, Hashable, CaseIterable {
    case dart, code, words, seat, lock

    public var title: String {
        switch self {
        case .dart: "Dart Range"
        case .code: "Code Runner"
        case .words: "Word Slice"
        case .seat: "Seat Them"
        case .lock: "Crack the Lock"
        }
    }

    // Days since 1 Jan 2026 in India time: the server's seed and game
    // (_puzzle_game in 0032_daily_subjects.sql).
    public static func todaySeed(_ now: Date = Date()) -> Int {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Asia/Kolkata")!
        let start = cal.date(from: DateComponents(year: 2026, month: 1, day: 1))!
        return cal.dateComponents([.day], from: start, to: cal.startOfDay(for: now)).day ?? 0
    }
}

public struct PuzzleInfo: Decodable, Sendable, Hashable {
    public let game: PuzzleGame
    public let seed: Int
    public let done: Bool
    public let score: Int?
    public let players: Int
    public let rank: Int?
    public let best: Int?
    public let top: [PuzzleScore]

    public init(game: PuzzleGame, seed: Int, done: Bool, score: Int?, players: Int, rank: Int?, best: Int?, top: [PuzzleScore]) {
        self.game = game
        self.seed = seed
        self.done = done
        self.score = score
        self.players = players
        self.rank = rank
        self.best = best
        self.top = top
    }
}

public struct PuzzleScore: Decodable, Sendable, Hashable {
    public let name: String
    public let score: Int
    public let isMe: Bool

    public init(name: String, score: Int, isMe: Bool) {
        self.name = name
        self.score = score
        self.isMe = isMe
    }
}

// A finished Daily next to everyone who played the same set (daily_result).
public struct DailyResult: Decodable, Sendable, Hashable {
    public let subject: Subject
    public let players: Int
    public let rank: Int
    public let beatPct: Int?
    public let college: DailyCollege?
    public let qRates: [Int]?
    public let top: [DailyTop]?

    public init(subject: Subject, players: Int, rank: Int, beatPct: Int?, college: DailyCollege?, qRates: [Int]?, top: [DailyTop]?) {
        self.subject = subject
        self.players = players
        self.rank = rank
        self.beatPct = beatPct
        self.college = college
        self.qRates = qRates
        self.top = top
    }
}

public struct DailyCollege: Decodable, Sendable, Hashable {
    public let name: String
    public let players: Int
    public let rank: Int
}

public struct DailyTop: Decodable, Sendable, Hashable {
    public let name: String
    public let score: Int
    public let correct: Int
    public let totalMs: Int
    public let isMe: Bool

    public init(name: String, score: Int, correct: Int, totalMs: Int, isMe: Bool) {
        self.name = name
        self.score = score
        self.correct = correct
        self.totalMs = totalMs
        self.isMe = isMe
    }
}

// Sprint: three minutes, as many as you can (sprint_* in 0032).
public enum SprintSubject: String, Codable, Sendable, Hashable, CaseIterable, Identifiable {
    case aptitude, english, gk
    public var id: String { rawValue }
    public var subject: Subject {
        switch self {
        case .aptitude: .aptitude
        case .english: .english
        case .gk: .gk
        }
    }
}

public struct SprintQuestion: Decodable, Sendable, Hashable {
    public let idx: Int
    public let section: String
    public let topic: String
    public let body: String
    public let options: [String]

    public init(idx: Int, section: String, topic: String, body: String, options: [String]) {
        self.idx = idx
        self.section = section
        self.topic = topic
        self.body = body
        self.options = options
    }
}

// A run still going, or its result.
public struct SprintState: Decodable, Sendable, Hashable {
    public let runId: String
    public let done: Bool
    public let subject: SprintSubject
    public let score: Int
    public let correct: Int
    public let answered: Int
    // Running
    public let remainingMs: Int?
    public let combo: Int?
    public let question: SprintQuestion?
    // Done
    public let bestCombo: Int?
    public let bestBefore: Int?
    public let weekRank: Int?
    public let weekPlayers: Int?

    public init(runId: String, done: Bool, subject: SprintSubject, score: Int, correct: Int, answered: Int, remainingMs: Int?,
                combo: Int?, question: SprintQuestion?, bestCombo: Int?, bestBefore: Int?, weekRank: Int?, weekPlayers: Int?) {
        self.runId = runId
        self.done = done
        self.subject = subject
        self.score = score
        self.correct = correct
        self.answered = answered
        self.remainingMs = remainingMs
        self.combo = combo
        self.question = question
        self.bestCombo = bestCombo
        self.bestBefore = bestBefore
        self.weekRank = weekRank
        self.weekPlayers = weekPlayers
    }

    // ×1, ×2 from the third right answer in a row, ×3 from the sixth.
    public static func multiplier(_ combo: Int) -> Int { combo >= 6 ? 3 : combo >= 3 ? 2 : 1 }
}

public struct SprintAnswer: Decodable, Sendable, Hashable {
    public let result: SprintAnswerResult?
    public let state: SprintState

    public init(result: SprintAnswerResult?, state: SprintState) {
        self.result = result
        self.state = state
    }
}

public struct SprintAnswerResult: Decodable, Sendable, Hashable {
    public let idx: Int
    public let correct: Bool
    public let correctIdx: Int
    public let points: Int
    public let mult: Int
    public let skipped: Bool

    public init(idx: Int, correct: Bool, correctIdx: Int, points: Int, mult: Int, skipped: Bool) {
        self.idx = idx
        self.correct = correct
        self.correctIdx = correctIdx
        self.points = points
        self.mult = mult
        self.skipped = skipped
    }
}

public struct SprintBoard: Decodable, Sendable, Hashable {
    public let players: Int
    public let me: SprintBoardMe?
    public let bestEver: Int?
    public let top: [SprintBoardRow]

    public init(players: Int, me: SprintBoardMe?, bestEver: Int?, top: [SprintBoardRow]) {
        self.players = players
        self.me = me
        self.bestEver = bestEver
        self.top = top
    }
}

public struct SprintBoardMe: Decodable, Sendable, Hashable {
    public let rank: Int
    public let score: Int
    public init(rank: Int, score: Int) {
        self.rank = rank
        self.score = score
    }
}

public struct SprintBoardRow: Decodable, Sendable, Hashable {
    public let name: String
    public let score: Int
    public let rank: Int
    public let isMe: Bool
    public init(name: String, score: Int, rank: Int, isMe: Bool) {
        self.name = name
        self.score = score
        self.rank = rank
        self.isMe = isMe
    }
}
