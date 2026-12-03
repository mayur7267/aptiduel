import Domain

// The games' dice. Normally the system's random numbers; the Daily Puzzle
// seeds them with the day, so everyone on the app gets the same puzzles in
// the same order (the website does the same in web/src/lib/games/rng.ts).
// A splitmix64 stream: small, fast and the same on every device.
nonisolated public struct GameDice: RandomNumberGenerator {
    nonisolated(unsafe) static var state: UInt64?
    nonisolated(unsafe) static var game: PuzzleGame?

    public init() {}

    // Start a run: seeded for today's puzzle, or plain random (nil).
    public static func seed(_ seed: Int?, game: PuzzleGame? = nil) {
        state = seed.map { UInt64(truncatingIfNeeded: $0) &* 0x9E37_79B9_7F4A_7C15 &+ 0x2545_F491_4F6C_DD1D }
        self.game = seed == nil ? nil : game
    }

    // The game being played as today's Daily Puzzle, if any.
    public static var dailyGame: PuzzleGame? { game }

    public mutating func next() -> UInt64 {
        guard var s = Self.state else {
            var g = SystemRandomNumberGenerator()
            return g.next()
        }
        s &+= 0x9E37_79B9_7F4A_7C15
        Self.state = s
        var z = s
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        return z ^ (z >> 31)
    }
}

// Shared so `&dice` works anywhere in the game logic.
nonisolated(unsafe) var dice = GameDice()
