import Foundation

// Crack the Lock: find the code from clues like "682: one number is
// correct and well placed". No digit repeats. Same rules as the web app
// (lib/games/lock.ts).
//
// The code only uses numbers shown in the clues, and the dials and the
// notepad offer only those (keys), so nothing hides in the other digits.
// Every lock has exactly one answer among codes made from them.
//
// Locks stay at 3 digits for the first eight, then 4. The first two use
// only plain clues ("nothing is correct", "one is correct and well /
// wrongly placed") and always start from a "nothing is correct" one, which
// rules out three digits at once. Locks 3-4 still start from it; 5-6 lead
// with two plain clues and add mixed ones ("one well placed, one wrongly
// placed"); from lock 7 mixed clues lead.

nonisolated struct LockClue: Sendable, Equatable {
    let guess: [Int]
    let right: Int // correct digit, correct place
    let moved: Int // correct digit, wrong place

    func fits(_ code: [Int]) -> Bool {
        let s = LockPuzzle.score(code, guess)
        return s.right == right && s.moved == moved
    }

    var line: String {
        let word = ["No", "One", "Two", "Three", "Four"]
        switch (right, moved) {
        case (0, 0): return "Nothing is correct"
        case let (r, 0): return "\(word[r]) number\(r > 1 ? "s are" : " is") correct and well placed"
        case let (0, m): return "\(word[m]) number\(m > 1 ? "s are" : " is") correct but wrongly placed"
        case let (r, m): return "\(word[r + m]) numbers are correct: \(word[r].lowercased()) well placed, \(word[m].lowercased()) wrongly placed"
        }
    }
}

nonisolated struct LockPuzzle: Sendable, Equatable {
    let digits: Int
    let clues: [LockClue]
    let code: [Int]
    let keys: [Int] // the digits the clues show, smallest first

    static func size(_ level: Int) -> Int { level < 8 ? 3 : 4 }

    static func keys(_ clues: [LockClue]) -> [Int] { Array(Set(clues.flatMap(\.guess))).sorted() }

    // Codes made only from the clue digits that fit every clue.
    static func answers(_ all: [[Int]], _ clues: [LockClue]) -> Int {
        let k = Set(keys(clues))
        return all.filter { x in x.allSatisfy(k.contains) && clues.allSatisfy { $0.fits(x) } }.count
    }

    // The clue digit `by` places after `d` on a dial, wrapping round.
    func step(_ d: Int, _ by: Int) -> Int {
        let at = keys.firstIndex(of: d) ?? 0
        return keys[((at + by) % keys.count + keys.count) % keys.count]
    }

    // Digits a "nothing is correct" clue rules out, for Tiko's first tip.
    var ruledOut: [Int] { clues.first { $0.right + $0.moved == 0 }?.guess ?? [] }

    static func score(_ code: [Int], _ guess: [Int]) -> (right: Int, moved: Int) {
        var right = 0, moved = 0
        for (i, g) in guess.enumerated() {
            if code[i] == g { right += 1 } else if code.contains(g) { moved += 1 }
        }
        return (right, moved)
    }

    // Every code with distinct digits.
    static func codes(_ len: Int) -> [[Int]] {
        var out: [[Int]] = []
        func build(_ cur: [Int]) {
            if cur.count == len { out.append(cur); return }
            for d in 0...9 where !cur.contains(d) { build(cur + [d]) }
        }
        build([])
        return out
    }

    static func make(level: Int) -> LockPuzzle {
        let len = size(level)
        let all = codes(len)
        let easy = level <= 1
        let maxClues = len == 3 ? 4 : 5
        while true {
            let code = Array(Array(0...9).shuffled(using: &dice).prefix(len))
            let pool = all.shuffled(using: &dice).prefix(400).map { g -> LockClue in
                let s = score(code, g)
                return LockClue(guess: g, right: s.right, moved: s.moved)
            }.filter { $0.right + $0.moved < len } // never give the code away
            let nothing = pool.filter { $0.right + $0.moved == 0 }
            let onePlaced = pool.filter { $0.right == 1 && $0.moved == 0 }
            let oneMoved = pool.filter { $0.right == 0 && $0.moved == 1 }
            let mixed = pool.filter { $0.right + $0.moved > 1 }
            if level <= 3 && nothing.isEmpty { continue } // easy locks start from "nothing is correct"
            let order: [LockClue] = easy ? [nothing[0]] + onePlaced + oneMoved
                : level <= 3 ? [nothing[0]] + onePlaced + oneMoved + mixed
                : level <= 5 ? Array(onePlaced.prefix(1)) + Array(oneMoved.prefix(1)) + mixed
                : mixed + Array(onePlaced.prefix(2)) + Array(nothing.prefix(1))
            var cand = all
            var clues: [LockClue] = []
            for c in order {
                if cand.count <= 1 { break }
                let kept = cand.filter { c.fits($0) }
                if kept.count < cand.count { clues.append(c); cand = kept }
            }
            guard cand.count == 1 else { continue }
            // Every digit of the code shows up in a clue.
            guard code.allSatisfy({ d in clues.contains { $0.guess.contains(d) } }) else { continue }
            // Drop clues the others already imply among the clue digits (but
            // keep the "nothing is correct" clue an easy lock starts from).
            let keep = level <= 3 ? nothing.first : nil
            for c in clues where c != keep {
                let rest = clues.filter { $0 != c }
                let shown = Set(keys(rest))
                if code.allSatisfy(shown.contains) && answers(all, rest) == 1 { clues = rest }
            }
            guard (3...maxClues).contains(clues.count) else { continue }
            return LockPuzzle(digits: len, clues: clues.shuffled(using: &dice), code: code, keys: keys(clues))
        }
    }
}
