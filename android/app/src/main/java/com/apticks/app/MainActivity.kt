package com.apticks.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.apticks.app.design.ApticksTheme
import com.apticks.app.domain.StreakCelebration

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer
    private var permissionAnswer: kotlinx.coroutines.CompletableDeferred<Boolean>? = null
    private val askNotifications = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        permissionAnswer?.complete(ok)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        container = (application as ApticksApp).container
        // adb: -e streak_demo up|milestone|day1|fell|note plays that moment.
        when (intent?.getStringExtra("streak_demo")) {
            "up" -> container.streak.show(StreakCelebration.Up(4, 5, false))
            "milestone" -> container.streak.show(StreakCelebration.Up(6, 7, false))
            "day1" -> container.streak.show(StreakCelebration.Up(0, 1, true))
            "fell" -> container.streak.show(StreakCelebration.Fell(5))
            "note" -> container.streak.demoNote = true
        }
        if (intent?.getBooleanExtra("reset_intro", false) == true) container.onboarding.replay()
        // Debug quick checks: -e open_game DartRange|SeatThem|CodeRunner|WordSlice|CrackLock,
        // --ez games_tab true, and --ei run_seconds n to shorten a game's clock.
        if (BuildConfig.DEBUG) {
            intent?.getIntExtra("run_seconds", 0)?.takeIf { it > 0 }?.let { com.apticks.app.games.RunLength.override = it.toDouble() }
            com.apticks.app.games.RunLength.gateFirst = intent?.getBooleanExtra("code_gate_first", false) == true
            if (intent?.getBooleanExtra("games_tab", false) == true) container.router.tab = com.apticks.app.core.AppTab.Games
            intent?.getStringExtra("open_game")?.let { g ->
                com.apticks.app.games.MiniGame.entries.firstOrNull { it.name == g }?.let { container.router.open(com.apticks.app.core.Screen.Game(it)) }
            }
        }
        // Reminders ask for permission to notify (Android 13 and later).
        container.reminders.askPermission = {
            if (android.os.Build.VERSION.SDK_INT < 33) true else {
                val answer = kotlinx.coroutines.CompletableDeferred<Boolean>()
                permissionAnswer = answer
                askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                answer.await()
            }
        }
        openDaily(intent)
        intent?.data?.let { container.router.handle(it) }
        setContent { ApticksTheme { RootView(container) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { container.router.handle(it) }
        openDaily(intent)
    }

    // A tapped Daily reminder opens the Daily tab, unless a duel is on screen.
    private fun openDaily(intent: Intent?) {
        if (intent?.getBooleanExtra("open_daily", false) == true && container.router.flow == null) container.router.tab = com.apticks.app.core.AppTab.Daily
    }
}
