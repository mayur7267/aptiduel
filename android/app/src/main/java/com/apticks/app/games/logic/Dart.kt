package com.apticks.app.games.logic

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

// Dart Range: estimate the answer by throwing a dart at a number line.
// Questions are made by code, so they never run out. Each one says where
// the line ends (a round number well past the answer, so the answer isn't
// always in the same place) and the shortcut Tiko shows after the throw.
// Same questions as iOS (Logic/DartQuestions.swift).
data class DartQuestion(val prompt: String, val unit: String, val answer: Double, val lineMax: Double, val tip: String)

// How close a throw landed, as a share of the whole line.
enum class DartHit(val points: Int, val label: String) {
    Bullseye(150, "BULL'S EYE!"), Great(110, "GREAT!"), Good(70, "GOOD"), Close(30, "CLOSE"), Miss(0, "MISS");

    val keepsCombo get() = this == Bullseye || this == Great

    companion object {
        fun of(error: Double, lineMax: Double): DartHit {
            val e = abs(error) / lineMax
            return if (e <= 0.015) Bullseye else if (e <= 0.04) Great else if (e <= 0.08) Good else if (e <= 0.15) Close else Miss
        }
    }
}

object DartQuestions {
    private fun r(lo: Int, hi: Int) = Dice.nextInt(lo, hi + 1)

    // Ten questions, getting a little harder as the round goes on.
    fun round(count: Int = 10): List<DartQuestion> {
        val easy = listOf(::percent, ::fraction, ::speed, ::average)
        val hard = listOf(::percent, ::multiply, ::divide, ::root, ::interest, ::fraction, ::speed)
        val out = mutableListOf<DartQuestion>()
        while (out.size < count) {
            val q = (if (out.size < 4) easy else hard).random(Dice)()
            if (out.none { it.prompt == q.prompt }) out.add(q)
        }
        return out
    }

    // Ten more harder questions for a long run, none repeating what came before.
    fun more(seen: List<DartQuestion>, count: Int = 10): List<DartQuestion> {
        val hard = listOf(::percent, ::multiply, ::divide, ::root, ::interest, ::fraction, ::speed, ::average)
        val prompts = seen.map { it.prompt }.toMutableSet()
        val out = mutableListOf<DartQuestion>()
        var tries = 0
        while (out.size < count) {
            tries++
            val q = hard.random(Dice)()
            if (prompts.add(q.prompt) || tries > 200) out.add(q)
        }
        return out
    }

    // A round number comfortably past the answer: 1.35 to 2.4 times it.
    private fun lineEnd(answer: Double): Double {
        val raw = answer * Dice.nextDouble(1.35, 2.4)
        val mag = 10.0.pow(floor(log10(max(raw, 1.0))))
        for (step in listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)) if (step * mag >= raw) return step * mag
        return 10 * mag
    }

    fun n(x: Double) = if (Math.rint(x) == x) x.toLong().toString() else String.format(java.util.Locale.US, "%.1f", x)

    private fun percent(): DartQuestion {
        val p = listOf(5, 12, 15, 18, 22, 25, 35, 45, 60, 75, 85).random(Dice)
        val base = r(6, 49) * 20
        val a = (p * base) / 100.0
        val ten = base / 10.0
        val tip = when (p) {
            5 -> "10% is ${n(ten)}, so 5% is half: ${n(a)}."
            25, 75 -> "$p% is ${if (p == 25) "a quarter" else "three quarters"}: ${n(a)}."
            else -> {
                val tens = p / 10; val rest = p % 10
                "10% is ${n(ten)}. $tens × that is ${n(ten * tens)}" + (if (rest == 0) "." else ", plus $rest% (${n(ten * rest / 10)}) = ${n(a)}.")
            }
        }
        return DartQuestion("$p% of $base", "", a, lineEnd(a), tip)
    }

    private fun fraction(): DartQuestion {
        val (num, den) = listOf(1 to 3, 2 to 3, 3 to 4, 3 to 8, 5 to 8, 2 to 5, 4 to 5, 5 to 6, 7 to 8).random(Dice)
        val base = r(4, 40) * den * 3
        val a = (base * num).toDouble() / den
        return DartQuestion("$num/$den of $base", "", a, lineEnd(a), "$base ÷ $den = ${n(base.toDouble() / den)}, × $num = ${n(a)}.")
    }

    private fun speed(): DartQuestion {
        val v = r(6, 18) * 5
        val t = r(3, 9) / 2.0
        val a = v * t
        return DartQuestion("$v km/h for ${n(t)} h", "km", a, lineEnd(a), "Distance = speed × time: $v × ${n(t)} = ${n(a)} km.")
    }

    private fun average(): DartQuestion {
        val xs = List(4) { r(21, 99) }
        val a = xs.sum() / 4.0
        return DartQuestion("Average of " + xs.joinToString(", "), "", a, lineEnd(a), "Sum ${xs.sum()} ÷ 4 = ${n(a)}. It always sits between the smallest and largest.")
    }

    private fun multiply(): DartQuestion {
        val x = r(13, 49); val y = r(12, 29)
        val rr = Math.round(x / 10.0).toInt() * 10
        val a = (x * y).toDouble()
        return DartQuestion("$x × $y", "", a, lineEnd(a), "$rr × $y = ${rr * y}, then ${if (x > rr) "add" else "take off"} ${abs(x - rr)} × $y = ${abs(x - rr) * y}. Exact: ${x * y}.")
    }

    private fun divide(): DartQuestion {
        val d = r(3, 9); val q = r(24, 140)
        val total = d * q + Dice.nextInt(0, d)
        val a = total.toDouble() / d
        return DartQuestion("$total ÷ $d", "", a, lineEnd(a), "$d × $q = ${d * q}, so it's just over $q: ${n(Math.round(a * 10) / 10.0)}.")
    }

    private fun root(): DartQuestion {
        val rt = r(12, 48)
        val x = rt * rt + r(-rt / 2, rt / 2)
        val a = sqrt(x.toDouble())
        return DartQuestion("√$x", "", a, lineEnd(a), "$rt² = ${rt * rt}, so √$x is about $rt (${n(Math.round(a * 10) / 10.0)}).")
    }

    private fun interest(): DartQuestion {
        val p = r(4, 30) * 500; val rate = listOf(4, 5, 6, 8, 10, 12).random(Dice); val t = r(2, 5)
        val a = (p * rate * t) / 100.0
        return DartQuestion("Simple interest: ₹$p, $rate% for $t yrs", "₹", a, lineEnd(a), "$rate% of $p is ${n(p * rate / 100.0)} a year, × $t = ₹${n(a)}.")
    }
}

// The aim moves in clean steps: about 1/200 of the line, rounded to a
// friendly number (1000 → 5, 150 → 1, 40 → 0.2), so a throw reads 578, not
// 577.3, and the − / + buttons can still reach the bull's-eye.
fun dartStep(lineMax: Double): Double {
    val raw = lineMax / 200
    val s = listOf(0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0).firstOrNull { it >= raw } ?: 100.0
    return if (lineMax >= 100) maxOf(1.0, s) else s // whole-number lines show whole steps
}

fun snapAim(f: Double, lineMax: Double): Double {
    val step = dartStep(lineMax)
    return (Math.round(f * lineMax / step) * step / lineMax).coerceIn(0.0, 1.0)
}

// The practice bot: a decent guesser that's sometimes way off.
object DartBot {
    fun guess(q: DartQuestion): Double {
        // Box-Muller: an error of about 6% of the line, now and then 15%.
        val u1 = Dice.nextDouble(0.0001, 1.0); val u2 = Dice.nextDouble()
        val z = sqrt(-2 * ln(u1)) * cos(2 * Math.PI * u2)
        val spread = if (Dice.nextDouble() < 0.15) 0.15 else 0.055
        return min(max(q.answer + z * spread * q.lineMax, 0.0), q.lineMax)
    }
}
