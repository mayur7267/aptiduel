package com.apticks.app.games.logic

// Seat Them: people around a round table, all facing the centre, and
// clues that fix exactly one arrangement (up to turning the table).
// Same rules as iOS (Logic/SeatPuzzle.swift).
//
// Seats are numbered clockwise as seen from above. Facing the centre,
// a person's right hand points anticlockwise, so the person immediately
// to your right sits one seat back (seat - 1).

data class SeatPerson(val id: Int, val name: String) {
    val initial get() = name.take(1)
}

sealed interface SeatClue {
    data class RightOf(val a: Int, val b: Int) : SeatClue // a sits immediately to the right of b
    data class LeftOf(val a: Int, val b: Int) : SeatClue
    data class SecondRightOf(val a: Int, val b: Int) : SeatClue
    data class SecondLeftOf(val a: Int, val b: Int) : SeatClue
    data class ThirdRightOf(val a: Int, val b: Int) : SeatClue
    data class ThirdLeftOf(val a: Int, val b: Int) : SeatClue
    data class Opposite(val a: Int, val b: Int) : SeatClue
    data class NextTo(val a: Int, val b: Int) : SeatClue
    data class NotNextTo(val a: Int, val b: Int) : SeatClue
    data class Between(val a: Int, val b: Int, val c: Int) : SeatClue // a sits between b and c

    val people: List<Int> get() = when (this) {
        is RightOf -> listOf(a, b); is LeftOf -> listOf(a, b); is SecondRightOf -> listOf(a, b); is SecondLeftOf -> listOf(a, b)
        is ThirdRightOf -> listOf(a, b); is ThirdLeftOf -> listOf(a, b); is Opposite -> listOf(a, b); is NextTo -> listOf(a, b)
        is NotNextTo -> listOf(a, b); is Between -> listOf(a, b, c)
    }

    // Does it hold, given each person's seat?
    fun holds(seat: (Int) -> Int, n: Int): Boolean {
        fun d(x: Int, y: Int) = ((seat(x) - seat(y)) % n + n) % n // clockwise steps from y to x
        fun adj(x: Int, y: Int) = d(x, y) == 1 || d(x, y) == n - 1
        return when (this) {
            is RightOf -> d(a, b) == n - 1
            is LeftOf -> d(a, b) == 1
            is SecondRightOf -> d(a, b) == n - 2
            is SecondLeftOf -> d(a, b) == 2
            is ThirdRightOf -> d(a, b) == n - 3
            is ThirdLeftOf -> d(a, b) == 3
            is Opposite -> d(a, b) == n / 2
            is NextTo -> adj(a, b)
            is NotNextTo -> !adj(a, b)
            is Between -> adj(a, b) && adj(a, c)
        }
    }

    // null until everyone it mentions is seated. pos[person] = seat.
    fun check(pos: List<Int?>, seats: Int): Boolean? {
        if (people.any { pos[it] == null }) return null
        return holds({ pos[it]!! }, seats)
    }

    fun text(people: List<SeatPerson>): String {
        fun nm(i: Int) = people[i].name
        return when (this) {
            is RightOf -> "${nm(a)} sits immediately to the right of ${nm(b)}."
            is LeftOf -> "${nm(a)} sits immediately to the left of ${nm(b)}."
            is SecondRightOf -> "${nm(a)} is second to the right of ${nm(b)}."
            is SecondLeftOf -> "${nm(a)} is second to the left of ${nm(b)}."
            is ThirdRightOf -> "${nm(a)} is third to the right of ${nm(b)}."
            is ThirdLeftOf -> "${nm(a)} is third to the left of ${nm(b)}."
            is Opposite -> "${nm(a)} sits opposite ${nm(b)}."
            is NextTo -> "${nm(a)} sits next to ${nm(b)}."
            is NotNextTo -> "${nm(a)} does not sit next to ${nm(b)}."
            is Between -> "${nm(a)} sits between ${nm(b)} and ${nm(c)}."
        }
    }

    // Plain clues come first when it's easy, roundabout ones when it's hard.
    val plain get() = this is RightOf || this is LeftOf || this is NextTo || this is Between
}

class SeatPuzzle(val people: List<SeatPerson>, val clues: List<SeatClue>, val solution: List<Int>) {
    val seats get() = people.size

    // Does this seating (seatOf[person]) solve it? Any turn of the table counts.
    fun solved(seatOf: List<Int?>) = seatOf.all { it != null } && clues.all { it.check(seatOf, seats) == true }

    companion object {
        val names = listOf("Aarav", "Bela", "Chirag", "Diya", "Esha", "Farhan", "Gauri", "Hari", "Ishaan", "Jaya")

        // A fresh puzzle with exactly one answer. Slow for 9 or 10 people, so
        // call it off the main thread.
        fun make(n: Int, level: Int): SeatPuzzle {
            val all = Arrangements.all(n)
            val total = all.size / n
            val people = names.take(n).mapIndexed { i, s -> SeatPerson(i, s) }
            while (true) {
                val arrangement = (0 until n).shuffled(Dice)
                val pos = IntArray(n)
                arrangement.forEachIndexed { seat, person -> pos[person] = seat }
                val pool = pool(pos, arrangement, n, level)

                // Keep each clue that rules out some arrangements, until one is left.
                var clues = mutableListOf<SeatClue>()
                var cand = IntArray(total) { it }
                for (c in pool) {
                    if (cand.size <= 1) break
                    val kept = cand.filter { i -> c.holds({ all[i * n + it].toInt() }, n) }.toIntArray()
                    if (kept.size < cand.size) { clues.add(c); cand = kept }
                }
                if (cand.size != 1) continue
                // Drop clues the others already imply.
                for (c in clues.reversed()) {
                    val rest = clues.filter { it != c }
                    if (count(all, n, rest) == 1) clues = rest.toMutableList()
                }
                return SeatPuzzle(people, clues.shuffled(Dice), arrangement)
            }
        }

        // Every true fact about the arrangement, ordered for the level.
        private fun pool(pos: IntArray, arrangement: List<Int>, n: Int, level: Int): List<SeatClue> {
            val facts = mutableListOf<SeatClue>()
            for (a in 0 until n) {
                for (b in 0 until n) {
                    if (a == b) continue
                    val d = ((pos[a] - pos[b]) % n + n) % n
                    val adj = d == 1 || d == n - 1
                    if (d == n - 1) facts.add(SeatClue.RightOf(a, b))
                    if (d == 1) facts.add(SeatClue.LeftOf(a, b))
                    if (n > 4 && d == n - 2) facts.add(SeatClue.SecondRightOf(a, b))
                    if (n > 4 && d == 2) facts.add(SeatClue.SecondLeftOf(a, b))
                    if (n >= 7 && d == n - 3) facts.add(SeatClue.ThirdRightOf(a, b))
                    if (n >= 7 && d == 3) facts.add(SeatClue.ThirdLeftOf(a, b))
                    if (n % 2 == 0 && d == n / 2 && a < b) facts.add(SeatClue.Opposite(a, b))
                    if (adj && a < b) facts.add(SeatClue.NextTo(a, b))
                    if (!adj && a < b) facts.add(SeatClue.NotNextTo(a, b))
                }
                val l = arrangement[(pos[a] + 1) % n]; val r = arrangement[(pos[a] + n - 1) % n]
                if (l != r) facts.add(SeatClue.Between(a, minOf(l, r), maxOf(l, r)))
            }
            facts.shuffle(Dice)
            val tier = if (level <= 1) 0 else if (level <= 3) 1 else 2
            if (tier >= 1) facts.removeAll { it is SeatClue.Between }
            if (tier == 2) facts.removeAll { it is SeatClue.NextTo }
            val plain = facts.filter { it.plain }
            val twisty = facts.filter { !it.plain && it !is SeatClue.NotNextTo }
            val nots = facts.filter { it is SeatClue.NotNextTo }
            return when (tier) {
                0 -> plain + twisty + nots
                1 -> (plain + twisty).shuffled(Dice) + nots
                else -> twisty + nots + plain
            }
        }

        // Arrangements (person 0 in seat 0) that satisfy every clue, up to 2.
        private fun count(all: ByteArray, n: Int, clues: List<SeatClue>): Int {
            var found = 0
            var i = 0
            while (i < all.size && found < 2) {
                val base = i
                if (clues.all { c -> c.holds({ all[base + it].toInt() }, n) }) found++
                i += n
            }
            return found
        }
    }
}

// Every seating with person 0 in seat 0, as seat numbers per person,
// flattened (n bytes each). 9! = 362,880 seatings for 10 people. Cached.
object Arrangements {
    private val cache = HashMap<Int, ByteArray>()

    @Synchronized
    fun all(n: Int): ByteArray {
        cache[n]?.let { return it }
        var size = n
        for (k in 1 until n) size *= k
        val out = ByteArray(size)
        var w = 0
        val seats = ByteArray(n - 1) { (it + 1).toByte() }
        fun permute(k: Int) {
            if (k == seats.size) {
                out[w++] = 0
                for (s in seats) out[w++] = s
                return
            }
            for (i in k until seats.size) {
                var t = seats[k]; seats[k] = seats[i]; seats[i] = t
                permute(k + 1)
                t = seats[k]; seats[k] = seats[i]; seats[i] = t
            }
        }
        permute(0)
        cache[n] = out
        return out
    }
}
