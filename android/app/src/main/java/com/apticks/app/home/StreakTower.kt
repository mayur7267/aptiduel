package com.apticks.app.home

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.Screen
import com.apticks.app.design.Bold
import com.apticks.app.design.Chip
import com.apticks.app.design.CloseButton
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.Logo
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.ui
import com.apticks.app.domain.Links
import com.apticks.app.domain.Streak
import com.apticks.app.domain.StreakCelebration
import com.apticks.app.domain.StreakInfo
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.launch
import java.util.Date

// Your Streak Tower (StreakTowerView.swift): the tower Tiko stands on, the
// next badge, the badge shelf, the days you played and your college's
// longest streaks. Opened from the streak chip on Home.
class StreakTowerModel(private val api: Api, private val router: AppRouter?) {
    sealed interface Load {
        data object Loading : Load
        data class Failed(val message: String) : Load
        data class Loaded(val info: StreakInfo) : Load
    }

    var load by mutableStateOf<Load>(Load.Loading)
        private set
    var replay by mutableStateOf<StreakCelebration?>(null)

    suspend fun fetch() {
        load = try { Load.Loaded(api.myStreak()) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Load.Failed(e.message ?: "") }
    }

    fun replayToday() {
        val s = (load as? Load.Loaded)?.info ?: return
        if (s.streak > 0) replay = StreakCelebration.Up(s.streak - 1, s.streak, s.streak == 1)
    }

    fun play() { router?.open(Screen.Matchmaking(null)) }
    fun close() { router?.close() }
}

@Composable
fun StreakTowerView(model: StreakTowerModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.fetch() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CloseButton({ model.close() })
                Spacer(Modifier.weight(1f))
                Logo()
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(44.dp))
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 40.dp)) {
                when (val l = model.load) {
                    StreakTowerModel.Load.Loading -> Spinner("Stacking your tower", Modifier.padding(top = 80.dp))
                    is StreakTowerModel.Load.Failed -> ErrorNote(l.message) { scope.launch { model.fetch() } }
                    is StreakTowerModel.Load.Loaded -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Hero(model, l.info)
                        Badges(l.info)
                        Calendar(l.info)
                        l.info.college?.let { CollegeTop(l.info, it) }
                    }
                }
            }
        }
        model.replay?.let { c ->
            StreakCelebrationView(c, onClose = { model.replay = null }, onTower = { model.replay = null }, onPlay = { model.replay = null; model.play() })
        }
    }
}

@Composable
private fun Hero(model: StreakTowerModel, s: StreakInfo) {
    val context = LocalContext.current
    val next = Streak.next(s.streak)
    val prev = Streak.milestones.lastOrNull { it <= s.streak } ?: 0
    val shown = minOf(s.streak, 8)
    val share = "🔥 I'm on a ${s.streak}-day streak on Apticks, quick 1v1 aptitude, coding and English duels. Can you build a taller tower? ${Links.SITE}"
    Column(Modifier.fillMaxWidth().card(22).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Chip("🔥 Your Streak Tower", Theme.orange, Theme.orangeTint)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text("${s.streak}", style = display(84f, Theme.lime), modifier = Modifier.alignByBaseline())
                Text(if (s.streak == 1) "day" else "days", style = display(22f), modifier = Modifier.alignByBaseline())
            }
            Text(
                when {
                    s.streak == 0 -> "No tower yet. One duel today lays the first block."
                    s.playedToday -> "Today's block is on. Come back tomorrow for day ${s.streak + 1}."
                    else -> "Play one duel today to stack day ${s.streak + 1}, or the tower falls at midnight."
                }, style = ui(14f, color = Theme.muted),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Best: ${s.best} days", Theme.text, Theme.raised)
                if (s.best > s.streak) Chip("${s.best - s.streak} to beat it", Theme.muted, Theme.raised)
            }
        }
        // The tower, newest block on top, Tiko standing on it.
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.offset(y = 4.dp)) { Tiko(if (s.streak > 0) TikoMood.Cheer else TikoMood.Think, 80f) }
            if (s.streak == 0) {
                Box(Modifier.size(210.dp, 66.dp).drawBehind {
                    val w = 2.dp.toPx()
                    drawRoundRect(Theme.line, Offset(w / 2, w / 2), androidx.compose.ui.geometry.Size(size.width - w, size.height - w), CornerRadius(14.dp.toPx()),
                        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                }, contentAlignment = Alignment.Center) { Text("Day 1 goes here", style = ui(14f, Semibold, Theme.muted)) }
            } else for (i in 0 until shown) {
                val day = s.streak - i
                StreakBlock(day, Streak.weekday(s.streak - day + if (s.playedToday) 0 else 1), 210f, 66f,
                    Modifier.padding(bottom = 8.dp).graphicsLayer { alpha = 1f - maxOf(0, i - 5) * 0.25f })
            }
            if (s.streak > shown) Text("+${s.streak - shown} more below", style = ui(12f, color = Theme.muted), modifier = Modifier.padding(top = 4.dp))
        }
        if (next != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text("Next badge: ${Streak.title(next)}", style = ui(13f, Semibold), modifier = Modifier.weight(1f))
                Text("${s.streak}/$next", style = mono(12f, Theme.muted))
            }
            Box(Modifier.fillMaxWidth().height(16.dp).background(Theme.raised, CircleShape)) {
                val f = (s.streak - prev).toFloat() / maxOf(1, next - prev)
                Box(Modifier.widthIn(min = 12.dp).fillMaxWidth(f).height(16.dp).background(Theme.lime, CircleShape))
                Box(Modifier.fillMaxSize().border(2.dp, Theme.ink, CircleShape))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!s.playedToday) FilledButton({ model.play() }, Modifier.weight(1f), Theme.lime, Theme.ink) {
                SymbolIcon(Sym.bolt, 15f, Theme.ink); Text("Play a duel", style = ui(15f, Bold, Theme.ink))
            }
            if (s.streak > 0) FilledButton("🎉 Replay", { model.replayToday() }, fill = Theme.raised, foreground = Theme.text, border = Theme.line)
            if (s.streak > 1) FilledButton({
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, share), null))
            }, fill = Theme.raised, foreground = Theme.text, border = Theme.line) { SymbolIcon(Sym.share, 15f, Theme.text); Text("Share", style = ui(15f, Bold)) }
        }
    }
}

@Composable
private fun Badges(s: StreakInfo) {
    Column(Modifier.fillMaxWidth().card(20).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Badges", style = ui(17f, Bold))
        Streak.milestones.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m ->
                    val got = s.best >= m
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(54.dp).drawBehind {
                            if (got) drawCircle(Color.Black, size.minDimension / 2, Offset(size.width / 2 + 4.dp.toPx(), size.height / 2 + 5.dp.toPx()))
                            else {
                                val w = 2.dp.toPx()
                                drawCircle(Theme.line, size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                            }
                        }.then(if (got) Modifier.background(streakFill(m), CircleShape).border(3.dp, Theme.ink, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                            if (got) Text("$m", style = display(18f, Theme.ink)) else SymbolIcon(Sym.lock, 14f, Theme.faint)
                        }
                        Text("$m days", style = ui(11f, Semibold, if (got) Theme.text else Theme.faint))
                    }
                }
            }
        }
    }
}

// The last eight weeks, Monday to Sunday: a brick for every day you played.
@Composable
private fun Calendar(s: StreakInfo) {
    val played = s.days.toSet()
    val today = Streak.istDay()
    val dow = Streak.weekdayIndex()
    val now = Date()
    val cells = (0 until 56).map { i ->
        val back = 55 - i - (6 - dow)
        Streak.istDay(Date(now.time - back * 86_400_000L)) to back
    }
    Column(Modifier.fillMaxWidth().card(20).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Days you played", style = ui(17f, Bold), modifier = Modifier.weight(1f))
            Text("${s.days.size} in the last 120 days", style = ui(12f, color = Theme.muted))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it, style = mono(11f, Theme.faint)) } }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEach { (day, back) ->
                    val on = day in played
                    val shape = RoundedCornerShape(6.dp)
                    Box(Modifier.weight(1f).aspectRatio(1f).drawBehind {
                        if (day == today) {
                            val p = 3.dp.toPx()
                            val w = 2.dp.toPx()
                            drawRoundRect(Theme.lime, Offset(-p + w / 2, -p + w / 2), androidx.compose.ui.geometry.Size(size.width + 2 * p - w, size.height + 2 * p - w), CornerRadius(8.dp.toPx()), style = Stroke(w))
                        }
                    }.background(if (on) Theme.lime else if (back < 0) Color.Transparent else Theme.raised, shape)
                        .border(if (on) 2.dp else 1.dp, if (on) Theme.ink else if (back < 0) Color.Transparent else Theme.line, shape))
                }
            }
        }
    }
}

@Composable
private fun CollegeTop(s: StreakInfo, college: String) {
    Column(Modifier.fillMaxWidth().card(20).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Longest streaks at $college", style = ui(17f, Bold))
        if (s.collegeTop.isEmpty()) Text("No live streaks here yet. Yours could be the first.", style = ui(14f, color = Theme.muted))
        else s.collegeTop.forEachIndexed { i, r ->
            Row(
                Modifier.fillMaxWidth().card(14, if (r.isMe) Theme.limeTint else Theme.raised, if (r.isMe) Theme.lime.copy(alpha = 0.5f) else Theme.line).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", style = mono(14f, Theme.muted), modifier = Modifier.width(18.dp))
                Text(if (r.isMe) "You" else r.name, style = ui(15f, Semibold), maxLines = 1, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.flame, 14f, Theme.orange)
                    Text("${r.streak}", style = mono(14f, Theme.orange))
                }
            }
        }
    }
}
