package com.apticks.app.games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.easeIn
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rounded
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.WordSlice
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

// Word Slice: a sentence drops in as word tiles. Swipe through the words
// that add nothing (returned back, free gift, 9 pm in the night) and
// leave the rest standing. One 3-minute clock for the whole game: clean
// as many sentences as you can against Tiko. Slicing a word the sentence
// needs costs 5 seconds. The clock pauses while Tiko explains. Same game
// as iOS (Words/WordSliceView.swift).
private enum class SlicePhase { Playing, Answered, Finished }

private val Coral = hex("ff7a8a")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSliceView(close: () -> Unit) {
    val runTime = remember { RunLength.seconds(180.0) }
    val penalty = 5.0
    val ctx = rememberContext()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val shake = rememberShake()

    var round by remember { mutableStateOf(WordSlice.round()) }
    var index by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(SlicePhase.Playing) }
    val sliced = remember { mutableStateListOf<Boolean>() }
    val gone = remember { mutableStateListOf<Boolean>() }
    var bad by remember { mutableStateOf<Int?>(null) }
    var clean by remember { mutableStateOf<Boolean?>(null) }
    var timeLeft by remember { mutableDoubleStateOf(runTime) }
    var shownAt by remember { mutableStateOf(System.nanoTime()) }
    var minus by remember { mutableStateOf(false) }
    var you by remember { mutableIntStateOf(0) }
    var bot by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    var cleanCount by remember { mutableIntStateOf(0) }
    val frames = remember { mutableStateMapOf<Int, Rect>() }
    val trail = remember { mutableStateListOf<Offset>() }
    var pop by remember { mutableStateOf<Triple<Int, Offset, String>?>(null) }
    var confetti by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    var tikoLine by remember { mutableStateOf("") }
    var tease by remember { mutableStateOf<String?>(null) }
    var boardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val s = round.getOrNull(index)
    val done = phase == SlicePhase.Answered

    fun prepare(w: WordSlice) {
        sliced.clear(); sliced.addAll(w.chunks.map { false })
        gone.clear(); gone.addAll(w.chunks.map { false })
        frames.clear()
        clean = null; tease = null; pop = null; bad = null
        shownAt = System.nanoTime()
        phase = SlicePhase.Playing
    }
    LaunchedEffect(Unit) { if (sliced.isEmpty()) prepare(round[0]) }

    fun endRun() {
        if (phase == SlicePhase.Finished) return
        newBest = you > 0 && GameRecords.submit(ctx, "words", you)
        tikoLine = TikoRival.line(you, bot, listOf("Your sentences need a diet 😂✂️", "Too many words, not enough slicing 😂"))
        phase = SlicePhase.Finished
        if (you > bot) { haptics.fanfare(); confetti++ } else haptics.rumble()
    }

    fun finish(ok: Boolean) {
        val w = s ?: return
        if (phase != SlicePhase.Playing) return
        if (Math.random() < 0.7) bot += 60 * w.cut.count { it } + 20 + (0..30).random()
        clean = ok; phase = SlicePhase.Answered
    }

    var strokeHurt = remember { booleanArrayOf(false) }
    fun slice(i: Int, at: Offset) {
        val w = s ?: return
        if (phase != SlicePhase.Playing || sliced.getOrNull(i) != false) return
        if (!w.cut[i]) {
            // That word was needed. One swipe costs 5 seconds at most.
            bad = i
            scope.launch { delay(500); if (bad == i) bad = null }
            if (strokeHurt[0]) return
            strokeHurt[0] = true
            timeLeft = maxOf(0.0, timeLeft - penalty)
            minus = true
            scope.launch { delay(1100); minus = false }
            combo = 0
            tease = listOf("Hey, that word was working! 😂", "Ouch. The sentence needed that 😬", "Not that one! 🙈").random()
            haptics.error()
            scope.launch { shake.kick() }
            if (timeLeft <= 0) endRun()
            return
        }
        sliced[i] = true
        scope.launch { delay(450); if (gone.size > i) gone[i] = true }
        combo++
        bestCombo = maxOf(bestCombo, combo)
        val pts = 60 + if (combo >= 2) 10 * (combo - 1) else 0
        you += pts
        pop = Triple((0..Int.MAX_VALUE).random(), at, "+$pts")
        haptics.slam()
        if (w.cut.indices.all { !w.cut[it] || sliced[it] }) {
            you += (30 * maxOf(0.0, 1 - (System.nanoTime() - shownAt) / 1e9 / 15)).roundToInt() // speed bonus
            cleanCount++
            confetti++
            haptics.fanfare()
            scope.launch { delay(380); finish(true) }
        }
    }

    fun next() {
        if (timeLeft <= 0) { endRun(); return }
        if (index + 1 >= round.size) round = round + WordSlice.round() // the whole bank done: go round again
        index++
        prepare(round[index])
    }

    fun restart() {
        you = 0; bot = 0; timeLeft = runTime; combo = 0; bestCombo = 0; cleanCount = 0; newBest = false; minus = false
        round = WordSlice.round(); index = 0
        prepare(round[0])
    }

    // The run clock ticks while a sentence is open. At zero the run ends.
    LaunchedEffect(index, phase == SlicePhase.Playing) {
        if (phase != SlicePhase.Playing) return@LaunchedEffect
        var lastWhole = kotlin.math.ceil(timeLeft).toInt()
        while (phase == SlicePhase.Playing) {
            delay(100)
            if (phase != SlicePhase.Playing) return@LaunchedEffect
            timeLeft = maxOf(0.0, timeLeft - 0.1)
            val whole = kotlin.math.ceil(timeLeft).toInt()
            if (whole != lastWhole && whole in 1..5) haptics.tick(0.4f)
            lastWhole = whole
            if (timeLeft <= 0) { endRun(); return@LaunchedEffect }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp).shake(shake), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GameTopBar("Word Slice", close) {
                Box(contentAlignment = Alignment.TopEnd) {
                    RunClock(timeLeft, phase == SlicePhase.Playing)
                    if (minus) Text("−5s", style = mono(13f, Theme.red, Heavy), modifier = Modifier.offset(y = 20.dp))
                }
            }
            VsScoreRow(you, bot, if (tease != null) TikoMood.Giggle else TikoMood.Happy)
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (combo >= 2) "✂️ SLICE ×$combo" else "✂️ Slice the extra words", style = ui(13f, Heavy, if (combo >= 2) Theme.orange else Theme.faint))
                    Spacer(Modifier.weight(1f))
                    Text("✨ $cleanCount clean", style = ui(13f, Heavy, Theme.lime))
                }
                RunBar(timeLeft, runTime, timeLeft <= 20, phase == SlicePhase.Playing, Modifier.fillMaxWidth())
            }
            Text("Swipe through the words that add nothing", style = ui(14f, Bold, Theme.soft), modifier = Modifier.align(Alignment.CenterHorizontally))
            if (s != null && sliced.size == s.chunks.size) key(index) {
                val reveal = done && clean != true
                // The board.
                Box(
                    // The whole row listens (and Android's back swipe stays off it), so a
                    // slice can start in the margin.
                    Modifier.fillMaxWidth().systemGestureExclusion()
                        .onGloballyPositioned { boardCoords = it }
                        .pointerInput(index) {
                            val gutter = 16.dp.toPx()
                            fun local(p: Offset) = Offset(p.x - gutter, p.y)
                            fun tileAt(p: Offset): Int? {
                                val bc = boardCoords ?: return null
                                val origin = bc.boundsInRoot().topLeft
                                val root = origin + p
                                return frames.entries.firstOrNull { (i, f) -> gone.getOrNull(i) == false && f.inflate(2f).contains(root) }?.key
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (phase != SlicePhase.Playing) return@awaitEachGesture
                                strokeHurt[0] = false
                                val hit = mutableSetOf<Int>()
                                val start = down.position
                                var moved = false
                                trail.clear(); trail.add(local(start))
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull() ?: break
                                    if (!c.pressed) break
                                    val p = c.position
                                    trail.add(local(p)); while (trail.size > 10) trail.removeAt(0)
                                    if (hypot(p.x - start.x, p.y - start.y) > 8 * density) {
                                        moved = true
                                        val i = tileAt(p)
                                        if (i != null && i !in hit) { hit.add(i); slice(i, local(p)) }
                                    }
                                    c.consume()
                                }
                                if (!moved) tileAt(start)?.let { slice(it, local(start)) } // a tap slices too
                                scope.launch { delay(120); trail.clear() }
                            }
                        }
                        .padding(horizontal = 16.dp).clay(hex("1a2030"), 24.dp, 6.dp, gloss = false)
                        .heightIn(min = 210.dp),
                ) {
                    FlowRow(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        s.chunks.forEachIndexed { i, word ->
                            if (gone.getOrNull(i) != true) key(i) {
                                Box(Modifier.onGloballyPositioned { frames[i] = it.boundsInRoot() }) { Tile(word, i, s, reveal, sliced[i], bad == i) }
                            }
                        }
                    }
                    // The blade trail.
                    Canvas(Modifier.matchParentSize()) {
                        if (trail.size > 1) {
                            val path = Path().apply { moveTo(trail[0].x, trail[0].y); for (p in trail.drop(1)) lineTo(p.x, p.y) }
                            soft(path, Color.White.copy(alpha = 0.4f), 4.dp.toPx(), stroke = 12.dp.toPx())
                            drawPath(path, Color.White, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    val pp = pop
                    if (pp != null) key(pp.first) {
                        val a = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.3, 0.6)) }
                        PopText(pp.third, Modifier.offset { IntOffset((pp.second.x - 30.dp.toPx()).roundToInt(), (pp.second.y - 55.dp.toPx()).roundToInt()) }
                            .graphicsLayer { val k = 0.4f + 0.6f * a.value; scaleX = k; scaleY = k; alpha = a.value.coerceIn(0f, 1f) }, Sun, 24f)
                    }
                    if (done && clean == true) {
                        val a = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.35, 0.6)) }
                        BurstSticker("CLEAN\nCUT!", Modifier.align(Alignment.BottomEnd).padding(6.dp).graphicsLayer {
                            rotationZ = -10f; val k = 2.2f - 1.2f * a.value; scaleX = k; scaleY = k; alpha = a.value.coerceIn(0f, 1f)
                        }, Theme.lime, 120f)
                    }
                }
                // Your sentence.
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clay(hex("1d2410"), 18.dp, 4.dp, gloss = false).border(2.dp, Theme.lime, rounded(18.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("YOUR SENTENCE", style = mono(11f, Theme.lime, Heavy).copy(letterSpacing = 1.2.sp))
                    Text(s.sentence(if (reveal) s.cut else sliced.toList()), style = ui(16f, Bold, Theme.text))
                }
            }
            Spacer(Modifier.weight(1f))
            // Footer.
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val w = s
                AnimatedVisibility(w != null && (done || tease != null), enter = slideInVertically { it } + fadeIn(), exit = fadeOut()) {
                    if (w != null) Row(Modifier.fillMaxWidth().clay(Theme.surface, 18.dp, 5.dp, gloss = false).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Tiko(if (done && clean == true) TikoMood.Cheer else TikoMood.Giggle, 48f, interactive = false)
                        val cuts = w.chunks.indices.filter { w.cut[it] }.joinToString(", ") { "“${w.chunks[it]}”" }
                        Text(if (done) (if (clean == true) w.why else "Cut: $cuts. ${w.why}") else tease ?: "", style = ui(14f, Semibold, Theme.text), modifier = Modifier.weight(1f))
                    }
                }
                if (done) ClayButton(if (timeLeft <= 0) "SEE RESULTS" else "NEXT →", ::next)
                else if (phase == SlicePhase.Playing) {
                    // Stuck? Show the answer and move on (no points for it).
                    ClayButton("Skip →", { combo = 0; finish(false) }, color = Theme.raised, foreground = Theme.soft, height = 44.dp, fullWidth = false, size = 15f)
                }
            }
        }
        ConfettiBurst(confetti, Modifier.align(Alignment.Center).size(2.dp), count = 40)
        if (phase == SlicePhase.Finished) {
            RunOver(you, bot, tikoLine,
                listOf(Triple("You", "$you", Theme.lime), Triple("Tiko", "$bot", Theme.violet), Triple("Clean", "$cleanCount", Sun)),
                newBest, "Best ever: ${GameRecords.best(ctx, "words") ?: you} · best combo ×$bestCombo", ::restart, close)
        }
    }
}

@Composable
private fun Tile(word: String, i: Int, s: WordSlice, reveal: Boolean, cut: Boolean, isBad: Boolean) {
    val color = if (cut) Coral else if (isBad) Theme.red else if (reveal && s.cut[i]) hex("5a2a36") else hex("2a3142")
    val shake = rememberShake()
    LaunchedEffect(isBad) { if (isBad) shake.kick() }
    val tile = @Composable { m: Modifier ->
        Box(m.clay(color, 14.dp, 5.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(word, style = ui(17f, Heavy, if (cut) Theme.ink else Theme.text).copy(textDecoration = if (reveal && s.cut[i]) TextDecoration.Underline else null), maxLines = 1, softWrap = false)
        }
    }
    if (cut) {
        // The halves fly apart and fall.
        val go = remember { Animatable(0f) }
        LaunchedEffect(Unit) { go.animateTo(1f, easeIn(0.5)) }
        Box {
            tile(Modifier.graphicsLayer { alpha = 0f })
            for (left in listOf(true, false)) tile(Modifier.matchParentSizeSafe().graphicsLayer {
                val v = go.value
                rotationZ = v * (if (left) -30f else 26f)
                translationX = v * (if (left) -22f else 22f) * density
                translationY = v * (if (left) 70f else 80f) * density
                alpha = 1f - v
            }.drawWithContent {
                val w = size.width; val h = size.height
                val top = w * 0.58f; val bottom = w * 0.42f; val pad = 20.dp.toPx()
                val p = Path().apply {
                    if (left) { moveTo(-pad, -pad); lineTo(top, -pad); lineTo(bottom, h + pad); lineTo(-pad, h + pad) }
                    else { moveTo(top, -pad); lineTo(w + pad, -pad); lineTo(w + pad, h + pad); lineTo(bottom, h + pad) }
                    close()
                }
                clipPath(p) { this@drawWithContent.drawContent() }
            })
        }
    } else tile(Modifier.shake(shake))
}

// Tiles overlap the hidden copy exactly.
private fun Modifier.matchParentSizeSafe() = this
