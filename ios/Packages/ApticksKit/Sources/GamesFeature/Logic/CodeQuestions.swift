import Foundation

// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints. Some games slip in one or
// two gate puzzles (AND / OR / NOT, GatePuzzle) as surprise rounds. Same
// questions as the web app (lib/games/code.ts).

nonisolated struct CodeQuestion: Sendable, Equatable {
    let lines: [String]
    let ask: Int // the line Tiko stops at
    let label: String // what's asked, shown in Tiko's bubble ("sum = ?")
    let answer: Int
    let options: [Int] // four gems, the answer among them
    let tip: String
}

nonisolated enum CodeStep: Sendable, Equatable {
    case code(CodeQuestion)
    case gates(GatePuzzle)
}

nonisolated enum CodeQuestions {
    private struct Raw { let lines: [String]; let ask: Int; let label: String; let answer: Int; let traps: [Int]; let tip: String }

    private static func r(_ lo: Int, _ hi: Int) -> Int { Int.random(in: lo...hi, using: &dice) }

    // Each template makes a fresh snippet, its answer, the usual mistakes
    // (traps) and a one-line explanation.
    private static let templates: [@Sendable () -> Raw] = [
        // Sum of odd numbers, times k.
        {
            let n = r(4, 7), k = r(2, 3)
            let odds = (1...n).filter { $0 % 2 == 1 }
            let s = odds.reduce(0, +) * k, all = n * (n + 1) / 2 * k
            return Raw(lines: ["int sum = 0;", "for (int i = 1; i <= \(n); i++) {", "  if (i % 2 == 1)", "    sum += i * \(k);", "}", "printf(\"%d\", sum);"],
                       ask: 5, label: "sum = ?", answer: s, traps: [all, all - s, s - (n % 2 == 1 ? n * k : 0), odds.reduce(0, +)],
                       tip: "Odd i: \(odds.map(String.init).joined(separator: ", ")). (\(odds.map(String.init).joined(separator: " + "))) × \(k) = \(s).")
        },
        // Doubling until a limit.
        {
            let a = r(2, 5), limit = r(30, 120)
            var x = a, steps = 0, path = [a]
            while x < limit { x *= 2; steps += 1; path.append(x) }
            let askX = Double.random(in: 0..<1, using: &dice) < 0.4
            return Raw(lines: ["int x = \(a);", "int steps = 0;", "while (x < \(limit)) {", "  x = x * 2;", "  steps++;", "}", "printf(\"%d\", \(askX ? "x" : "steps"));"],
                       ask: 6, label: askX ? "x = ?" : "steps = ?", answer: askX ? x : steps,
                       traps: askX ? [x / 2, x * 2, limit] : [steps + 1, steps - 1, x],
                       tip: "x goes \(path.map(String.init).joined(separator: " → ")). It stops at \(x), after \(steps) doubling\(steps == 1 ? "" : "s").")
        },
        // Swap without a temp.
        {
            let p = r(3, 19)
            var q = r(3, 19)
            if q == p { q += 4 }
            return Raw(lines: ["int a = \(p), b = \(q);", "a = a + b;", "b = a - b;", "a = a - b;", "printf(\"%d\", a);"],
                       ask: 4, label: "a = ?", answer: q, traps: [p, p + q, abs(q - p)],
                       tip: "a = \(p + q), then b = \(p + q) − \(q) = \(p), then a = \(p + q) − \(p) = \(q). They swapped.")
        },
        // Digit sum.
        {
            let n = r(123, 987)
            let d = String(n).compactMap { Int(String($0)) }
            let s = d.reduce(0, +)
            return Raw(lines: ["int n = \(n), s = 0;", "while (n > 0) {", "  s += n % 10;", "  n = n / 10;", "}", "printf(\"%d\", s);"],
                       ask: 5, label: "s = ?", answer: s, traps: [s + 1, d[2], (Int(String(String(n).reversed())) ?? 0) % 100, s - d[0]],
                       tip: "n % 10 takes the last digit: \(d[2]) + \(d[1]) + \(d[0]) = \(s).")
        },
        // Integer division and remainder.
        {
            let b = r(3, 6), a = r(13, 29)
            let x = a / b * b, y = a % b
            return Raw(lines: ["int x = \(a) / \(b) * \(b);", "int y = \(a) % \(b);", "printf(\"%d\", x + y * 2);"],
                       ask: 2, label: "x + y × 2 = ?", answer: x + y * 2, traps: [a + y * 2, x + y, (x + y) * 2, a],
                       tip: "\(a) / \(b) is \(a / b) (whole numbers only), so x = \(x). y = \(y). \(x) + \(y * 2) = \(x + y * 2).")
        },
        // Smallest or largest in an array.
        {
            let arr = [r(1, 9), r(10, 19), r(20, 29), r(30, 39)].shuffled(using: &dice)
            let isMin = Bool.random(using: &dice)
            let best = isMin ? arr.min()! : arr.max()!
            return Raw(lines: ["int arr[] = {\(arr.map(String.init).joined(separator: ", "))};", "int best = arr[0];", "for (int i = 1; i < 4; i++)",
                               "  if (arr[i] \(isMin ? "<" : ">") best) best = arr[i];", "printf(\"%d\", best);"],
                       ask: 4, label: "best = ?", answer: best, traps: [isMin ? arr.max()! : arr.min()!, arr[0], arr[3]],
                       tip: "best keeps the \(isMin ? "smaller" : "bigger") value each time, so it ends as the \(isMin ? "smallest" : "largest"): \(best).")
        },
        // Post- and pre-increment.
        {
            let a = r(2, 9)
            return Raw(lines: ["int x = \(a);", "int y = x++ * 2;", "int z = ++x + y;", "printf(\"%d\", z);"],
                       ask: 3, label: "z = ?", answer: 3 * a + 2, traps: [3 * a, 3 * a + 1, 3 * a + 4],
                       tip: "x++ uses \(a) first, so y = \(2 * a) and x becomes \(a + 1). ++x adds first: \(a + 2) + \(2 * a) = \(3 * a + 2).")
        },
        // Triangle loop count.
        {
            let a = r(3, 6)
            return Raw(lines: ["int count = 0;", "for (int i = 0; i < \(a); i++)", "  for (int j = i; j < \(a); j++)", "    count++;", "printf(\"%d\", count);"],
                       ask: 4, label: "count = ?", answer: a * (a + 1) / 2, traps: [a * a, a * (a - 1) / 2, a],
                       tip: "The inner loop runs \(a), \(a - 1), … 1 times: \((1...a).reversed().map(String.init).joined(separator: " + ")) = \(a * (a + 1) / 2).")
        },
        // Recursion: factorial or Fibonacci.
        {
            if Bool.random(using: &dice) {
                let n = r(3, 5)
                func f(_ k: Int) -> Int { k <= 1 ? 1 : k * f(k - 1) }
                return Raw(lines: ["int f(int n) {", "  if (n <= 1) return 1;", "  return n * f(n - 1);", "}", "printf(\"%d\", f(\(n)));"],
                           ask: 4, label: "f(\(n)) = ?", answer: f(n), traps: [f(n - 1), n * (n + 1) / 2, f(n) * (n + 1)],
                           tip: "f(\(n)) = \((1...n).reversed().map(String.init).joined(separator: " × ")) = \(f(n)).")
            }
            let n = r(5, 8)
            var fib = [0, 1]
            for i in 2...(n + 1) { fib.append(fib[i - 1] + fib[i - 2]) }
            return Raw(lines: ["int f(int n) {", "  if (n < 2) return n;", "  return f(n - 1) + f(n - 2);", "}", "printf(\"%d\", f(\(n)));"],
                       ask: 4, label: "f(\(n)) = ?", answer: fib[n], traps: [fib[n - 1], fib[n + 1], fib[n] + 1],
                       tip: "It's Fibonacci: \(fib.prefix(n + 1).map(String.init).joined(separator: ", ")). f(\(n)) = \(fib[n]).")
        },
        // continue and break.
        {
            let k = r(5, 8)
            let kept = (1...k).filter { $0 % 3 != 0 }
            let s = kept.reduce(0, +), all = k * (k + 1) / 2
            let next = (k + 1) % 3 == 0 ? k + 2 : k + 1
            return Raw(lines: ["int s = 0;", "for (int i = 1; i <= 10; i++) {", "  if (i % 3 == 0) continue;", "  if (i > \(k)) break;", "  s += i;", "}", "printf(\"%d\", s);"],
                       ask: 6, label: "s = ?", answer: s, traps: [all, s + next, all - s],
                       tip: "continue skips \([3, 6].filter { $0 <= k }.map(String.init).joined(separator: " and ")); break stops after \(k). \(kept.map(String.init).joined(separator: " + ")) = \(s).")
        },
        // Ternary.
        {
            let a = r(4, 30)
            var b = r(4, 30)
            if b == a { b += 3 }
            let d = abs(a - b)
            let m = d % 3 == 0 ? d / 3 : d * 2
            return Raw(lines: ["int a = \(a), b = \(b);", "int m = (a > b) ? a - b : b - a;", "m = (m % 3 == 0) ? m / 3 : m * 2;", "printf(\"%d\", m);"],
                       ask: 3, label: "m = ?", answer: m, traps: [d, d % 3 == 0 ? d * 2 : d / 3, a - b, d + 3],
                       tip: "m = \(d) (the gap). \(d) \(d % 3 == 0 ? "is a multiple of 3, so ÷ 3 = \(m)" : "isn't a multiple of 3, so × 2 = \(m)").")
        },
        // Bitwise AND, OR, XOR.
        {
            let a = r(5, 15)
            var b = r(3, 15)
            if b == a { b = a - 2 }
            let ops: [(String, Int, String)] = [("&", a & b, "& keeps the bits on in both"), ("|", a | b, "| keeps the bits on in either"), ("^", a ^ b, "^ keeps the bits on in just one")]
            let pick = ops.randomElement(using: &dice)!
            func bin(_ x: Int) -> String { let s = String(x, radix: 2); return String(repeating: "0", count: max(0, 4 - s.count)) + s }
            return Raw(lines: ["int a = \(a), b = \(b);", "int c = a \(pick.0) b;", "printf(\"%d\", c);"],
                       ask: 2, label: "c = ?", answer: pick.1, traps: ops.map { $0.1 } + [a + b],
                       tip: "a = \(bin(a)), b = \(bin(b)). \(pick.2): \(bin(pick.1)) = \(pick.1).")
        },
        // Shifts.
        {
            let x = r(3, 12), s = r(1, 3)
            let v = (x << s) >> 1
            return Raw(lines: ["int x = \(x);", "x = x << \(s);", "x = x >> 1;", "printf(\"%d\", x);"],
                       ask: 3, label: "x = ?", answer: v, traps: [x << s, x * s, x * s / 2, v + 1],
                       tip: "<< \(s) multiplies by \(1 << s): \(x << s). >> 1 halves it: \(v).")
        },
        // String length.
        {
            let w = ["TIKO", "CODE", "DUEL", "HOSTEL", "PLACEMENT", "CAMPUS", "APTITUDE", "RESUME"].randomElement(using: &dice)!
            return Raw(lines: ["char s[] = \"\(w)\";", "int n = 0;", "while (s[n] != '\\0')", "  n++;", "printf(\"%d\", n);"],
                       ask: 4, label: "n = ?", answer: w.count, traps: [w.count + 1, w.count - 1, w.count * 2],
                       tip: "n counts letters until the hidden '\\0' at the end: \(w.count).")
        },
        // Count one letter in a word.
        {
            let w = ["EXCELLENT", "PEPPER", "BANANA", "COMMITTEE", "ASSESS", "PARALLEL", "SUCCESS", "TOMORROW"].randomElement(using: &dice)!
            var counts: [Character: Int] = [:]
            for c in w { counts[c, default: 0] += 1 }
            let ch = counts.filter { $0.value >= 2 }.keys.randomElement(using: &dice)!
            let n = counts[ch]!
            return Raw(lines: ["char s[] = \"\(w)\";", "int c = 0;", "for (int i = 0; s[i]; i++)", "  if (s[i] == '\(ch)') c++;", "printf(\"%d\", c);"],
                       ask: 4, label: "c = ?", answer: n, traps: [n + 1, n - 1, w.count],
                       tip: "'\(ch)' appears \(n) times in \(w).")
        },
        // Every second element.
        {
            let a = (0..<6).map { _ in r(1, 9) }
            let even = [a[0], a[2], a[4]], odd = [a[1], a[3], a[5]]
            let s = even.reduce(0, +)
            return Raw(lines: ["int a[] = {\(a.map(String.init).joined(separator: ", "))};", "int s = 0;", "for (int i = 0; i < 6; i += 2)", "  s += a[i];", "printf(\"%d\", s);"],
                       ask: 4, label: "s = ?", answer: s, traps: [odd.reduce(0, +), a.reduce(0, +), s + a[1]],
                       tip: "i = 0, 2, 4, so s = a[0] + a[2] + a[4] = \(even.map(String.init).joined(separator: " + ")) = \(s).")
        },
        // Arrays start at 0.
        {
            let a = Array((2...19).shuffled(using: &dice).prefix(5))
            let i = r(1, 2)
            let v = a[i] + a[i + 1]
            return Raw(lines: ["int a[] = {\(a.map(String.init).joined(separator: ", "))};", "int i = \(i);", "printf(\"%d\", a[i] + a[i+1]);"],
                       ask: 2, label: "sum = ?", answer: v, traps: [a[i - 1] + a[i], a[i + 1] + a[i + 2], a[i] + 1],
                       tip: "Arrays start at 0, so a[\(i)] = \(a[i]) and a[\(i + 1)] = \(a[i + 1]). \(a[i]) + \(a[i + 1]) = \(v).")
        },
        // Counting down in steps.
        {
            let n = r(20, 50), k = r(3, 7)
            var x = n, c = 0
            while x > 0 { x -= k; c += 1 }
            return Raw(lines: ["int n = \(n), c = 0;", "while (n > 0) {", "  n -= \(k);", "  c++;", "}", "printf(\"%d\", c);"],
                       ask: 5, label: "c = ?", answer: c, traps: [n / k, c + 1, c - 1],
                       tip: "\(n) ÷ \(k) is \(n / k) remainder \(n % k), so n reaches 0 or below after \(c) steps.")
        },
        // else-if order.
        {
            if Bool.random(using: &dice) {
                let m = r(40, 99)
                let b = m >= 90 ? 3 : m >= 75 ? 2 : m >= 50 ? 1 : 0
                let cut = b == 3 ? 90 : b == 2 ? 75 : 50
                return Raw(lines: ["int m = \(m), b = 0;", "if (m >= 90) b = 3;", "else if (m >= 75) b = 2;", "else if (m >= 50) b = 1;", "printf(\"%d\", b);"],
                           ask: 4, label: "b = ?", answer: b, traps: [0, 1, 2, 3],
                           tip: b == 0 ? "\(m) passes none of the checks, so b stays 0." : "The first check \(m) passes is m >= \(cut), so b = \(b). else-if stops there.")
            }
            let m = r(75, 99)
            return Raw(lines: ["int m = \(m), b = 0;", "if (m >= 50) b = 1;", "else if (m >= 75) b = 2;", "else if (m >= 90) b = 3;", "printf(\"%d\", b);"],
                       ask: 4, label: "b = ?", answer: 1, traps: [m >= 90 ? 3 : 2, 0, 3],
                       tip: "m >= 50 is checked first and it's true, so b = 1. The other checks never run.")
        },
        // switch without break.
        {
            let k = r(1, 4)
            let answers = [3, 2, 13, 10], plain = [1, 2, 3, 10]
            let tips = ["No break after case 1, so it falls into case 2: 1 + 2 = 3.", "case 2 adds 2, then break stops it: 2.",
                        "No break after case 3, so it falls into default: 3 + 10 = 13.", "4 matches no case, so default runs: 10."]
            return Raw(lines: ["int x = 0, k = \(k);", "switch (k) {", "  case 1: x += 1;", "  case 2: x += 2; break;", "  case 3: x += 3;", "  default: x += 10; }", "printf(\"%d\", x);"],
                       ask: 6, label: "x = ?", answer: answers[k - 1], traps: plain + [13, 3],
                       tip: tips[k - 1])
        },
        // do-while runs at least once.
        {
            let s = Bool.random(using: &dice) ? r(10, 20) : r(2, 9)
            var i = s
            var path = [s]
            repeat { i += 5; path.append(i) } while i < 10
            return Raw(lines: ["int i = \(s);", "do {", "  i += 5;", "} while (i < 10);", "printf(\"%d\", i);"],
                       ask: 4, label: "i = ?", answer: i, traps: [s, i + 5, i - 5],
                       tip: s >= 10 ? "do-while runs once before it checks: \(s) + 5 = \(i). Then i < 10 is false." : "It adds 5 while i < 10: \(path.map(String.init).joined(separator: " → ")).")
        },
        // A pointer changes the variable.
        {
            let a = r(3, 20), k = r(2, 9)
            return Raw(lines: ["int a = \(a);", "int *p = &a;", "*p = *p + \(k);", "printf(\"%d\", a);"],
                       ask: 3, label: "a = ?", answer: a + k, traps: [a, k, a * k],
                       tip: "p points to a, so *p = *p + \(k) changes a itself: \(a + k).")
        },
        // Pointer steps through an array.
        {
            let a = Array((2...30).shuffled(using: &dice).prefix(5))
            let off = r(1, 2), add = r(1, 2)
            let v = a[off + add]
            return Raw(lines: ["int a[] = {\(a.map(String.init).joined(separator: ", "))};", "int *p = a + \(off);", "printf(\"%d\", *(p + \(add)));"],
                       ask: 2, label: "value = ?", answer: v, traps: [a[add], a[off], a[off] + add, a[off + add - 1]],
                       tip: "p starts at a[\(off)], so p + \(add) is a[\(off + add)] = \(v).")
        },
        // C passes a copy.
        {
            let a = r(3, 25), k = r(5, 20)
            return Raw(lines: ["void add(int x) {", "  x = x + \(k);", "}", "int a = \(a);", "add(a);", "printf(\"%d\", a);"],
                       ask: 5, label: "a = ?", answer: a, traps: [a + k, k, a * 2],
                       tip: "C passes a copy. add() changes its own x, so a stays \(a).")
        },
        // static keeps its value.
        {
            let calls = r(2, 4), k = r(2, 5)
            return Raw(lines: ["int f() {", "  static int c = 0;", "  c += \(k);", "  return c;", "}", Array(repeating: "f();", count: calls - 1).joined(separator: " "), "printf(\"%d\", f());"],
                       ask: 6, label: "f() = ?", answer: calls * k, traps: [k, (calls - 1) * k, (calls + 1) * k],
                       tip: "static keeps c between calls, so it grows by \(k) each time. Call \(calls) returns \(calls * k).")
        },
        // Clock arithmetic.
        {
            let h = r(1, 11), k = r(5, 30)
            let v = (h + k) % 12
            return Raw(lines: ["int h = \(h);", "h = (h + \(k)) % 12;", "printf(\"%d\", h);"],
                       ask: 2, label: "h = ?", answer: v, traps: [h + k, (h + k) % 24, v + 1, k % 12],
                       tip: "\(h) + \(k) = \(h + k). % 12 keeps the remainder: \(v).")
        },
        // Reverse a number.
        {
            var n = r(123, 987)
            while n % 10 == 0 { n = r(123, 987) }
            let d = String(n).compactMap { Int(String($0)) }
            let rev = d[2] * 100 + d[1] * 10 + d[0]
            return Raw(lines: ["int n = \(n), r = 0;", "while (n > 0) {", "  r = r * 10 + n % 10;", "  n = n / 10;", "}", "printf(\"%d\", r);"],
                       ask: 5, label: "r = ?", answer: rev, traps: [n, d.reduce(0, +), rev / 10, rev % 100],
                       tip: "Each turn moves n's last digit onto r: \(d[2]) → \(d[2])\(d[1]) → \(rev).")
        },
        // Euclid's GCD.
        {
            let g = r(2, 9)
            var pair = [(2, 3), (3, 4), (3, 5), (4, 5), (2, 5), (5, 7), (3, 7), (4, 7), (5, 6)].randomElement(using: &dice)!
            if Bool.random(using: &dice) { pair = (pair.1, pair.0) }
            let a = g * pair.0, b = g * pair.1
            return Raw(lines: ["int a = \(a), b = \(b);", "while (b != 0) {", "  int t = a % b;", "  a = b;", "  b = t;", "}", "printf(\"%d\", a);"],
                       ask: 6, label: "a = ?", answer: g, traps: [min(a, b), abs(a - b), g * 2, b],
                       tip: "This is Euclid's method. It ends with the biggest number that divides both \(a) and \(b): \(g).")
        },
        // Count divisors.
        {
            let n = [12, 16, 18, 20, 24, 28, 30, 36].randomElement(using: &dice)!
            let divs = (1...n).filter { n % $0 == 0 }
            return Raw(lines: ["int n = \(n), c = 0;", "for (int i = 1; i <= n; i++)", "  if (n % i == 0)", "    c++;", "printf(\"%d\", c);"],
                       ask: 4, label: "c = ?", answer: divs.count, traps: [divs.count - 2, divs.count + 1, n / 2],
                       tip: "c counts the numbers that divide \(n): \(divs.map(String.init).joined(separator: ", ")). That's \(divs.count).")
        },
        // Power by repeated multiplying.
        {
            let b = r(2, 3), e = r(3, b == 2 ? 6 : 4)
            func pw(_ k: Int) -> Int { var p = 1; for _ in 0..<k { p *= b }; return p }
            return Raw(lines: ["int p = 1;", "for (int i = 0; i < \(e); i++)", "  p = p * \(b);", "printf(\"%d\", p);"],
                       ask: 3, label: "p = ?", answer: pw(e), traps: [b * e, pw(e - 1), pw(e + 1)],
                       tip: "\(b) multiplied \(e) times: \(Array(repeating: String(b), count: e).joined(separator: " × ")) = \(pw(e)).")
        },
        // Short-circuit && and ||.
        {
            let b = r(3, 9)
            if Bool.random(using: &dice) {
                return Raw(lines: ["int a = 0, b = \(b);", "if (a > 0 && ++b > 5)", "  a = 1;", "printf(\"%d\", a + b);"],
                           ask: 3, label: "a + b = ?", answer: b, traps: [b + 1, b + 2, 1],
                           tip: "a > 0 is false, so && stops right there. ++b never runs and a stays 0: \(b).")
            }
            return Raw(lines: ["int a = 0, b = \(b);", "if (a == 0 || ++b > 5)", "  a = 1;", "printf(\"%d\", a + b);"],
                       ask: 3, label: "a + b = ?", answer: b + 1, traps: [b + 2, b, 1],
                       tip: "a == 0 is true, so || skips ++b. a becomes 1: 1 + \(b) = \(b + 1).")
        },
        // Integer division before double.
        {
            let b = r(2, 4)
            var a = r(7, 23)
            if a % b == 0 { a += 1 }
            let v = a / b * 2
            return Raw(lines: ["double d = \(a) / \(b);", "int x = d * 2;", "printf(\"%d\", x);"],
                       ask: 2, label: "x = ?", answer: v, traps: [2 * a / b, Int((2 * Double(a) / Double(b)).rounded()), v + 2],
                       tip: "\(a) / \(b) uses whole numbers first: \(a / b). Only then it becomes \(a / b).0, so x = \(v).")
        },
        // A 2D array.
        {
            let v = Array((1...9).shuffled(using: &dice).prefix(6))
            let m = [Array(v[0..<3]), Array(v[3..<6])]
            let c1 = r(0, 2), c0 = r(0, 2)
            let ans = m[1][c1] + m[0][c0]
            return Raw(lines: ["int m[2][3] = {{\(m[0].map(String.init).joined(separator: ","))},{\(m[1].map(String.init).joined(separator: ","))}};", "int x = m[1][\(c1)];", "int y = m[0][\(c0)];", "printf(\"%d\", x + y);"],
                       ask: 3, label: "x + y = ?", answer: ans, traps: [m[0][c1] + m[1][c0], m[1][c0] + m[0][c1], m[0][c1] + m[0][c0]],
                       tip: "Row 1 is {\(m[1].map(String.init).joined(separator: ","))}, so x = \(m[1][c1]). Row 0 is {\(m[0].map(String.init).joined(separator: ","))}, so y = \(m[0][c0]). \(m[1][c1]) + \(m[0][c0]) = \(ans).")
        },
    ]

    static func question(_ i: Int? = nil) -> CodeQuestion {
        let raw = templates[i ?? Int.random(in: 0..<templates.count, using: &dice)]()
        var opts: [Int] = [raw.answer]
        for t in raw.traps.shuffled(using: &dice) where opts.count < 4 && !opts.contains(t) && t >= 0 { opts.append(t) }
        while opts.count < 4 {
            let t = raw.answer + [-3, -2, -1, 1, 2, 3, 4].randomElement(using: &dice)!
            if t >= 0 && !opts.contains(t) { opts.append(t) }
        }
        return CodeQuestion(lines: raw.lines, ask: raw.ask, label: raw.label, answer: raw.answer, options: opts.shuffled(using: &dice), tip: raw.tip)
    }

    // A whole 5-minute run: plenty of code questions (templates cycle,
    // each with fresh numbers), and 0, 1 or 2 gate rounds slipped in
    // early enough that you reach them.
    static func run(count: Int = 40, forceGate: Bool = false) -> [CodeStep] {
        var order: [Int] = []
        while order.count < count {
            var next = Array(templates.indices).shuffled(using: &dice)
            if let last = order.last, next.first == last { next.swapAt(0, next.count - 1) }
            order += next
        }
        var steps: [CodeStep] = order.prefix(count).map { .code(question($0)) }
        let roll = Double.random(in: 0..<1, using: &dice)
        let gates = roll < 0.4 ? 0 : roll < 0.8 ? 1 : 2
        for at in Array(Array(2..<min(10, count)).shuffled(using: &dice).prefix(gates)) { steps[at] = .gates(GatePuzzle.make(level: Int.random(in: 0...2, using: &dice))) }
        if forceGate { steps[0] = .gates(GatePuzzle.make(level: 1)) }
        return steps
    }
}
