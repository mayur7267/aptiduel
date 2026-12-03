package com.apticks.app

import android.content.Context
import com.apticks.app.core.AppRouter
import com.apticks.app.core.CompanionState
import com.apticks.app.core.FeedbackState
import com.apticks.app.core.LaunchState
import com.apticks.app.core.OnboardingState
import com.apticks.app.core.ReviewState
import com.apticks.app.core.Screen
import com.apticks.app.core.StreakState
import com.apticks.app.core.TourState
import com.apticks.app.core.prefs
import com.apticks.app.net.Api
import com.apticks.app.onboarding.OnboardingModel

// The composition root (AppContainer.swift): builds the backend, the shared
// state and the tabs' models, and hands each feature only what it needs.
class AppContainer(context: Context) {
    private val prefs = prefs(context)
    val context: Context = context.applicationContext
    val api = Api(context)
    val router = AppRouter()
    val companion = CompanionState(prefs)
    val tour = TourState(prefs)
    val onboarding = OnboardingState(prefs)
    val launch = LaunchState()
    val feedback = FeedbackState()
    val review = ReviewState(prefs)
    val streak = StreakState(prefs)
    val reminders = com.apticks.app.core.ReminderState(context.applicationContext, prefs)
    val intro = OnboardingModel(api, router, onboarding)
    // The tabs keep their models, so switching tabs shows the last data straight away.
    val home = com.apticks.app.home.HomeModel(api, router, streak)
    val daily = com.apticks.app.daily.DailyModel(api, router)
    val leaderboard = com.apticks.app.ranks.LeaderboardModel(api, router)
    val profile = com.apticks.app.profile.ProfileModel(api, router)
    val account = com.apticks.app.profile.AccountModel(api, router)

    // Where the player is, for feedback sent by shaking the phone.
    val currentScreen: String get() = when (val s = router.flow?.screen) {
        is Screen.Matchmaking -> "matchmaking" + (s.company?.let { " (${it.name})" } ?: "")
        is Screen.SubjectMatch -> "matchmaking (${s.subject.raw})"
        is Screen.Duel -> "duel ${s.id}"
        is Screen.Result -> "result ${s.id}"
        is Screen.Challenge -> "challenge ${s.code}"
        Screen.NewRoom -> "new live room"
        is Screen.Live -> "live duel ${s.id}"
        is Screen.Player -> "player ${s.id}"
        is Screen.Campus -> "campus link ${s.id}"
        Screen.Streak -> "streak tower"
        is Screen.Game -> "game ${s.game.name}"
        is Screen.DailyPuzzle -> "daily puzzle ${s.game.name}"
        Screen.Sprint -> "sprint"
        null -> "${router.tab.name.lowercase()} tab"
    }
}
