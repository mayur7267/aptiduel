package com.apticks.app.duel

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.apticks.app.core.AppRouter
import com.apticks.app.core.Screen
import com.apticks.app.design.Bold
import com.apticks.app.design.BotTag
import com.apticks.app.design.BouncingDots
import com.apticks.app.design.BubbleTail
import com.apticks.app.design.Chip
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.JetBrainsMono
import com.apticks.app.design.ProgressDots
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.SvgFigure
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.linear
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.snappy
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.AnswerMark
import com.apticks.app.domain.AnswerResult
import com.apticks.app.domain.CodeLang
import com.apticks.app.domain.CodeSet
import com.apticks.app.domain.Duel
import com.apticks.app.domain.DuelMode
import com.apticks.app.domain.LivePlayer
import com.apticks.app.domain.LiveState
import com.apticks.app.domain.OpponentReplay
import com.apticks.app.domain.Question
import com.apticks.app.domain.QuestionView
import com.apticks.app.domain.SECTION_LABEL
import com.apticks.app.domain.TimelineStep
import com.apticks.app.domain.clock
import com.apticks.app.domain.companyList
import com.apticks.app.net.Api
import com.apticks.app.onboarding.RollingNumber
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.TikoMove
import com.apticks.app.tiko.TikoPlay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class DuelPhase { Loading, Question, Submitting, Reveal }

// A duel in progress (DuelPlayViewModel.swift). The server keeps the time;
// this shows it, sends answers and replays a finished opponent's run
// against yours.
class DuelPlayModel(val duelId: String, private val api: Api, private val router: AppRouter) {
    var duel by mutableStateOf<Duel?>(null)
        private set
    var question by mutableStateOf<Question?>(null)
        private set
    var phase by mutableStateOf(DuelPhase.Loading)
        private set
    var chosen by mutableStateOf<Int?>(null)
        private set
    var result by mutableStateOf<AnswerResult?>(null)
        private set
    var score by mutableIntStateOf(0)
        private set
    val marks = mutableStateListOf<AnswerMark>()
    var remainingMs by mutableIntStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var oppRevealed by mutableIntStateOf(-1)
        private set
    var leaving by mutableStateOf(false)
    var race by mutableStateOf<LiveState?>(null)
        private set
    private var deadline = 0L
    private var answered = -1
    private val followUps = mutableListOf<Job>()
    lateinit var scope: CoroutineScope

    val urgent get() = remainingMs < 10_000 && phase == DuelPhase.Question
    val fractionLeft: Float get() { val q = question ?: return 0f; return if (q.timeLimitMs > 0) remainingMs.toFloat() / q.timeLimitMs else 0f }
    val revealedHere get() = phase == DuelPhase.Reveal && oppRevealed == question?.qIndex
    val opponentReplay: OpponentReplay get() {
        val q = question ?: return OpponentReplay.of(emptyList(), 0, 0, false)
        return OpponentReplay.of(timeline ?: emptyList(), q.qIndex, q.timeLimitMs - remainingMs, revealedHere)
    }
    // Racing a finished run: you've answered, they haven't yet.
    val waitingFor: String? get() = if (phase == DuelPhase.Reveal && !revealedHere && timeline != null) duel?.opponent?.name else null
    val clockKey get() = if (phase == DuelPhase.Question) question?.qIndex ?: -1 else -1
    val isLive get() = duel?.mode == DuelMode.Live
    private val timeline: List<TimelineStep>? get() = if (isLive) null else duel?.opponentTimeline

    // About every 1.5 s in a live race; it also keeps you marked as present.
    suspend fun followRace() {
        while (isLive) {
            runCatching { api.liveState(duelId) }.getOrNull()?.let { race = it }
            delay(1500)
        }
    }

    suspend fun load() = coroutineScope {
        try {
            val d = async { api.duel(duelId) }
            val n = async { api.nextQuestion(duelId) }
            val dd = d.await()
            val next = n.await()
            duel = dd
            // Restore right/wrong dots for questions answered earlier.
            marks.clear(); marks.addAll(dd.myAnswers.orEmpty().map { if (it.correct) AnswerMark.Right else AnswerMark.Wrong })
            show(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A live duel opened before its countdown ended goes back to it.
            if (e.message == "The duel hasn't started yet.") router.open(Screen.Live(duelId)) else error = e.message
        }
    }

    suspend fun retry() { error = null; answered = -1; load() }

    // Counts down the question on screen and answers for you at zero.
    suspend fun runClock() {
        while (phase == DuelPhase.Question) {
            remainingMs = msLeft()
            if (remainingMs == 0) {
                // On its own job: answering stops the clock, which would
                // cancel the answer on its way.
                scope.launch { submit(null) }
                return
            }
            delay(100)
        }
    }

    suspend fun submit(choice: Int?) {
        val q = question ?: return
        if (phase != DuelPhase.Question || answered == q.qIndex) return
        answered = q.qIndex
        val myMs = q.timeLimitMs - msLeft()
        chosen = choice
        phase = DuelPhase.Submitting
        try {
            val r = api.submitAnswer(duelId, q.qIndex, choice)
            result = r
            score = r.score
            marks.add(if (r.correct) AnswerMark.Right else AnswerMark.Wrong)
            phase = DuelPhase.Reveal
            // If you beat the opponent to it, they answer a moment later
            // rather than at the same instant, which would look rigged.
            val step = timeline?.firstOrNull { it.qIndex == q.qIndex }
            val wait = step?.let { if (it.ms > myMs) minOf(it.ms - myMs, 1200 + Random.nextInt(2000)) else 0 } ?: 0
            later(wait) { oppRevealed = q.qIndex }
            later(wait + if (r.correct) 900 else 1500) { if (r.done) router.open(Screen.Result(duelId)) else loadNext() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Usually a double submit after coming back: just move on.
            if (e.message?.contains("already answered") == true) loadNext() else error = e.message
        }
    }

    // Back from the background: catch up with the server's clock.
    suspend fun catchUp() { if (phase == DuelPhase.Question) loadNext() }

    // The clock keeps running on the server, so leaving isn't free.
    fun leave() { stop(); router.close() }
    fun stop() { followUps.forEach { it.cancel() }; followUps.clear() }

    private fun msLeft() = maxOf(0, (deadline - System.currentTimeMillis()).toInt())
    private fun later(ms: Int, fn: suspend () -> Unit) { followUps += scope.launch { delay(ms.toLong()); fn() } }

    private suspend fun loadNext() {
        try { show(api.nextQuestion(duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    private fun show(next: QuestionView) {
        when (next) {
            is QuestionView.Done -> router.open(Screen.Result(duelId))
            is QuestionView.Ask -> {
                val n = next.question
                deadline = System.currentTimeMillis() + n.remainingMs
                question = n
                score = n.score
                chosen = null
                result = null
                remainingMs = n.remainingMs
                while (marks.size < n.qIndex) marks.add(AnswerMark.Unknown)
                phase = DuelPhase.Question
            }
        }
    }
}

@Composable
fun DuelPlayView(model: DuelPlayModel) {
    val scope = rememberCoroutineScope()
    model.scope = scope
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { model.load() }
    LaunchedEffect(model.clockKey) { model.runClock() }
    LaunchedEffect(model.isLive) { model.followRace() }
    DisposableEffect(Unit) { onDispose { model.stop() } }
    // Back from the background.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) scope.launch { model.catchUp() } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(model.result) { model.result?.let { if (it.correct) haptics.success() else haptics.error() } }

    val e = model.error
    val q = model.question
    when {
        e != null -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorNote(e) { scope.launch { model.retry() } }
            Text("Back to home", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.leave() })
        }
        q != null -> Play(model, q)
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner("Loading duel") }
    }
}

@Composable
private fun Play(model: DuelPlayModel, q: Question) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val minH = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.heightIn(min = minH).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TopBar(model, q)
                AnimatedVisibility(model.leaving, enter = fadeIn(snappy()) + expandVertically(snappy()), exit = fadeOut(snappy()) + shrinkVertically(snappy())) { LeaveConfirm(model) }
                Versus(model, q)
                Fuse(model.fractionLeft, model.urgent)
                Tags(q)
                Text(q.body, style = ui(18f, Semibold).copy(lineHeight = androidx.compose.ui.unit.TextUnit(18f * 1.21f + 4f, androidx.compose.ui.unit.TextUnitType.Sp)))
                q.figure?.let { f ->
                    Box(Modifier.fillMaxWidth().card(16).padding(12.dp), contentAlignment = Alignment.Center) { SvgFigure(f, Modifier.heightIn(max = 210.dp)) }
                }
                q.code?.let { CodeBlock(it) }
                Spacer(Modifier.weight(1f).heightIn(min = 8.dp))
                // Pinned to the bottom for thumbs.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DuelBuddy(q, model.phase, model.result, model.chosen, model.urgent, model.waitingFor)
                    Options(model, q) { i -> scope.launch { model.submit(i) } }
                }
            }
        }
    }
}

@Composable
private fun TopBar(model: DuelPlayModel, q: Question) {
    val urgent = model.urgent
    Row(verticalAlignment = Alignment.CenterVertically) {
        CloseButton({ model.leaving = true })
        Spacer(Modifier.weight(1f))
        Text("Question ${q.qIndex + 1} of ${q.total}", style = ui(15f, Semibold))
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(36.dp).background(if (urgent) Theme.orangeTint else Theme.surface, CircleShape).border(1.dp, if (urgent) Theme.orange.copy(alpha = 0.4f) else Theme.line, CircleShape).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SymbolIcon(Sym.clock, 14f, if (urgent) Theme.orange else Theme.lime)
            Text(clock(model.remainingMs), style = mono(15f, if (urgent) Theme.orange else Theme.text).copy(fontFeatureSettings = "tnum"))
        }
    }
}

@Composable
private fun LeaveConfirm(model: DuelPlayModel) {
    Column(Modifier.fillMaxWidth().card(16, Theme.orangeTint, Theme.orange.copy(alpha = 0.4f)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Leave this duel? The clock keeps running, and questions you don't answer in time count as wrong.", style = ui(14f, color = Theme.orangeSoft))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledButton("Keep playing", { model.leaving = false }, Modifier.weight(1f), Theme.lime, Theme.ink, radius = 12.dp, height = 44.dp)
            FilledButton("Leave", { model.leave() }, Modifier.weight(1f), Theme.surface, Theme.text, Theme.line, 12.dp, 44.dp)
        }
    }
}

@Composable
private fun Tags(q: Question) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(q.topic)
        Chip(SECTION_LABEL[q.section] ?: q.section)
        q.companies?.takeIf { it.isNotEmpty() }?.let { Chip(companyList(it) + " pattern", Theme.violet, Theme.violetTint) }
    }
}

// You against the opponent: live scores and right/wrong dots.
@Composable
private fun Versus(model: DuelPlayModel, q: Question) {
    val opp = model.duel?.opponent
    val replay = model.opponentReplay
    val shape = Continuous(20.dp)
    Row(
        Modifier.fillMaxWidth().sticker(20.dp).background(Theme.surface, shape)
            .background(Brush.horizontalGradient(0f to Theme.lime.copy(alpha = 0.09f), 0.42f to Color.Transparent, 0.58f to Color.Transparent, 1f to Theme.orange.copy(alpha = 0.09f)), shape)
            .border(2.dp, Theme.line, shape).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("You", style = ui(14f, Semibold))
            RollingNumber("${model.score}", mono(28f, Theme.lime))
            ProgressDots(model.marks.toList(), q.qIndex, q.total)
        }
        Text("VS", style = display(12f, Theme.soft), modifier = Modifier.graphicsLayer { rotationZ = -6f }.background(Theme.raised, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val racer = model.race?.opponent
            when {
                model.isLive && racer != null -> LiveOpponent(racer, q.total)
                opp != null && opp.finished && model.duel?.opponentTimeline != null -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(opp.name, style = ui(14f, Semibold), maxLines = 1)
                        if (opp.isBot) BotTag()
                    }
                    RollingNumber("${replay.score}", mono(28f, Theme.orange))
                    ProgressDots(replay.marks, if (replay.answeredHere) -1 else q.qIndex, q.total, Theme.orange)
                    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!model.revealedHere && !replay.answeredHere) { BouncingDots(Theme.orange, 4f); Text("Thinking", style = ui(12f, Semibold, Theme.muted)) }
                        else if (!model.revealedHere) { SymbolIcon(Sym.check, 10f, Theme.orange); Text("Answered", style = ui(12f, Semibold, Theme.muted)) }
                    }
                }
                opp != null && opp.finished -> {
                    Text(opp.name, style = ui(14f, Semibold), maxLines = 1)
                    Text("${opp.score}", style = display(24f, Theme.orange))
                    Text("score to beat", style = ui(12f, color = Theme.muted))
                }
                opp != null -> {
                    Text(opp.name, style = ui(14f, Semibold), maxLines = 1)
                    Text("playing now", style = ui(12f, color = Theme.muted))
                }
                else -> {
                    val (title, line) = when (model.duel?.mode) {
                        DuelMode.Daily -> "Daily challenge" to "Same 5 questions for everyone today"
                        DuelMode.Quick -> "Solo run" to "No one near your rating yet. Others will race this run."
                        else -> "Your friend" to "They get these same 5 questions from your link."
                    }
                    Text(title, style = ui(14f, Semibold))
                    Text(line, style = ui(12f, color = Theme.muted), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
    }
}

// Your friend in a live race: their score and dots as they go.
@Composable
fun LiveOpponent(player: LivePlayer, total: Int) {
    Text(player.name, style = ui(14f, Semibold), maxLines = 1)
    RollingNumber("${player.score}", mono(28f, Theme.orange))
    ProgressDots(player.marks.map { if (it) AnswerMark.Right else AnswerMark.Wrong }, if (player.finished) -1 else player.answered, total, Theme.orange)
    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            player.finished -> { SymbolIcon(Sym.check, 10f, Theme.orange); Text("Finished", style = ui(12f, Semibold, Theme.muted)) }
            !player.present -> Text("Connection lost…", style = ui(12f, Semibold, Theme.muted))
            else -> { BouncingDots(Theme.orange, 4f); Text("On question ${minOf(player.answered + 1, total)}", style = ui(12f, Semibold, Theme.muted)) }
        }
    }
}

// A fuse with tick marks, burning down.
@Composable
fun Fuse(fraction: Float, urgent: Boolean) {
    val f by animateFloatAsState(fraction, linear(0.1), label = "fuse")
    Box(Modifier.fillMaxWidth().height(10.dp).background(Theme.line, CircleShape)) {
        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(if (urgent) Theme.orange else Theme.lime).drawBehind {
            var x = 12.dp.toPx()
            while (x < size.width) { drawRect(Theme.ink.copy(alpha = 0.4f), Offset(x, 0f), Size(2.dp.toPx(), size.height)); x += 14.dp.toPx() }
        })
    }
}

private val PEP = listOf("Read it carefully. You've got this.", "Speed bonus: answer fast for up to +50.", "Halfway there!", "Trust your first instinct.", "Last one, make it count!")
private val CHEERS = listOf("Nice!", "Brilliant!", "Too easy!", "Nailed it!", "Yes!")
val KEYS = listOf("A", "B", "C", "D")

// Tiko reads along with you, gets nervous when time runs low, then jumps
// for a right answer or droops at a wrong one.
@Composable
private fun DuelBuddy(q: Question, phase: DuelPhase, result: AnswerResult?, chosen: Int?, urgent: Boolean, waitingFor: String?) {
    var mood = TikoMood.Think
    var line = PEP.getOrElse(q.qIndex) { PEP[0] }
    var tone = Theme.soft
    var play: TikoPlay? = null
    if (phase == DuelPhase.Submitting) line = "Checking…"
    else if (phase == DuelPhase.Reveal && result != null) {
        val right = KEYS[result.correctIdx]
        if (result.correct) {
            mood = TikoMood.Cheer; line = "+${result.points} points! ${CHEERS[q.qIndex % CHEERS.size]}"; tone = Theme.lime; play = TikoPlay(TikoMove.Boing, q.qIndex)
        } else {
            mood = TikoMood.Sad; line = if (chosen == null) "Time's up! It was $right." else "Not quite. It's $right."; tone = Theme.redSoft; play = TikoPlay(TikoMove.Droop, q.qIndex)
        }
    } else if (urgent) { mood = TikoMood.Confused; line = "Quick! Pick your best guess."; tone = Theme.orangeSoft }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        Tiko(mood, 68f, play = play)
        Box(Modifier.weight(1f).padding(bottom = 8.dp)) {
            Column(Modifier.fillMaxWidth().sticker(16.dp).card(16, border = Theme.line, width = 2.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line, style = ui(14f, Bold, tone))
                if (waitingFor != null) Text("Waiting for $waitingFor…", style = ui(12f, color = Theme.muted))
            }
            BubbleTail(false, Modifier.align(Alignment.BottomStart).offset(x = (-7).dp, y = (-12).dp))
        }
    }
}

@Composable
private fun Options(model: DuelPlayModel, q: Question, pick: (Int) -> Unit) {
    val figures = q.optionFigures?.takeIf { it.size == q.options.size }
    if (figures != null) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            q.options.indices.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { i -> OptionButton(i, q.options[i], figures[i], model.phase, model.chosen, model.result, Modifier.weight(1f)) { pick(i) } }
                }
            }
        }
    } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        q.options.indices.forEach { i -> OptionButton(i, q.options[i], null, model.phase, model.chosen, model.result, Modifier.fillMaxWidth(), mono = q.code != null) { pick(i) } }
    }
}

@Composable
fun OptionButton(index: Int, text: String, figure: String?, phase: DuelPhase, chosen: Int?, result: AnswerResult?, modifier: Modifier = Modifier, mono: Boolean = false, onPick: () -> Unit) {
    val revealed = phase == DuelPhase.Reveal && result != null
    val isCorrect = revealed && result?.correctIdx == index
    val isWrongPick = revealed && chosen == index && result?.correct == false
    val isPending = phase == DuelPhase.Submitting && chosen == index
    // Like an OMR sheet: a lettered bubble that gets filled in.
    val c = when {
        isCorrect -> listOf(Theme.limeTint, Theme.lime, hex("4b5d0c"), Theme.lime, Theme.lime, Theme.ink)
        isWrongPick -> listOf(Theme.redTint, Theme.red, hex("5a2230"), Theme.red, Theme.red, Theme.ink)
        isPending -> listOf(Theme.raised, Theme.text, hex("232a3b"), Theme.text, Theme.text, Theme.ink)
        else -> listOf(Theme.surface, Theme.line, if (revealed) Color.Transparent else hex("232a3b"), Color.Transparent, Theme.lineStrong, Theme.muted)
    }
    val (fill, border, pop, bubbleFill, bubbleBorder, bubbleText) = Six(c)
    val dim by animateFloatAsState(if (revealed && !isCorrect && !isWrongPick) 0.45f else 1f, easeOut(0.2), label = "dim")
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push by animateFloatAsState(if (pressed) 3f else 0f, easeOut(0.12), label = "push")
    val shape = Continuous(16.dp)
    Box(
        modifier.graphicsLayer { alpha = dim }
            .drawBehind { val o = 4.dp.toPx(); drawContext.transform.translate(o, o); drawPath(continuousPath(size, 16.dp.toPx()), pop); drawContext.transform.translate(-o, -o) }
            .clickable(source, null, enabled = phase == DuelPhase.Question, onClick = onPick),
    ) {
        Box(Modifier.graphicsLayer { translationX = push * density; translationY = push * density }.background(fill, shape).border(2.dp, border, shape)) {
            val mark: @Composable () -> Unit = {
                Box(Modifier.size(30.dp).background(bubbleFill, CircleShape).border(2.dp, bubbleBorder, CircleShape), contentAlignment = Alignment.Center) {
                    if (isCorrect) SymbolIcon(Sym.check, 12f, bubbleText) else Text(KEYS[index], style = mono(13f, bubbleText))
                }
            }
            if (figure != null) Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) { SvgFigure(figure) }
                Box(Modifier.padding(8.dp)) { mark() }
            } else Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                mark()
                Text(text, style = if (mono) mono(16f, Theme.text, Semibold) else ui(16f, Semibold), modifier = Modifier.weight(1f))
            }
        }
    }
}

private data class Six(val a: Color, val b: Color, val c: Color, val d: Color, val e: Color, val f: Color) {
    constructor(l: List<Color>) : this(l[0], l[1], l[2], l[3], l[4], l[5])
}

// MARK: Code (CodeBlock.swift)
// A coding question's program, like a tab in an editor: the file name, a
// language menu, line numbers and light syntax colours. The language is
// the one picked on Home's Coding card, and changing it here changes it there.

private val KEYWORDS = mapOf(
    CodeLang.C to setOf("int", "void", "for", "while", "if", "else", "return", "break", "continue"),
    CodeLang.Cpp to setOf("int", "void", "for", "while", "if", "else", "return", "break", "continue", "cout", "using", "namespace"),
    CodeLang.Java to setOf("int", "void", "static", "for", "while", "if", "else", "return", "break", "continue", "System"),
    CodeLang.Python to setOf("for", "in", "while", "if", "elif", "else", "return", "break", "continue", "def", "and", "or", "not"),
    CodeLang.Pseudo to setOf("Integer", "for", "to", "down", "step", "end", "while", "if", "else", "return", "break", "continue", "function", "print", "and", "or", "mod"),
)

// Keywords violet, function names light violet, numbers orange, strings lime, comments faint.
fun highlight(line: String, lang: CodeLang): AnnotatedString = buildAnnotatedString {
    val words = KEYWORDS[lang].orEmpty()
    fun push(s: String, color: Color, bold: Boolean = false) = withStyle(SpanStyle(color = color, fontWeight = if (bold) FontWeight.SemiBold else null)) { append(s) }
    var i = 0
    while (i < line.length) {
        val rest = line.substring(i)
        if (rest.startsWith("//") || (lang == CodeLang.Python && rest.startsWith("#"))) { push(rest, Theme.faint); break }
        val ch = line[i]
        when {
            ch == '"' -> {
                var j = i + 1
                while (j < line.length && line[j] != '"') { if (line[j] == '\\') j++; if (j < line.length) j++ }
                if (j < line.length) j++
                push(line.substring(i, minOf(j, line.length)), Theme.lime); i = minOf(j, line.length)
            }
            ch.isDigit() -> { var j = i; while (j < line.length && line[j].isDigit()) j++; push(line.substring(i, j), Theme.orange); i = j }
            ch.isLetter() || ch == '_' -> {
                var j = i
                while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                val word = line.substring(i, j)
                when {
                    word in words -> push(word, Theme.violet, true)
                    j < line.length && line[j] == '(' -> push(word, Theme.violetSoft)
                    else -> push(word, Theme.soft)
                }
                i = j
            }
            else -> { push(ch.toString(), Theme.soft); i++ }
        }
    }
}

@Composable
fun CodeBlock(code: CodeSet) {
    val prefs = LocalContext.current.getSharedPreferences("apticks", Context.MODE_PRIVATE)
    var lang by remember { mutableStateOf(CodeLang.from(prefs.getString("apticks-code-lang", null)) ?: CodeLang.C) }
    var menu by remember { mutableStateOf(false) }
    val lines = code.text(lang).split("\n")
    val numberWidth = if (lines.size >= 10) 18 else 10
    val shape = Continuous(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Theme.bar).border(2.dp, Theme.line, shape)) {
        Row(Modifier.fillMaxWidth().background(Theme.surface).drawBehind { drawRect(Theme.line, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }, verticalAlignment = Alignment.CenterVertically) {
            Text(lang.file, style = mono(12f, Theme.soft), modifier = Modifier.drawBehind { drawRect(Theme.violet, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }.padding(horizontal = 12.dp, vertical = 9.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.padding(end = 6.dp)) {
                Row(Modifier.height(30.dp).background(Theme.raised, Continuous(8.dp)).border(1.dp, Theme.line, Continuous(8.dp)).plainPress { menu = true }.padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(lang.label, style = mono(12f))
                    SymbolIcon(Sym.upDown, 9f, Theme.text)
                }
                DropdownMenu(menu, { menu = false }, containerColor = Theme.raised) {
                    CodeLang.entries.forEach { l ->
                        DropdownMenuItem({ Text(l.label, style = ui(15f)) }, { lang = l; prefs.edit().putString("apticks-code-lang", l.raw).apply(); menu = false },
                            trailingIcon = if (l == lang) ({ SymbolIcon(Sym.check, 14f, Theme.text) }) else null)
                    }
                }
            }
        }
        Column(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.forEachIndexed { i, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${i + 1}", style = mono(13f, Theme.faint.copy(alpha = 0.7f), FontWeight.Normal), textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(numberWidth.dp))
                    Text(highlight(line, lang), style = mono(13f, Theme.soft, FontWeight.Normal), softWrap = false)
                }
            }
        }
    }
}

