package com.apticks.app.games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.easeIn
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.games.logic.DartBot
import com.apticks.app.games.logic.DartHit
import com.apticks.app.games.logic.DartQuestion
import com.apticks.app.games.logic.DartQuestions
import com.apticks.app.games.logic.dartStep
import com.apticks.app.games.logic.snapAim
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

// Dart Range: estimate the answer by throwing a dart at a number line.
// One 5-minute clock: throw at as many questions as you can against Tiko,
// whose dart shows as a ghost. Tiko teases you when its dart lands closer,
// and at the end if it wins. The clock only runs while you aim. Same game
// as iOS (GamesFeature/Dart/DartRangeView.swift).
private enum class DartPhase { Aiming, Flying, Landed, Finished }

@Composable
fun DartRangeView(close: () -> Unit) {
    val runTime = remember { RunLength.seconds(300.0) }
    val ctx = rememberContext()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val shake = rememberShake()

    var questions by remember { mutableStateOf(DartQuestions.round()) }
    var index by remember { mutableIntStateOf(0) }
    var aim by remember { mutableDoubleStateOf(0.5) }
    var phase by remember { mutableStateOf(DartPhase.Aiming) }
    var timeLeft by remember { mutableDoubleStateOf(runTime) }
    var aimedAt by remember { mutableStateOf(0L) }
    var you by remember { mutableIntStateOf(0) }
    var bot by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    var bulls by remember { mutableIntStateOf(0) }
    var hit by remember { mutableStateOf<DartHit?>(null) }
    var gained by remember { mutableIntStateOf(0) }
    var botGuess by remember { mutableDoubleStateOf(0.0) }
    val flight = remember { Animatable(0f) }
    var confetti by remember { mutableIntStateOf(0) }
    var lastStep by remember { mutableIntStateOf(-1) }
    var newBest by remember { mutableStateOf(false) }
    val pointsRise = remember { Animatable(0f) }
    var tikoCloser by remember { mutableStateOf(false) }
    var tikoLine by remember { mutableStateOf("") }

    val q: DartQuestion = questions[index]
    fun format(v: Double) = if (q.lineMax >= 100 || Math.rint(v) == v) v.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    fun endRun() {
        if (phase == DartPhase.Finished) return
        newBest = you > 0 && GameRecords.submit(ctx, "dart", you)
        tikoLine = TikoRival.line(you, bot, listOf("My ghost dart says hi 👻🎯", "Maybe estimate before you throw? 😂"))
        phase = DartPhase.Finished
        if (you > bot) { haptics.fanfare(); confetti++ } else haptics.rumble()
    }

    fun land() {
        val guess = aim * q.lineMax
        val h = DartHit.of(guess - q.answer, q.lineMax)
        combo = if (h.keepsCombo) combo + 1 else 0
        bestCombo = maxOf(bestCombo, combo)
        if (h == DartHit.Bullseye) bulls++
        // Speed bonus: up to 30 for a quick throw, gone after 12 s.
        val took = (System.nanoTime() - aimedAt) / 1e9
        val speed = if (h == DartHit.Miss) 0 else (30 * maxOf(0.0, 1 - took / 12)).roundToInt()
        gained = h.points + speed + (if (combo >= 2) 10 * (combo - 1) else 0)
        botGuess = DartBot.guess(q)
        val bh = DartHit.of(botGuess - q.answer, q.lineMax)
        tikoCloser = abs(botGuess - q.answer) < abs(guess - q.answer) && h != DartHit.Bullseye
        hit = h
        phase = DartPhase.Landed
        you += gained
        bot += bh.points + if (bh == DartHit.Miss) 0 else (5..22).random()
        scope.launch { pointsRise.snapTo(0f); delay(150); pointsRise.animateTo(1f, easeOut(0.6)) }
        scope.launch { shake.kick() }
        when (h) {
            DartHit.Bullseye -> { haptics.slam(); confetti++ }
            DartHit.Great -> haptics.slam()
            DartHit.Good, DartHit.Close -> haptics.thud()
            DartHit.Miss -> haptics.tick(0.35f)
        }
    }

    fun throwDart() {
        if (phase != DartPhase.Aiming) return
        phase = DartPhase.Flying
        haptics.tick(0.5f)
        scope.launch {
            flight.snapTo(0f)
            delay(30)
            flight.animateTo(1f, easeIn(0.42))
            land()
        }
    }

    fun next() {
        if (timeLeft <= 0) { endRun(); return }
        if (index + 2 >= questions.size) questions = questions + DartQuestions.more(questions)
        hit = null; tikoCloser = false; aim = 0.5
        index++
        phase = DartPhase.Aiming
        scope.launch { flight.snapTo(0f) }
    }

    fun restart() {
        questions = DartQuestions.round()
        index = 0; you = 0; bot = 0; combo = 0; bestCombo = 0; bulls = 0; timeLeft = runTime
        hit = null; aim = 0.5; newBest = false; tikoCloser = false
        phase = DartPhase.Aiming
        scope.launch { flight.snapTo(0f) }
    }

    // The run clock ticks only while you aim. At zero the run ends.
    LaunchedEffect(index, phase == DartPhase.Aiming) {
        if (phase != DartPhase.Aiming) return@LaunchedEffect
        aimedAt = System.nanoTime()
        var lastWhole = kotlin.math.ceil(timeLeft).toInt()
        while (phase == DartPhase.Aiming) {
            delay(100)
            if (phase != DartPhase.Aiming) return@LaunchedEffect
            timeLeft = maxOf(0.0, timeLeft - 0.1)
            val whole = kotlin.math.ceil(timeLeft).toInt()
            if (whole != lastWhole && whole in 1..5) haptics.tick(0.4f)
            lastWhole = whole
            if (timeLeft <= 0) { endRun(); return@LaunchedEffect }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp).shake(shake, amount = if (hit == DartHit.Miss) 0.5f else 1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GameTopBar("Dart Range", close) { RunClock(timeLeft, phase == DartPhase.Aiming) }
            VsScoreRow(you, bot, if (tikoCloser && phase == DartPhase.Landed) TikoMood.Giggle else TikoMood.Happy)
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (combo >= 2) "🔥 COMBO ×$combo" else "🎯 Aim close", style = ui(13f, Heavy, if (combo >= 2) Theme.orange else Theme.faint))
                Spacer(Modifier.weight(1f))
                Text("Bull's eyes $bulls", style = ui(13f, Heavy, Sun))
            }
            // The question.
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clay(Theme.raised, 20.dp, 5.dp, gloss = false).padding(vertical = 16.dp, horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(q.prompt, style = display(if (q.prompt.length > 18) 22f else 34f, Theme.text, Heavy).copy(textAlign = TextAlign.Center), maxLines = 2)
                RunBar(timeLeft, runTime, timeLeft <= 30, phase == DartPhase.Aiming, Modifier.width(220.dp))
            }
            // The range.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp)) {
                val d = LocalDensity.current
                val w = with(d) { maxWidth.toPx() }; val hgt = with(d) { maxHeight.toPx() }
                val pad = with(d) { 26.dp.toPx() }
                val boardY = hgt * 0.58f
                fun x(f: Double) = pad + f.toFloat() * (w - pad * 2)
                val tx = x(aim)
                @Composable fun at(px: Float, py: Float, width: Int, content: @Composable () -> Unit) = Box(
                    Modifier.offset { IntOffset((px - width.dp.toPx() / 2).roundToInt(), py.roundToInt()) }.width(width.dp), contentAlignment = Alignment.TopCenter,
                ) { content() }

                Box(Modifier.fillMaxSize().systemGestureExclusion().pointerInput(index) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun move(px: Float) {
                            if (phase != DartPhase.Aiming) return
                            val f = snapAim(((px - pad) / (w - pad * 2)).coerceIn(0f, 1f).toDouble(), q.lineMax)
                            aim = f
                            val step = (f * 40).toInt()
                            if (step != lastStep) { lastStep = step; haptics.tick(if (step % 10 == 0) 0.55f else 0.22f) }
                        }
                        move(down.position.x)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull() ?: break
                            if (!c.pressed) break
                            move(c.position.x); c.consume()
                        }
                    }
                }) {
                    Canvas(Modifier.fillMaxSize()) {
                        // Aim line while aiming.
                        if (phase == DartPhase.Aiming) drawLine(Theme.lime.copy(alpha = 0.7f), Offset(tx, 30.dp.toPx()), Offset(tx, boardY), 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 7.dp.toPx())))
                        // The plank.
                        val plankTl = Offset(6.dp.toPx(), boardY)
                        val plank = Size(w - 12.dp.toPx(), 40.dp.toPx())
                        translate(plankTl.x, plankTl.y) {
                            drawClayAt(hex("d39558"), plank, 14.dp.toPx(), 7.dp.toPx())
                            for (i in 0 until 6) if (i % 2 == 0) drawRect(Color.White.copy(alpha = 0.06f), Offset(plank.width / 6 * i, 0f), Size(plank.width / 6, plank.height))
                        }
                        for (i in 0..20) {
                            val big = i % 5 == 0
                            val px = x(i / 20.0)
                            val hh = (if (big) 30 else 14).dp.toPx()
                            val cy = boardY + (if (big) 20 else 13).dp.toPx()
                            drawRect(Theme.ink.copy(alpha = if (big) 0.55f else 0.25f), Offset(px - (if (big) 1.5f else 1f).dp.toPx(), cy - hh / 2), Size((if (big) 3 else 2).dp.toPx(), hh))
                        }
                        if (phase == DartPhase.Landed || phase == DartPhase.Finished) {
                            val ax = x(q.answer / q.lineMax)
                            val zw = maxOf(6.dp.toPx(), (w - pad * 2) * 0.03f)
                            drawRect(Theme.lime.copy(alpha = 0.45f), Offset(ax - zw / 2, boardY), Size(zw, 40.dp.toPx()))
                        }
                    }
                    // Quarter marks only when they're whole numbers (no "62.5").
                    val stepBy = if (q.lineMax % 4 == 0.0) 1 else 2
                    for (i in 0..4 step stepBy) at(x(i / 4.0), boardY + with(d) { 48.dp.toPx() }, 80) {
                        Text(format(q.lineMax * i / 4), style = mono(12f, Theme.muted, com.apticks.app.design.Bold), maxLines = 1)
                    }
                    if (phase == DartPhase.Aiming) at(tx.coerceIn(with(d) { 50.dp.toPx() }, w - with(d) { 50.dp.toPx() }), 0f, 140) {
                        Text("≈ " + format(aim * q.lineMax) + (if (q.unit == "km") " km" else ""), style = mono(15f, Theme.ink, Heavy), maxLines = 1,
                            modifier = Modifier.clay(Theme.lime, 10.dp, 3.dp, gloss = false).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                    if (phase == DartPhase.Landed || phase == DartPhase.Finished) {
                        val ax = x(q.answer / q.lineMax)
                        at(ax.coerceIn(with(d) { 50.dp.toPx() }, w - with(d) { 50.dp.toPx() }), boardY + with(d) { 72.dp.toPx() }, 140) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("exact " + format(q.answer), style = mono(12f, Theme.ink, Heavy), maxLines = 1,
                                    modifier = Modifier.clay(Sun, 8.dp, 0.dp, gloss = false).padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        // Tiko's ghost dart.
                        val gx = x(botGuess / q.lineMax)
                        at(gx, boardY - with(d) { 60.dp.toPx() }, 20) {
                            DartShape(Theme.violet, Modifier.size(20.dp, 64.dp).graphicsLayer { alpha = 0.5f; rotationZ = 14f; transformOrigin = TransformOrigin(0.5f, 1f) })
                        }
                        at((gx + with(d) { 10.dp.toPx() }).coerceIn(with(d) { 50.dp.toPx() }, w - with(d) { 50.dp.toPx() }), boardY - with(d) { 78.dp.toPx() }, 60) {
                            Text("Tiko", style = mono(10f, Theme.violet, Heavy))
                        }
                    }
                    // Your dart: hovering over the aim, then thrown from below and stuck.
                    val dartW = with(d) { 24.dp.toPx() }; val dartH = with(d) { 76.dp.toPx() }
                    if (phase == DartPhase.Aiming) {
                        at(tx, boardY - with(d) { 78.dp.toPx() } - dartH / 2, 24) { DartShape(Theme.lime, Modifier.size(24.dp, 76.dp).graphicsLayer { alpha = 0.85f }) }
                    } else {
                        val endY = boardY - with(d) { 34.dp.toPx() } - dartH / 2
                        val from = Offset(w * 0.12f - tx, hgt + with(d) { 40.dp.toPx() } - boardY)
                        val peak = Offset((w * 0.12f - tx) / 2, -hgt * 0.55f)
                        at(tx, endY, 24) {
                            DartShape(Theme.lime, Modifier.size(24.dp, 76.dp).graphicsLayer {
                                val t = flight.value; val u = 1 - t
                                translationX = u * u * from.x + 2 * u * t * peak.x
                                translationY = u * u * from.y + 2 * u * t * peak.y
                                val dx = 2 * u * (peak.x - from.x) + 2 * t * (0 - peak.x)
                                val dy = 2 * u * (peak.y - from.y) + 2 * t * (0 - peak.y)
                                val angle = atan2(dy, dx) - PI.toFloat() / 2
                                val lean = if (t >= 1f) 0.28f else angle
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                rotationZ = if (t == 0f) 0f else lean * 180f / PI.toFloat()
                            })
                        }
                    }
                    // Result sticker and points.
                    val h = hit
                    if (h != null && phase == DartPhase.Landed) {
                        val sx = tx.coerceIn(with(d) { 80.dp.toPx() }, w - with(d) { 80.dp.toPx() })
                        at(sx, boardY - with(d) { 95.dp.toPx() } - with(d) { 60.dp.toPx() }, 200) {
                            val pop = remember(index) { Animatable(0f) }
                            LaunchedEffect(index) { pop.animateTo(1f, swiftSpring(0.35, 0.55)) }
                            Box(Modifier.size(200.dp, 120.dp).graphicsLayer { val k = 2.2f - 1.2f * pop.value; scaleX = k; scaleY = k; alpha = pop.value.coerceIn(0f, 1f) }, contentAlignment = Alignment.Center) {
                                if (h == DartHit.Bullseye) BurstSticker("BULL'S\nEYE!", Modifier.graphicsLayer { rotationZ = -8f }, size = 120f)
                                else PopText(h.label, Modifier.graphicsLayer { rotationZ = -5f }, if (h == DartHit.Miss) Theme.red else if (h == DartHit.Great) Theme.lime else Theme.orange, 26f)
                            }
                        }
                        if (gained > 0) at((tx + with(d) { 56.dp.toPx() }).coerceIn(with(d) { 60.dp.toPx() }, w - with(d) { 50.dp.toPx() }), boardY - with(d) { 66.dp.toPx() }, 120) {
                            PopText("+$gained", Modifier.graphicsLayer { translationY = (10 - 30 * pointsRise.value) * density; alpha = pointsRise.value }, Theme.lime, 24f)
                        }
                    }
                }
            }
            // Footer.
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val h = hit
                AnimatedVisibility(phase == DartPhase.Landed && h != null, enter = slideInVertically { it } + fadeIn(), exit = fadeOut()) {
                    Row(Modifier.fillMaxWidth().clay(Theme.surface, 18.dp, 5.dp, gloss = false).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Tiko(if (tikoCloser) TikoMood.Giggle else if (h?.keepsCombo == true) TikoMood.Cheer else if (h == DartHit.Miss) TikoMood.Sad else TikoMood.Happy, 50f, interactive = false)
                        Text(if (tikoCloser) "Mine's closer 😏 " + q.tip else q.tip, style = ui(14f, Semibold, Theme.text), modifier = Modifier.weight(1f))
                    }
                }
                // Fine aim: drag to get close, then step to the exact number.
                if (phase == DartPhase.Aiming) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fun nudge(dir: Int) {
                        if (phase != DartPhase.Aiming) return
                        val next = snapAim(aim + dir * dartStep(q.lineMax) / q.lineMax, q.lineMax)
                        if (next != aim) { aim = next; haptics.tick(0.35f) }
                    }
                    NudgeButton("−") { nudge(-1) }
                    Box(Modifier.weight(1f).height(52.dp).clay(Theme.surface, 16.dp, 4.dp, gloss = false), contentAlignment = Alignment.Center) {
                        Text("≈ " + format(aim * q.lineMax) + (if (q.unit == "km") " km" else ""), style = mono(20f, Theme.lime, Heavy), maxLines = 1)
                    }
                    NudgeButton("+") { nudge(1) }
                }
                ClayButton(
                    if (phase == DartPhase.Aiming) "THROW 🎯" else if (timeLeft <= 0) "SEE RESULTS" else "NEXT →",
                    { if (phase == DartPhase.Aiming) throwDart() else next() },
                    enabled = phase != DartPhase.Flying,
                )
            }
        }
        ConfettiBurst(confetti, Modifier.align(Alignment.Center).size(2.dp), count = 40)
        if (phase == DartPhase.Finished) {
            RunOver(you, bot, tikoLine,
                listOf(Triple("You", "$you", Theme.lime), Triple("Tiko", "$bot", Theme.violet), Triple("Bull's eyes", "$bulls", Sun)),
                newBest, "Best ever: ${GameRecords.best(ctx, "dart") ?: you} · best combo ×$bestCombo", ::restart, close)
        }
    }
}

// Clay drawn at the current origin with an explicit size (inside a translate).
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawClayAt(color: Color, sz: Size, radius: Float, depth: Float) {
    val shape = com.apticks.app.design.continuousPath(sz, radius)
    soft(com.apticks.app.design.continuousPath(Size(sz.width, sz.height + depth), radius, Offset(0f, depth + 5.dp.toPx())), Color.Black.copy(alpha = 0.38f), 10.dp.toPx())
    drawPath(com.apticks.app.design.continuousPath(sz, radius, Offset(0f, depth)), color.darker)
    drawPath(shape, Brush.verticalGradient(listOf(color.lighter, color, color.mix(Color.Black, 0.1)), 0f, sz.height))
    clipPath(shape) {
        soft(com.apticks.app.design.continuousPath(sz, radius, Offset(0f, -2.dp.toPx())), Color.Black.copy(alpha = 0.28f), 5.dp.toPx(), stroke = 8.dp.toPx())
    }
    val gh = (radius * 0.7f).coerceIn(4.dp.toPx(), 14.dp.toPx()); val inset = radius * 0.75f
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.05f)), 4.dp.toPx(), 4.dp.toPx() + gh),
        Offset(inset, 4.dp.toPx()), Size(sz.width - 2 * inset, gh), androidx.compose.ui.geometry.CornerRadius(gh / 2))
}

// A dart pointing down: glossy fins at the top, a steel shaft and tip.
@Composable
fun DartShape(fins: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val fin = Path().apply { moveTo(w / 2, h * 0.06f); lineTo(w, 0f); lineTo(w / 2, h * 0.32f); lineTo(0f, 0f); close() }
        val shadow = Path().apply { addPath(fin); addRect(androidx.compose.ui.geometry.Rect(w / 2 - 3.dp.toPx(), h * 0.18f, w / 2 + 3.dp.toPx(), h)) }
        translate(2.dp.toPx(), 4.dp.toPx()) { soft(shadow, Color.Black.copy(alpha = 0.35f), 3.dp.toPx()) }
        translate(0f, 2.dp.toPx()) { drawPath(fin, fins.darker) }
        drawPath(fin, Brush.linearGradient(listOf(fins.mix(Color.White, 0.45), fins, fins.mix(Color.Black, 0.25)), Offset(0f, 0f), Offset(w, h * 0.3f)))
        drawRoundRect(Brush.horizontalGradient(listOf(hex("ffffff"), hex("c3cad8"), hex("7e889e")), w / 2 - 3.dp.toPx(), w / 2 + 3.dp.toPx()),
            Offset(w / 2 - 3.dp.toPx(), h * 0.18f), Size(6.dp.toPx(), h * 0.58f), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
        val tip = Path().apply { moveTo(w / 2 - 4.dp.toPx(), h * 0.74f); lineTo(w / 2 + 4.dp.toPx(), h * 0.74f); lineTo(w / 2, h); close() }
        drawPath(tip, Brush.horizontalGradient(listOf(hex("eef1f7"), hex("8a93a8")), w / 2 - 4.dp.toPx(), w / 2 + 4.dp.toPx()))
    }
}

// A − / + button that keeps stepping while held.
@Composable
private fun NudgeButton(label: String, step: () -> Unit) {
    val latest = androidx.compose.runtime.rememberUpdatedState(step)
    val scope = rememberCoroutineScope() // repeats stop if the screen goes away mid-press
    var down by remember { mutableStateOf(false) }
    val scale by androidx.compose.animation.core.animateFloatAsState(if (down) 0.92f else 1f, swiftSpring(0.2, 0.6), label = "nudge")
    Box(
        Modifier.size(52.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clay(Theme.raised, 16.dp, if (down) 2.dp else 5.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    down = true
                    latest.value()
                    val job = scope.launch {
                        delay(350)
                        while (true) { latest.value(); delay(70) }
                    }
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.changes.none { it.pressed }) break
                    }
                    job.cancel()
                    down = false
                }
            },
        contentAlignment = Alignment.Center,
    ) { Text(label, style = display(26f, Theme.text, Heavy)) }
}
