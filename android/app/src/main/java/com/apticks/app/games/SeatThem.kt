package com.apticks.app.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.SeatPuzzle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Seat Them: a 2-minute run of round-table puzzles. Tables grow from 4
// friends to 10 and the clues get trickier each time. Drag friends (or
// tap one, then a seat) until every clue turns green. Clues check
// themselves live; holding someone seated shows their left and right
// seats, facing the centre. One hint per run, and Tiko's score to beat.
// Same game as iOS (Seat/SeatThemView.swift).
private enum class SeatPhase { Intro, Playing, Cleared, Over }

private val SeatSizes = listOf(4, 5, 6, 7, 8, 9, 10)
private fun seatSize(round: Int) = SeatSizes[minOf(round, SeatSizes.size - 1)]
val PersonColors = listOf(Theme.lime, Theme.violet, Theme.orange, Theme.cyan, hex("ff8ad1"), hex("ffd66b"), hex("6ea8ff"), hex("7ef0b5"), hex("e2b6ff"), hex("d9b38c"))

private suspend fun generateSeat(round: Int) = withContext(Dispatchers.Default) { SeatPuzzle.make(seatSize(round), round) }

@Composable
fun SeatThemView(close: () -> Unit) {
    val runTime = remember { RunLength.seconds(120.0) }
    val ctx = rememberContext()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(SeatPhase.Intro) }
    var round by remember { mutableIntStateOf(0) }
    var puzzle by remember { mutableStateOf<SeatPuzzle?>(null) }
    var upcoming by remember { mutableStateOf<SeatPuzzle?>(null) }
    var seatOf by remember { mutableStateOf<List<Int?>>(emptyList()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var drag by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    var hover by remember { mutableStateOf<Int?>(null) }
    var runStart by remember { mutableStateOf(System.nanoTime()) }
    var now by remember { mutableStateOf(System.nanoTime()) }
    var hints by remember { mutableIntStateOf(1) }
    var cleared by remember { mutableIntStateOf(0) }
    var biggest by remember { mutableIntStateOf(0) }
    var confetti by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    var tiko by remember { mutableIntStateOf(3) }
    var tikoLine by remember { mutableStateOf("") }
    var toast by remember { mutableStateOf<String?>(null) }
    var prepared by remember { mutableIntStateOf(0) }

    val p = puzzle
    val n = p?.seats ?: seatSize(round)
    val statuses = p?.clues?.map { it.check(seatOf, n) } ?: emptyList()
    fun left() = maxOf(0.0, runTime - (now - runStart) / 1e9)

    // Clue checks buzz as they flip.
    var lastStatuses by remember { mutableStateOf<List<Boolean?>>(emptyList()) }
    LaunchedEffect(statuses) {
        val old = lastStatuses
        if (phase == SeatPhase.Playing && old.size == statuses.size) {
            if (old.zip(statuses).any { (a, b) -> a != false && b == false }) haptics.warning()
            else if (old.zip(statuses).any { (a, b) -> a != true && b == true }) haptics.tick(0.7f)
        }
        lastStatuses = statuses
    }

    LaunchedEffect(prepared) {
        if (puzzle != null) return@LaunchedEffect
        tiko = TikoRival.target(ctx, "seatRun", 3)
        tikoLine = "I cleared $tiko tables. Beat that! 😎"
        val first = generateSeat(round)
        puzzle = first
        seatOf = List(first.seats) { null }
        upcoming = generateSeat(round + 1)
    }

    fun endRun() {
        if (phase == SeatPhase.Over) return
        newBest = GameRecords.submit(ctx, "seatRun", cleared) && cleared > 0
        tikoLine = TikoRival.line(cleared, tiko, listOf("Even the chairs were confused 🪑😂", "Seating is hard. For you 😂"))
        phase = SeatPhase.Over
        if (cleared > tiko) { haptics.fanfare(); confetti++ } else haptics.rumble()
    }

    fun checkSolved() {
        val pz = puzzle ?: return
        if (!pz.solved(seatOf)) return
        cleared++
        biggest = maxOf(biggest, pz.seats)
        if (cleared == tiko + 1) {
            toast = "You passed Tiko! 😤"
            scope.launch { delay(1800); toast = null }
        }
        confetti++
        haptics.slam()
        phase = SeatPhase.Cleared
        scope.launch {
            delay(850)
            val nextRound = round + 1
            val u = upcoming
            val next = if (u != null && u.seats == seatSize(nextRound)) u else generateSeat(nextRound)
            upcoming = null
            if (phase != SeatPhase.Cleared) return@launch
            if (left() <= 0) { endRun(); return@launch }
            round = nextRound
            puzzle = next
            seatOf = List(next.seats) { null }
            selected = null
            phase = SeatPhase.Playing
            upcoming = generateSeat(nextRound + 1)
        }
    }

    fun seat(person: Int, s: Int) {
        val next = seatOf.toMutableList()
        val from = next[person]
        val other = next.indexOfFirst { it == s }
        if (other >= 0 && other != person) next[other] = from // swap, or back to the tray
        next[person] = s
        seatOf = next
        selected = null
        haptics.tick(0.85f)
        checkSolved()
    }
    fun unseat(person: Int) {
        seatOf = seatOf.toMutableList().also { it[person] = null }
        selected = null
        haptics.tick(0.4f)
    }
    fun hint() {
        val pz = puzzle ?: return
        if (phase != SeatPhase.Playing || hints <= 0) return
        fun solSeat(person: Int) = pz.solution.indexOf(person)
        // Line the answer up with someone already seated, if anyone is.
        val anchor = (0 until n).firstOrNull { seatOf[it] != null }
        val rot = anchor?.let { (seatOf[it]!! - solSeat(it) + n) % n } ?: 0
        fun want(person: Int) = (solSeat(person) + rot) % n
        val person = (0 until n).firstOrNull { seatOf[it] != want(it) } ?: return
        val next = seatOf.toMutableList()
        val other = next.indexOfFirst { it == want(person) }
        if (other >= 0) next[other] = null
        next[person] = want(person)
        seatOf = next; selected = null
        hints--
        haptics.tick(0.7f)
        checkSolved()
    }
    fun start() {
        val pz = puzzle ?: return
        seatOf = List(pz.seats) { null }
        runStart = System.nanoTime(); now = runStart
        haptics.slam()
        phase = SeatPhase.Playing
    }
    fun restart() {
        round = 0; cleared = 0; biggest = 0; hints = 1; newBest = false; toast = null
        puzzle = null; upcoming = null; selected = null
        phase = SeatPhase.Intro
        prepared++
    }

    // The run clock.
    LaunchedEffect(phase == SeatPhase.Playing || phase == SeatPhase.Cleared) {
        var lastWarn = -1
        while (phase == SeatPhase.Playing || phase == SeatPhase.Cleared) {
            delay(200)
            now = System.nanoTime()
            val l = left()
            val whole = kotlin.math.ceil(l).toInt()
            if (whole in 1..10 && whole != lastWarn) { lastWarn = whole; haptics.tick(0.45f) }
            if (l <= 0 && phase == SeatPhase.Playing) { endRun(); return@LaunchedEffect }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GameTopBar("Seat Them", close) {
                RunClock(if (phase == SeatPhase.Intro) runTime else if (phase == SeatPhase.Over) 0.0 else left(), phase == SeatPhase.Playing)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TABLE ${round + 1}", style = mono(12f, Theme.ink, Heavy), modifier = Modifier.clay(Theme.lime, 8.dp, 3.dp, gloss = false).padding(horizontal = 8.dp, vertical = 4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("$n FRIENDS", style = mono(10f, Theme.faint).copy(letterSpacing = 1.sp))
                    Text("CLEARED $cleared", style = mono(11f, Theme.text, Heavy))
                }
                RivalChip(tiko, cleared)
                Spacer(Modifier.weight(1f))
                ClayButton(if (hints > 0) "💡 Hint" else "No hints", ::hint, color = Theme.raised, foreground = if (hints > 0) Sun else Theme.faint,
                    radius = 12.dp, height = 34.dp, fullWidth = false, size = 13f, enabled = hints > 0 && phase == SeatPhase.Playing)
            }
            if (p != null) key(round) {
                // Clues.
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clay(Theme.surface, 18.dp, 5.dp, gloss = false)
                        .heightIn(max = if (n >= 8) 230.dp else 190.dp).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    p.clues.forEachIndexed { i, clue ->
                        val st = statuses.getOrNull(i)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            val sc by animateFloatAsState(if (st == null) 1f else 1.1f, swiftSpring(0.3, 0.45), label = "mark")
                            Box(Modifier.size(20.dp).graphicsLayer { scaleX = sc; scaleY = sc }
                                .background(if (st == true) Theme.lime else if (st == false) Theme.red else Color.Transparent, CircleShape)
                                .border(1.5.dp, if (st == true) Theme.lime else if (st == false) Theme.red else Theme.lineStrong, CircleShape), contentAlignment = Alignment.Center) {
                                if (st != null) Text(if (st) "✓" else "✕", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Black, color = Theme.ink))
                            }
                            val text = clue.text(p.people)
                            Text(buildAnnotatedString {
                                text.split(" ").forEachIndexed { k, word ->
                                    val piece = (if (k == 0) "" else " ") + word
                                    val core = word.trim('.', ',')
                                    val person = p.people.firstOrNull { it.name == core }
                                    if (person != null) withStyle(SpanStyle(color = PersonColors[person.id % PersonColors.size], fontWeight = FontWeight.Bold)) { append(piece) } else append(piece)
                                }
                            }, style = ui(if (n >= 8) 13f else 14f, Semibold, if (st == true) Theme.muted else Theme.text))
                        }
                    }
                }
                SeatBoard(p, n, seatOf, selected, drag, hover, phase == SeatPhase.Playing, Modifier.weight(1f),
                    onDrag = { k, pt, hv -> if (drag == null) { haptics.tick(0.6f); selected = null }; drag = k to pt; if (hv != hover) { hover = hv; if (hv != null) haptics.tick(0.3f) } },
                    onDrop = { k, pt, tableH ->
                        val s = hover
                        drag = null; hover = null
                        if (s != null) seat(k, s) else if (pt.y > tableH - 10 && seatOf[k] != null) unseat(k) else haptics.tick(0.25f)
                    },
                    onTapPerson = { k ->
                        val sel = selected; val s = seatOf[k]
                        if (sel != null && sel != k && s != null) seat(sel, s)
                        else { selected = if (selected == k) null else k; haptics.tick(0.5f) }
                    },
                    onTapSeat = { s -> selected?.let { seat(it, s) } },
                    onTapTray = { val sel = selected; if (sel != null && seatOf[sel] != null) unseat(sel) },
                )
            } else Spacer(Modifier.weight(1f))
        }
        ConfettiBurst(confetti, Modifier.align(Alignment.Center).size(2.dp), count = 50, power = 1.1f)
        if (phase == SeatPhase.Cleared) {
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.35, 0.6)) }
            Column(Modifier.align(Alignment.Center).graphicsLayer { val k = 0.5f + 0.5f * a.value; scaleX = k; scaleY = k; alpha = a.value.coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BurstSticker("TABLE\nCLEARED!", fill = Theme.lime, size = 150f)
                Text("Next: ${seatSize(round + 1)} friends", style = display(16f, Theme.text, Heavy),
                    modifier = Modifier.background(Theme.ink.copy(alpha = 0.85f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        toast?.let { RunToast(it, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 96.dp)) }
        if (phase == SeatPhase.Intro) {
            RunIntro("Seat Them",
                listOf("⏱" to "2 minutes. Clear as many tables as you can.", "👥" to "Starts with 4 friends, grows to 10.",
                    "🧩" to "Every table's clues get trickier.", "💡" to "Just 1 hint for the whole run.", "↺" to "Facing the centre, your right is anticlockwise."),
                tikoLine, GameRecords.best(ctx, "seatRun")?.let { "Your best run: $it table${if (it == 1) "" else "s"}" }, puzzle != null, ::start,
            ) { GameIcon(MiniGame.SeatThem, 96.dp, Theme.violet) }
        }
        if (phase == SeatPhase.Over) {
            RunOver(cleared, tiko, tikoLine,
                listOf(Triple("Tables cleared", "$cleared", Theme.lime), Triple("Tiko", "$tiko", Theme.violet), Triple("Biggest", if (biggest > 0) "$biggest" else "–", Theme.cyan)),
                newBest, GameRecords.best(ctx, "seatRun")?.let { "Best run: $it table${if (it == 1) "" else "s"}" }, ::restart, close)
        }
    }
}

@Composable
private fun SeatBoard(
    p: SeatPuzzle, n: Int, seatOf: List<Int?>, selected: Int?, drag: Pair<Int, Offset>?, hover: Int?, playing: Boolean, modifier: Modifier,
    onDrag: (Int, Offset, Int?) -> Unit, onDrop: (Int, Offset, Float) -> Unit, onTapPerson: (Int) -> Unit, onTapSeat: (Int) -> Unit, onTapTray: () -> Unit,
) {
    val token = if (n <= 6) 50f else if (n <= 8) 42f else 36f
    val perRow = if (n <= 6) n else (n + 1) / 2
    val trayH = if (n <= 6) 104f else 150f
    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        val w = maxWidth.value; val h = maxHeight.value
        val d = LocalDensity.current.density
        val tableH = h - trayH
        val center = Offset(w / 2, tableH / 2 + 4)
        val ring = min(w * 0.38f, tableH * 0.42f)
        val table = ring - token * 0.95f
        fun seatPoint(s: Int): Offset {
            // Seat 0 at the top, numbered clockwise.
            val a = -PI / 2 + s.toDouble() / n * 2 * PI
            return Offset(center.x + cos(a).toFloat() * ring, center.y + sin(a).toFloat() * ring)
        }
        fun place(person: Int): Offset {
            seatOf[person]?.let { val pt = seatPoint(it); return Offset(pt.x, pt.y + 9) } // the name hangs under the circle
            val row = person / perRow; val col = person % perRow
            val inRow = minOf(perRow, n - row * perRow)
            val slot = (w - 40) / perRow
            val x0 = 20 + (w - 40 - slot * inRow) / 2
            return Offset(x0 + slot * (col + 0.5f), tableH + if (n <= 6) trayH / 2 - 4 else 38 + row * 66f)
        }
        // "L" / "R" on the seats beside whoever you're holding, as they'd see it facing the centre.
        fun sideTag(s: Int): String? {
            if (!playing) return null
            val who = drag?.first ?: selected ?: return null
            val mine = seatOf[who] ?: return null
            return if (s == (mine + n - 1) % n) "R" else if (s == (mine + 1) % n) "L" else null
        }
        @Composable fun at(c: Offset, size: Float, content: @Composable () -> Unit) =
            Box(Modifier.offset { IntOffset(((c.x - size / 2) * d).roundToInt(), ((c.y - size / 2) * d).roundToInt()) }.size(size.dp), contentAlignment = Alignment.Center) { content() }

        // The table.
        val wood = hex("b9773f")
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(center.x * d, center.y * d); val r = table * d
            soft(ovalPath(androidx.compose.ui.geometry.Rect(c + Offset(0f, 9 * d + 14 * d), r)), Color.Black.copy(alpha = 0.45f), 14 * d)
            drawCircle(wood.darker, r, c + Offset(0f, 9 * d))
            drawCircle(Brush.radialGradient(listOf(wood.mix(Color.White, 0.32), wood, wood.mix(Color.Black, 0.22)), Offset(c.x - r + 2 * r * 0.4f, c.y - r + 2 * r * 0.3f), r * 1.2f), r, c)
            drawCircle(Color.White.copy(alpha = 0.18f), r * 0.84f, c, style = Stroke(2 * d))
            val circle = ovalPath(androidx.compose.ui.geometry.Rect(c, r))
            clipPath(circle) { soft(circle, Color.Black.copy(alpha = 0.25f), 4 * d, stroke = 6 * d) }
            // Seats.
            for (s in 0 until n) {
                val pt = seatPoint(s); val sc = Offset(pt.x * d, pt.y * d)
                val lit = hover == s
                val rr = (token + 8) / 2 * d * (if (lit || selected != null) 1.06f else 1f)
                drawCircle(Brush.radialGradient(listOf(Theme.ink.copy(alpha = 0.85f), if (lit) Theme.lime.copy(alpha = 0.3f) else Theme.surface), Offset(sc.x, sc.y - rr + 2 * rr * 0.35f), token * 0.7f * d), rr, sc)
                drawCircle(if (lit) Theme.lime else Color.White.copy(alpha = 0.08f), rr - (if (lit) 1.5f else 0.75f) * d, sc, style = Stroke((if (lit) 3f else 1.5f) * d))
            }
            // The tray.
            val tl = Offset(16 * d, (tableH + 6) * d)
            val sz = androidx.compose.ui.geometry.Size((w - 32) * d, (trayH - 12) * d)
            translate(tl.x, tl.y) {
                drawPath(continuousPath(sz, 20 * d), Theme.surface)
                drawPath(continuousPath(androidx.compose.ui.geometry.Size(sz.width - 1.5f * d, sz.height - 1.5f * d), 20 * d, Offset(0.75f * d, 0.75f * d)), Theme.line,
                    style = Stroke(1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 5 * d))))
            }
        }
        at(center, 120f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("☕️ 🍪", style = TextStyle(fontSize = (if (n >= 8) 18 else 22).sp))
                Text("FACING\nCENTRE", style = mono(10f, hex("f3d9bd"), Heavy).copy(textAlign = TextAlign.Center))
            }
        }
        for (s in 0 until n) sideTag(s)?.let { tag ->
            val pt = seatPoint(s)
            at(Offset(pt.x + (pt.x - center.x) * 0.36f, pt.y + (pt.y - center.y) * 0.36f), 22f) {
                Box(Modifier.size(22.dp).background(Sun, CircleShape).border(2.dp, Theme.ink, CircleShape), contentAlignment = Alignment.Center) {
                    Text(tag, style = display(11f, Theme.ink, Heavy))
                }
            }
        }
        if (seatOf.all { it != null } && playing) at(Offset(w / 2, tableH + trayH / 2), 300f) {
            Text("Everyone's seated. Fix the red clues.", style = ui(13f, Semibold, Theme.muted))
        }
        // People.
        for (person in p.people) key(person.id) {
            val dragging = drag?.first == person.id
            val target = if (dragging) drag!!.second else place(person.id)
            val pos = remember { Animatable(target, Offset.VectorConverter) }
            LaunchedEffect(target, dragging) { if (dragging) pos.snapTo(target) else pos.animateTo(target, swiftSpring(0.38, 0.68)) }
            val scale by animateFloatAsState(if (dragging) 1.18f else if (selected == person.id) 1.12f else 1f, swiftSpring(0.25, 0.6), label = "person")
            val color = PersonColors[person.id % PersonColors.size]
            Column(
                Modifier.offset { IntOffset(((pos.value.x - (token + 16) / 2) * d).roundToInt(), ((pos.value.y - (token + 24) / 2) * d).roundToInt()) }
                    .size((token + 16).dp, (token + 24).dp).graphicsLayer { scaleX = scale; scaleY = scale },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(Modifier.size(token.dp).then(if (selected == person.id) Modifier.padding(0.dp).border(3.dp, Theme.text, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                    ClayBall(color, token.dp)
                    Text(person.initial, style = display(token * 0.4f, Theme.ink.copy(alpha = 0.85f), Heavy), modifier = Modifier.offset(y = (token * 0.04f).dp))
                }
                Text(person.name, style = ui(if (n >= 8) 9.5f else 11f, Heavy, Theme.text), maxLines = 1, softWrap = false,
                    modifier = Modifier.background(Theme.ink.copy(alpha = 0.75f), RoundedCornerShape(50)).padding(horizontal = 5.dp, vertical = 1.dp))
            }
        }
        // One gesture layer: drag a friend, or tap a friend, a seat or the tray.
        Box(Modifier.fillMaxSize().systemGestureExclusion().pointerInput(p, seatOf, playing, n) {
            fun personAt(pt: Offset) = p.people.lastOrNull { val c = place(it.id); kotlin.math.abs(pt.x - c.x) <= (token + 16) / 2 && kotlin.math.abs(pt.y - c.y) <= (token + 24) / 2 }?.id
            fun seatAt(pt: Offset) = (0 until n).firstOrNull { hypot(pt.x - seatPoint(it).x, pt.y - seatPoint(it).y) <= (token + 8) / 2 }
            fun nearSeat(pt: Offset): Int? {
                val near = (0 until n).minByOrNull { hypot(seatPoint(it).x - pt.x, seatPoint(it).y - pt.y) } ?: return null
                return near.takeIf { hypot(seatPoint(it).x - pt.x, seatPoint(it).y - pt.y) < token + 2 }
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = down.position / d
                val k = personAt(start)
                var dragging = false
                var last = start
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull() ?: break
                    if (!c.pressed) break
                    last = c.position / d
                    if (k != null && playing && (dragging || (last - start).getDistance() > 6)) {
                        dragging = true
                        onDrag(k, Offset(last.x, last.y - 18), nearSeat(last))
                        c.consume()
                    }
                }
                if (dragging && k != null) onDrop(k, last, tableH)
                else if (playing) {
                    val person = personAt(start)
                    val seat = seatAt(start)
                    when {
                        person != null -> onTapPerson(person)
                        seat != null -> onTapSeat(seat)
                        start.y > tableH -> onTapTray()
                    }
                }
            }
        })
    }
}
