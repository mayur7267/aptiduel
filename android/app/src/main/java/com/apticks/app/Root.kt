package com.apticks.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.activity.compose.BackHandler
import com.apticks.app.companion.CompanionView
import com.apticks.app.companion.TikoTour
import com.apticks.app.companion.tourTarget
import com.apticks.app.core.AppTab
import com.apticks.app.core.FlowSession
import com.apticks.app.core.Screen
import com.apticks.app.design.BrandSplash
import com.apticks.app.design.GraphPaper
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.easeInOut
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.tap
import com.apticks.app.design.ui
import com.apticks.app.domain.StreakCelebration
import com.apticks.app.onboarding.OnboardingView

// The iOS app's RootView: the tabs on graph paper, Tiko in the corner, the
// tab bar, the tour, the intro over everything on first launch, full-screen
// flows over the tabs, the Streak Tower moment and the launch splash.
@Composable
fun RootView(c: AppContainer) {
    val router = c.router
    // The evening reminders follow how today is going: none on a day the
    // Daily is done. Home reloads after every game.
    androidx.compose.runtime.LaunchedEffect(c.home.me) {
        val me = c.home.me ?: return@LaunchedEffect
        c.reminders.update(me.quests.daily > 0, me.streak)
    }
    Box(Modifier.fillMaxSize()) {
        GraphPaper()
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (router.tab) {
                    AppTab.Home -> HomeTab(c)
                    AppTab.Daily -> DailyTab(c)
                    AppTab.Games -> GamesTab(c)
                    AppTab.Ranks -> RanksTab(c)
                    AppTab.Profile -> ProfileTab(c)
                }
                CompanionView(router, c.companion, c.tour, c.onboarding, c.launch, Modifier.align(Alignment.BottomEnd))
            }
            TabBar(c, unplayedDaily = c.homeMe?.let { it.quests.daily == 0 } ?: false)
        }
        TikoTour(c.tour, router, c.companion)

        // First launch: the intro, over everything.
        AnimatedVisibility(
            c.onboarding.showing,
            enter = fadeIn(easeInOut(0.45)),
            exit = fadeOut(easeInOut(0.45)) + scaleOut(easeInOut(0.45), targetScale = 1.06f),
            modifier = Modifier.zIndex(1f),
        ) { OnboardingView(c.intro, c.launch) }

        // The Streak Tower moment, over the tabs once Home sees a new block.
        val pending = c.streak.pending
        if (pending != null && !c.launch.splashing && !c.onboarding.showing && router.flow == null) {
            StreakMoment(c, pending)
        }

        // Full-screen flows slide up over the tabs (fullScreenCover).
        val flow = router.flow
        // The last flow stays drawn while the cover slides away.
        val shown = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<FlowSession?>(null) }
        if (flow != null) shown.value = flow
        AnimatedVisibility(
            flow != null,
            enter = slideInVertically(coverSpec()) { it },
            exit = slideOutVertically(coverSpec()) { it },
            modifier = Modifier.zIndex(2f),
        ) {
            shown.value?.let { FlowHost(it, c) }
        }

        // Shake the phone anywhere to report a problem; Profile and answer
        // review open the same sheet.
        com.apticks.app.feedback.ShakeDetector {
            if (c.feedback.request == null && !c.launch.splashing) c.feedback.open(com.apticks.app.domain.FeedbackKind.Bug, mapOf("via" to "shake", "screen" to c.currentScreen))
        }
        c.feedback.request?.let { req ->
            androidx.compose.runtime.key(req.id) {
                val m = androidx.compose.runtime.remember { com.apticks.app.feedback.FeedbackModel(req, c.api) }
                com.apticks.app.feedback.FeedbackSheet(m) { c.feedback.request = null }
            }
        }

        if (c.launch.splashing) Box(Modifier.zIndex(3f)) { BrandSplash { c.launch.splashFinished() } }
    }
}

// iOS presents covers with a quick ease-out that settles softly.
private fun <T> coverSpec() = tween<T>(420, easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f))

// The full-screen flow: matchmaking, the duel, its result, challenge links.
@Composable
fun FlowHost(flow: FlowSession, c: AppContainer) {
    BackHandler { c.router.close() }
    // Text fields in a flow (a name, an email code) scroll above the keyboard.
    Box(Modifier.fillMaxSize().imePadding()) {
        GraphPaper()
        AnimatedContent(flow.screen, transitionSpec = { fadeIn(easeInOut(0.25)) togetherWith fadeOut(easeInOut(0.25)) }, label = "flow") { screen ->
            FlowScreen(screen, c)
        }
        // The Streak Tower moment over a result: your first duel of the day.
        c.streak.pending?.let { StreakMoment(c, it) }
    }
}

// The website's sidebar, as a bottom tab bar.
@Composable
fun TabBar(c: AppContainer, unplayedDaily: Boolean) {
    val router = c.router
    val haptics = rememberHaptics()
    val items = listOf(
        Triple(AppTab.Home, "Home", Sym.house), Triple(AppTab.Daily, "Daily", Sym.calendar), Triple(AppTab.Games, "Games", Sym.gamepad),
        Triple(AppTab.Ranks, "Ranks", Sym.chart), Triple(AppTab.Profile, "Profile", Sym.person),
    )
    Column(Modifier.fillMaxWidth().background(Theme.bar)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 8.dp).navigationBarsPadding()) {
            items.forEach { (tab, label, icon) ->
                val active = router.tab == tab
                val color = if (active) Theme.lime else Theme.faint
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp).tap {
                        if (router.tab != tab) haptics.selection()
                        router.tab = tab
                    }.then(if (tab == AppTab.Profile) Modifier.tourTarget("profile", c.tour, outline = false) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Box {
                        SymbolIcon(icon, 20f, color)
                        if (tab == AppTab.Daily && unplayedDaily) {
                            Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(7.dp).background(Theme.lime, CircleShape))
                        }
                    }
                    Text(label, style = ui(11f, Semibold, color))
                }
            }
        }
    }
}

@Composable
fun StreakMoment(c: AppContainer, pending: StreakCelebration) {
    com.apticks.app.home.StreakCelebrationView(
        pending,
        onClose = { c.streak.dismiss() },
        onTower = { c.streak.dismiss(); c.router.open(Screen.Streak) },
        onPlay = { c.streak.dismiss(); c.router.open(Screen.Matchmaking(null)) },
    )
}
