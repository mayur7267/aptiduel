package com.apticks.app.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.Screen
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.ui
import com.apticks.app.domain.PuzzleGame
import com.apticks.app.domain.PuzzleInfo
import com.apticks.app.games.logic.Dice
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Today's Daily Puzzle (DailyPuzzle.swift): one of the five games, seeded
// with the day so everyone gets the same puzzles, one try, and the end of
// the run posts your score to the day's board. Played from Games, the same
// game is the usual practice run.

// How a run reaches the server: set by DailyPuzzleHost, read by RunOver.
class DailyPuzzleLink(val submit: suspend (Int) -> PuzzleInfo, val backToSheet: () -> Unit)

val LocalDailyPuzzle = compositionLocalOf<DailyPuzzleLink?> { null }

fun PuzzleGame.mini() = when (this) {
    PuzzleGame.Dart -> MiniGame.DartRange
    PuzzleGame.Code -> MiniGame.CodeRunner
    PuzzleGame.Words -> MiniGame.WordSlice
    PuzzleGame.Seat -> MiniGame.SeatThem
    PuzzleGame.Lock -> MiniGame.CrackLock
}

@Composable
fun DailyPuzzleHost(game: PuzzleGame, api: Api, router: AppRouter) {
    var info by remember { mutableStateOf<PuzzleInfo?>(null) }
    var ready by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        try {
            val p = api.dailyPuzzle()
            info = p
            error = null
            // Seed before the game makes its first puzzle.
            if (!p.done && p.game == game) { Dice.seed(p.seed, p.game); ready = true }
            else if (p.game != game) router.open(Screen.DailyPuzzle(p.game))
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }
    LaunchedEffect(game) { load() }
    DisposableEffect(Unit) { onDispose { Dice.seed(null) } }

    val back = { router.close(AppTab.Daily) }
    Box(Modifier.fillMaxSize().background(Theme.ink), contentAlignment = Alignment.Center) {
        val i = info
        val e = error
        when {
            ready -> CompositionLocalProvider(LocalDailyPuzzle provides DailyPuzzleLink({ score -> api.submitPuzzle(game, score) }, back)) {
                GameScreen(game.mini()) { router.close() }
            }
            i != null && i.done -> PuzzleDoneView(i, back)
            e != null -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ErrorNote(e) { scope.launch { load() } }
                ClayButton("Close", { router.close() }, color = Theme.raised, foreground = Theme.text, height = 48.dp, size = 16f)
            }
            else -> Spinner("Opening today's puzzle")
        }
    }
}

// Already played today: your score and the day's board.
@Composable
private fun PuzzleDoneView(info: PuzzleInfo, back: () -> Unit) {
    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Tiko(TikoMood.Happy, 84f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("TODAY'S PUZZLE · ${info.game.title.uppercase()}", style = mono(11f, Theme.sky).copy(letterSpacing = 1.4.sp))
            Text("You played this one.", style = display(24f, Theme.text, Heavy))
            Text("One try a day. A new puzzle at midnight.", style = ui(14f, color = Theme.muted))
        }
        PuzzleBoard(info)
        ClayButton("Back to Daily set", back, height = 54.dp)
    }
}

// On the run's end card: post the score once, then show where it placed.
@Composable
fun DailyRunResult(score: Int, link: DailyPuzzleLink) {
    var info by remember { mutableStateOf<PuzzleInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try { info = link.submit(score) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }
    val i = info
    val e = error
    when {
        i != null -> PuzzleBoard(i)
        e != null -> Text(e, style = ui(13f, color = Theme.red))
        else -> Text("Posting your score…", style = ui(13f, Semibold, Theme.muted))
    }
}

@Composable
fun PuzzleBoard(info: PuzzleInfo) {
    Column(Modifier.fillMaxWidth().clay(Theme.surface, 20.dp, 5.dp, gloss = false).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TODAY'S BOARD", style = mono(11f, Theme.muted).copy(letterSpacing = 1.2.sp))
            Spacer(Modifier.weight(1f))
            info.rank?.let { r ->
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = Theme.lime)) { append("#$r ") }
                    withStyle(SpanStyle(color = Theme.muted)) { append("of ${info.players}") }
                }, style = mono(14f, weight = Heavy))
            }
        }
        info.top.take(5).forEachIndexed { i, r ->
            val c = if (r.isMe) Theme.ink else Theme.text
            Row(Modifier.fillMaxWidth().background(if (r.isMe) Theme.lime else Theme.ink.copy(alpha = 0.6f), Continuous(12.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", style = mono(12f, if (r.isMe) Theme.ink else if (i == 0) Theme.sun else Theme.muted, Heavy), modifier = Modifier.width(18.dp))
                Text(if (r.isMe) "You" else r.name, style = ui(14f, Semibold, c), maxLines = 1, modifier = Modifier.weight(1f))
                Text("${r.score}", style = mono(14f, c, Heavy))
            }
        }
    }
}
