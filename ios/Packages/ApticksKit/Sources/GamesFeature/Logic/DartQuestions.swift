import Foundation

// Dart Range: estimate the answer by throwing a dart at a number line.
// Questions are made by code, so they never run out. Each one says where
// the line ends (a round number well past the answer, so the answer isn't
// always in the same place) and the shortcut Tiko shows after the throw.
public struct DartQuestion: Equatable, Sendable {
    public let prompt: String // "18% of 640"
    public let unit: String // shown after the number, e.g. "km"
    public let answer: Double
    public let lineMax: Double
    public let tip: String
}

// How close a throw landed, as a share of the whole line.
public enum DartHit: Equatable, Sendable {
    case bullseye, great, good, close, miss

    public init(error: Double, lineMax: Double) {
        let e = abs(error) / lineMax
        self = e <= 0.015 ? .bullseye : e <= 0.04 ? .great : e <= 0.08 ? .good : e <= 0.15 ? .close : .miss
    }

    public var points: Int {
        switch self {
        case .bullseye: 150
        case .great: 110
        case .good: 70
        case .close: 30
        case .miss: 0
        }
    }

    public var label: String {
        switch self {
        case .bullseye: "BULL'S EYE!"
        case .great: "GREAT!"
        case .good: "GOOD"
        case .close: "CLOSE"
        case .miss: "MISS"
        }
    }

    public var keepsCombo: Bool { self == .bullseye || self == .great }
}

public enum DartQuestions {
    // Ten questions, getting a little harder as the round goes on.
    public static func round(count: Int = 10) -> [DartQuestion] {
        var g = GameDice()
        return round(count: count, using: &g)
    }

    public static func round<G: RandomNumberGenerator>(count: Int, using g: inout G) -> [DartQuestion] {
        let easy: [(inout G) -> DartQuestion] = [percent, fraction, speed, average]
        let hard: [(inout G) -> DartQuestion] = [percent, multiply, divide, root, interest, fraction, speed]
        var out: [DartQuestion] = []
        while out.count < count {
            let pool = out.count < 4 ? easy : hard
            let q = pool.randomElement(using: &g)!(&g)
            if !out.contains(where: { $0.prompt == q.prompt }) { out.append(q) }
        }
        return out
    }

    // Ten more harder questions for a long run, none repeating what came before.
    public static func more(after seen: [DartQuestion], count: Int = 10) -> [DartQuestion] {
        var g = GameDice()
        let hard: [(inout GameDice) -> DartQuestion] = [percent, multiply, divide, root, interest, fraction, speed, average]
        var prompts = Set(seen.map(\.prompt))
        var out: [DartQuestion] = []
        var tries = 0
        while out.count < count {
            tries += 1
            let q = hard.randomElement(using: &g)!(&g)
            if prompts.insert(q.prompt).inserted || tries > 200 { out.append(q) }
        }
        return out
    }

    // A round number comfortably past the answer: 1.35 to 2.4 times it.
    static func lineEnd<G: RandomNumberGenerator>(_ answer: Double, _ g: inout G) -> Double {
        let raw = answer * Double.random(in: 1.35...2.4, using: &g)
        let mag = pow(10, floor(log10(max(raw, 1))))
        for step in [1.0, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10] where step * mag >= raw { return step * mag }
        return 10 * mag
    }

    static func n(_ x: Double) -> String {
        x.rounded() == x ? String(Int(x)) : String(format: "%.1f", x)
    }

    static func percent<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let p = [5, 12, 15, 18, 22, 25, 35, 45, 60, 75, 85].randomElement(using: &g)!
        let base = Int.random(in: 6...49, using: &g) * 20
        let a = Double(p * base) / 100
        let ten = Double(base) / 10
        let tip: String
        switch p {
        case 5: tip = "10% is \(n(ten)), so 5% is half: \(n(a))."
        case 25, 75: tip = "\(p)% is \(p == 25 ? "a quarter" : "three quarters"): \(n(a))."
        default:
            let tens = p / 10, rest = p % 10
            tip = "10% is \(n(ten)). \(tens) × that is \(n(ten * Double(tens)))" + (rest == 0 ? "." : ", plus \(rest)% (\(n(ten * Double(rest) / 10))) = \(n(a)).")
        }
        return DartQuestion(prompt: "\(p)% of \(base)", unit: "", answer: a, lineMax: lineEnd(a, &g), tip: tip)
    }

    static func fraction<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let (num, den) = [(1, 3), (2, 3), (3, 4), (3, 8), (5, 8), (2, 5), (4, 5), (5, 6), (7, 8)].randomElement(using: &g)!
        let base = Int.random(in: 4...40, using: &g) * den * 3
        let a = Double(base * num) / Double(den)
        return DartQuestion(prompt: "\(num)/\(den) of \(base)", unit: "", answer: a, lineMax: lineEnd(a, &g),
                            tip: "\(base) ÷ \(den) = \(n(Double(base) / Double(den))), × \(num) = \(n(a)).")
    }

    static func speed<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let v = Int.random(in: 6...18, using: &g) * 5
        let t = Double(Int.random(in: 3...9, using: &g)) / 2
        let a = Double(v) * t
        return DartQuestion(prompt: "\(v) km/h for \(n(t)) h", unit: "km", answer: a, lineMax: lineEnd(a, &g),
                            tip: "Distance = speed × time: \(v) × \(n(t)) = \(n(a)) km.")
    }

    static func average<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let xs = (0..<4).map { _ in Int.random(in: 21...99, using: &g) }
        let a = Double(xs.reduce(0, +)) / 4
        return DartQuestion(prompt: "Average of " + xs.map(String.init).joined(separator: ", "), unit: "", answer: a, lineMax: lineEnd(a, &g),
                            tip: "Sum \(xs.reduce(0, +)) ÷ 4 = \(n(a)). It always sits between the smallest and largest.")
    }

    static func multiply<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let x = Int.random(in: 13...49, using: &g), y = Int.random(in: 12...29, using: &g)
        let r = Int((Double(x) / 10).rounded()) * 10
        let a = Double(x * y)
        return DartQuestion(prompt: "\(x) × \(y)", unit: "", answer: a, lineMax: lineEnd(a, &g),
                            tip: "\(r) × \(y) = \(r * y), then \(x > r ? "add" : "take off") \(abs(x - r)) × \(y) = \(abs(x - r) * y). Exact: \(x * y).")
    }

    static func divide<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let d = Int.random(in: 3...9, using: &g), q = Int.random(in: 24...140, using: &g)
        let total = d * q + Int.random(in: 0..<d, using: &g)
        let a = Double(total) / Double(d)
        return DartQuestion(prompt: "\(total) ÷ \(d)", unit: "", answer: a, lineMax: lineEnd(a, &g),
                            tip: "\(d) × \(q) = \(d * q), so it's just over \(q): \(n((a * 10).rounded() / 10)).")
    }

    static func root<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let r = Int.random(in: 12...48, using: &g)
        let x = r * r + Int.random(in: -r / 2...r / 2, using: &g)
        let a = Double(x).squareRoot()
        return DartQuestion(prompt: "√\(x)", unit: "", answer: a, lineMax: lineEnd(a, &g),
                            tip: "\(r)² = \(r * r), so √\(x) is about \(r) (\(n((a * 10).rounded() / 10))).")
    }

    static func interest<G: RandomNumberGenerator>(_ g: inout G) -> DartQuestion {
        let p = Int.random(in: 4...30, using: &g) * 500, r = [4, 5, 6, 8, 10, 12].randomElement(using: &g)!, t = Int.random(in: 2...5, using: &g)
        let a = Double(p * r * t) / 100
        return DartQuestion(prompt: "Simple interest: ₹\(p), \(r)% for \(t) yrs", unit: "₹", answer: a, lineMax: lineEnd(a, &g),
                            tip: "\(r)% of \(p) is \(n(Double(p * r) / 100)) a year, × \(t) = ₹\(n(a)).")
    }
}

// The aim moves in clean steps: about 1/200 of the line, rounded to a
// friendly number (1000 → 5, 150 → 1, 40 → 0.2), so a throw reads 578, not
// 577.3, and the − / + buttons can still reach the bull's-eye.
public enum DartAim {
    public static func step(_ lineMax: Double) -> Double {
        let raw = lineMax / 200
        let s = [0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100].first { $0 >= raw } ?? 100
        return lineMax >= 100 ? max(1, s) : s // whole-number lines show whole steps
    }

    public static func snap(_ f: Double, _ lineMax: Double) -> Double {
        let s = step(lineMax)
        return min(max((f * lineMax / s).rounded() * s / lineMax, 0), 1)
    }
}

// The practice bot: a decent guesser that's sometimes way off.
public enum DartBot {
    public static func guess(_ q: DartQuestion) -> Double {
        // Box-Muller: an error of about 6% of the line, now and then 15%.
        let u1 = Double.random(in: 0.0001...1), u2 = Double.random(in: 0...1)
        let z = (-2 * log(u1)).squareRoot() * cos(2 * .pi * u2)
        let spread = Double.random(in: 0...1) < 0.15 ? 0.15 : 0.055
        return min(max(q.answer + z * spread * q.lineMax, 0), q.lineMax)
    }
}
