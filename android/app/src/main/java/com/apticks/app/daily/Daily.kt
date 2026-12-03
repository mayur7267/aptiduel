package com.apticks.app.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.Screen
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.Logo
import com.apticks.app.design.PressButton
import com.apticks.app.design.Refreshable
import com.apticks.app.design.Spinner
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.rise
import com.apticks.app.design.ui
import com.apticks.app.domain.DailyRow
import com.apticks.app.domain.DailyToday
import com.apticks.app.domain.Duel
import com.apticks.app.domain.Subject
import com.apticks.app.design.TodaySheet
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.apticks.app.domain.clock
import com.apticks.app.domain.untilIstMidnight
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Date

// Today's daily challenge (DailyViewModel.swift). Today's run is only made
// when Start is pressed, so opening this tab doesn't count as starting a
// game, and the clock begins with the first question.
class DailyModel(private val api: Api, private val router: AppRouter) {
    var duel by mutableStateOf<Duel?>(null)
        private set
    var ready by mutableStateOf(false)
        private set
    var starting by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    // Daily set (0032): every subject's Daily and the puzzle. null on an
    // older server, which has the one Aptitude Daily above.
    var today by mutableStateOf<DailyToday?>(null)
        private set
    var opening by mutableStateOf<Subject?>(null)
        private set

    val finished get() = duel?.me?.finished == true

    suspend fun load() {
        try {
            val t = api.dailyToday()
            if (t != null) { today = t; error = null; return }
            today = null
            if (api.me().quests.daily == 0) { duel = null; ready = true }
            else {
                // Finished today: asking again returns that run, it doesn't make one.
                duel = api.duel(api.dailyChallenge().duelId)
                ready = false
            }
            error = null
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    suspend fun start() {
        if (starting) return
        starting = true
        try { router.open(Screen.Duel(api.dailyChallenge().duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        starting = false
    }

    fun open() { duel?.let { router.open(Screen.Result(it.id)) } }

    // A row of Daily set: your result if you've played it, else the run.
    suspend fun open(row: DailyRow) {
        val id = row.duelId
        if (row.done && id != null) return router.open(Screen.Result(id))
        if (opening != null) return
        opening = row.subject
        try { router.open(Screen.Duel(api.dailyChallenge(row.subject).duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        opening = null
    }

    fun openPuzzle() { today?.let { router.open(Screen.DailyPuzzle(it.puzzle.game)) } }
}

@Composable
fun DailyView(model: DailyModel, router: AppRouter) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(router.refresh) { model.load() }
    Refreshable({ model.load() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Logo()
            val today = model.today
            if (today == null) Text("Daily Challenge", style = display(24f))
            val e = model.error
            when {
                e != null -> ErrorNote(e) { scope.launch { model.load() } }
                today != null -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                        Tiko(TikoMood.Wave, 58f)
                        Text("Four subjects and a puzzle. Five questions each, easy to hard, the same for everyone. One try each.", style = ui(14f, color = Theme.muted))
                    }
                    TodaySheet(today, untilIstMidnight(Date()), model.opening, { row -> scope.launch { model.open(row) } }, { model.openPuzzle() })
                    Text("Any one Daily keeps your streak alive.", style = ui(13f, color = Theme.faint), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                model.duel != null || model.ready -> Card(model)
                else -> Spinner("Opening today's challenge")
            }
        }
    }
}

@Composable
private fun Card(model: DailyModel) {
    val scope = rememberCoroutineScope()
    val finished = model.finished
    val duel = model.duel
    val shape = Continuous(22.dp)
    Column(
        Modifier.rise().fillMaxWidth().background(Brush.linearGradient(0f to Theme.violetDeep, 0.7f to Theme.surface, start = Offset(0f, 0f), end = Offset.Infinite), shape)
            .border(2.dp, Theme.violetStrong, shape).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Tiko(if (finished) TikoMood.Cheer else TikoMood.Wave, 76f)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (finished) "Done for today" else "Today's Daily Challenge", style = display(22f))
            Text(if (finished) "You scored ${duel?.me?.correct ?: 0}/5 in ${clock(duel?.me?.totalMs ?: 0)}. A new set opens in ${untilIstMidnight(Date())}."
                else "5 questions, the same for everyone today. You get one try, and the clock starts when you press Start.", style = ui(15f, color = Theme.violetSoft.copy(alpha = 0.8f)))
        }
        PressButton(if (finished) "See today's rank" else if (model.starting) "Starting…" else "Start", { if (finished) model.open() else scope.launch { model.start() } },
            fill = Theme.text, foreground = Theme.ink, pop = Theme.violetStrong, radius = 16.dp, fullWidth = false, enabled = !model.starting)
    }
}
