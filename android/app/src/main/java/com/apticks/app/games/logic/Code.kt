package com.apticks.app.games.logic

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints. Some games slip in one or
// two gate puzzles (AND / OR / NOT, GatePuzzle) as surprise rounds. Same
// questions as iOS (Logic/CodeQuestions.swift) and the web (lib/games/code.ts).

data class CodeQuestion(
    val lines: List<String>,
    val ask: Int, // the line Tiko stops at
    val label: String, // what's asked, shown in Tiko's bubble ("sum = ?")
    val answer: Int,
    val options: List<Int>, // four gems, the answer among them
    val tip: String,
)

sealed interface CodeStep {
    data class Code(val q: CodeQuestion) : CodeStep
    data class Gates(val p: GatePuzzle) : CodeStep
}

object CodeQuestions {
    private class Raw(val lines: List<String>, val ask: Int, val label: String, val answer: Int, val traps: List<Int>, val tip: String)

    private fun r(lo: Int, hi: Int) = Dice.nextInt(lo, hi + 1)
    private fun coin() = Dice.nextBoolean()
    private const val P = "printf(\"%d\", "

    // Each template makes a fresh snippet, its answer, the usual mistakes
    // (traps) and a one-line explanation.
    private val templates: List<() -> Raw> = listOf(
        // Sum of odd numbers, times k.
        {
            val n = r(4, 7); val k = r(2, 3)
            val odds = (1..n).filter { it % 2 == 1 }
            val s = odds.sum() * k; val all = n * (n + 1) / 2 * k
            Raw(listOf("int sum = 0;", "for (int i = 1; i <= $n; i++) {", "  if (i % 2 == 1)", "    sum += i * $k;", "}", "${P}sum);"),
                5, "sum = ?", s, listOf(all, all - s, s - (if (n % 2 == 1) n * k else 0), odds.sum()),
                "Odd i: ${odds.joinToString(", ")}. (${odds.joinToString(" + ")}) × $k = $s.")
        },
        // Doubling until a limit.
        {
            val a = r(2, 5); val limit = r(30, 120)
            var x = a; var steps = 0; val path = mutableListOf(a)
            while (x < limit) { x *= 2; steps++; path.add(x) }
            val askX = Dice.nextDouble() < 0.4
            Raw(listOf("int x = $a;", "int steps = 0;", "while (x < $limit) {", "  x = x * 2;", "  steps++;", "}", "$P${if (askX) "x" else "steps"});"),
                6, if (askX) "x = ?" else "steps = ?", if (askX) x else steps,
                if (askX) listOf(x / 2, x * 2, limit) else listOf(steps + 1, steps - 1, x),
                "x goes ${path.joinToString(" → ")}. It stops at $x, after $steps doubling${if (steps == 1) "" else "s"}.")
        },
        // Swap without a temp.
        {
            val p = r(3, 19); var q = r(3, 19)
            if (q == p) q += 4
            Raw(listOf("int a = $p, b = $q;", "a = a + b;", "b = a - b;", "a = a - b;", "${P}a);"),
                4, "a = ?", q, listOf(p, p + q, abs(q - p)),
                "a = ${p + q}, then b = ${p + q} − $q = $p, then a = ${p + q} − $p = $q. They swapped.")
        },
        // Digit sum.
        {
            val n = r(123, 987)
            val d = n.toString().map { it - '0' }
            val s = d.sum()
            Raw(listOf("int n = $n, s = 0;", "while (n > 0) {", "  s += n % 10;", "  n = n / 10;", "}", "${P}s);"),
                5, "s = ?", s, listOf(s + 1, d[2], n.toString().reversed().toInt() % 100, s - d[0]),
                "n % 10 takes the last digit: ${d[2]} + ${d[1]} + ${d[0]} = $s.")
        },
        // Integer division and remainder.
        {
            val b = r(3, 6); val a = r(13, 29)
            val x = a / b * b; val y = a % b
            Raw(listOf("int x = $a / $b * $b;", "int y = $a % $b;", "${P}x + y * 2);"),
                2, "x + y × 2 = ?", x + y * 2, listOf(a + y * 2, x + y, (x + y) * 2, a),
                "$a / $b is ${a / b} (whole numbers only), so x = $x. y = $y. $x + ${y * 2} = ${x + y * 2}.")
        },
        // Smallest or largest in an array.
        {
            val arr = listOf(r(1, 9), r(10, 19), r(20, 29), r(30, 39)).shuffled(Dice)
            val isMin = coin()
            val best = if (isMin) arr.min() else arr.max()
            Raw(listOf("int arr[] = {${arr.joinToString(", ")}};", "int best = arr[0];", "for (int i = 1; i < 4; i++)",
                "  if (arr[i] ${if (isMin) "<" else ">"} best) best = arr[i];", "${P}best);"),
                4, "best = ?", best, listOf(if (isMin) arr.max() else arr.min(), arr[0], arr[3]),
                "best keeps the ${if (isMin) "smaller" else "bigger"} value each time, so it ends as the ${if (isMin) "smallest" else "largest"}: $best.")
        },
        // Post- and pre-increment.
        {
            val a = r(2, 9)
            Raw(listOf("int x = $a;", "int y = x++ * 2;", "int z = ++x + y;", "${P}z);"),
                3, "z = ?", 3 * a + 2, listOf(3 * a, 3 * a + 1, 3 * a + 4),
                "x++ uses $a first, so y = ${2 * a} and x becomes ${a + 1}. ++x adds first: ${a + 2} + ${2 * a} = ${3 * a + 2}.")
        },
        // Triangle loop count.
        {
            val a = r(3, 6)
            Raw(listOf("int count = 0;", "for (int i = 0; i < $a; i++)", "  for (int j = i; j < $a; j++)", "    count++;", "${P}count);"),
                4, "count = ?", a * (a + 1) / 2, listOf(a * a, a * (a - 1) / 2, a),
                "The inner loop runs $a, ${a - 1}, … 1 times: ${(a downTo 1).joinToString(" + ")} = ${a * (a + 1) / 2}.")
        },
        // Recursion: factorial or Fibonacci.
        {
            if (coin()) {
                val n = r(3, 5)
                fun f(k: Int): Int = if (k <= 1) 1 else k * f(k - 1)
                Raw(listOf("int f(int n) {", "  if (n <= 1) return 1;", "  return n * f(n - 1);", "}", "${P}f($n));"),
                    4, "f($n) = ?", f(n), listOf(f(n - 1), n * (n + 1) / 2, f(n) * (n + 1)),
                    "f($n) = ${(n downTo 1).joinToString(" × ")} = ${f(n)}.")
            } else {
                val n = r(5, 8)
                val fib = mutableListOf(0, 1)
                for (i in 2..n + 1) fib.add(fib[i - 1] + fib[i - 2])
                Raw(listOf("int f(int n) {", "  if (n < 2) return n;", "  return f(n - 1) + f(n - 2);", "}", "${P}f($n));"),
                    4, "f($n) = ?", fib[n], listOf(fib[n - 1], fib[n + 1], fib[n] + 1),
                    "It's Fibonacci: ${fib.take(n + 1).joinToString(", ")}. f($n) = ${fib[n]}.")
            }
        },
        // continue and break.
        {
            val k = r(5, 8)
            val kept = (1..k).filter { it % 3 != 0 }
            val s = kept.sum(); val all = k * (k + 1) / 2
            val next = if ((k + 1) % 3 == 0) k + 2 else k + 1
            Raw(listOf("int s = 0;", "for (int i = 1; i <= 10; i++) {", "  if (i % 3 == 0) continue;", "  if (i > $k) break;", "  s += i;", "}", "${P}s);"),
                6, "s = ?", s, listOf(all, s + next, all - s),
                "continue skips ${listOf(3, 6).filter { it <= k }.joinToString(" and ")}; break stops after $k. ${kept.joinToString(" + ")} = $s.")
        },
        // Ternary.
        {
            val a = r(4, 30); var b = r(4, 30)
            if (b == a) b += 3
            val d = abs(a - b)
            val m = if (d % 3 == 0) d / 3 else d * 2
            Raw(listOf("int a = $a, b = $b;", "int m = (a > b) ? a - b : b - a;", "m = (m % 3 == 0) ? m / 3 : m * 2;", "${P}m);"),
                3, "m = ?", m, listOf(d, if (d % 3 == 0) d * 2 else d / 3, a - b, d + 3),
                "m = $d (the gap). $d ${if (d % 3 == 0) "is a multiple of 3, so ÷ 3 = $m" else "isn't a multiple of 3, so × 2 = $m"}.")
        },
        // Bitwise AND, OR, XOR.
        {
            val a = r(5, 15); var b = r(3, 15)
            if (b == a) b = a - 2
            val ops = listOf(Triple("&", a and b, "& keeps the bits on in both"), Triple("|", a or b, "| keeps the bits on in either"), Triple("^", a xor b, "^ keeps the bits on in just one"))
            val (op, v, why) = ops.random(Dice)
            fun bin(x: Int) = Integer.toBinaryString(x).padStart(4, '0')
            Raw(listOf("int a = $a, b = $b;", "int c = a $op b;", "${P}c);"),
                2, "c = ?", v, ops.map { it.second } + (a + b),
                "a = ${bin(a)}, b = ${bin(b)}. $why: ${bin(v)} = $v.")
        },
        // Shifts.
        {
            val x = r(3, 12); val s = r(1, 3)
            val v = (x shl s) shr 1
            Raw(listOf("int x = $x;", "x = x << $s;", "x = x >> 1;", "${P}x);"),
                3, "x = ?", v, listOf(x shl s, x * s, x * s / 2, v + 1),
                "<< $s multiplies by ${1 shl s}: ${x shl s}. >> 1 halves it: $v.")
        },
        // String length.
        {
            val w = listOf("TIKO", "CODE", "DUEL", "HOSTEL", "PLACEMENT", "CAMPUS", "APTITUDE", "RESUME").random(Dice)
            Raw(listOf("char s[] = \"$w\";", "int n = 0;", "while (s[n] != '\\0')", "  n++;", "${P}n);"),
                4, "n = ?", w.length, listOf(w.length + 1, w.length - 1, w.length * 2),
                "n counts letters until the hidden '\\0' at the end: ${w.length}.")
        },
        // Count one letter in a word.
        {
            val w = listOf("EXCELLENT", "PEPPER", "BANANA", "COMMITTEE", "ASSESS", "PARALLEL", "SUCCESS", "TOMORROW").random(Dice)
            val counts = w.groupingBy { it }.eachCount()
            val ch = counts.filter { it.value >= 2 }.keys.random(Dice)
            val n = counts.getValue(ch)
            Raw(listOf("char s[] = \"$w\";", "int c = 0;", "for (int i = 0; s[i]; i++)", "  if (s[i] == '$ch') c++;", "${P}c);"),
                4, "c = ?", n, listOf(n + 1, n - 1, w.length),
                "'$ch' appears $n times in $w.")
        },
        // Every second element.
        {
            val a = List(6) { r(1, 9) }
            val even = listOf(a[0], a[2], a[4]); val odd = listOf(a[1], a[3], a[5])
            val s = even.sum()
            Raw(listOf("int a[] = {${a.joinToString(", ")}};", "int s = 0;", "for (int i = 0; i < 6; i += 2)", "  s += a[i];", "${P}s);"),
                4, "s = ?", s, listOf(odd.sum(), a.sum(), s + a[1]),
                "i = 0, 2, 4, so s = a[0] + a[2] + a[4] = ${even.joinToString(" + ")} = $s.")
        },
        // Arrays start at 0.
        {
            val a = (2..19).shuffled(Dice).take(5)
            val i = r(1, 2)
            val v = a[i] + a[i + 1]
            Raw(listOf("int a[] = {${a.joinToString(", ")}};", "int i = $i;", "${P}a[i] + a[i+1]);"),
                2, "sum = ?", v, listOf(a[i - 1] + a[i], a[i + 1] + a[i + 2], a[i] + 1),
                "Arrays start at 0, so a[$i] = ${a[i]} and a[${i + 1}] = ${a[i + 1]}. ${a[i]} + ${a[i + 1]} = $v.")
        },
        // Counting down in steps.
        {
            val n = r(20, 50); val k = r(3, 7)
            var x = n; var c = 0
            while (x > 0) { x -= k; c++ }
            Raw(listOf("int n = $n, c = 0;", "while (n > 0) {", "  n -= $k;", "  c++;", "}", "${P}c);"),
                5, "c = ?", c, listOf(n / k, c + 1, c - 1),
                "$n ÷ $k is ${n / k} remainder ${n % k}, so n reaches 0 or below after $c steps.")
        },
        // else-if order.
        {
            if (coin()) {
                val m = r(40, 99)
                val b = if (m >= 90) 3 else if (m >= 75) 2 else if (m >= 50) 1 else 0
                val cut = if (b == 3) 90 else if (b == 2) 75 else 50
                Raw(listOf("int m = $m, b = 0;", "if (m >= 90) b = 3;", "else if (m >= 75) b = 2;", "else if (m >= 50) b = 1;", "${P}b);"),
                    4, "b = ?", b, listOf(0, 1, 2, 3),
                    if (b == 0) "$m passes none of the checks, so b stays 0." else "The first check $m passes is m >= $cut, so b = $b. else-if stops there.")
            } else {
                val m = r(75, 99)
                Raw(listOf("int m = $m, b = 0;", "if (m >= 50) b = 1;", "else if (m >= 75) b = 2;", "else if (m >= 90) b = 3;", "${P}b);"),
                    4, "b = ?", 1, listOf(if (m >= 90) 3 else 2, 0, 3),
                    "m >= 50 is checked first and it's true, so b = 1. The other checks never run.")
            }
        },
        // switch without break.
        {
            val k = r(1, 4)
            val answers = listOf(3, 2, 13, 10); val plain = listOf(1, 2, 3, 10)
            val tips = listOf("No break after case 1, so it falls into case 2: 1 + 2 = 3.", "case 2 adds 2, then break stops it: 2.",
                "No break after case 3, so it falls into default: 3 + 10 = 13.", "4 matches no case, so default runs: 10.")
            Raw(listOf("int x = 0, k = $k;", "switch (k) {", "  case 1: x += 1;", "  case 2: x += 2; break;", "  case 3: x += 3;", "  default: x += 10; }", "${P}x);"),
                6, "x = ?", answers[k - 1], plain + listOf(13, 3), tips[k - 1])
        },
        // do-while runs at least once.
        {
            val s = if (coin()) r(10, 20) else r(2, 9)
            var i = s; val path = mutableListOf(s)
            do { i += 5; path.add(i) } while (i < 10)
            Raw(listOf("int i = $s;", "do {", "  i += 5;", "} while (i < 10);", "${P}i);"),
                4, "i = ?", i, listOf(s, i + 5, i - 5),
                if (s >= 10) "do-while runs once before it checks: $s + 5 = $i. Then i < 10 is false." else "It adds 5 while i < 10: ${path.joinToString(" → ")}.")
        },
        // A pointer changes the variable.
        {
            val a = r(3, 20); val k = r(2, 9)
            Raw(listOf("int a = $a;", "int *p = &a;", "*p = *p + $k;", "${P}a);"),
                3, "a = ?", a + k, listOf(a, k, a * k),
                "p points to a, so *p = *p + $k changes a itself: ${a + k}.")
        },
        // Pointer steps through an array.
        {
            val a = (2..30).shuffled(Dice).take(5)
            val off = r(1, 2); val add = r(1, 2)
            val v = a[off + add]
            Raw(listOf("int a[] = {${a.joinToString(", ")}};", "int *p = a + $off;", "$P*(p + $add));"),
                2, "value = ?", v, listOf(a[add], a[off], a[off] + add, a[off + add - 1]),
                "p starts at a[$off], so p + $add is a[${off + add}] = $v.")
        },
        // C passes a copy.
        {
            val a = r(3, 25); val k = r(5, 20)
            Raw(listOf("void add(int x) {", "  x = x + $k;", "}", "int a = $a;", "add(a);", "${P}a);"),
                5, "a = ?", a, listOf(a + k, k, a * 2),
                "C passes a copy. add() changes its own x, so a stays $a.")
        },
        // static keeps its value.
        {
            val calls = r(2, 4); val k = r(2, 5)
            Raw(listOf("int f() {", "  static int c = 0;", "  c += $k;", "  return c;", "}", List(calls - 1) { "f();" }.joinToString(" "), "${P}f());"),
                6, "f() = ?", calls * k, listOf(k, (calls - 1) * k, (calls + 1) * k),
                "static keeps c between calls, so it grows by $k each time. Call $calls returns ${calls * k}.")
        },
        // Clock arithmetic.
        {
            val h = r(1, 11); val k = r(5, 30)
            val v = (h + k) % 12
            Raw(listOf("int h = $h;", "h = (h + $k) % 12;", "${P}h);"),
                2, "h = ?", v, listOf(h + k, (h + k) % 24, v + 1, k % 12),
                "$h + $k = ${h + k}. % 12 keeps the remainder: $v.")
        },
        // Reverse a number.
        {
            var n = r(123, 987)
            while (n % 10 == 0) n = r(123, 987)
            val d = n.toString().map { it - '0' }
            val rev = d[2] * 100 + d[1] * 10 + d[0]
            Raw(listOf("int n = $n, r = 0;", "while (n > 0) {", "  r = r * 10 + n % 10;", "  n = n / 10;", "}", "${P}r);"),
                5, "r = ?", rev, listOf(n, d.sum(), rev / 10, rev % 100),
                "Each turn moves n's last digit onto r: ${d[2]} → ${d[2]}${d[1]} → $rev.")
        },
        // Euclid's GCD.
        {
            val g = r(2, 9)
            var pair = listOf(2 to 3, 3 to 4, 3 to 5, 4 to 5, 2 to 5, 5 to 7, 3 to 7, 4 to 7, 5 to 6).random(Dice)
            if (coin()) pair = pair.second to pair.first
            val a = g * pair.first; val b = g * pair.second
            Raw(listOf("int a = $a, b = $b;", "while (b != 0) {", "  int t = a % b;", "  a = b;", "  b = t;", "}", "${P}a);"),
                6, "a = ?", g, listOf(minOf(a, b), abs(a - b), g * 2, b),
                "This is Euclid's method. It ends with the biggest number that divides both $a and $b: $g.")
        },
        // Count divisors.
        {
            val n = listOf(12, 16, 18, 20, 24, 28, 30, 36).random(Dice)
            val divs = (1..n).filter { n % it == 0 }
            Raw(listOf("int n = $n, c = 0;", "for (int i = 1; i <= n; i++)", "  if (n % i == 0)", "    c++;", "${P}c);"),
                4, "c = ?", divs.size, listOf(divs.size - 2, divs.size + 1, n / 2),
                "c counts the numbers that divide $n: ${divs.joinToString(", ")}. That's ${divs.size}.")
        },
        // Power by repeated multiplying.
        {
            val b = r(2, 3); val e = r(3, if (b == 2) 6 else 4)
            fun pw(k: Int): Int { var p = 1; repeat(k) { p *= b }; return p }
            Raw(listOf("int p = 1;", "for (int i = 0; i < $e; i++)", "  p = p * $b;", "${P}p);"),
                3, "p = ?", pw(e), listOf(b * e, pw(e - 1), pw(e + 1)),
                "$b multiplied $e times: ${List(e) { b }.joinToString(" × ")} = ${pw(e)}.")
        },
        // Short-circuit && and ||.
        {
            val b = r(3, 9)
            if (coin()) {
                Raw(listOf("int a = 0, b = $b;", "if (a > 0 && ++b > 5)", "  a = 1;", "${P}a + b);"),
                    3, "a + b = ?", b, listOf(b + 1, b + 2, 1),
                    "a > 0 is false, so && stops right there. ++b never runs and a stays 0: $b.")
            } else {
                Raw(listOf("int a = 0, b = $b;", "if (a == 0 || ++b > 5)", "  a = 1;", "${P}a + b);"),
                    3, "a + b = ?", b + 1, listOf(b + 2, b, 1),
                    "a == 0 is true, so || skips ++b. a becomes 1: 1 + $b = ${b + 1}.")
            }
        },
        // Integer division before double.
        {
            val b = r(2, 4); var a = r(7, 23)
            if (a % b == 0) a += 1
            val v = a / b * 2
            Raw(listOf("double d = $a / $b;", "int x = d * 2;", "${P}x);"),
                2, "x = ?", v, listOf(2 * a / b, (2.0 * a / b).roundToInt(), v + 2),
                "$a / $b uses whole numbers first: ${a / b}. Only then it becomes ${a / b}.0, so x = $v.")
        },
        // A 2D array.
        {
            val v = (1..9).shuffled(Dice).take(6)
            val m = listOf(v.subList(0, 3), v.subList(3, 6))
            val c1 = r(0, 2); val c0 = r(0, 2)
            val ans = m[1][c1] + m[0][c0]
            Raw(listOf("int m[2][3] = {{${m[0].joinToString(",")}},{${m[1].joinToString(",")}}};", "int x = m[1][$c1];", "int y = m[0][$c0];", "${P}x + y);"),
                3, "x + y = ?", ans, listOf(m[0][c1] + m[1][c0], m[1][c0] + m[0][c1], m[0][c1] + m[0][c0]),
                "Row 1 is {${m[1].joinToString(",")}}, so x = ${m[1][c1]}. Row 0 is {${m[0].joinToString(",")}}, so y = ${m[0][c0]}. ${m[1][c1]} + ${m[0][c0]} = $ans.")
        },
    )

    val count get() = templates.size

    fun question(i: Int? = null): CodeQuestion {
        val raw = templates[i ?: Dice.nextInt(templates.size)]()
        val opts = mutableListOf(raw.answer)
        for (t in raw.traps.shuffled(Dice)) if (opts.size < 4 && t !in opts && t >= 0) opts.add(t)
        while (opts.size < 4) {
            val t = raw.answer + listOf(-3, -2, -1, 1, 2, 3, 4).random(Dice)
            if (t >= 0 && t !in opts) opts.add(t)
        }
        return CodeQuestion(raw.lines, raw.ask, raw.label, raw.answer, opts.shuffled(Dice), raw.tip)
    }

    // A whole 5-minute run: plenty of code questions (templates cycle,
    // each with fresh numbers), and 0, 1 or 2 gate rounds slipped in
    // early enough that you reach them.
    fun run(count: Int = 40, forceGate: Boolean = false): List<CodeStep> {
        val order = mutableListOf<Int>()
        while (order.size < count) {
            val next = templates.indices.shuffled(Dice).toMutableList()
            if (order.isNotEmpty() && next.first() == order.last()) { val t = next[0]; next[0] = next[next.size - 1]; next[next.size - 1] = t }
            order += next
        }
        val steps = order.take(count).map<Int, CodeStep> { CodeStep.Code(question(it)) }.toMutableList()
        val roll = Dice.nextDouble()
        val gates = if (roll < 0.4) 0 else if (roll < 0.8) 1 else 2
        for (at in (2 until minOf(10, count)).shuffled(Dice).take(gates)) steps[at] = CodeStep.Gates(GatePuzzle.make(Dice.nextInt(0, 3)))
        if (forceGate) steps[0] = CodeStep.Gates(GatePuzzle.make(1))
        return steps
    }
}
