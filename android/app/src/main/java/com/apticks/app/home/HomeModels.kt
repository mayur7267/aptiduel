package com.apticks.app.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.apticks.app.core.AppRouter
import com.apticks.app.core.CompanionPage
import com.apticks.app.core.Screen
import com.apticks.app.core.StreakState
import com.apticks.app.domain.Board
import com.apticks.app.domain.BoardScope
import com.apticks.app.domain.COMPANIES
import com.apticks.app.domain.Drive
import com.apticks.app.domain.DuelSummary
import com.apticks.app.domain.Me
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.domain.company
import com.apticks.app.net.Api
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

enum class HomeAction { Challenge, Daily }

// The pages of home's Today deck.
enum class TodayPage(val raw: String) { Daily("daily"), Goals("goals"), Test("test");
    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } }
}

// One of today's three goals.
data class Goal(val title: String, val have: Int, val need: Int, val action: Action) {
    enum class Action { Daily, Quick, Friend }
    val done get() = have >= need
}

val Me.goals get() = listOf(
    Goal("Play the Daily Challenge", quests.daily, 1, Goal.Action.Daily),
    Goal("Win 2 Quick Matches", quests.quickWins, 2, Goal.Action.Quick),
    Goal("Get a friend to accept a challenge", quests.accepted, 1, Goal.Action.Friend),
)
val Me.goalsDone get() = goals.count { it.done }

// HomeViewModel.swift.
class HomeModel(private val api: Api, val router: AppRouter, val streak: StreakState) {
    var me by mutableStateOf<Me?>(null)
        private set
    var duels by mutableStateOf<List<DuelSummary>>(emptyList())
        private set
    var board by mutableStateOf<Board?>(null)
        private set
    var subjects by mutableStateOf<SubjectRatings?>(null)
        private set
    // Daily set (0032): null on an older server (one Aptitude Daily).
    var today by mutableStateOf<com.apticks.app.domain.DailyToday?>(null)
        private set
    var openingDaily by mutableStateOf<Subject?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf<HomeAction?>(null)
        private set
    val drive = DriveModel(api, router)
    val calendar = DailyCalendarModel(api)
    var dailyJustDone by mutableStateOf(false)
        private set
    // Tiko's note on the streak chip ("Day 5 done!"), when it's due.
    var streakNote by mutableStateOf<Int?>(null)

    // The test loads alongside the rest, so home first shows up with the
    // Today deck already on the right page.
    suspend fun load() = coroutineScope {
        val test = async { drive.load() }
        val m = async { api.me() }
        val d = async { api.myDuels(8) }
        val b = async { api.leaderboard(BoardScope.College, 5, Subject.Aptitude) }
        val s = async { runCatching { api.mySubjects() }.getOrNull() }
        val t = async { runCatching { api.dailyToday() }.getOrNull() }
        test.await()
        s.await()?.let { subjects = it }
        t.await()?.let { today = it }
        try {
            val newMe = m.await()
            val newDuels = d.await()
            val newBoard = b.await()
            dailyJustDone = me?.let { it.quests.daily == 0 && newMe.quests.daily > 0 } ?: false
            me = newMe
            streak.check(newMe)
            // The full moment already says it; otherwise a small note.
            if (streak.pending == null && streak.noteDue(newMe)) streakNote = newMe.streak
            duels = newDuels
            board = newBoard
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    // The Today page worth opening on.
    val suggestedPage: TodayPage get() {
        val me = me ?: return TodayPage.Daily
        if (dailyJustDone) return TodayPage.Daily
        if (drive.stage == Drive.Stage.Today || drive.stage == Drive.Stage.HowDidItGo) return TodayPage.Test
        if (me.quests.daily == 0) return TodayPage.Daily
        if (me.goalsDone < me.goals.size) return TodayPage.Goals
        if (drive.stage is Drive.Stage.Upcoming) return TodayPage.Test
        return TodayPage.Daily
    }

    // A live room, and its lobby to share the link from.
    fun startChallenge() = router.open(Screen.NewRoom)

    suspend fun startDaily() {
        if (busy != null) return
        busy = HomeAction.Daily
        error = null
        // With Daily set, "the Daily" is your Daily (the subject you play most).
        try {
            val t = today
            router.open(Screen.Duel((if (t != null) api.dailyChallenge(t.main) else api.dailyChallenge()).duelId))
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        busy = null
    }

    // A tile of Daily set: your result if you've played it, else the run.
    suspend fun openDaily(row: com.apticks.app.domain.DailyRow) {
        val id = row.duelId
        if (row.done && id != null) return router.open(Screen.Result(id))
        if (openingDaily != null) return
        openingDaily = row.subject
        try { router.open(Screen.Duel(api.dailyChallenge(row.subject).duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        openingDaily = null
    }

    fun openPuzzle() {
        val t = today ?: return
        router.open(Screen.DailyPuzzle(t.puzzle.game))
    }

    // Your newest challenge link, while it can still be accepted (7 days).
    fun latestChallenge(now: Date): DuelSummary? = duels.firstOrNull { d ->
        val created = d.created
        d.code != null && created != null && now.time - created.time < 7 * 86_400_000L
    }

    // What Tiko says on the home tab: the most useful nudge first.
    val nudge: CompanionPage get() {
        val me = me ?: return CompanionPage()
        if (me.gamesPlayed == 0) return CompanionPage(TikoMood.Wave, "Start your first duel and I'll cheer you on!")
        if (me.streak > 0 && !me.playedToday) return CompanionPage(TikoMood.Think, "Your ${me.streak}-day streak needs a duel today!")
        if (me.quests.daily == 0) return CompanionPage(TikoMood.Point, "Today's Daily Challenge is waiting for you.")
        if (me.quests.quickWins >= 2 && me.quests.accepted >= 1) return CompanionPage(TikoMood.Cheer, "Every goal done today. You're on fire!")
        return CompanionPage(TikoMood.Happy)
    }
}

// The placement test you're preparing for (DriveViewModel.swift).
class DriveModel(private val api: Api, private val router: AppRouter) {
    companion object { const val OTHER = "Another company" }

    var drive by mutableStateOf<Drive?>(null)
        private set
    var editing by mutableStateOf(false)
        private set
    var company by mutableStateOf(COMPANIES[0].name)
    var otherCompany by mutableStateOf("")
    var date by mutableStateOf(LocalDate.now().plusDays(14))
    var cleared by mutableStateOf<String?>(null)
        private set
    var reporting by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    val stage: Drive.Stage get() = drive?.stage ?: Drive.Stage.Unset
    val asksHowItWent get() = stage == Drive.Stage.HowDidItGo || reporting
    val dateRange get() = LocalDate.now().minusDays(30)..LocalDate.now().plusDays(365)
    private val chosenCompany get() = if (company == OTHER) otherCompany.trim() else company
    val canSave get() = !busy && chosenCompany.length >= 2

    suspend fun load() { runCatching { api.myDrive() }.getOrNull()?.let { drive = it } }

    fun startEditing() {
        drive?.company?.let { current ->
            if (COMPANIES.any { it.name == current }) company = current else { company = OTHER; otherCompany = current }
        }
        // A past test's date is no use for the next one.
        date = LocalDate.now().plusDays(14)
        (stage as? Drive.Stage.Upcoming)?.let { date = LocalDate.now().plusDays(it.days.toLong()) }
        editing = true
        error = null
    }

    fun cancelEditing() { editing = false }

    suspend fun save() = run { api.setDrive(chosenCompany, date.toString()) }
    suspend fun clear() = run { api.setDrive(null, null) }
    fun startReporting() { reporting = true }

    suspend fun answer(c: String) {
        if (c == "skipped") run { api.submitDriveResult("skipped", null) } else cleared = c
    }

    fun back() { cleared = null }

    suspend fun finish(difficulty: String) {
        val c = cleared ?: return
        run { api.submitDriveResult(c, difficulty) }
    }

    // A company duel for the test's company, or a quick match for others.
    fun practise() = router.open(Screen.Matchmaking(company(drive?.company)))

    private suspend fun run(work: suspend () -> Drive) {
        busy = true
        error = null
        try {
            drive = work()
            editing = false
            reporting = false
            cleared = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
        busy = false
    }
}

// Every day you finished the Daily Challenge, a month at a time. Days are
// IST, like the server's (DailyCalendarViewModel.swift).
class DailyCalendarModel(private val api: Api) {
    data class Day(val id: String, val number: Int?, val done: Boolean, val isToday: Boolean, val future: Boolean)

    private val zone = ZoneId.of("Asia/Kolkata")
    private fun now() = LocalDate.now(zone)

    var days by mutableStateOf<Set<String>>(emptySet())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    // The first of the month on show.
    var month by mutableStateOf(now().withDayOfMonth(1))
        private set

    // This week from home, which already has it, so the calendar never opens empty.
    fun seed(week: List<Boolean>, todayIdx: Int) {
        val add = week.mapIndexedNotNull { i, done -> if (done) now().plusDays((i - todayIdx).toLong()).toString() else null }
        days = days + add
    }

    suspend fun load() {
        try { days = days + api.dailyDays(); error = null } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    val today get() = now().toString()
    val monthTitle: String get() = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("en", "IN")))

    // Monday first: M T W T F S S.
    val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")

    // The month in six weeks of seven, so the calendar keeps its height.
    val weeks: List<List<Day>> get() {
        val count = month.lengthOfMonth()
        val lead = month.dayOfWeek.value - 1
        val t = today
        val cells = MutableList(lead) { Day("blank-$it", null, false, false, false) }
        for (n in 1..count) {
            val k = month.plusDays((n - 1).toLong()).toString()
            cells += Day(k, n, k in days, k == t, k > t)
        }
        while (cells.size < 42) cells += Day("blank-${cells.size}", null, false, false, false)
        return cells.chunked(7)
    }

    val doneInMonth get() = weeks.flatten().count { it.done }
    private val thisMonth get() = now().withDayOfMonth(1)
    private val firstMonth: LocalDate get() {
        val first = days.minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return thisMonth
        return minOf(first.withDayOfMonth(1), thisMonth)
    }
    val canGoBack get() = month > firstMonth
    val canGoForward get() = month < thisMonth
    fun previous() { if (canGoBack) month = month.minusMonths(1) }
    fun next() { if (canGoForward) month = month.plusMonths(1) }

    val total get() = days.size

    // The most days in a row.
    val bestRun: Int get() {
        var best = 0
        var run = 0
        var last: LocalDate? = null
        for (d in days.sorted().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }) {
            run = if (last != null && last.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            last = d
        }
        return best
    }

    // Days in a row up to today, or up to yesterday while today's is open.
    val currentRun: Int get() {
        var day = if (today in days) now() else now().minusDays(1)
        var run = 0
        while (day.toString() in days) { run++; day = day.minusDays(1) }
        return run
    }

    @Suppress("unused") private fun name(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, Locale.US)
}
