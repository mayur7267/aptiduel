package com.apticks.app.daily

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.AppRouter
import com.apticks.app.design.Bold
import com.apticks.app.design.CardPress
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.Heavy
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.SubjectLook
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.domain.SprintAnswerResult
import com.apticks.app.domain.SprintBoard
import com.apticks.app.domain.SprintState
import com.apticks.app.domain.SprintSubject
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

// Sprint: three minutes, as many questions as you can (SprintViewModel.swift).
// Right answers in a row build a combo: ×2 from the third, ×3 from the
// sixth; a wrong answer or a skip resets it. The server checks every
// answer and keeps a weekly board.
class SprintModel(private val api: Api, private val router: AppRouter) {
    sealed interface Stage {
        data object Pick : Stage
        data class Count(val n: Int) : Stage // 3, 2, 1, then 0 = GO
        data object Run : Stage
        data object Done : Stage
    }
    enum class Phase { Question, Submitting, Reveal }
    data class Pop(val id: Int, val text: String, val good: Boolean)

    var subject by mutableStateOf(SprintSubject.Aptitude)
    var stage by mutableStateOf<Stage>(Stage.Pick)
        private set
    var state by mutableStateOf<SprintState?>(null)
        private set
    var deadline by mutableLongStateOf(0L)
        private set
    var total by mutableStateOf(180.0)
        private set
    var phase by mutableStateOf(Phase.Question)
        private set
    var chosen by mutableStateOf<Int?>(null)
        private set
    var reveal by mutableStateOf<SprintAnswerResult?>(null)
        private set
    // "+20" or "✕" floating up from the score after an answer.
    var pop by mutableStateOf<Pop?>(null)
        private set
    val boards = mutableStateMapOf<SprintSubject, SprintBoard>()
    var error by mutableStateOf<String?>(null)
        private set
    private var ending = false
    private var pops = 0

    val board get() = boards[subject]
    val combo get() = state?.combo ?: 0
    val multiplier get() = SprintState.multiplier(combo)

    suspend fun loadBoard() {
        val s = subject
        runCatching { api.sprintBoard(s) }.getOrNull()?.let { boards[s] = it }
    }

    // 3, 2, 1, then the run starts (its clock starts on the server).
    suspend fun start() {
        error = null
        ending = false
        for (n in 3 downTo 0) {
            stage = Stage.Count(n)
            delay(if (n == 0) 350 else 650)
        }
        try { show(api.sprintStart(subject)) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            error = e.message
            stage = Stage.Pick
        }
    }

    private suspend fun show(s: SprintState) {
        state = s
        if (s.done) {
            stage = Stage.Done
            boards.remove(s.subject)
            loadBoard()
        } else {
            if (stage != Stage.Run) {
                total = maxOf(1.0, (s.remainingMs ?: 180_000) / 1000.0)
                deadline = System.currentTimeMillis() + (total * 1000).toLong()
            }
            stage = Stage.Run
        }
    }

    // A null choice is a skip.
    suspend fun answer(choice: Int?) {
        val s = state ?: return
        val q = s.question ?: return
        if (phase != Phase.Question || ending) return
        chosen = choice
        phase = Phase.Submitting
        try {
            val r = api.sprintAnswer(s.runId, q.idx, choice)
            val res = r.result
            if (res != null && !res.skipped) {
                reveal = res
                phase = Phase.Reveal
                pops++
                pop = Pop(pops, if (res.correct) "+${res.points}" else "✕", res.correct)
                // A short look at the answer, quicker when you got it right.
                delay(if (res.correct) 320 else 700)
            }
            chosen = null
            reveal = null
            phase = Phase.Question
            show(r.state)
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            error = e.message
            phase = Phase.Question
        }
    }

    // The clock ran out on the phone, or you quit.
    suspend fun finish() {
        val s = state ?: return
        if (ending || s.done) return
        ending = true
        try { show(api.sprintFinish(s.runId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    fun pick() { stage = Stage.Pick }
    fun close() = router.close()
}

@Composable
fun SprintView(model: SprintModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(model.subject) { model.loadBoard() }
    Box(Modifier.fillMaxSize().background(Theme.ink).statusBarsPadding().navigationBarsPadding()) {
        when (val st = model.stage) {
            SprintModel.Stage.Pick -> Pick(model) { scope.launch { model.start() } }
            is SprintModel.Stage.Count -> Countdown(model, st.n)
            SprintModel.Stage.Run -> Run(model)
            SprintModel.Stage.Done -> Done(model) { scope.launch { model.start() } }
        }
    }
}

// MARK: Pick

@Composable
private fun Pick(model: SprintModel, start: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CloseButton({ model.close() })
            Spacer(Modifier.weight(1f))
            Text("WEEKLY BOARD", style = mono(11f, Theme.muted).copy(letterSpacing = 1.2.sp),
                modifier = Modifier.background(Theme.surface, CircleShape).border(1.dp, Theme.line, CircleShape).padding(horizontal = 12.dp, vertical = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            Tiko(TikoMood.Point, 66f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("3 MINUTES", style = mono(10f, Theme.ink, Heavy).copy(letterSpacing = 1.sp),
                    modifier = Modifier.graphicsLayer { rotationZ = -2f }.background(Theme.orange, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                Text("Sprint", style = display(30f))
                Text("As many as you can. Three right in a row doubles your points.", style = ui(14f, color = Theme.muted))
            }
        }
        model.error?.let { ErrorNote(it) { start() } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SprintSubject.entries.forEach { s -> SubjectButton(s, model.subject == s, Modifier.weight(1f)) { model.subject = s } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MultiplierTile("×1", "1-2 in a row", Theme.soft, false, Modifier.weight(1f))
            MultiplierTile("×2", "3-5 in a row", Theme.orange, true, Modifier.weight(1f))
            MultiplierTile("×3", "6+ in a row", Theme.red, true, Modifier.weight(1f))
        }
        PressButton(start, fill = Theme.text, foreground = Theme.ink, pop = SubjectLook.of(model.subject.subject).pop, radius = 16.dp, height = 56.dp) {
            SymbolIcon(Sym.bolt, 16f, Theme.ink)
            Text("Start ${model.subject.subject.label} sprint", style = ui(17f, Bold, Theme.ink))
        }
        WeekBoard(model.board, model.subject)
    }
}

@Composable
private fun SubjectButton(s: SprintSubject, on: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val look = SubjectLook.of(s.subject)
    val blurb = when (s) {
        SprintSubject.Aptitude -> "Quick quant and reasoning"
        SprintSubject.English -> "Words, grammar, idioms"
        SprintSubject.Gk -> "India, science, the world"
    }
    val shape = Continuous(16.dp)
    CardPress(onTap, modifier, radius = 16.dp, pop = if (on) look.pop else Theme.ink) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 112.dp).background(if (on) look.fill else Theme.surface, shape).border(2.dp, if (on) look.edge else Theme.line, shape).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(look.glyph, style = mono(17f, if (on) Theme.ink else look.fill, Heavy))
            Text(s.subject.label, style = display(15f, if (on) Theme.ink else Theme.text))
            Text(blurb, style = ui(11f, Semibold, if (on) Theme.ink.copy(alpha = 0.75f) else Theme.muted))
        }
    }
}

@Composable
private fun MultiplierTile(m: String, note: String, color: Color, flame: Boolean, modifier: Modifier) {
    Column(modifier.background(Theme.surface, Continuous(12.dp)).border(1.dp, Theme.line, Continuous(12.dp)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (flame) SymbolIcon(Sym.flame, 14f, color)
            Text(m, style = display(18f, color, Heavy))
        }
        Text(note, style = ui(11f, color = Theme.muted))
    }
}

// MARK: Countdown

@Composable
private fun Countdown(model: SprintModel, n: Int) {
    val haptics = rememberHaptics()
    LaunchedEffect(n) { haptics.impact(com.apticks.app.design.Haptics.Impact.Medium, 1f) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${model.subject.subject.label.uppercase()} SPRINT", style = mono(12f, SubjectLook.of(model.subject.subject).fill).copy(letterSpacing = 2.sp))
        AnimatedContent(n, transitionSpec = { (scaleIn(swiftSpring(0.35, 0.6), initialScale = 2.2f) + fadeIn()) togetherWith fadeOut() }, label = "count") { k ->
            Text(if (k > 0) "$k" else "GO!", style = display(104f, Theme.text, Heavy))
        }
    }
}

// MARK: Run

@Composable
private fun Run(model: SprintModel) {
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= model.deadline) { model.finish(); break }
            delay(100)
        }
    }
    val left = maxOf(0.0, (model.deadline - now) / 1000.0)
    val s = model.state
    val look = SubjectLook.of(model.subject.subject)
    val urgent = left < 15
    val secs = ceil(left).toInt()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CloseButton({ scope.launch { model.finish() } })
            Spacer(Modifier.weight(1f))
            Text("%d:%02d".format(secs / 60, secs % 60), style = mono(24f, if (urgent) Theme.orange else Theme.text, Heavy),
                modifier = Modifier.graphicsLayer { val k = if (urgent && (left * 2).toInt() % 2 == 0) 1.08f else 1f; scaleX = k; scaleY = k })
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.TopEnd) {
                Text("${s?.score ?: 0}", style = display(30f, look.fill, Heavy))
                model.pop?.let { p -> PopUp(p) }
            }
        }
        // The fuse: one bar for the whole run.
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Theme.line)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((left / model.total).toFloat().coerceIn(0f, 1f)).clip(CircleShape).background(if (urgent) Theme.orange else Theme.lime))
        }
        ComboMeter(model)
        val q = s?.question
        if (q != null) {
            AnimatedContent(q, transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith fadeOut() }, contentKey = { it.idx }, label = "q", modifier = Modifier.weight(1f)) { qq ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(qq.topic, style = ui(12f, Semibold, Theme.soft), modifier = Modifier.background(Theme.raised, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 5.dp))
                        Text("#${qq.idx + 1}", style = mono(12f, Theme.faint, Semibold))
                    }
                    Text(qq.body, style = ui(18f, Semibold, Theme.text))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        qq.options.forEachIndexed { i, text ->
                            SprintOption(i, text, model.phase, model.chosen, model.reveal) { scope.launch { model.answer(i) } }
                        }
                        Text("Skip (resets the combo)", style = ui(14f, Semibold, Theme.muted), modifier = Modifier.align(Alignment.CenterHorizontally)
                            .plainPress(enabled = model.phase == SprintModel.Phase.Question) { scope.launch { model.answer(null) } }.padding(vertical = 10.dp, horizontal = 16.dp))
                    }
                }
            }
        } else Spinner("Next question")
    }
}

@Composable
private fun ComboMeter(model: SprintModel) {
    val mult = model.multiplier
    val combo = model.combo
    val toNext = if (combo >= 6) 0 else if (combo >= 3) 6 - combo else 3 - combo
    val haptics = rememberHaptics()
    var last by remember { mutableStateOf(mult) }
    LaunchedEffect(mult) { if (mult > last) haptics.success(); last = mult }
    val multColor = if (mult == 3) Theme.red else if (mult == 2) Theme.orange else Theme.soft
    Row(Modifier.fillMaxWidth().background(Theme.surface, Continuous(16.dp)).border(1.dp, Theme.line, Continuous(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (m in 1..3) {
                val on = m <= mult
                val k by animateFloatAsState(if (on) 1f else 0.8f, swiftSpring(0.3, 0.5), label = "flame")
                SymbolIcon(Sym.flame, 19f * k, if (on) (if (m == 3) Theme.red else if (m == 2) Theme.orange else Theme.soft) else Theme.lineStrong)
            }
            Text("×$mult", style = display(18f, multColor, Heavy))
        }
        Spacer(Modifier.weight(1f))
        Text(if (combo > 0) "$combo in a row" + (if (toNext > 0) " · $toNext to ×${mult + 1}" else "") else "Get 3 in a row for ×2", style = ui(12f, Semibold, Theme.muted))
    }
}

// An answer, like an OMR bubble that fills in.
@Composable
private fun SprintOption(index: Int, text: String, phase: SprintModel.Phase, chosen: Int?, reveal: SprintAnswerResult?, action: () -> Unit) {
    val isRight = phase == SprintModel.Phase.Reveal && reveal?.correctIdx == index
    val isWrongPick = phase == SprintModel.Phase.Reveal && chosen == index && reveal?.correct == false
    val pending = phase == SprintModel.Phase.Submitting && chosen == index
    val border = if (isRight) Theme.lime else if (isWrongPick) Theme.red else if (pending) Theme.lineStrong else Theme.line
    val fill = if (isRight) Theme.limeTint else if (isWrongPick) Theme.redTint else Theme.surface
    val haptics = rememberHaptics()
    val shake = remember { Animatable(0f) }
    LaunchedEffect(isWrongPick) {
        if (isWrongPick) { haptics.error(); for (x in listOf(6f, -6f, 5f, -4f, 0f)) shake.animateTo(x, swiftSpring(0.06, 1.0)) }
    }
    LaunchedEffect(isRight) { if (isRight && chosen == index) haptics.success() }
    val shape = Continuous(16.dp)
    CardPress(action, Modifier.graphicsLayer { translationX = shake.value * density }, radius = 16.dp, pop = Theme.ink, enabled = phase == SprintModel.Phase.Question) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(fill, shape).border(2.dp, border, shape).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).background(if (isRight) Theme.lime else if (isWrongPick) Theme.red else Color.Transparent, CircleShape)
                .border(2.dp, if (isRight) Theme.lime else if (isWrongPick) Theme.red else Theme.lineStrong, CircleShape), contentAlignment = Alignment.Center) {
                Text(listOf("A", "B", "C", "D")[index], style = mono(13f, if (isRight || isWrongPick) Theme.ink else Theme.muted, Heavy))
            }
            Text(text, style = ui(16f, Semibold, Theme.text), modifier = Modifier.weight(1f))
        }
    }
}

// "+20" floating up from the score.
@Composable
private fun PopUp(p: SprintModel.Pop) {
    val up = remember(p.id) { Animatable(0f) }
    LaunchedEffect(p.id) { up.animateTo(1f, com.apticks.app.design.easeOut(0.7)) }
    Text(p.text, style = display(18f, if (p.good) Theme.lime else Theme.red, Heavy),
        modifier = Modifier.graphicsLayer { translationY = (-26 - 18 * up.value) * density; alpha = 1 - up.value })
}

// MARK: Done

@Composable
private fun Done(model: SprintModel, again: () -> Unit) {
    val s = model.state
    val look = SubjectLook.of(model.subject.subject)
    val score = s?.score ?: 0
    val pb = score > 0 && (s?.bestBefore == null || score > (s.bestBefore ?: 0))
    val acc = if ((s?.answered ?: 0) > 0) (100.0 * (s?.correct ?: 0) / (s?.answered ?: 1)).roundToInt() else 0
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { haptics.success() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 28.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Stamp("TIME!")
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${model.subject.subject.label.uppercase()} SPRINT", style = mono(11f, look.fill).copy(letterSpacing = 2.sp))
            Text("$score", style = display(72f, look.fill, Heavy))
            if (pb) Text("NEW BEST", style = mono(12f, Theme.ink, Heavy), modifier = Modifier.graphicsLayer { rotationZ = -3f }
                .background(Theme.sun, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Right", "${s?.correct ?: 0}/${s?.answered ?: 0}", Modifier.weight(1f))
            Stat("Accuracy", "$acc%", Modifier.weight(1f))
            Stat("Best combo", "${s?.bestCombo ?: 0}", Modifier.weight(1f))
        }
        val rank = s?.weekRank
        val players = s?.weekPlayers
        if (rank != null && players != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(Sym.trophy, 14f, Theme.soft)
            Text("#$rank of $players this week", style = ui(14f, Semibold, Theme.soft))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PressButton(again, Modifier.weight(1f), fill = Theme.text, foreground = Theme.ink, pop = look.pop, radius = 16.dp, height = 56.dp) {
                SymbolIcon(Sym.bolt, 16f, Theme.ink)
                Text("Again", style = ui(16f, Bold, Theme.ink))
            }
            PressButton("Subject", { model.pick() }, fill = Theme.surface, foreground = Theme.text, pop = Theme.ink, border = Theme.line, radius = 16.dp, height = 56.dp, fullWidth = false)
        }
        WeekBoard(model.board, model.subject)
        Text("Done", style = ui(15f, Semibold, Theme.muted), modifier = Modifier.plainPress { model.close() }.padding(12.dp))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(Theme.surface, Continuous(16.dp)).border(1.dp, Theme.line, Continuous(16.dp)).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = ui(12f, Semibold, Theme.muted))
        Text(value, style = mono(22f, Theme.text, Heavy))
    }
}

@Composable
private fun Stamp(text: String) {
    val down = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(100); down.animateTo(1f, swiftSpring(0.35, 0.5)) }
    Text(text, style = display(32f, Theme.ink, Heavy), modifier = Modifier.graphicsLayer {
        rotationZ = -6f; val k = 2.2f - 1.2f * down.value; scaleX = k; scaleY = k; alpha = down.value.coerceIn(0f, 1f)
    }.background(Theme.orange, Continuous(14.dp)).padding(horizontal = 18.dp, vertical = 8.dp))
}

@Composable
private fun WeekBoard(board: SprintBoard?, subject: SprintSubject) {
    board ?: return
    val look = SubjectLook.of(subject.subject)
    Column(Modifier.fillMaxWidth().background(Theme.surface, Continuous(20.dp)).border(2.dp, Theme.line, Continuous(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("THIS WEEK · ${subject.subject.label.uppercase()}", style = mono(11f, Theme.faint).copy(letterSpacing = 1.2.sp))
            Spacer(Modifier.weight(1f))
            board.bestEver?.let { Text("Your best ever: $it", style = ui(12f, color = Theme.muted)) }
        }
        if (board.top.isEmpty()) Text("No one yet this week. Set the score to beat.", style = ui(14f, color = Theme.muted))
        else board.top.forEach { r ->
            Row(Modifier.fillMaxWidth().background(if (r.isMe) look.fill else Theme.ink.copy(alpha = 0.6f), Continuous(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val c = if (r.isMe) Theme.ink else Theme.text
                Text("${r.rank}", style = mono(12f, c, Heavy), modifier = Modifier.width(20.dp))
                Text(if (r.isMe) "You" else r.name, style = ui(14f, Semibold, c), maxLines = 1, modifier = Modifier.weight(1f))
                Text("${r.score}", style = mono(14f, c, Heavy))
            }
        }
        val me = board.me
        if (me != null && board.top.none { it.isMe }) Text("You: #${me.rank} with ${me.score}", style = ui(12f, color = Theme.muted))
    }
}
