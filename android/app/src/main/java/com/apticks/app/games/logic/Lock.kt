package com.apticks.app.games.logic

// Crack the Lock: find the code from clues like "682: one number is
// correct and well placed". No digit repeats. Same rules as iOS
// (Logic/LockPuzzle.swift).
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

data class LockClue(val guess: List<Int>, val right: Int, val moved: Int) {
    fun fits(code: List<Int>): Boolean {
        val (r, m) = LockPuzzle.score(code, guess)
        return r == right && m == moved
    }

    val line: String get() {
        val word = listOf("No", "One", "Two", "Three", "Four")
        return when {
            right == 0 && moved == 0 -> "Nothing is correct"
            moved == 0 -> "${word[right]} number${if (right > 1) "s are" else " is"} correct and well placed"
            right == 0 -> "${word[moved]} number${if (moved > 1) "s are" else " is"} correct but wrongly placed"
            else -> "${word[right + moved]} numbers are correct: ${word[right].lowercase()} well placed, ${word[moved].lowercase()} wrongly placed"
        }
    }
}

data class LockPuzzle(val digits: Int, val clues: List<LockClue>, val code: List<Int>, val keys: List<Int>) {
    // The clue digit `by` places after `d` on a dial, wrapping round.
    fun step(d: Int, by: Int): Int {
        val at = keys.indexOf(d).coerceAtLeast(0)
        return keys[((at + by) % keys.size + keys.size) % keys.size]
    }

    // Digits a "nothing is correct" clue rules out, for Tiko's first tip.
    val ruledOut: List<Int> get() = clues.firstOrNull { it.right + it.moved == 0 }?.guess ?: emptyList()

    companion object {
        fun size(level: Int) = if (level < 8) 3 else 4

        // The digits the clues show, smallest first.
        fun keysOf(clues: List<LockClue>) = clues.flatMap { it.guess }.toSortedSet().toList()

        // Codes made only from the clue digits that fit every clue.
        fun answers(all: List<List<Int>>, clues: List<LockClue>): Int {
            val k = keysOf(clues).toSet()
            return all.count { x -> x.all { it in k } && clues.all { it.fits(x) } }
        }

        fun score(code: List<Int>, guess: List<Int>): Pair<Int, Int> {
            var right = 0; var moved = 0
            guess.forEachIndexed { i, g -> if (code[i] == g) right++ else if (g in code) moved++ }
            return right to moved
        }

        // Every code with distinct digits.
        fun codes(len: Int): List<List<Int>> {
            val out = mutableListOf<List<Int>>()
            fun build(cur: List<Int>) {
                if (cur.size == len) { out.add(cur); return }
                for (d in 0..9) if (d !in cur) build(cur + d)
            }
            build(emptyList())
            return out
        }

        fun make(level: Int): LockPuzzle {
            val len = size(level)
            val all = codes(len)
            val easy = level <= 1
            val maxClues = if (len == 3) 4 else 5
            while (true) {
                val code = (0..9).shuffled(Dice).take(len)
                val pool = all.shuffled(Dice).take(400).map { g -> val (r, m) = score(code, g); LockClue(g, r, m) }
                    .filter { it.right + it.moved < len } // never give the code away
                val nothing = pool.filter { it.right + it.moved == 0 }
                val onePlaced = pool.filter { it.right == 1 && it.moved == 0 }
                val oneMoved = pool.filter { it.right == 0 && it.moved == 1 }
                val mixed = pool.filter { it.right + it.moved > 1 }
                if (level <= 3 && nothing.isEmpty()) continue // easy locks start from "nothing is correct"
                val order = when {
                    easy -> listOf(nothing[0]) + onePlaced + oneMoved
                    level <= 3 -> listOf(nothing[0]) + onePlaced + oneMoved + mixed
                    level <= 5 -> onePlaced.take(1) + oneMoved.take(1) + mixed
                    else -> mixed + onePlaced.take(2) + nothing.take(1)
                }
                var cand = all
                var clues = mutableListOf<LockClue>()
                for (c in order) {
                    if (cand.size <= 1) break
                    val kept = cand.filter { c.fits(it) }
                    if (kept.size < cand.size) { clues.add(c); cand = kept }
                }
                if (cand.size != 1) continue
                // Every digit of the code shows up in a clue.
                if (!code.all { d -> clues.any { d in it.guess } }) continue
                // Drop clues the others already imply among the clue digits (but
                // keep the "nothing is correct" clue an easy lock starts from).
                val keep = if (level <= 3) nothing.firstOrNull() else null
                for (c in clues.toList()) {
                    if (c == keep) continue
                    val rest = clues.filter { it != c }
                    val shown = keysOf(rest).toSet()
                    if (code.all { it in shown } && answers(all, rest) == 1) clues = rest.toMutableList()
                }
                if (clues.size !in 3..maxClues) continue
                return LockPuzzle(len, clues.shuffled(Dice), code, keysOf(clues))
            }
        }
    }
}
