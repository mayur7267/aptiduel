import Foundation

// Seat Them: people around a round table, all facing the centre, and
// clues that fix exactly one arrangement (up to turning the table).
//
// Seats are numbered clockwise as seen from above. Facing the centre,
// a person's right hand points anticlockwise, so the person immediately
// to your right sits one seat back (seat - 1).
//
// Puzzles get harder with `level`: the clue pool loses "between" and
// "next to", and leans on "second / third to the right", "opposite" and
// "not next to". Every puzzle is trimmed to the fewest clues that still
// give one answer.
nonisolated public struct SeatPerson: Hashable, Sendable, Identifiable {
    public let id: Int
    public let name: String
    public var initial: String { String(name.prefix(1)) }
}

nonisolated public enum SeatClue: Hashable, Sendable {
    case rightOf(Int, Int) // a sits immediately to the right of b
    case leftOf(Int, Int)
    case secondRightOf(Int, Int)
    case secondLeftOf(Int, Int)
    case thirdRightOf(Int, Int)
    case thirdLeftOf(Int, Int)
    case opposite(Int, Int)
    case nextTo(Int, Int)
    case notNextTo(Int, Int)
    case between(Int, Int, Int) // a sits between b and c

    var people: [Int] {
        switch self {
        case let .rightOf(a, b), let .leftOf(a, b), let .secondRightOf(a, b), let .secondLeftOf(a, b),
             let .thirdRightOf(a, b), let .thirdLeftOf(a, b), let .opposite(a, b), let .nextTo(a, b), let .notNextTo(a, b): [a, b]
        case let .between(a, b, c): [a, b, c]
        }
    }

    // Does it hold, given each person's seat?
    func holds(_ seat: (Int) -> Int, _ n: Int) -> Bool {
        func d(_ x: Int, _ y: Int) -> Int { ((seat(x) - seat(y)) % n + n) % n } // clockwise steps from y to x
        func adj(_ x: Int, _ y: Int) -> Bool { d(x, y) == 1 || d(x, y) == n - 1 }
        switch self {
        case let .rightOf(a, b): return d(a, b) == n - 1
        case let .leftOf(a, b): return d(a, b) == 1
        case let .secondRightOf(a, b): return d(a, b) == n - 2
        case let .secondLeftOf(a, b): return d(a, b) == 2
        case let .thirdRightOf(a, b): return d(a, b) == n - 3
        case let .thirdLeftOf(a, b): return d(a, b) == 3
        case let .opposite(a, b): return d(a, b) == n / 2
        case let .nextTo(a, b): return adj(a, b)
        case let .notNextTo(a, b): return !adj(a, b)
        case let .between(a, b, c): return adj(a, b) && adj(a, c)
        }
    }

    // nil until everyone it mentions is seated. pos[person] = seat.
    public func check(_ pos: [Int?], seats n: Int) -> Bool? {
        guard people.allSatisfy({ pos[$0] != nil }) else { return nil }
        return holds({ pos[$0]! }, n)
    }

    public func text(_ people: [SeatPerson]) -> String {
        let nm = { people[$0].name }
        switch self {
        case let .rightOf(a, b): return "\(nm(a)) sits immediately to the right of \(nm(b))."
        case let .leftOf(a, b): return "\(nm(a)) sits immediately to the left of \(nm(b))."
        case let .secondRightOf(a, b): return "\(nm(a)) is second to the right of \(nm(b))."
        case let .secondLeftOf(a, b): return "\(nm(a)) is second to the left of \(nm(b))."
        case let .thirdRightOf(a, b): return "\(nm(a)) is third to the right of \(nm(b))."
        case let .thirdLeftOf(a, b): return "\(nm(a)) is third to the left of \(nm(b))."
        case let .opposite(a, b): return "\(nm(a)) sits opposite \(nm(b))."
        case let .nextTo(a, b): return "\(nm(a)) sits next to \(nm(b))."
        case let .notNextTo(a, b): return "\(nm(a)) does not sit next to \(nm(b))."
        case let .between(a, b, c): return "\(nm(a)) sits between \(nm(b)) and \(nm(c))."
        }
    }

    // How a clue ranks for a puzzle's difficulty: plain ones first when it's
    // easy, roundabout ones first when it's hard.
    fileprivate var plain: Bool {
        switch self {
        case .rightOf, .leftOf, .nextTo, .between: true
        default: false
        }
    }
}

nonisolated public struct SeatPuzzle: Sendable {
    public let people: [SeatPerson]
    public let clues: [SeatClue]
    public let solution: [Int] // solution[seat] = person

    public var seats: Int { people.count }

    public static let names = ["Aarav", "Bela", "Chirag", "Diya", "Esha", "Farhan", "Gauri", "Hari", "Ishaan", "Jaya"]

    // A fresh puzzle with exactly one answer. Slow for 9 or 10 people in a
    // debug build, so call it off the main thread.
    public static func make(seats n: Int, level: Int) -> SeatPuzzle {
        let all = Arrangements.all(n)
        let total = all.count / n
        let people = names.prefix(n).enumerated().map { SeatPerson(id: $0.offset, name: $0.element) }
        while true {
            let arrangement = Array(0..<n).shuffled(using: &dice)
            var pos = Array(repeating: 0, count: n)
            for (seat, person) in arrangement.enumerated() { pos[person] = seat }
            let pool = Self.pool(pos: pos, arrangement: arrangement, n: n, level: level)

            // Keep each clue that rules out some arrangements, until one is left.
            var clues: [SeatClue] = []
            var cand = Array(0..<Int32(total))
            all.withUnsafeBufferPointer { buf in
                for c in pool where cand.count > 1 {
                    let kept = cand.filter { i in c.holds({ Int(buf[Int(i) * n + $0]) }, n) }
                    if kept.count < cand.count { clues.append(c); cand = kept }
                }
            }
            guard cand.count == 1 else { continue }
            // Drop clues the others already imply.
            for c in clues.reversed() {
                let rest = clues.filter { $0 != c }
                if count(all, n, rest) == 1 { clues = rest }
            }
            return SeatPuzzle(people: Array(people), clues: clues.shuffled(using: &dice), solution: arrangement)
        }
    }

    // Every true fact about the arrangement, ordered for the level.
    static func pool(pos: [Int], arrangement: [Int], n: Int, level: Int) -> [SeatClue] {
        var facts: [SeatClue] = []
        for a in 0..<n {
            for b in 0..<n where a != b {
                let d = ((pos[a] - pos[b]) % n + n) % n
                let adj = d == 1 || d == n - 1
                if d == n - 1 { facts.append(.rightOf(a, b)) }
                if d == 1 { facts.append(.leftOf(a, b)) }
                if n > 4 && d == n - 2 { facts.append(.secondRightOf(a, b)) }
                if n > 4 && d == 2 { facts.append(.secondLeftOf(a, b)) }
                if n >= 7 && d == n - 3 { facts.append(.thirdRightOf(a, b)) }
                if n >= 7 && d == 3 { facts.append(.thirdLeftOf(a, b)) }
                if n % 2 == 0 && d == n / 2 && a < b { facts.append(.opposite(a, b)) }
                if adj && a < b { facts.append(.nextTo(a, b)) }
                if !adj && a < b { facts.append(.notNextTo(a, b)) }
            }
            let l = arrangement[(pos[a] + 1) % n], r = arrangement[(pos[a] + n - 1) % n]
            if l != r { facts.append(.between(a, min(l, r), max(l, r))) }
        }
        facts.shuffle(using: &dice)
        let tier = level <= 1 ? 0 : level <= 3 ? 1 : 2
        if tier >= 1 { facts.removeAll { if case .between = $0 { true } else { false } } }
        if tier == 2 { facts.removeAll { if case .nextTo = $0 { true } else { false } } }
        let isNot = { (c: SeatClue) -> Bool in if case .notNextTo = c { true } else { false } }
        let plain = facts.filter { $0.plain }
        let twisty = facts.filter { !$0.plain && !isNot($0) }
        let nots = facts.filter(isNot)
        switch tier {
        case 0: return plain + twisty + nots
        case 1: return (plain + twisty).shuffled(using: &dice) + nots
        default: return twisty + nots + plain
        }
    }

    // Arrangements (person 0 in seat 0) that satisfy every clue, up to 2.
    static func count(_ all: [UInt8], _ n: Int, _ clues: [SeatClue]) -> Int {
        var found = 0
        all.withUnsafeBufferPointer { buf in
            var i = 0
            while i < buf.count && found < 2 {
                let base = i
                if clues.allSatisfy({ c in c.holds({ Int(buf[base + $0]) }, n) }) { found += 1 }
                i += n
            }
        }
        return found
    }

    // Does this seating (seatOf[person]) solve it? Any turn of the table counts.
    public func solved(_ seatOf: [Int?]) -> Bool {
        seatOf.allSatisfy { $0 != nil } && clues.allSatisfy { $0.check(seatOf, seats: seats) == true }
    }
}

// Every seating with person 0 in seat 0, as seat numbers per person,
// flattened (n bytes each). 9! = 362,880 seatings for 10 people. Cached.
nonisolated enum Arrangements {
    private static let lock = NSLock()
    nonisolated(unsafe) private static var cache: [Int: [UInt8]] = [:]

    static func all(_ n: Int) -> [UInt8] {
        lock.lock(); defer { lock.unlock() }
        if let hit = cache[n] { return hit }
        var out: [UInt8] = []
        out.reserveCapacity((1..<n).reduce(1, *) * n)
        var seats = Array(1..<n).map(UInt8.init)
        func permute(_ k: Int) {
            if k == seats.count {
                out.append(0)
                out.append(contentsOf: seats)
                return
            }
            for i in k..<seats.count {
                seats.swapAt(k, i)
                permute(k + 1)
                seats.swapAt(k, i)
            }
        }
        permute(0)
        cache[n] = out
        return out
    }
}
