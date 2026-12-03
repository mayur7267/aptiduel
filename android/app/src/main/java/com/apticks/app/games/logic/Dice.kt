package com.apticks.app.games.logic

import com.apticks.app.domain.PuzzleGame
import kotlin.random.Random

// The games' dice (GameDice.swift). Normally plain random numbers; the
// Daily Puzzle seeds them with the day, so everyone gets the same puzzles
// in the same order. A splitmix64 stream: small, fast and the same on
// every device.
object Dice : Random() {
    private var state: Long? = null

    // The game being played as today's Daily Puzzle, if any.
    var dailyGame: PuzzleGame? = null
        private set

    // Start a run: seeded for today's puzzle, or plain random (null).
    fun seed(seed: Int?, game: PuzzleGame? = null) {
        state = seed?.let { it.toLong() * -7046029254386353131L + 0x2545F4914F6CDD1DL }
        dailyGame = if (seed == null) null else game
    }

    private fun next64(): Long {
        val s0 = state ?: return Default.nextLong()
        val s = s0 + -7046029254386353131L // 0x9E3779B97F4A7C15
        state = s
        var z = s
        z = (z xor (z ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -7723592293110705685L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    override fun nextBits(bitCount: Int): Int = if (bitCount == 0) 0 else (next64() ushr (64 - bitCount)).toInt()
}
