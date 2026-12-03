package com.apticks.app.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// The iOS app's Domain/Rules, rule for rule.

// MARK: Companies

data class Company(val slug: String, val name: String, val blurb: String, val emoji: String = "🔵", val hex: String = "#4a4a4a", val comingSoon: Boolean = false)

val COMPANIES = listOf(
    Company("tcs-nqt", "TCS NQT", "Numerical, reasoning and verbal", "🔵", "#1565c0"),
    Company("infosys", "Infosys", "Puzzles, reasoning and maths", "🟣", "#4527a0"),
    Company("accenture", "Accenture", "Abstract and critical reasoning", "🟣", "#6a0dad"),
    Company("wipro", "Wipro", "Quant, analytical and verbal", "🟢", "#1b5e20"),
    Company("cognizant", "Cognizant", "Quant, logical and English", "🔵", "#0277bd"),
    Company("capgemini", "Capgemini", "Logic games, English and maths", "🔵", "#01579b"),
    Company("hcl", "HCL Tech", "Analytical, reasoning and verbal", "🟢", "#2e7d32"),
    Company("tech-mahindra", "Tech Mahindra", "Quant, reasoning and verbal", "🔴", "#b71c1c"),
    Company("hexaware", "Hexaware", "Numerical, verbal and reasoning", "🟠", "#e65100"),
    Company("mphasis", "Mphasis", "Quant, logical and verbal", "🟣", "#4a148c"),
    Company("deloitte", "Deloitte", "Numerical, logical and verbal", "🟢", "#006064"),
    Company("ltimindtree", "LTIMindtree", "Quant, logical and verbal", "🔵", "#0b3b8c"),
    Company("ibm", "IBM", "Cognitive and abstract reasoning", "🔵", "#1f70c1"),
    Company("zoho", "Zoho", "Puzzles, reasoning and maths", "🔴", "#e42527"),
    Company("virtusa", "Virtusa", "Quant, analytical and verbal", "🟢", "#5a2d82"),
    Company("persistent", "Persistent", "Numerical, reasoning and verbal", "🟠", "#fd5f07"),
)

fun company(named: String?) = COMPANIES.firstOrNull { it.name == named }

// MARK: Formatting

// 108000 -> "1:48"
fun clock(ms: Int): String {
    val total = max(0, Math.round(ms / 1000.0).toInt())
    return "${total / 60}:" + String.format(Locale.US, "%02d", total % 60)
}

fun initials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val first = parts.firstOrNull() ?: return "?"
    if (parts.size == 1) return first.take(2).uppercase()
    return (first.take(1) + parts.last().take(1)).uppercase()
}

fun signed(n: Int) = if (n > 0) "+$n" else if (n < 0) "−${abs(n)}" else "±0"

fun greeting(date: Date = Date()): String {
    val h = Calendar.getInstance().apply { time = date }.get(Calendar.HOUR_OF_DAY)
    return if (h < 5) "Up late" else if (h < 12) "Good morning" else if (h < 17) "Good afternoon" else "Good evening"
}

// Time left until the daily challenge resets at midnight IST.
fun untilIstMidnight(now: Date = Date()): String {
    val ist = 5.5 * 3600.0
    val day = 86400.0
    val left = day - ((now.time / 1000.0 + ist) % day)
    val s = left.toInt()
    val hh = s / 3600
    val mm = (s % 3600) / 60
    return if (hh > 0) "${hh}h " + String.format(Locale.US, "%02d", mm) + "m" else "${max(mm, 1)}m"
}

fun batch(gradYear: Int?): String? = gradYear?.let { "Batch ’${it.toString().takeLast(2)}" }

// 1500 -> "1,500", grouped the Indian way like the website.
fun grouped(n: Int): String = java.text.NumberFormat.getIntegerInstance(Locale("en", "IN")).format(n)

val SECTION_LABEL = mapOf("quant" to "Quant", "reasoning" to "Reasoning", "verbal" to "Verbal", "coding" to "Coding")

fun companyList(companies: List<String>, shown: Int = 3): String {
    val more = companies.size - shown
    return companies.take(shown).joinToString(" · ") + if (more > 0) " +$more" else ""
}

fun answerGrid(grid: List<Boolean>) = grid.joinToString("") { if (it) "🟩" else "🟥" }

val INDIA: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

// Today in India, where the Daily resets: "2026-11-14".
fun istToday(now: Date = Date()): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = INDIA }.format(now)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

// "2026-11-14" -> "14 Nov"
fun shortDay(day: String): String {
    val p = day.split("-").mapNotNull { it.toIntOrNull() }
    if (p.size != 3 || p[1] !in 1..12) return day
    return "${p[2]} ${MONTHS[p[1] - 1]}"
}

// MARK: Links

sealed interface AppLink {
    data class ChallengeLink(val code: String) : AppLink
    data class DuelLink(val id: String) : AppLink
    data class ResultLink(val id: String) : AppLink
    data class Play(val company: Company?) : AppLink
    data class Campus(val id: Int) : AppLink
}

object Links {
    const val SITE = "https://www.playapticks.in"
    fun challenge(code: String) = "$SITE/c/$code"
    fun daily(code: String) = "$SITE/d/$code"
    const val STORY = "$SITE/?via=story"
    fun campus(id: Int, name: String) = SITE + campusPath(id, name)
    fun campusPath(id: Int, name: String): String {
        val folded = java.text.Normalizer.normalize(name.lowercase(), java.text.Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
        val slug = folded.replace(Regex("[^a-z0-9]+"), "-").trim('-').take(48).trim('-')
        return "/join/$id" + if (slug.isEmpty()) "" else "-$slug"
    }
    const val PRIVACY = "$SITE/privacy"
    const val SUPPORT = "$SITE/support"

    // Where a link into the app leads: apticks://c/CODE or https://…/c/CODE.
    fun route(uri: android.net.Uri): AppLink? {
        val parts = uri.pathSegments.toMutableList()
        if (uri.scheme == "apticks") uri.host?.let { parts.add(0, it) }
        return when (parts.firstOrNull()) {
            "c" -> parts.getOrNull(1)?.takeIf { Regex("[A-Za-z0-9]{4,12}").matches(it) }?.let { AppLink.ChallengeLink(it) }
            "duel" -> parts.getOrNull(1)?.takeIf { runCatching { java.util.UUID.fromString(it) }.isSuccess }?.let {
                if (parts.getOrNull(2) == "result") AppLink.ResultLink(it) else AppLink.DuelLink(it)
            }
            "join" -> parts.getOrNull(1)?.takeWhile { it.isDigit() }?.toIntOrNull()?.takeIf { it > 0 }?.let { AppLink.Campus(it) }
            "play" -> if (parts.size < 2) AppLink.Play(null) else COMPANIES.firstOrNull { it.slug == parts[1] && !it.comingSoon }?.let { AppLink.Play(it) }
            else -> null
        }
    }
}

fun campusShareText(college: String, link: String) =
    "Our college has its own leaderboard on Apticks 🏆 Quick 1v1 aptitude, coding and English duels. Join $college and let's see who's #1: $link"

fun inviteShareText(name: String, code: String, subject: Subject = Subject.Aptitude) = when (subject) {
    Subject.English -> "$name challenged you to an English duel on Apticks. Same 5 questions for both of you: vocabulary, grammar and usage. About 3 minutes, no sign-up: ${Links.challenge(code)}"
    Subject.Coding -> "$name challenged you to a coding duel on Apticks. Same 5 short programs for both of you: say what each one prints, in C, C++, Java, Python or pseudocode. About 4 minutes, no sign-up: ${Links.challenge(code)}"
    Subject.Aptitude -> "$name challenged you to an aptitude duel on Apticks. Same 5 placement questions for both of you, about 3 minutes, no sign-up: ${Links.challenge(code)}"
    Subject.Gk -> "$name challenged you to a GK duel on Apticks. Same 5 general knowledge questions for both of you: India, science, history, sport. About 2 minutes, no sign-up: ${Links.challenge(code)}"
}

fun liveInviteText(name: String, code: String, subject: Subject = Subject.Aptitude) = when (subject) {
    Subject.English -> "$name wants a live English duel with you on Apticks: the same 5 questions at the same time, vocabulary, grammar and usage. About 3 minutes. Join here: ${Links.challenge(code)}"
    Subject.Coding -> "$name wants a live coding duel with you on Apticks: the same 5 short programs at the same time, say what each one prints. C, C++, Java, Python or pseudocode, about 4 minutes. Join here: ${Links.challenge(code)}"
    Subject.Aptitude -> "$name wants to duel you live on Apticks: the same 5 placement aptitude questions at the same time, about 3 minutes. Join here: ${Links.challenge(code)}"
    Subject.Gk -> "$name wants a live GK duel with you on Apticks: the same 5 general knowledge questions at the same time. About 2 minutes. Join here: ${Links.challenge(code)}"
}

fun challengeShareText(name: String, correct: Int, ms: Int, code: String, subject: Subject = Subject.Aptitude): String {
    val what = when (subject) {
        Subject.Aptitude -> "5 placement aptitude questions, 3 minutes"
        Subject.Coding -> "5 short programs, say what each one prints, 4 minutes"
        Subject.English -> "5 English questions on vocabulary and grammar, 3 minutes"
        Subject.Gk -> "5 general knowledge questions, 2 minutes"
    }
    return "$name scored $correct/5 in ${clock(ms)} on Apticks. Think you can beat that? $what: ${Links.challenge(code)}"
}

fun dailyShareText(day: String, correct: Int, totalMs: Int, grid: List<Boolean>, streak: Int, code: String, subject: Subject = Subject.Aptitude): String {
    val name = if (subject == Subject.Aptitude) "" else "${subject.label} "
    val what = when (subject) { Subject.Aptitude -> "placement"; Subject.Coding -> "coding"; Subject.English -> "English"; Subject.Gk -> "GK" }
    val lines = mutableListOf("Apticks ${name}Daily · ${shortDay(day)}", "${answerGrid(grid)}  $correct/5 · ${clock(totalMs)}")
    if (streak >= 2) lines += "🔥 $streak-day streak"
    lines += listOf("", "Same 5 $what questions for everyone today. Can you beat me? ${Links.daily(code)}")
    return lines.joinToString("\n")
}

// MARK: Outcomes

enum class DuelOutcome {
    Win, Loss, Draw;

    val flipped get() = when (this) { Win -> Loss; Loss -> Win; Draw -> Draw }

    companion object {
        // Who won: more points, or the same points in less time.
        fun of(myScore: Int, myMs: Int, theirScore: Int, theirMs: Int) = when {
            myScore == theirScore && myMs == theirMs -> Draw
            myScore > theirScore || (myScore == theirScore && myMs < theirMs) -> Win
            else -> Loss
        }
    }
}

enum class AnswerMark { Right, Wrong, Unknown }

// A finished opponent's run, replayed against the question you're on.
data class OpponentReplay(val marks: List<AnswerMark>, val score: Int, val answeredHere: Boolean) {
    companion object {
        fun of(timeline: List<TimelineStep>, question: Int, elapsedMs: Int, revealed: Boolean): OpponentReplay {
            val marks = mutableListOf<AnswerMark>()
            var score = 0
            var here = false
            for (step in timeline) {
                if (step.qIndex < question || (step.qIndex == question && revealed)) {
                    score += step.points; marks += if (step.correct) AnswerMark.Right else AnswerMark.Wrong
                } else if (step.qIndex == question && step.ms <= elapsedMs) {
                    here = true; marks += AnswerMark.Unknown
                }
            }
            return OpponentReplay(marks, score, here)
        }
    }
}

// MARK: Story picture

data class StoryData(val chip: String, val headline: String, val correct: Int, val score: Int, val time: String, val grid: List<Boolean>, val extra: String?) {
    companion object {
        fun grid(duel: Duel): List<Boolean>? = duel.review?.takeIf { it.size == 5 }?.sortedBy { it.qIndex }?.map { it.isCorrect }

        fun of(duel: Duel, today: String = istToday()): StoryData? {
            val grid = grid(duel) ?: return null
            val me = duel.me
            val chip = when {
                duel.mode == DuelMode.Daily -> "DAILY · ${shortDay(today).uppercase()}"
                duel.company != null -> "${duel.company.uppercase()} PRACTICE"
                duel.playedSubject != Subject.Aptitude -> "${duel.playedSubject.label.uppercase()} MATCH"
                else -> mapOf(DuelMode.Quick to "QUICK MATCH", DuelMode.Live to "LIVE DUEL", DuelMode.Challenge to "CHALLENGE")[duel.mode] ?: "APTITUDE DUEL"
            }
            var headline = "My score"
            var extra: String? = null
            val opp = duel.opponent
            if (duel.mode == DuelMode.Daily) {
                headline = "Today's Daily"
                extra = duel.daily?.let { "#${it.rank} of ${it.players} today" }
            } else if (opp != null && duel.outcome == DuelOutcome.Win) {
                headline = "I won!"
                val gap = me.score - opp.score
                extra = if (opp.isBot) null else if (gap > 0) "Beat ${opp.name} by $gap points" else "Beat ${opp.name} on time"
            } else if (duel.outcome == DuelOutcome.Draw) {
                headline = "It's a draw"
            }
            return StoryData(chip, headline, me.correct, me.score, clock(me.totalMs), grid, extra)
        }
    }
}

// MARK: Streaks

sealed interface StreakCelebration {
    data class Up(val from: Int, val to: Int, val fresh: Boolean) : StreakCelebration
    data class Fell(val from: Int) : StreakCelebration
}

data class StreakSeen(val streak: Int, val day: String)

object Streak {
    val milestones = listOf(3, 7, 14, 30, 50, 100, 200, 365)
    fun isMilestone(n: Int) = n in milestones
    fun next(after: Int) = milestones.firstOrNull { it > after }
    fun title(n: Int) = when (n) {
        3 -> "Hat-trick!"; 7 -> "Week 1 complete!"; 14 -> "Two weeks strong!"; 30 -> "A month of duels!"
        50 -> "Half-century!"; 100 -> "Centurion!"; 200 -> "Unstoppable!"; 365 -> "A whole year!"
        else -> "$n days!"
    }
    fun colorIndex(day: Int) = (max(1, day) - 1) % 4

    fun istDay(date: Date = Date()): String = istToday(date)

    // "THU" for the day `daysAgo` days before today, in India.
    fun weekday(daysAgo: Int, now: Date = Date()): String =
        SimpleDateFormat("EEE", Locale.US).apply { timeZone = INDIA }.format(Date(now.time - daysAgo * 86_400_000L)).uppercase()

    // 0 = Monday, in India.
    fun weekdayIndex(now: Date = Date()): Int = (Calendar.getInstance(INDIA).apply { time = now }.get(Calendar.DAY_OF_WEEK) + 5) % 7

    // Tiko's note on the streak chip, back on Home after the day's first duel.
    fun homeNote(n: Int): Pair<String, String> {
        val m = next(n)
        val sub = when {
            n == 1 -> "Your tower has started. See you tomorrow!"
            m != null && m - n <= 3 -> "${m - n} more ${if (m - n == 1) "day" else "days"} to your $m-day badge."
            else -> "See you tomorrow for day ${n + 1}."
        }
        return "Day $n done! 🔥" to sub
    }

    fun days(streak: Int, playedToday: Boolean, now: Date = Date()): List<String> =
        (0 until max(0, streak)).reversed().map { i -> istDay(Date(now.time - (i + if (playedToday) 0 else 1) * 86_400_000L)) }

    fun decide(streak: Int, playedToday: Boolean, seen: StreakSeen?): StreakCelebration? {
        if (seen == null) return if (streak > 0 && playedToday) StreakCelebration.Up(streak - 1, streak, streak == 1) else null
        if (streak > seen.streak) return StreakCelebration.Up(seen.streak, streak, seen.streak == 0)
        if (streak > 0 && streak < seen.streak) return StreakCelebration.Up(0, streak, true)
        if (streak == 0 && seen.streak >= 2) return StreakCelebration.Fell(seen.streak)
        return null
    }
}

// MARK: Tiers

data class Tier(val name: String, val min: Int)

val TIERS = listOf(Tier("Fresher", 0), Tier("Trainee", 900), Tier("Analyst", 1100), Tier("Consultant", 1300), Tier("Lead", 1500), Tier("Architect", 1700))

data class TierInfo(val name: String, val min: Int, val next: Tier?, val progress: Double, val toNext: Int)

fun tierFor(rating: Int): TierInfo {
    var i = TIERS.size - 1
    while (i > 0 && rating < TIERS[i].min) i--
    val tier = TIERS[i]
    val next = TIERS.getOrNull(i + 1)
    val floor = if (i == 0) 800 else tier.min
    val progress = next?.let { min(1.0, max(0.0, (rating - floor).toDouble() / (it.min - floor))) } ?: 1.0
    return TierInfo(tier.name, tier.min, next, progress, next?.let { it.min - rating } ?: 0)
}

fun promoted(from: Int, to: Int) = tierFor(to).min > tierFor(from).min
