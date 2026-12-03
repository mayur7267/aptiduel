package com.apticks.app.duel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.Screen
import com.apticks.app.design.Bold
import com.apticks.app.design.BotTag
import com.apticks.app.design.BouncingDots
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Ease
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.JetBrainsMono
import com.apticks.app.design.PlayerAvatar
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.curve
import com.apticks.app.design.display
import com.apticks.app.design.easeInOut
import com.apticks.app.design.plainPress
import com.apticks.app.design.popIn
import com.apticks.app.design.popSpec
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rememberWallClock
import com.apticks.app.design.snappy
import com.apticks.app.design.ui
import com.apticks.app.domain.Company
import com.apticks.app.domain.Duel
import com.apticks.app.domain.Me
import com.apticks.app.domain.Player
import com.apticks.app.domain.Subject
import com.apticks.app.domain.grouped
import com.apticks.app.domain.tierFor
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

// The Quick Match lobby (MatchmakingViewModel.swift): a short search, then
// the opponent reveal and a 3-2-1 countdown into the duel. With a company,
// the questions all come from that company's test pattern.
class MatchmakingModel(val company: Company?, val subject: Subject = Subject.Aptitude, private val api: Api, private val router: AppRouter) {
    var me by mutableStateOf<Me?>(null)
        private set
    var duel by mutableStateOf<Duel?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var statusIndex by mutableIntStateOf(0)
        private set
    var count by mutableIntStateOf(3)
        private set
    var attempt by mutableIntStateOf(0)
        private set
    // An unfinished match comes back instead of a new one.
    var resumed by mutableStateOf(false)
        private set

    val status: String get() {
        val lines = company?.let { listOf("Picking ${it.name} pattern questions", "Finding a bot near your rating", "Lining up a fair match") } ?: when (subject) {
            Subject.Coding -> listOf("Looking for coders near your rating", "Checking recent runs", "Picking 5 programs on 5 topics")
            Subject.English -> listOf("Looking for players near your English rating", "Checking recent runs", "Picking 5 questions on 5 topics")
            Subject.Aptitude -> listOf("Looking for players near your rating", "Checking recent runs", "Lining up a fair match")
            Subject.Gk -> listOf("Looking for players near your GK rating", "Checking recent runs", "Picking 5 questions on 5 topics")
        }
        return lines[statusIndex % lines.size]
    }

    val label: String get() {
        val d = duel
        if (d != null && resumed) return "Unfinished ${d.company?.let { "$it practice" } ?: d.playedSubject.quickMatchName}"
        return company?.let { "${it.name} practice" } ?: subject.quickMatchName
    }

    suspend fun find() = coroutineScope {
        // A short, varied search so a match feels found rather than instant.
        val wait = Random.nextDouble(1.8, 3.3)
        val minimum = async { delay((wait * 1000).toLong()) }
        launch { me = runCatching { api.me() }.getOrNull() }
        try {
            val m = if (company != null) api.companyMatch(company.name) else api.quickMatch(subject)
            val d = api.duel(m.duelId)
            minimum.await()
            resumed = (m.resumed ?: false) || d.me.answered > 0
            duel = d
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
        }
    }

    suspend fun runStatus() {
        while (duel == null && error == null) {
            delay(1100)
            statusIndex++
        }
    }

    // A resumed match's clock is already running, so it skips the countdown.
    suspend fun runCountdown() {
        val d = duel ?: return
        while (true) {
            delay(if (resumed) 1400 else 900)
            if (resumed || count <= 1) { router.open(Screen.Duel(d.id)); return }
            count--
        }
    }

    fun retry() { error = null; attempt++ }
    fun cancel() = router.close()
}

@Composable
fun MatchmakingView(model: MatchmakingModel) {
    val haptics = rememberHaptics()
    LaunchedEffect(model.attempt) { launch { model.find() }; model.runStatus() }
    LaunchedEffect(model.duel?.id) { model.runCountdown() }
    LaunchedEffect(model.duel != null) { if (model.duel != null) haptics.success() }
    var firstCount by remember { mutableStateOf(true) }
    LaunchedEffect(model.count) { if (!firstCount) haptics.impact(com.apticks.app.design.Haptics.Impact.Medium); firstCount = false }

    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(Brush.radialGradient(listOf(Theme.lime.copy(alpha = 0.09f), Color.Transparent), Offset(size.width * 0.5f, size.height * 0.38f), 320 * density))
    }) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CloseButton({ model.cancel() })
                Spacer(Modifier.weight(1f))
                Text(model.label, style = ui(14f, Semibold, Theme.muted))
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(44.dp))
            }
            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                val e = model.error
                val d = model.duel
                AnimatedContent(Triple(e, d != null, 0), transitionSpec = { fadeIn(snappy()) togetherWith fadeOut(snappy()) }, label = "mm") { (err, found, _) ->
                    when {
                        err != null -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ErrorNote(err) { model.retry() }
                            Text("Back to home", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.cancel() })
                        }
                        found && model.duel != null -> Reveal(model.duel!!.me, model.duel!!.opponent, model.count, model.resumed)
                        else -> Searching(model.me, model.status) { model.cancel() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Searching(me: Me?, status: String, onCancel: () -> Unit) {
    val t by rememberWallClock()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(36.dp)) {
        Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(280.dp)) {
                val r = size.minDimension / 2
                val w = 2.dp.toPx()
                // Ripples out from the middle.
                for (delay in doubleArrayOf(0.0, 0.8, 1.6)) {
                    var p = ((t - delay) / 2.4) % 1.0
                    if (p < 0) p += 1
                    val k = Ease.bezier(0.2, 0.6, 0.4, 1.0)(p).toFloat()
                    drawCircle(Theme.lime.copy(alpha = 0.4f), (r - w / 2) * (0.35f + 0.65f * k), alpha = 0.9f * (1 - k), style = Stroke(w))
                }
                drawCircle(Theme.line, r - 280 * 0.14f * density - 0.5f.dp.toPx(), style = Stroke(1.dp.toPx()))
                drawCircle(Theme.line, r - 280 * 0.30f * density - 0.5f.dp.toPx(), style = Stroke(1.dp.toPx()))
                // The radar sweep.
                clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)) }) {
                    rotate((t / 2.2 * 360 % 360).toFloat()) {
                        drawCircle(Brush.sweepGradient(0f to Theme.lime.copy(alpha = 0.28f), 0.22f to Color.Transparent, 1f to Color.Transparent, center = center), r)
                    }
                }
            }
            Orbit(t, false)
            Orbit(t, true)
            Box(Modifier.background(Theme.lime, CircleShape).padding(4.dp).background(Theme.ink, CircleShape).padding(4.dp)) { PlayerAvatar(me?.name ?: "You", false, 92f) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Tiko(TikoMood.Think, 64f)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                Text("Finding an opponent", style = display(22f))
                Box(Modifier.padding(bottom = 6.dp)) { BouncingDots(Theme.lime, 6f) }
            }
            AnimatedContent(status + (me?.let { " · ${grouped(it.rating)}" } ?: ""), transitionSpec = { fadeIn(easeInOut(0.35)) togetherWith fadeOut(easeInOut(0.35)) }, label = "status") {
                Text(it, style = ui(14f, color = Theme.muted), textAlign = TextAlign.Center)
            }
        }
        FilledButton("Cancel", onCancel, fill = Color.Transparent, foreground = Theme.muted, border = Theme.line, radius = 12.dp, height = 42.dp)
    }
}

// Glowing dots orbiting the radar.
@Composable
private fun Orbit(t: Double, reverse: Boolean) {
    val angle = ((t / 7) % 1.0 * 360 * if (reverse) -1 else 1).toFloat()
    val inset = if (reverse) 280 * 0.22f else 280 * 0.06f
    Box(Modifier.size(280.dp).padding(inset.dp).graphicsLayer { rotationZ = angle }) {
        if (reverse) GlowDot(Theme.cyan, 10f, Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 6.dp))
        else {
            GlowDot(Theme.orange, 12f, Modifier.align(Alignment.TopCenter))
            GlowDot(Theme.violet, 10f, Modifier.align(Alignment.BottomStart).padding(bottom = 34.dp, start = 16.dp))
        }
    }
}

@Composable
private fun GlowDot(color: Color, size: Float, modifier: Modifier) {
    Box(modifier.size(size.dp).drawBehind {
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), center, this.size.minDimension / 2 + 7.dp.toPx()), this.size.minDimension / 2 + 7.dp.toPx())
        drawCircle(color)
    })
}

@Composable
private fun Reveal(me: Player, opponent: Player?, count: Int, resuming: Boolean) {
    val entered = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entered.animateTo(1f, curve(0.22f, 1f, 0.36f, 1f, 0.55)) }
    val e = entered.value
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(36.dp)) {
        Text(if (resuming) "FINISH THIS MATCH FIRST" else if (opponent != null) "OPPONENT FOUND" else "READY",
            style = ui(12f, Bold, Theme.lime).copy(letterSpacing = 2.8.sp), modifier = Modifier.popIn())
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Side(me, "You", Theme.lime, Modifier.weight(1f).graphicsLayer { translationX = -60 * (1 - e) * density; alpha = e })
            Text("VS", style = display(30f, Theme.lime), modifier = Modifier.padding(top = 32.dp).popIn(0.25))
            Box(Modifier.weight(1f).graphicsLayer { translationX = 60 * (1 - e) * density; alpha = e }) {
                if (opponent != null) Side(opponent, null, Theme.orange, Modifier.fillMaxWidth())
                else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(84.dp).drawBehind {
                        val w = 2.dp.toPx()
                        drawCircle(Theme.lineStrong, size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                    }, contentAlignment = Alignment.Center) { Text("?", style = ui(24f, color = Theme.muted)) }
                    Text("Solo run", style = ui(15f, Semibold))
                }
            }
        }
        opponent?.tagline?.let { Text("“$it”", style = ui(14f, color = Theme.muted).copy(fontStyle = FontStyle.Italic), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp)) }
        if (resuming) Text("You left this match unfinished and its clock is still running. Taking you back…", style = ui(14f, color = Theme.muted), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp))
        else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("STARTING IN", style = ui(12f, Semibold, Theme.muted).copy(letterSpacing = 1.2.sp))
            // .numericText(countsDown: true): the new digit comes down from above.
            AnimatedContent(count, transitionSpec = { (slideInVertically(popSpec()) { -it / 2 } + fadeIn(popSpec())) togetherWith (slideOutVertically(popSpec()) { it / 2 } + fadeOut(popSpec())) }, label = "count") {
                Text("$it", style = display(60f))
            }
        }
    }
}

@Composable
private fun Side(player: Player, label: String?, ring: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.background(ring, CircleShape).padding(4.dp).background(Theme.ink, CircleShape).padding(4.dp)) { PlayerAvatar(player.name, player.isBot, 84f) }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label ?: player.name, style = ui(15f, Bold), maxLines = 1)
            if (player.isBot) BotTag()
        }
        Text(buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = JetBrainsMono)) { append(grouped(player.rating)) }
            append(" · ${tierFor(player.rating).name}")
        }, style = ui(12f, color = Theme.muted))
        if (!player.isBot && player.college != null && label == null) Text(player.college, style = ui(12f, color = Theme.faint), maxLines = 1)
    }
}

