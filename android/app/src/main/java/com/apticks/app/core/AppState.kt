package com.apticks.app.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.apticks.app.domain.AppLink
import com.apticks.app.domain.Company
import com.apticks.app.domain.FeedbackKind
import com.apticks.app.domain.Links
import com.apticks.app.domain.Me
import com.apticks.app.domain.Streak
import com.apticks.app.domain.StreakCelebration
import com.apticks.app.domain.StreakSeen
import com.apticks.app.domain.Subject
import com.apticks.app.tiko.TikoMood
import java.util.UUID

// The iOS app's AppCore: app-wide state, one class each.

enum class AppTab { Home, Daily, Games, Ranks, Profile }

// Full-screen flows over the tabs, like the website's /play and /duel pages.
sealed interface Screen {
    data class Matchmaking(val company: Company?) : Screen
    data class SubjectMatch(val subject: Subject) : Screen // a Quick Match in Coding or English
    data class Duel(val id: String) : Screen
    data class Result(val id: String) : Screen
    data class Challenge(val code: String) : Screen // a link: a live room's lobby, or a recorded challenge
    data object NewRoom : Screen // open a live room (signing in first if you're a guest)
    data class Live(val id: String) : Screen // a live friend duel in play
    data class Player(val id: String) : Screen // someone's public profile
    data class Campus(val id: Int) : Screen // a college's campus link: join its board
    data object Streak : Screen // your Streak Tower
    data class Game(val game: com.apticks.app.games.MiniGame) : Screen // a solo mind game against Tiko
    data class DailyPuzzle(val game: com.apticks.app.domain.PuzzleGame) : Screen // today's Daily Puzzle: seeded, one try
    data object Sprint : Screen // three minutes, as many as you can
}

// One presented flow. Its screen changes in place (matchmaking → duel →
// result) without dismissing and re-presenting the cover.
class FlowSession(screen: Screen) {
    val id: String = UUID.randomUUID().toString()
    var screen by mutableStateOf(screen)
}

// Navigation for the whole app: which tab is showing and which flow, if
// any, is presented over it.
class AppRouter {
    var tab by mutableStateOf(AppTab.Home)
    var flow by mutableStateOf<FlowSession?>(null)
    // Bumped when tab data should reload: after a flow closes, or the account changing.
    var refresh by mutableIntStateOf(0)
        private set

    fun open(screen: Screen) {
        val f = flow
        if (f != null) f.screen = screen else flow = FlowSession(screen)
    }

    fun close(to: AppTab? = null) {
        flow = null
        if (to != null) tab = to
        refresh++
    }

    fun reload() { refresh++ }

    fun accountChanged() {
        tab = AppTab.Home
        refresh++
    }

    // A link opened the app. Ignored during a duel, whose clock keeps
    // running on the server.
    fun handle(uri: android.net.Uri) {
        val s = flow?.screen
        if (s is Screen.Duel || s is Screen.Live) return
        when (val link = Links.route(uri)) {
            is AppLink.ChallengeLink -> open(Screen.Challenge(link.code))
            is AppLink.DuelLink -> open(Screen.Duel(link.id))
            is AppLink.ResultLink -> open(Screen.Result(link.id))
            is AppLink.Play -> open(Screen.Matchmaking(link.company))
            is AppLink.Campus -> open(Screen.Campus(link.id))
            null -> Unit
        }
    }
}

// Whether the launch splash is still on screen, so animations underneath
// (the intro's first scene, Tiko's first words) wait for it.
class LaunchState {
    var splashing by mutableStateOf(true)
        private set
    fun splashFinished() { splashing = false }
}

// The first-launch intro. Shown until it's finished once; Profile can bring it back.
class OnboardingState(private val prefs: SharedPreferences) {
    var showing by mutableStateOf(!prefs.getBoolean(DONE, false))
        private set
    fun finish() { prefs.edit().putBoolean(DONE, true).apply(); showing = false }
    fun replay() { showing = true }
    companion object { const val DONE = "apticks-onboarding-done" }
}

data class TourStep(val target: String?, val mood: TikoMood, val title: String, val text: String)

// The first-run tour of the home tab, card by card.
val TOUR_STEPS = listOf(
    TourStep(null, TikoMood.Wave, "Hi, I'm Tiko!", "I'll hop you around Apticks. It takes about 20 seconds."),
    TourStep("subjects", TikoMood.Point, "Four subjects",
        "Tap a tab to switch. Aptitude, Coding and English are ready, each with its own rating. Coding shows each program in C, C++, Java, Python or pseudocode. GK is coming soon."),
    TourStep("quick", TikoMood.Point, "Quick Match",
        "Race someone near your rating in the subject you picked: 5 questions, a few minutes. A right answer scores 100, plus up to 50 for speed."),
    TourStep("challenge", TikoMood.Happy, "Duel a friend",
        "Send a link on WhatsApp. When your friend joins, you both race the same 5 questions live."),
    TourStep("company", TikoMood.Think, "Company prep",
        "Preparing for TCS NQT, Infosys, Cognizant or Wipro? Duel on just the topics their tests ask about."),
    TourStep("daily", TikoMood.Happy, "Daily Challenge",
        "One set a day, the same for everyone. Play daily to keep your streak alive. Swipe this card for more."),
    TourStep("goals", TikoMood.Cheer, "Daily goals",
        "Three small goals every day. Swipe once more to count down to your placement test."),
    TourStep("profile", TikoMood.Wave, "Your profile",
        "Add your name and college to join your college leaderboard, and save your account with your email."),
    TourStep(null, TikoMood.Cheer, "You're ready!", "Your first duel is one tap away. Good luck!"),
)

// The tour's progress, and where its targets are on screen (in root pixels).
class TourState(private val prefs: SharedPreferences) {
    var open by mutableStateOf(false)
    var step by mutableIntStateOf(0)
    val frames = mutableStateMapOf<String, Rect>()
    var scrollTarget by mutableStateOf<String?>(null)
    var replayRequested by mutableStateOf(false)

    var done: Boolean
        get() = prefs.getBoolean(DONE, false)
        set(v) { prefs.edit().putBoolean(DONE, v).apply() }

    val activeTarget: String? get() = if (open) TOUR_STEPS[step].target else null
    // Shown on the first visit, or when Profile asks for a replay.
    val shouldStart: Boolean get() = (!done || replayRequested) && !open

    fun start() { step = 0; open = true }

    companion object { const val DONE = "apticks-tour-done" }
}

// Tiko the companion's size in the corner. Screens leave room for it.
const val COMPANION_SIZE = 64f

data class CompanionPage(val mood: TikoMood? = null, val say: String? = null)

// Tabs set their own entry; the tour hides the companion while its own
// Tiko is hopping around. The player can switch Tiko off from Profile.
class CompanionState(private val prefs: SharedPreferences) {
    val pages = mutableStateMapOf<AppTab, CompanionPage>()
    var touring by mutableStateOf(false)
    var off by mutableStateOf(prefs.getBoolean(OFF, false))
        private set
    fun switchOff(v: Boolean) { off = v; prefs.edit().putBoolean(OFF, v).apply() }
    companion object { const val OFF = "apticks-tiko-off" }
}

// The Streak Tower moment: when Home loads, the streak is compared with the
// one this device last showed, and a new block (or a fallen tower) is
// celebrated once.
class StreakState(private val prefs: SharedPreferences) {
    var pending by mutableStateOf<StreakCelebration?>(null)
    var demoNote = false

    fun check(me: Me) {
        val key = "streak-seen-${me.id}"
        // Stored as "streak|day"; the first Android build stored a bare number.
        val raw = prefs.all[key]
        val seen = when (raw) {
            is String -> raw.split("|").let { p -> p[0].toIntOrNull()?.let { StreakSeen(it, p.getOrElse(1) { "" }) } }
            is Int -> StreakSeen(raw, "")
            else -> null
        }
        val c = Streak.decide(me.streak, me.playedToday, seen)
        if (c != null || seen?.streak != me.streak) prefs.edit().putString(key, "${me.streak}|${Streak.istDay()}").apply()
        if (c != null) pending = c
    }

    // Back on Home after the day's first duel: Tiko's note on the streak
    // chip, once a day on this device.
    fun noteDue(me: Me): Boolean {
        if (demoNote) { demoNote = false; return me.streak > 0 }
        if (!me.playedToday || me.streak <= 0) return false
        val key = "streak-note-${me.id}"
        val today = Streak.istDay()
        if (prefs.getString(key, null) == today) return false
        prefs.edit().putString(key, today).apply()
        return true
    }

    fun show(c: StreakCelebration) { pending = c }
    fun dismiss() { pending = null }
}

// When to ask for a Play Store rating: the third win seen on this phone,
// then no more than once every 90 days, three times a year at most.
class ReviewState(private val prefs: SharedPreferences) {
    fun recordWin(duelId: String, now: Long = System.currentTimeMillis()): Boolean {
        if (prefs.getString(LAST, null) == duelId) return false
        val wins = prefs.getInt(WINS, 0) + 1
        prefs.edit().putString(LAST, duelId).putInt(WINS, wins).apply()
        val yearAgo = now - 365L * 86_400_000
        val asks = prefs.getString(ASKS, "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }.filter { it > yearAgo }
        val lastAsk = asks.maxOrNull() ?: Long.MIN_VALUE / 2
        if (wins < 3 || asks.size >= 3 || now - lastAsk < 90L * 86_400_000) return false
        prefs.edit().putString(ASKS, (asks + now).joinToString(",")).apply()
        return true
    }

    companion object {
        const val WINS = "apticks-review-wins"
        const val LAST = "apticks-review-last-duel"
        const val ASKS = "apticks-review-asks"
        const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.apticks.app"
    }
}

// Opens the feedback sheet from anywhere: Profile, a question in answer
// review, or a shake of the phone.
data class FeedbackRequest(val kind: FeedbackKind, val context: Map<String, String> = emptyMap(), val id: String = UUID.randomUUID().toString())

class FeedbackState {
    var request by mutableStateOf<FeedbackRequest?>(null)
    fun open(kind: FeedbackKind, context: Map<String, String> = emptyMap()) { request = FeedbackRequest(kind, context) }
}

fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("apticks", Context.MODE_PRIVATE)
