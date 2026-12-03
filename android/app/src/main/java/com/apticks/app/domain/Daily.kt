package com.apticks.app.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone

// Today's Dailies, one per subject, and the Daily Puzzle (Daily.swift;
// daily_today in supabase/migrations/0032_daily_subjects.sql).

@Serializable
data class DailyToday(
    val day: String,
    @SerialName("main") val mainRaw: String, // "Your Daily": the subject you play most
    val subjects: List<DailyRow>,
    val puzzle: PuzzleInfo,
) {
    val main get() = Subject.from(mainRaw)

    // Rows filled today, out of five (four subjects and the puzzle).
    val filled get() = subjects.count { it.done } + if (puzzle.done) 1 else 0

    fun row(s: Subject) = subjects.firstOrNull { it.subject == s }

    // Your Daily first, then the usual order.
    val rows: List<DailyRow> get() = listOf(Subject.Aptitude, Subject.Coding, Subject.English, Subject.Gk)
        .sortedBy { if (it == main) 0 else 1 }.mapNotNull { row(it) }
}

@Serializable
data class DailyRow(
    @SerialName("subject") val subjectRaw: String,
    val started: Boolean = false,
    val done: Boolean = false,
    val duelId: String? = null,
    val correct: Int? = null,
    val score: Int? = null,
    val totalMs: Int? = null,
    val grid: List<Boolean>? = null,
    val players: Int = 0,
    val rank: Int? = null,
) {
    val subject get() = Subject.from(subjectRaw)
}

// The Daily Puzzle's game (the website's names).
@Serializable
enum class PuzzleGame(val title: String) {
    @SerialName("dart") Dart("Dart Range"),
    @SerialName("code") Code("Code Runner"),
    @SerialName("words") Words("Word Slice"),
    @SerialName("seat") Seat("Seat Them"),
    @SerialName("lock") Lock("Crack the Lock");

    companion object {
        // Days since 1 Jan 2026 in India time: the server's seed
        // (_puzzle_game in 0032_daily_subjects.sql).
        fun todaySeed(now: Long = System.currentTimeMillis()): Int {
            val ist = TimeZone.getTimeZone("Asia/Kolkata")
            val start = Calendar.getInstance(ist).apply { clear(); set(2026, Calendar.JANUARY, 1) }
            val today = Calendar.getInstance(ist).apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            return ((today.timeInMillis - start.timeInMillis) / 86_400_000L).toInt()
        }
    }
}

@Serializable
data class PuzzleInfo(
    val game: PuzzleGame,
    val seed: Int = 0,
    val done: Boolean = false,
    val score: Int? = null,
    val players: Int = 0,
    val rank: Int? = null,
    val best: Int? = null,
    val top: List<PuzzleScore> = emptyList(),
)

@Serializable
data class PuzzleScore(val name: String, val score: Int, val isMe: Boolean = false)

// Sprint: three minutes, as many as you can (sprint_* in 0032).
enum class SprintSubject(val raw: String, val subject: Subject) {
    Aptitude("aptitude", Subject.Aptitude), English("english", Subject.English), Gk("gk", Subject.Gk);
    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: Aptitude }
}

@Serializable
data class SprintQuestion(val idx: Int, val section: String = "", val topic: String = "", val body: String, val options: List<String>)

// A run still going, or its result.
@Serializable
data class SprintState(
    val runId: String,
    val done: Boolean = false,
    @SerialName("subject") val subjectRaw: String = "aptitude",
    val score: Int = 0,
    val correct: Int = 0,
    val answered: Int = 0,
    // Running
    val remainingMs: Int? = null,
    val combo: Int? = null,
    val question: SprintQuestion? = null,
    // Done
    val bestCombo: Int? = null,
    val bestBefore: Int? = null,
    val weekRank: Int? = null,
    val weekPlayers: Int? = null,
) {
    val subject get() = SprintSubject.from(subjectRaw)

    companion object {
        // ×1, ×2 from the third right answer in a row, ×3 from the sixth.
        fun multiplier(combo: Int) = if (combo >= 6) 3 else if (combo >= 3) 2 else 1
    }
}

@Serializable
data class SprintAnswer(val result: SprintAnswerResult? = null, val state: SprintState)

@Serializable
data class SprintAnswerResult(val idx: Int, val correct: Boolean, val correctIdx: Int, val points: Int = 0, val mult: Int = 1, val skipped: Boolean = false)

@Serializable
data class SprintBoard(val players: Int = 0, val me: SprintBoardMe? = null, val bestEver: Int? = null, val top: List<SprintBoardRow> = emptyList())

@Serializable
data class SprintBoardMe(val rank: Int, val score: Int)

@Serializable
data class SprintBoardRow(val name: String, val score: Int, val rank: Int, val isMe: Boolean = false)
