package com.apticks.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.apticks.app.core.Screen
import com.apticks.app.design.Theme
import com.apticks.app.design.ui
import com.apticks.app.domain.Me

// The tabs and the full-screen flows, each with its model (AppContainer.view(for:) on iOS).
@Composable fun HomeTab(c: AppContainer) = com.apticks.app.home.HomeView(c, c.home)
@Composable fun DailyTab(c: AppContainer) = com.apticks.app.daily.DailyView(c.daily, c.router)
@Composable fun GamesTab(c: AppContainer) = com.apticks.app.games.GamesHubView({ c.router.open(Screen.Game(it)) }, c.router.refresh)
@Composable fun RanksTab(c: AppContainer) = com.apticks.app.ranks.LeaderboardView(c.leaderboard, c.router, c.companion)
@Composable fun ProfileTab(c: AppContainer) = com.apticks.app.profile.ProfileView(c, c.profile, c.account)
@Composable fun FlowScreen(s: Screen, c: AppContainer) = when (s) {
    is Screen.Game -> com.apticks.app.games.GameScreen(s.game) { c.router.close() }
    is Screen.DailyPuzzle -> com.apticks.app.games.DailyPuzzleHost(s.game, c.api, c.router)
    Screen.Sprint -> com.apticks.app.daily.SprintView(androidx.compose.runtime.remember { com.apticks.app.daily.SprintModel(c.api, c.router) })
    Screen.Streak -> com.apticks.app.home.StreakTowerView(androidx.compose.runtime.remember { com.apticks.app.home.StreakTowerModel(c.api, c.router) })
    is Screen.Matchmaking -> com.apticks.app.duel.MatchmakingView(androidx.compose.runtime.remember { com.apticks.app.duel.MatchmakingModel(s.company, com.apticks.app.domain.Subject.Aptitude, c.api, c.router) })
    is Screen.SubjectMatch -> com.apticks.app.duel.MatchmakingView(androidx.compose.runtime.remember { com.apticks.app.duel.MatchmakingModel(null, s.subject, c.api, c.router) })
    is Screen.Duel -> com.apticks.app.duel.DuelPlayView(androidx.compose.runtime.remember { com.apticks.app.duel.DuelPlayModel(s.id, c.api, c.router) })
    is Screen.Result -> com.apticks.app.duel.ResultView(androidx.compose.runtime.remember { com.apticks.app.duel.ResultModel(s.id, c.api, c.router, c.streak) }, c.review, c.reminders, c.feedback)
    is Screen.Challenge -> com.apticks.app.challenge.ChallengeView(androidx.compose.runtime.remember { com.apticks.app.challenge.ChallengeModel(s.code, c.api, c.router) })
    Screen.NewRoom -> { val ctx = androidx.compose.ui.platform.LocalContext.current; com.apticks.app.challenge.NewRoomView(androidx.compose.runtime.remember { com.apticks.app.challenge.NewRoomModel(c.api, c.router) { com.apticks.app.challenge.subjectOpenOnHome(ctx) } }) }
    is Screen.Live -> com.apticks.app.challenge.LiveStartView(androidx.compose.runtime.remember { com.apticks.app.challenge.LiveStartModel(s.id, c.api, c.router) })
    is Screen.Player -> com.apticks.app.ranks.PlayerView(androidx.compose.runtime.remember { com.apticks.app.ranks.PlayerModel(s.id, c.api, c.router) })
    is Screen.Campus -> com.apticks.app.ranks.CampusView(androidx.compose.runtime.remember { com.apticks.app.ranks.CampusModel(s.id, c.api, c.router) })
}
val AppContainer.homeMe: Me? get() = home.me

