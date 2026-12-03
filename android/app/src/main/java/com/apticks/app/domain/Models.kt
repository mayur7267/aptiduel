package com.apticks.app.domain

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Shapes returned by the database functions in supabase/migrations, field
// for field as in the iOS app's Domain/Models (keys arrive in snake_case).

// MARK: Subjects

// A subject this version doesn't know yet reads as Aptitude, so a newer
// server never breaks an older app.
object SubjectSerializer : KSerializer<Subject> {
    override val descriptor = PrimitiveSerialDescriptor("Subject", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder) = Subject.from(decoder.decodeString())
    override fun serialize(encoder: Encoder, value: Subject) = encoder.encodeString(value.raw)
}

@Serializable(with = SubjectSerializer::class)
enum class Subject(val raw: String, val label: String) {
    Aptitude("aptitude", "Aptitude"), Coding("coding", "Coding"), English("english", "English"), Gk("gk", "GK");

    // "Coding Quick Match", or just "Quick Match" for Aptitude.
    val quickMatchName get() = if (this == Aptitude) "Quick Match" else "$label Quick Match"
    val ratingLabel get() = if (this == Aptitude) "Rating" else "$label rating"
    val duelPhrase get() = when (this) { Aptitude -> "an aptitude duel"; Coding -> "a coding duel"; English -> "an English duel"; Gk -> "a GK duel" }

    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: Aptitude }
}

// The four binder tabs on Home. GK shows once the server has it
// (SubjectRatings.gk); until then its tab says coming soon.
enum class SubjectTab(val raw: String, val label: String, val glyph: String, val subject: Subject?) {
    Aptitude("aptitude", "Aptitude", "Σ", Subject.Aptitude),
    Coding("coding", "Coding", "</>", Subject.Coding),
    English("english", "English", "Aa", Subject.English),
    Gk("gk", "GK", "?", Subject.Gk);

    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } }
}

enum class CodeLang(val raw: String, val label: String, val file: String) {
    C("c", "C", "main.c"), Cpp("cpp", "C++", "main.cpp"), Java("java", "Java", "Main.java"),
    Python("python", "Python", "main.py"), Pseudo("pseudo", "Pseudo", "pseudocode");
    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } }
}

@Serializable
data class CodeSet(val c: String, val cpp: String, val java: String, val python: String, val pseudo: String) {
    fun text(lang: CodeLang) = when (lang) { CodeLang.C -> c; CodeLang.Cpp -> cpp; CodeLang.Java -> java; CodeLang.Python -> python; CodeLang.Pseudo -> pseudo }
}

@Serializable
data class SubjectRating(val rating: Int, val games: Int)

@Serializable
data class SubjectRatings(
    val aptitude: SubjectRating, val coding: SubjectRating, val english: SubjectRating? = null,
    val gk: SubjectRating? = null, // null before 0032_daily_subjects.sql: GK isn't live yet
) {
    operator fun get(s: Subject) = when (s) { Subject.Aptitude -> aptitude; Subject.Coding -> coding; Subject.English -> english; Subject.Gk -> gk }

    // Whether the server has GK.
    val gkLive get() = gk != null

    companion object {
        // One rating across subjects, for show: each subject's rating
        // weighted by the games played in it.
        fun overall(r: SubjectRatings?, aptitude: Int): Int {
            val played = listOfNotNull(r?.aptitude, r?.coding, r?.english, r?.gk).filter { it.games > 0 }
            val games = played.sumOf { it.games }
            if (games == 0) return aptitude
            return Math.round(played.sumOf { (it.rating * it.games).toDouble() } / games).toInt()
        }
    }
}

// MARK: Players

fun isGuestName(name: String) = Regex("Player \\d{4}").matches(name)

@Serializable
data class Quests(val daily: Int = 0, val quickWins: Int = 0, val accepted: Int = 0)

@Serializable
data class Me(
    val id: String,
    val name: String,
    val rating: Int,
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val streak: Int = 0,
    val streakBest: Int = 0,
    val playedToday: Boolean = false,
    val collegeId: Int? = null,
    val college: String? = null,
    val gradYear: Int? = null,
    val collegeRank: Int? = null,
    val todayIdx: Int = 0, // 0 = Monday, IST
    val dailyWeek: List<Boolean> = List(7) { false },
    val quests: Quests = Quests(),
) {
    val hasGuestName get() = isGuestName(name)
}

@Serializable
data class Player(
    val id: String? = null,
    val seat: Int = 0,
    val name: String,
    val rating: Int = 1000,
    val college: String? = null,
    val isBot: Boolean = false,
    val tagline: String? = null,
    val score: Int = 0,
    val correct: Int = 0,
    val totalMs: Int = 0,
    val answered: Int = 0,
    val finished: Boolean = false,
    val isReplay: Boolean = false,
    val ratingBefore: Int? = null,
    val ratingAfter: Int? = null,
) {
    val hasGuestName get() = isGuestName(name)
    val ratingDelta: Int? get() = if (ratingBefore != null && ratingAfter != null && !isReplay) ratingAfter - ratingBefore else null
}

@Serializable
data class StreakTop(val name: String, val streak: Int, val isMe: Boolean = false)

@Serializable
data class StreakInfo(
    val streak: Int, val best: Int, val playedToday: Boolean, val days: List<String> = emptyList(),
    val college: String? = null, val collegeTop: List<StreakTop> = emptyList(),
)

@Serializable
data class CollegeTop(val name: String, val rating: Int)

@Serializable
data class CollegeCard(
    val id: Int, val name: String, val city: String? = null, val country: String? = null,
    val players: Int = 0, val top: List<CollegeTop> = emptyList(),
) {
    val college get() = College(id, name, city, country, players)
}

@Serializable
data class College(val id: Int, val name: String, val city: String? = null, val country: String? = null, val players: Int? = null) {
    // "Mumbai, India".
    val place: String get() = listOfNotNull(city, country?.let { java.util.Locale("", it).displayCountry.ifEmpty { null } })
        .filter { it.isNotEmpty() }.joinToString(", ")
    val flagEmoji get() = flag(country) ?: "🎓"

    companion object {
        fun flag(code: String?): String? {
            if (code == null || code.length != 2 || !code.all { it in 'A'..'Z' }) return null
            return code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
        }
    }
}

data class AccountInfo(val guest: Boolean, val email: String?)

@Serializable
data class PublicRecord(val played: Int, val wins: Int, val losses: Int)

@Serializable
data class PublicProfile(
    val id: String,
    val name: String,
    val college: String? = null,
    val gradYear: Int? = null,
    val rating: Int,
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val streak: Int = 0,
    val streakBest: Int = 0,
    val isBot: Boolean = false,
    val tagline: String? = null,
    val isMe: Boolean = false,
    val joined: String = "",
    val collegeRank: Int? = null,
    val recent: List<String> = emptyList(),
    val vsMe: PublicRecord? = null,
    val subjects: SubjectRatings? = null,
) {
    val winRate: Int? get() = if (gamesPlayed > 0) Math.round(wins.toDouble() / gamesPlayed * 100).toInt() else null
}

// MARK: Duels

@Serializable
enum class DuelMode { @SerialName("challenge") Challenge, @SerialName("quick") Quick, @SerialName("daily") Daily, @SerialName("live") Live }

@Serializable
data class TimelineStep(val qIndex: Int, val ms: Int, val correct: Boolean, val points: Int)

@Serializable
data class MyAnswer(val qIndex: Int, val correct: Boolean)

@Serializable
data class DailyRank(val rank: Int, val players: Int)

@Serializable
data class ReviewItem(
    val qIndex: Int,
    val section: String = "",
    val topic: String = "",
    val companies: List<String>? = null,
    val body: String,
    val figure: String? = null,
    val code: CodeSet? = null,
    val options: List<String>,
    val optionFigures: List<String>? = null,
    val correctIdx: Int,
    val chosenIdx: Int? = null,
    val isCorrect: Boolean = false,
    val points: Int = 0,
    val ms: Int = 0,
    val explanation: String = "",
    val oppCorrect: Boolean? = null,
)

@Serializable
data class Duel(
    val id: String,
    val code: String = "",
    val mode: DuelMode,
    val subject: Subject? = null,
    val company: String? = null,
    val status: String = "",
    val isCreator: Boolean = false,
    val me: Player,
    val opponent: Player? = null,
    val opponentTimeline: List<TimelineStep>? = null,
    val myAnswers: List<MyAnswer>? = null,
    val review: List<ReviewItem>? = null,
    val daily: DailyRank? = null,
) {
    val isCoding get() = subject == Subject.Coding
    val playedSubject get() = subject ?: Subject.Aptitude
    val outcome: DuelOutcome? get() = opponent?.takeIf { it.finished }?.let { DuelOutcome.of(me.score, me.totalMs, it.score, it.totalMs) }
    val awaitingOpponent: Boolean get() =
        if (mode == DuelMode.Challenge) opponent?.finished != true else opponent?.let { !it.finished } ?: false
}

@Serializable
data class DuelSummary(
    val id: String,
    val mode: DuelMode,
    val subject: Subject? = null,
    val company: String? = null,
    val status: String = "",
    val createdAt: String = "",
    val code: String? = null,
    val seat: Int = 0,
    val isReplay: Boolean = false,
    val score: Int = 0,
    val correct: Int = 0,
    val totalMs: Int = 0,
    val finished: Boolean = false,
    val ratingBefore: Int? = null,
    val ratingAfter: Int? = null,
    val opponentName: String? = null,
    val opponentIsBot: Boolean? = null,
    val opponentCollege: String? = null,
    val opponentIsReplay: Boolean? = null,
    val opponentScore: Int? = null,
    val opponentTotalMs: Int? = null,
    val opponentFinished: Boolean? = null,
) {
    val created: java.util.Date? get() = parseTimestamp(createdAt)
}

@Serializable
data class Question(
    val qIndex: Int,
    val total: Int = 5,
    val section: String = "",
    val topic: String = "",
    val companies: List<String>? = null,
    val difficulty: Int = 1,
    val body: String,
    val figure: String? = null,
    val code: CodeSet? = null,
    val options: List<String>,
    val optionFigures: List<String>? = null,
    val timeLimitMs: Int = 40_000,
    val remainingMs: Int = 40_000,
    val score: Int = 0,
)

// next_question: the next question, or the run's final score.
sealed interface QuestionView {
    data class Done(val score: Int) : QuestionView
    data class Ask(val question: Question) : QuestionView
}

@Serializable
data class AnswerResult(
    val correct: Boolean, val correctIdx: Int, val points: Int,
    val score: Int = 0, val elapsedMs: Int = 0, val done: Boolean = false,
)

@Serializable
data class MatchStart(val duelId: String, val resumed: Boolean? = null)

@Serializable
data class DuelRef(val duelId: String)

@Serializable
data class NewChallenge(val duelId: String, val code: String)

@Serializable
data class ShareCode(val code: String)

// MARK: Challenges and live rooms

@Serializable
data class Challenger(val name: String, val rating: Int, val college: String? = null, val gradYear: Int? = null)

@Serializable
data class Challenge(
    val code: String,
    val open: Boolean,
    val live: Boolean? = null,
    val started: Boolean? = null,
    val full: Boolean? = null,
    val mySeat: Int? = null,
    val subject: Subject? = null,
    val challenger: Challenger,
    val challengerFinished: Boolean = false,
    val score: Int = 0,
    val correct: Int = 0,
    val totalMs: Int = 0,
    val acceptedCount: Int = 0,
)

@Serializable
data class ChallengeMine(val name: String, val finished: Boolean, val score: Int, val correct: Int, val totalMs: Int)

@Serializable
data class ChallengeFriend(
    val duelId: String, val name: String, val college: String? = null,
    val finished: Boolean, val score: Int, val correct: Int, val totalMs: Int,
)

@Serializable
data class ChallengeStatus(val duelId: String, val code: String, val open: Boolean, val me: ChallengeMine, val friends: List<ChallengeFriend> = emptyList())

@Serializable
enum class LiveStatus {
    @SerialName("waiting") Waiting, @SerialName("starting") Starting, @SerialName("playing") Playing,
    @SerialName("done") Done, @SerialName("async") Async, @SerialName("closed") Closed,
}

@Serializable
data class LivePlayer(
    val id: String? = null,
    val seat: Int = 0,
    val name: String,
    val rating: Int = 1000,
    val college: String? = null,
    val present: Boolean = false,
    val answered: Int = 0,
    val correct: Int = 0,
    val score: Int = 0,
    val finished: Boolean = false,
    val marks: List<Boolean> = emptyList(),
)

@Serializable
data class LiveState(
    val id: String,
    val code: String,
    val status: LiveStatus,
    val isHost: Boolean = false,
    val nowMs: Long = 0,
    val startsAtMs: Long? = null,
    val me: LivePlayer,
    val opponent: LivePlayer? = null,
    val rematchId: String? = null,
    val subject: Subject? = null,
)

@Serializable
data class RoomRef(val duelId: String, val code: String)

@Serializable
data class JoinedRoom(val duelId: String, val mode: DuelMode)

// MARK: Boards

enum class BoardScope(val raw: String, val title: String) { College("college", "My college"), India("india", "Everyone") }

@Serializable
data class BoardRow(
    val id: String? = null,
    val rank: Int,
    val name: String,
    val rating: Int,
    val college: String? = null,
    val gradYear: Int? = null,
    val weekDelta: Int = 0,
    val isMe: Boolean = false,
)

@Serializable
data class Board(
    val scope: String,
    val subject: Subject? = null,
    val college: String? = null,
    val players: Int = 0,
    val rows: List<BoardRow> = emptyList(),
    val me: BoardRow? = null,
) {
    val needsCollege get() = scope == "college" && college == null
    val isEmpty get() = rows.isEmpty() && !needsCollege
    val pinnedMe: BoardRow? get() = if (rows.any { it.isMe }) null else me
}

// MARK: Drives

@Serializable
data class Drive(
    val company: String? = null,
    val driveOn: String? = null,
    val daysLeft: Int? = null,
    val answered: Boolean? = null,
    val cleared: String? = null,
    val practised: Int? = null,
    val accuracy: Int? = null,
    val weakTopics: List<String>? = null,
) {
    sealed interface Stage {
        data object Unset : Stage
        data class Upcoming(val days: Int) : Stage
        data object Today : Stage
        data object HowDidItGo : Stage
        data object Answered : Stage
    }

    val stage: Stage get() {
        val d = daysLeft
        if (company == null || d == null) return Stage.Unset
        if (answered == true) return Stage.Answered
        if (d < 0) return Stage.HowDidItGo
        return if (d == 0) Stage.Today else Stage.Upcoming(d)
    }

    // "Sun, 15 Nov"
    val prettyDate: String? get() {
        val date = driveOn?.let { runCatching { dayFormat().parse(it) }.getOrNull() } ?: return null
        return java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale("en", "IN")).format(date)
    }

    companion object {
        fun dayFormat() = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        fun dayString(date: java.util.Date): String = dayFormat().format(date)
    }
}

// MARK: Sharing and feedback

enum class ShareKind(val raw: String) { Daily("daily"), Story("story"), Challenge("challenge"), Campus("campus") }
enum class ShareChannel(val raw: String) { Whatsapp("whatsapp"), Share("share"), Copy("copy"), Download("download") }

enum class FeedbackKind(val raw: String) { Bug("bug"), Idea("idea"), Question("question") }

data class FeedbackDraft(val kind: FeedbackKind, val message: String, val email: String? = null, val context: Map<String, String> = emptyMap()) {
    val trimmedMessage get() = message.trim()
    val isSendable get() = trimmedMessage.length in 3..2000
}

// Postgres timestamps, with or without fractional seconds.
fun parseTimestamp(s: String): java.util.Date? =
    runCatching { java.util.Date.from(java.time.OffsetDateTime.parse(s.replace(" ", "T").let { if (Regex("[+-]\\d{2}$").containsMatchIn(it)) "$it:00" else it }).toInstant()) }.getOrNull()
