package com.apticks.app.games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Medium
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.CodeQuestion
import com.apticks.app.games.logic.CodeQuestions
import com.apticks.app.games.logic.CodeStep
import com.apticks.app.games.logic.GatePiece
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Code Runner: Tiko runs a short C snippet line by line and stops at the
// print. Pick the gem with the value it prints to open the chest. One
// 5-minute clock for the whole game: solve as many as you can against
// Tiko's score. A wrong gem costs 10 seconds. Some games slip in one or
// two gate puzzles (AND / OR / NOT) as surprise rounds. The clock only
// runs while a question is open. Same game as iOS (Code/CodeRunnerView.swift).
private enum class CodePhase { Running, Asking, Answered, Finished }

private const val LINE_H = 34
private val Gems = listOf(Theme.cyan, Theme.lime, Pink, Theme.violet)
private val Keywords = setOf("int", "for", "while", "if", "else", "return", "printf", "continue", "break", "char", "switch", "case", "default", "do", "void", "static", "double")

@Composable
fun CodeRunnerView(close: () -> Unit) {
    val runTime = remember { RunLength.seconds(300.0) }
    val penalty = 10.0
    val ctx = rememberContext()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val shake = rememberShake()
    val bulbShake = rememberShake()

    var steps by remember { mutableStateOf<List<CodeStep>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(CodePhase.Running) }
    var runLine by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var place by remember { mutableStateOf<List<Int?>>(emptyList()) }
    var right by remember { mutableStateOf<Boolean?>(null) }
    var timeLeft by remember { mutableDoubleStateOf(runTime) }
    var askedAt by remember { mutableStateOf(0L) }
    var minus by remember { mutableStateOf(false) }
    var you by remember { mutableIntStateOf(0) }
    var bot by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var gained by remember { mutableIntStateOf(0) }
    var confetti by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    var tikoLine by remember { mutableStateOf("") }
    val rise = remember { Animatable(0f) }

    val step = steps.getOrNull(index)
    val done = phase == CodePhase.Answered

    fun prepare(s: CodeStep) {
        runLine = 0; picked = null; right = null
        scope.launch { rise.snapTo(0f) }
        place = if (s is CodeStep.Gates) List(s.p.slots) { null } else emptyList()
        phase = CodePhase.Running
    }

    LaunchedEffect(Unit) {
        if (steps.isEmpty()) {
            val run = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { CodeQuestions.run(forceGate = RunLength.gateFirst) }
            steps = run; index = 0; prepare(run[0])
        }
    }

    fun endRun() {
        if (phase == CodePhase.Finished) return
        newBest = you > 0 && GameRecords.submit(ctx, "code", you)
        tikoLine = TikoRival.line(you, bot, listOf("Wrong gem, right confidence 😂", "My code runs. Yours… crashed 💥😂"))
        phase = CodePhase.Finished
        if (you > bot) { haptics.fanfare(); confetti++ } else haptics.rumble()
    }

    fun resolve(ok: Boolean) {
        val s = step ?: return
        if (phase != CodePhase.Asking) return
        val c = if (ok) combo + 1 else 0
        // Speed bonus: up to 40 for a quick answer, gone by 20 s (40 s on gates).
        val slow = if (s is CodeStep.Gates) 40.0 else 20.0
        val quick = maxOf(0.0, 1 - (System.nanoTime() - askedAt) / 1e9 / slow)
        val pts = if (ok) 100 + (40 * quick).roundToInt() + (if (c >= 2) 10 * (c - 1) else 0) else 0
        combo = c; bestCombo = maxOf(bestCombo, c); gained = pts
        if (Math.random() < 0.7) bot += 100 + (0..35).random()
        right = ok; you += pts
        phase = CodePhase.Answered
        if (ok) {
            correct++; confetti++
            haptics.slam()
            scope.launch { delay(100); rise.animateTo(1f, easeOut(0.6)) }
        } else {
            timeLeft = maxOf(0.0, timeLeft - penalty); minus = true
            haptics.error()
            scope.launch { delay(1100); minus = false }
            scope.launch { shake.kick() }
            // Show the answer on a gate round.
            if (s is CodeStep.Gates) {
                val used = mutableSetOf<Int>()
                val answer = s.p.solution.map { g ->
                    if (g == null) null else s.p.pieces.indices.firstOrNull { s.p.pieces[it] == g && it !in used }?.also { used.add(it) }
                }
                scope.launch { delay(300); place = answer }
            }
        }
    }

    fun onPlace(next: List<Int?>) {
        val s = step as? CodeStep.Gates ?: return
        if (phase != CodePhase.Asking) return
        place = next
        val g = next.map { it?.let { k -> s.p.pieces[k] } }
        if (s.p.lit(g)) resolve(true)
        else if (next.count { it != null } == s.p.pieces.size) { scope.launch { bulbShake.kick(0.4) }; resolve(false) }
    }

    fun next() {
        if (timeLeft <= 0) { endRun(); return }
        if (index + 1 >= steps.size) steps = steps + CodeQuestions.run() // a very fast run
        index++
        prepare(steps[index])
    }

    fun restart() {
        you = 0; bot = 0; timeLeft = runTime; combo = 0; bestCombo = 0; correct = 0; newBest = false; minus = false
        val run = CodeQuestions.run()
        steps = run; index = 0; prepare(run[0])
    }

    // Tiko runs down the code a line at a time, then the question opens.
    LaunchedEffect(index, phase == CodePhase.Running, steps.size) {
        val s = step ?: return@LaunchedEffect
        if (phase != CodePhase.Running) return@LaunchedEffect
        if (s is CodeStep.Code) while (runLine < s.q.ask) {
            delay(300)
            if (phase != CodePhase.Running) return@LaunchedEffect
            runLine++
            haptics.tick(0.25f)
        }
        delay(250)
        if (phase != CodePhase.Running) return@LaunchedEffect
        askedAt = System.nanoTime()
        phase = CodePhase.Asking
        haptics.tick(0.5f)
    }

    // The run clock ticks only while a question is open. At zero the run ends.
    LaunchedEffect(index, phase == CodePhase.Asking) {
        if (phase != CodePhase.Asking) return@LaunchedEffect
        var lastWhole = kotlin.math.ceil(timeLeft).toInt()
        while (phase == CodePhase.Asking) {
            delay(100)
            if (phase != CodePhase.Asking) return@LaunchedEffect
            timeLeft = maxOf(0.0, timeLeft - 0.1)
            val whole = kotlin.math.ceil(timeLeft).toInt()
            if (whole != lastWhole && whole in 1..5) haptics.tick(0.4f)
            lastWhole = whole
            if (timeLeft <= 0) { endRun(); return@LaunchedEffect }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp).shake(shake), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GameTopBar("Code Runner", close) {
                Box(contentAlignment = Alignment.TopEnd) {
                    RunClock(timeLeft, phase == CodePhase.Asking)
                    if (minus) Text("−10s", style = mono(13f, Theme.red, Heavy), modifier = Modifier.offset(y = 20.dp))
                }
            }
            VsScoreRow(you, bot, if (right == false) TikoMood.Giggle else TikoMood.Happy)
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✅ $correct solved", style = ui(13f, Heavy, Theme.lime))
                    Spacer(Modifier.weight(1f))
                    when {
                        combo >= 2 -> Text("🔥 COMBO ×$combo", style = ui(13f, Heavy, Theme.orange))
                        step is CodeStep.Gates -> Text("⚡ GATE BREAK", style = ui(13f, Heavy, Sun))
                        else -> Text("QUESTION ${index + 1}", style = ui(13f, Heavy, Theme.cyan))
                    }
                }
                RunBar(timeLeft, runTime, timeLeft <= 30, phase == CodePhase.Asking, Modifier.fillMaxWidth())
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (step) {
                    is CodeStep.Code -> key(index) {
                        CodeRound(step.q, phase, runLine, done, right, picked, gained, rise.value) { i -> if (phase == CodePhase.Asking) { picked = i; resolve(step.q.options[i] == step.q.answer) } }
                    }
                    is CodeStep.Gates -> key(index) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clay(hex("2a2440"), 18.dp, 4.dp, gloss = false).padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("⚡", style = ui(26f))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("GATE BREAK!", style = display(16f, Sun, Heavy))
                                    Text("Light the bulb. Use every gate in the tray.", style = ui(13f, Semibold, Theme.soft))
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                GateBoard(step.p, place, ::onPlace, phase == CodePhase.Asking, maxGap = 88f, bulbShake = bulbShake)
                                if (done && right == true) BurstSticker("BULB\nLIT!", Modifier.align(Alignment.Center), hex("ffd84a"), 120f)
                            }
                        }
                    }
                    null -> {}
                }
            }
            // Footer.
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val tip = (step as? CodeStep.Code)?.q?.tip ?: "AND needs both inputs to be 1, OR needs at least one, and NOT flips a wire."
                AnimatedVisibility(done, enter = slideInVertically { it } + fadeIn(), exit = fadeOut()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth().clay(Theme.surface, 18.dp, 5.dp, gloss = false).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Tiko(if (right == true) TikoMood.Cheer else TikoMood.Giggle, 48f, interactive = false)
                            Text(if (right == true) tip else "Wrong one 😂 −10s. $tip", style = ui(14f, Semibold, Theme.text), modifier = Modifier.weight(1f))
                        }
                        ClayButton(if (timeLeft <= 0) "SEE RESULTS" else "NEXT →", ::next)
                    }
                }
            }
        }
        ConfettiBurst(confetti, Modifier.align(Alignment.Center).size(2.dp), count = 40)
        if (phase == CodePhase.Finished) {
            RunOver(you, bot, tikoLine,
                listOf(Triple("You", "$you", Theme.lime), Triple("Tiko", "$bot", Theme.violet), Triple("Solved", "$correct", Sun)),
                newBest, "Best ever: ${GameRecords.best(ctx, "code") ?: you} · best combo ×$bestCombo", ::restart, close)
        }
    }
}

// Keywords violet, numbers orange, text in quotes yellow.
private fun highlighted(line: String) = buildAnnotatedString {
    var token = StringBuilder()
    var inQuote = false
    fun flush() {
        if (token.isEmpty()) return
        val t = token.toString()
        when {
            t in Keywords -> withStyle(SpanStyle(color = Theme.violet)) { append(t) }
            t.toIntOrNull() != null -> withStyle(SpanStyle(color = Theme.orange)) { append(t) }
            else -> append(t)
        }
        token = StringBuilder()
    }
    for (ch in line) {
        if (inQuote) {
            token.append(ch)
            if (ch == '"') { withStyle(SpanStyle(color = Sun)) { append(token.toString()) }; token = StringBuilder(); inQuote = false }
        } else if (ch == '"') { flush(); token.append('"'); inQuote = true }
        else if (ch.isLetterOrDigit() || ch == '_') token.append(ch)
        else { flush(); append(ch) }
    }
    flush()
}

@Composable
private fun CodeRound(q: CodeQuestion, phase: CodePhase, runLine: Int, done: Boolean, right: Boolean?, picked: Int?, gained: Int, rise: Float, pick: (Int) -> Unit) {
    val tikoY by animateFloatAsState((10 + runLine * LINE_H - 2).toFloat(), swiftSpring(0.28, 0.55), label = "tiko")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clay(Theme.surface, 20.dp, 5.dp, gloss = false)) {
            Column(Modifier.fillMaxWidth().padding(start = 42.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
                q.lines.forEachIndexed { i, line ->
                    val at = i == q.ask && phase != CodePhase.Running
                    Row(Modifier.height(LINE_H.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.height(28.dp).background(if (i <= runLine) Theme.raised else Color.Transparent, RoundedCornerShape(9.dp))
                                .then(if (at) Modifier.border(2.dp, Theme.lime, RoundedCornerShape(9.dp)) else Modifier).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val col = if (i <= runLine) Theme.text else Theme.faint
                            Text("${i + 1}", style = mono(12.5f, Theme.faint, Medium))
                            Text(highlighted(line), style = mono(12.5f, col, Medium), maxLines = 1, softWrap = false)
                        }
                        if (at) Text(if (done) q.label.replace("?", "${q.answer}") else q.label, style = mono(12f, Theme.ink, Heavy), maxLines = 1,
                            modifier = Modifier.clay(Sun, 8.dp, 3.dp).padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            Box(Modifier.offset(x = 6.dp, y = tikoY.dp)) {
                Tiko(if (phase == CodePhase.Running) TikoMood.Happy else if (done) (if (right == true) TikoMood.Cheer else TikoMood.Sad) else TikoMood.Think, 30f, still = true, interactive = false)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (phase == CodePhase.Running) "Tiko is running the code…" else "Tiko stops at line ${q.ask + 1}. Pick the gem that opens the chest:",
                style = ui(15f, Bold, Theme.text), modifier = Modifier.weight(1f))
            ClayChest(60.dp, done && right == true)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                q.options.forEachIndexed { i, v -> Gem(v, i, q, phase, done, picked) { pick(i) } }
            }
            if (done && right == true) PopText("+$gained · chest opens!", Modifier.graphicsLayer { translationY = (-10 - 24 * rise) * density; alpha = rise }, Sun, 20f)
        }
    }
}

@Composable
private fun Gem(value: Int, i: Int, q: CodeQuestion, phase: CodePhase, done: Boolean, picked: Int?, onClick: () -> Unit) {
    val color = Gems[i % Gems.size]
    val isAnswer = value == q.answer
    val wrong = done && picked == i && !isAnswer
    val dim = phase == CodePhase.Running || (done && !isAnswer && picked != i)
    val scale by animateFloatAsState(if (done && isAnswer) 1.08f else 1f, swiftSpring(0.35, 0.5), label = "gem")
    val sides = if (i % 2 == 0) 6 else 5
    Box(
        Modifier.size(72.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (dim) 0.35f else 1f }
            .clickable(MutableInteractionSource(), indication = null, enabled = phase == CodePhase.Asking, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(72.dp)) {
            val path = gemPath(sides, size.width, size.height)
            val shadowCol = if (done && isAnswer) Theme.lime else Color.Black.copy(alpha = 0.4f)
            translate(0f, if (done && isAnswer) 0f else 6.dp.toPx()) { soft(path, shadowCol, (if (done && isAnswer) 12 else 8).dp.toPx()) }
            translate(0f, 5.dp.toPx()) { drawPath(path, color.darker) }
            if (wrong) drawPath(path, Theme.red)
            else drawPath(path, Brush.radialGradient(listOf(color.mix(Color.White, 0.55), color, color.mix(Color.Black, 0.35)), Offset(size.width * 0.35f, size.height * 0.28f), 60.dp.toPx()))
            rotate(-30f, Offset(center.x - 14.dp.toPx(), center.y - 20.dp.toPx())) {
                drawOval(Color.White.copy(alpha = 0.7f), Offset(center.x - 14.dp.toPx() - 9.dp.toPx(), center.y - 20.dp.toPx() - 5.dp.toPx()), androidx.compose.ui.geometry.Size(18.dp.toPx(), 10.dp.toPx()))
            }
        }
        Text("$value", style = display(if (value >= 100) 20f else 26f, Theme.ink, Heavy), maxLines = 1)
    }
}

// A cut gem: a pentagon or hexagon.
private fun gemPath(sides: Int, w: Float, h: Float) = Path().apply {
    val cx = w / 2; val cy = h / 2; val rad = minOf(w, h) / 2
    val start = if (sides == 5) -PI / 2 else 0.0
    for (i in 0 until sides) {
        val a = start + i.toDouble() / sides * 2 * PI
        val x = cx + cos(a).toFloat() * rad; val y = cy + sin(a).toFloat() * rad * (if (sides == 5) 1.02f else 0.92f)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Suppress("unused") private fun unusedPiece() = GatePiece.And
@Suppress("unused") private fun unusedShadow() = Modifier.shadow(0.dp)
