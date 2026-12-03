package com.apticks.app.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rounded
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.LockPuzzle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

// Crack the Lock: a 3-minute run of code locks. Roll the dials to the code
// the clues point to. A wrong try costs 5 seconds; after it, each clue
// shows whether your dials fit it. One hint per run. Same game as iOS
// (Lock/CrackLockView.swift).
private enum class LockPhase { Intro, Playing, Cleared, Over }

private val Gold = hex("ffc23d")
private const val HINTS = 2

private suspend fun generateLock(level: Int) = withContext(Dispatchers.Default) { LockPuzzle.make(level) }

@Composable
fun CrackLockView(close: () -> Unit) {
    val runTime = remember { RunLength.seconds(180.0) }
    val penalty = 5.0
    val ctx = rememberContext()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val shake = rememberShake()

    var phase by remember { mutableStateOf(LockPhase.Intro) }
    var level by remember { mutableIntStateOf(0) }
    var puzzle by remember { mutableStateOf<LockPuzzle?>(null) }
    var upcoming by remember { mutableStateOf<LockPuzzle?>(null) }
    var dials by remember { mutableStateOf(listOf(0, 1, 2)) }
    var fixed by remember { mutableStateOf(setOf<Int>()) } // dials the hint set
    var tried by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var runStart by remember { mutableStateOf(System.nanoTime()) }
    var now by remember { mutableStateOf(System.nanoTime()) }
    var hints by remember { mutableIntStateOf(HINTS) }
    var crossed by remember { mutableStateOf(setOf<Int>()) } // the notepad (clue digits)
    var cleared by remember { mutableIntStateOf(0) }
    var confetti by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    var tiko by remember { mutableIntStateOf(3) }
    var tikoLine by remember { mutableStateOf("") }
    var toast by remember { mutableStateOf<String?>(null) }
    var nudge by remember { mutableStateOf<String?>(null) }
    var minus by remember { mutableStateOf(false) }
    var prepared by remember { mutableIntStateOf(0) }

    fun left() = maxOf(0.0, runTime - (now - runStart) / 1e9)
    fun reset(p: LockPuzzle) { dials = p.keys.take(p.digits); fixed = emptySet(); tried = false; open = false; nudge = null; crossed = emptySet() }

    LaunchedEffect(prepared) {
        if (puzzle != null) return@LaunchedEffect
        tiko = TikoRival.target(ctx, "lockRun", 2)
        tikoLine = "I cracked $tiko locks. Bet you can't 😎"
        val first = generateLock(level)
        puzzle = first
        reset(first)
        upcoming = generateLock(level + 1)
    }

    fun endRun() {
        if (phase == LockPhase.Over) return
        newBest = GameRecords.submit(ctx, "lockRun", cleared) && cleared > 0
        tikoLine = TikoRival.line(cleared, tiko, listOf("The lock's laughing too 🔒😂", "Have you tried 1234? Kidding 😂"))
        phase = LockPhase.Over
        if (cleared > tiko) { haptics.fanfare(); confetti++ } else haptics.rumble()
    }

    fun roll(i: Int, by: Int) {
        // The dials turn through the clue digits only.
        val p = puzzle ?: return
        dials = dials.toMutableList().also { it[i] = p.step(it[i], by) }
        haptics.tick(0.55f)
        nudge = null
    }

    fun unlock() {
        val p = puzzle ?: return
        if (phase != LockPhase.Playing) return
        if (dials.toSet().size < dials.size) { nudge = "No digit repeats in this lock"; haptics.warning(); return }
        if (dials == p.code) {
            open = true
            cleared++
            if (cleared == tiko + 1) { toast = "You passed Tiko! 😤"; scope.launch { delay(1800); toast = null } }
            confetti++
            haptics.slam()
            phase = LockPhase.Cleared
            scope.launch {
                delay(1000)
                val nextLevel = level + 1
                val next = upcoming ?: generateLock(nextLevel)
                upcoming = null
                if (phase != LockPhase.Cleared) return@launch
                if (left() <= 0) { endRun(); return@launch }
                level = nextLevel; puzzle = next; reset(next); phase = LockPhase.Playing
                upcoming = generateLock(nextLevel + 1)
            }
        } else {
            haptics.rumble()
            runStart -= (penalty * 1e9).toLong()
            tried = true; minus = true
            scope.launch { shake.kick(0.45) }
            scope.launch { delay(1000); minus = false }
        }
    }

    fun hint() {
        val p = puzzle ?: return
        if (phase != LockPhase.Playing || hints <= 0) return
        val i = (0 until p.digits).firstOrNull { it !in fixed && dials[it] != p.code[it] } ?: (0 until p.digits).firstOrNull { it !in fixed } ?: return
        dials = dials.toMutableList().also { it[i] = p.code[i] }
        fixed = fixed + i
        hints--
        haptics.tick(0.7f)
    }

    fun start() {
        val p = puzzle ?: return
        reset(p)
        runStart = System.nanoTime(); now = runStart
        haptics.slam()
        phase = LockPhase.Playing
    }

    fun restart() {
        level = 0; cleared = 0; hints = HINTS; newBest = false; toast = null
        puzzle = null; upcoming = null
        phase = LockPhase.Intro
        prepared++
    }

    LaunchedEffect(phase == LockPhase.Playing || phase == LockPhase.Cleared) {
        var lastWarn = -1
        while (phase == LockPhase.Playing || phase == LockPhase.Cleared) {
            delay(200)
            now = System.nanoTime()
            val l = left()
            val whole = kotlin.math.ceil(l).toInt()
            if (whole in 1..10 && whole != lastWarn) { lastWarn = whole; haptics.tick(0.45f) }
            if (l <= 0 && phase == LockPhase.Playing) { endRun(); return@LaunchedEffect }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GameTopBar("Crack the Lock", close) {
                Box(contentAlignment = Alignment.TopEnd) {
                    RunClock(if (phase == LockPhase.Intro) runTime else if (phase == LockPhase.Over) 0.0 else left(), phase == LockPhase.Playing)
                    if (minus) Text("−5s", style = mono(13f, Theme.red, Heavy), modifier = Modifier.offset(y = 20.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("LOCK ${level + 1}", style = mono(12f, Theme.ink, Heavy), modifier = Modifier.clay(Gold, 8.dp, 3.dp, gloss = false).padding(horizontal = 8.dp, vertical = 4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("OPENED", style = mono(10f, Theme.faint).copy(letterSpacing = 1.sp))
                    Text("$cleared", style = mono(13f, Theme.text, Heavy))
                }
                RivalChip(tiko, cleared)
                Spacer(Modifier.weight(1f))
                ClayButton(if (hints > 0) "💡 Hint" else "No hints", ::hint, color = Theme.raised, foreground = if (hints > 0) Sun else Theme.faint,
                    radius = 12.dp, height = 34.dp, fullWidth = false, size = 13f, enabled = hints > 0 && phase == LockPhase.Playing)
            }
            val p = puzzle
            if (p != null) key(level) {
                // The lock.
                val lift by animateFloatAsState(if (open) 1f else 0f, swiftSpring(0.4, 0.45), label = "shackle")
                Column(Modifier.fillMaxWidth().padding(top = 4.dp).shake(shake, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(172.dp, 108.dp).offset(y = 27.dp).graphicsLayer {
                        translationY = -26 * lift * density; rotationZ = -12 * lift; transformOrigin = TransformOrigin(0.82f, 1f)
                    }) { drawShackle(Offset(11.dp.toPx(), 11.dp.toPx()), 150.dp.toPx(), 86.dp.toPx(), 22.dp.toPx()) }
                    Column(Modifier.clay(Gold, 30.dp, 9.dp).padding(vertical = 16.dp, horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (i in 0 until p.digits) Dial(dials[i], p, i in fixed, if (p.digits == 3) 64 else 56) { by -> if (i !in fixed && phase == LockPhase.Playing) roll(i, by) }
                        }
                        Text(nudge ?: "Only numbers from the clues · no repeats", style = mono(11f, if (nudge == null) hex("6b4a0e") else Theme.red, Heavy))
                    }
                }
                // The notepad (the clue digits): tap one to cross it out once a clue rules it out.
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (n in p.keys) {
                        val out = n in crossed
                        Box(
                            Modifier.weight(1f).height(36.dp).clay(if (out) Theme.surface else hex("2a3142"), 10.dp, 3.dp, gloss = false)
                                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                                    crossed = if (out) crossed - n else crossed + n
                                    haptics.tick(0.3f)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$n", style = mono(16f, if (out) hex("4a5266") else Theme.text, Heavy))
                            if (out) Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(2.5.dp).graphicsLayer { rotationZ = -12f }.background(Theme.red.copy(alpha = 0.8f), CircleShape))
                        }
                    }
                }
                // Clues.
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Tiko's first step on the early locks, until those digits are crossed out.
                    val out = p.ruledOut
                    if (level <= 1 && phase == LockPhase.Playing && out.isNotEmpty() && !out.all { it in crossed }) {
                        TikoSays("Start here: ${out.joinToString(", ")} aren't in the code. Cross them out ✂️", com.apticks.app.tiko.TikoMood.Point, 44f)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { ClayBall(Theme.lime, 10.dp, false); Text("right digit, right place", style = ui(12f, Semibold, Theme.muted)) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { ClayBall(Sun, 10.dp, false); Text("right digit, wrong place", style = ui(12f, Semibold, Theme.muted)) }
                    }
                    for (c in p.clues) {
                        val ok = c.fits(dials)
                        Row(Modifier.fillMaxWidth().clay(Theme.surface, 16.dp, 4.dp, gloss = false).padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (g in c.guess) Box(Modifier.size(28.dp, 34.dp).clay(hex("f4f1ff"), 8.dp, 3.dp, gloss = false), contentAlignment = Alignment.Center) {
                                    Text("$g", style = display(18f, Theme.ink, Heavy))
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(c.line, style = ui(13f, Semibold, Theme.text))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(c.right) { ClayBall(Theme.lime, 11.dp, false) }
                                    repeat(c.moved) { ClayBall(Sun, 11.dp, false) }
                                    if (c.right + c.moved == 0) ClayBall(Theme.lineStrong, 11.dp, false)
                                }
                            }
                            if (tried) Box(Modifier.size(22.dp).background(if (ok) Theme.lime else Theme.red, CircleShape), contentAlignment = Alignment.Center) {
                                Text(if (ok) "✓" else "✕", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Theme.ink))
                            }
                        }
                    }
                }
                ClayButton(if (open) "OPEN! 🔓" else "UNLOCK 🔑", ::unlock, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), enabled = phase == LockPhase.Playing)
            } else Spacer(Modifier.weight(1f))
        }
        ConfettiBurst(confetti, Modifier.align(Alignment.Center).size(2.dp), count = 50, power = 1.1f)
        if (phase == LockPhase.Cleared) {
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.35, 0.6)) }
            Column(Modifier.align(Alignment.Center).graphicsLayer { val k = 0.5f + 0.5f * a.value; scaleX = k; scaleY = k; alpha = a.value.coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BurstSticker("CRACKED!", fill = Theme.lime, size = 150f)
                Text("Next: ${LockPuzzle.size(level + 1)} digits", style = display(16f, Theme.text, Heavy),
                    modifier = Modifier.background(Theme.ink.copy(alpha = 0.85f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        toast?.let { RunToast(it, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 96.dp)) }
        if (phase == LockPhase.Intro) {
            RunIntro("Crack the Lock",
                listOf("⏱" to "3 minutes. Open as many locks as you can.",
                    "🔢" to "Each clue checks a guess. Green dot: right number, right place. Yellow: right number, wrong place.",
                    "✍️" to "Tap a number under the lock to cross it out once a clue rules it out.",
                    "🚫" to "The code only uses numbers shown in the clues, never twice. Locks grow from 3 digits to 4.", "⏳" to "A wrong try costs 5 seconds.", "💡" to "2 hints for the whole run."),
                tikoLine, GameRecords.best(ctx, "lockRun")?.let { "Your best run: $it lock${if (it == 1) "" else "s"}" }, puzzle != null, ::start,
            ) { GameIcon(MiniGame.CrackLock, 96.dp, Theme.orange) }
        }
        if (phase == LockPhase.Over) {
            RunOver(cleared, tiko, tikoLine, listOf(Triple("Locks opened", "$cleared", Gold), Triple("Tiko", "$tiko", Theme.violet)),
                newBest, GameRecords.best(ctx, "lockRun")?.let { "Best run: $it lock${if (it == 1) "" else "s"}" }, ::restart, close)
        }
    }
}

// One dial: the number before, the number, the number after. Tap above or
// below to step, or swipe up to count up.
@Composable
private fun Dial(d: Int, p: LockPuzzle, locked: Boolean, width: Int, roll: (Int) -> Unit) {
    Column(
        Modifier.size(width.dp, 116.dp)
            .background(Brush.verticalGradient(listOf(hex("07090f"), hex("2a3142"), hex("394154"), hex("2a3142"), hex("07090f"))), rounded(14.dp))
            .border(if (locked) 3.dp else 2.dp, if (locked) Gold else hex("6b4a0e"), rounded(14.dp))
            .pointerInput(locked) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last = down.position
                    while (true) {
                        val e = awaitPointerEvent(); val c = e.changes.firstOrNull() ?: break
                        if (!c.pressed) break
                        last = c.position; c.consume()
                    }
                    val dy = (last.y - down.position.y) / density
                    if (abs(dy) < 8) roll(if (down.position.y / density < 58) -1 else 1) // tap the number you want
                    else roll(if (dy < 0) maxOf(1, (-dy / 26).toInt()) else -maxOf(1, (dy / 26).toInt())) // swipe up to count up
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).size(1.dp, 5.dp).background(Color.White.copy(alpha = 0.18f), CircleShape))
        Text("${p.step(d, -1)}", style = mono(16f, Theme.faint.copy(alpha = 0.7f), Bold))
        Text("$d", style = display(40f, if (locked) Gold else Theme.text, Heavy))
        Text("${p.step(d, 1)}", style = mono(16f, Theme.faint.copy(alpha = 0.7f), Bold))
    }
}
