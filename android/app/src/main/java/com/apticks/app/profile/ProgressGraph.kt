package com.apticks.app.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Bold
import com.apticks.app.design.JetBrainsMono
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.easeInOut
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.trimPath
import com.apticks.app.design.ui
import com.apticks.app.domain.Me
import com.apticks.app.domain.TIERS
import com.apticks.app.domain.Tier
import com.apticks.app.domain.grouped
import com.apticks.app.domain.signed
import com.apticks.app.domain.tierFor
import com.apticks.app.onboarding.position
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private data class TierTheme(val color: Color, val gradient: List<Color>)

private fun tierTheme(name: String) = when (name) {
    "Fresher" -> TierTheme(Theme.muted, listOf(Theme.faint, Theme.soft))
    "Trainee" -> TierTheme(Theme.cyan, listOf(Theme.cyan, Theme.violet))
    "Analyst" -> TierTheme(Theme.lime, listOf(Theme.lime, Theme.cyan))
    "Consultant" -> TierTheme(Theme.violet, listOf(Theme.violet, Theme.orange))
    "Lead" -> TierTheme(Theme.orange, listOf(Theme.orange, hex("ffd700")))
    "Architect" -> TierTheme(hex("ffd700"), listOf(hex("ffd700"), Theme.lime))
    else -> TierTheme(Theme.lime, listOf(Theme.lime, Theme.cyan))
}

// Gaming-style XP progress card (ProgressGraph.swift): tier badge, a thick
// animated XP bar, four arcade stat capsules, and rating history on graph paper.
@Composable
fun ProgressGraph(me: Me?, title: String, history: List<Int>, rating: Int, weekChange: Int, winRate: Int?) {
    val tier = tierFor(rating)
    val theme = tierTheme(tier.name)
    val xpPercent = (tier.progress * 100).roundToInt()
    val hasHistory = history.size >= 2
    val drawn = remember { Animatable(0f) }
    val circled = remember { Animatable(0f) }
    val bar = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { bar.animateTo(1f, easeOut(0.9, 0.1)) }
        launch { drawn.animateTo(1f, easeInOut(1.3, 0.3)) }
        launch { circled.animateTo(1f, easeOut(0.5, 1.6)) }
    }
    Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header: XP tier emblem and rating.
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = mono(10f, Theme.muted).copy(letterSpacing = 2.sp))
                    Row(Modifier.background(theme.color.copy(alpha = 0.14f), RoundedCornerShape(6.dp)).border(1.dp, theme.color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(theme.color, CircleShape))
                        Text(tier.name.uppercase(), style = mono(10f, theme.color).copy(letterSpacing = 1.2.sp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    Text(grouped(rating), style = mono(24f), modifier = Modifier.alignByBaseline())
                    Text("XP", style = mono(12f, Theme.muted, Semibold), modifier = Modifier.alignByBaseline())
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (weekChange != 0) {
                    val c = if (weekChange > 0) Theme.lime else Theme.redSoft
                    Text("${signed(weekChange)} this week", style = mono(11f, c), modifier = Modifier.background(if (weekChange > 0) Theme.limeTint else Theme.redTint, RoundedCornerShape(12.dp))
                        .border(1.dp, c.copy(alpha = 0.3f), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
                me?.collegeRank?.let { Text("#$it in college", style = mono(10f, Theme.muted, Semibold)) }
            }
        }
        // XP gauge progress bar.
        Column(Modifier.fillMaxWidth().background(Theme.ink.copy(alpha = 0.45f), RoundedCornerShape(14.dp)).border(1.dp, Theme.line.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LEVEL PROGRESS", style = mono(10f, Theme.muted).copy(letterSpacing = 1.2.sp), modifier = Modifier.weight(1f))
                val next = tier.next
                if (next != null) Text("$xpPercent% (${next.min - rating} to ${next.name})", style = mono(11f, Theme.soft, Semibold))
                else Text("MAX TIER REACHED 🏆", style = mono(11f, Theme.lime))
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(12.dp).background(Theme.ink, CircleShape).border(1.dp, Theme.lineStrong, CircleShape)) {
                val w = max(8f, maxWidth.value * (tier.progress.toFloat() * bar.value))
                Box(Modifier.size(w.dp, 12.dp).background(Brush.horizontalGradient(theme.gradient), CircleShape))
            }
            Row {
                Text("${tier.name} · ${grouped(tier.min)}", style = mono(9f, Theme.faint, androidx.compose.ui.text.font.FontWeight.Normal), modifier = Modifier.weight(1f))
                Text(tier.next?.let { "${it.name} · ${grouped(it.min)}" } ?: "Top Tier", style = mono(9f, Theme.faint, androidx.compose.ui.text.font.FontWeight.Normal))
            }
        }
        // Four arcade stat badges.
        if (me != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCapsule("⚔️", "${me.gamesPlayed}", "DUELS", Theme.text, Modifier.weight(1f))
            StatCapsule("🏆", "${me.wins}", "WINS", Theme.lime, Modifier.weight(1f))
            StatCapsule("🎯", winRate?.let { "$it%" } ?: "—", "WIN %", Theme.text, Modifier.weight(1f))
            StatCapsule("🔥", "${me.streak}d", "STREAK", Theme.orange, Modifier.weight(1f))
        }
        // Rating history graph.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text("RATING HISTORY", style = mono(10f, Theme.muted).copy(letterSpacing = 1.4.sp), modifier = Modifier.weight(1f))
                // One point per rated duel, plus where you started.
                Text(if (hasHistory) "last ${history.size - 1} ${if (history.size == 2) "duel" else "duels"}" else "no duels yet", style = mono(9f, Theme.faint, androidx.compose.ui.text.font.FontWeight.Normal))
            }
            val measurer = rememberTextMeasurer()
            BoxWithConstraints(Modifier.fillMaxWidth().height(140.dp).background(Theme.ink.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).border(1.dp, Theme.line.copy(alpha = 0.8f), RoundedCornerShape(12.dp))) {
                val plot = layout(maxWidth.value, 140f, history, rating, tier.next, hasHistory)
                Canvas(Modifier.fillMaxSize()) {
                    val d = density
                    // Graph paper.
                    var x = 0f
                    while (x <= size.width) { drawRect(Theme.lime.copy(alpha = 0.07f), Offset(x, 0f), Size(0.5f * d, size.height)); x += 14 * d }
                    var y = 0f
                    while (y <= size.height) { drawRect(Theme.lime.copy(alpha = 0.07f), Offset(0f, y), Size(size.width, 0.5f * d)); y += 14 * d }
                    for (line in plot.tiers) {
                        drawLine(if (line.next) Theme.lime.copy(alpha = 0.7f) else Theme.lineStrong, Offset(0f, line.y * d), Offset(size.width, line.y * d),
                            (if (line.next) 1.5f else 1f) * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * d, 4 * d)))
                        val t = measurer.measure(line.label, TextStyle(fontFamily = JetBrainsMono, fontWeight = Bold, fontSize = 9.sp, color = if (line.next) Theme.lime else Theme.faint))
                        drawText(t, topLeft = Offset(size.width - 2 * d - t.size.width, line.y * d - 7 * d - t.size.height / 2f))
                    }
                    // The pencil line, drawn in.
                    if (plot.points.size > 1) {
                        val p = Path().apply { moveTo(plot.points[0].x * d, plot.points[0].y * d); plot.points.drop(1).forEach { lineTo(it.x * d, it.y * d) } }
                        if (drawn.value > 0) drawPath(trimPath(p, 0f, drawn.value), Theme.text, style = Stroke(2.6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    plot.points.forEachIndexed { i, pt ->
                        if (drawn.value >= i.toFloat() / max(1, plot.points.size - 1)) drawCircle(Theme.text, 2.5f * d, Offset(pt.x * d, pt.y * d))
                    }
                    // A quick, slightly-too-big loop of red pen, as a teacher would draw it.
                    plot.points.lastOrNull()?.let { c ->
                        val loop = Path()
                        for (i in 0..40) {
                            val t = i / 40.0 * 2.15 * Math.PI - 0.6
                            val r = 15 + 2.5 * sin(t * 1.7)
                            val pt = Offset(((c.x + cos(t) * r * 1.25) * d).toFloat(), ((c.y + sin(t) * r) * d).toFloat())
                            if (i == 0) loop.moveTo(pt.x, pt.y) else loop.lineTo(pt.x, pt.y)
                        }
                        if (circled.value > 0) drawPath(trimPath(loop, 0f, circled.value), Theme.redSoft, style = Stroke(2.2f * d, cap = StrokeCap.Round))
                    }
                }
                plot.points.lastOrNull()?.let { last ->
                    RedPen(if (hasHistory) "${signed(weekChange)} this week!" else "your first duel goes here", 14f,
                        modifier = Modifier.position(max(70f, last.x - 62), max(14f, last.y - 30)).graphicsLayer { alpha = circled.value })
                }
            }
        }
    }
}

@Composable
private fun StatCapsule(emoji: String, value: String, label: String, accent: Color, modifier: Modifier) {
    Column(modifier.background(Theme.ink.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).border(1.dp, Theme.line.copy(alpha = 0.7f), RoundedCornerShape(10.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(emoji, style = ui(13f))
        Text(value, style = mono(14f, accent))
        Text(label, style = mono(8f, Theme.faint).copy(letterSpacing = 1.sp))
    }
}

private data class TierLine(val y: Float, val label: String, val next: Boolean)
private data class Plot(val points: List<Offset>, val tiers: List<TierLine>)

private fun layout(w: Float, h: Float, history: List<Int>, rating: Int, next: Tier?, hasHistory: Boolean): Plot {
    val series = if (hasHistory) history else listOf(rating, rating)
    var lo = (series.minOrNull() ?: rating) - 40.0
    var hi = maxOf(series.maxOrNull() ?: rating, next?.min ?: rating) + 30.0
    if (hi - lo < 120) hi = lo + 120
    if (!hasHistory) lo = rating - 80.0
    val top = 12f
    val bottom = 10f
    val right = 26f
    fun y(v: Double) = top + (h - top - bottom) * (1 - (v - lo) / (hi - lo)).toFloat()
    val count = series.size
    val points = series.mapIndexed { i, v ->
        // A hand-drawn wobble, the same every time.
        val wobble = (((i * 37) % 7) - 3) * 0.6f
        Offset(8 + (w - right - 8) * i / max(1, count - 1), y(v.toDouble()) + wobble)
    }
    val tiers = TIERS.filter { it.min > lo && it.min < hi }.map { TierLine(y(it.min.toDouble()), "${it.name.uppercase()} ${grouped(it.min)}", it.name == next?.name) }
    return Plot(if (hasHistory) points else listOf(points[0]), tiers)
}

// Your stats as a mark sheet, the week as OMR bubbles, and Tiko's remark.
@Composable
fun ReportCard(me: Me, winRate: Int?) {
    val remark = when {
        me.gamesPlayed == 0 -> "Yet to appear. All the best!"
        winRate != null && winRate >= 60 -> "Outstanding! Keep it up."
        me.streak >= 3 -> "Great streak. Don't break it!"
        winRate != null && winRate >= 40 -> "Good work. Practise daily."
        else -> "Needs practice. You've got this!"
    }
    Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row {
            Text("REPORT CARD", style = mono(12f, Theme.muted).copy(letterSpacing = 2.4.sp), modifier = Modifier.weight(1f))
            Text("SEASON 1", style = mono(10f, Theme.faint, Semibold).copy(letterSpacing = 1.4.sp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            MarkRow("Duels played", "${me.gamesPlayed}")
            MarkRow("Wins", "${me.wins}")
            MarkRow("Win rate", winRate?.let { "$it%" } ?: "—")
            MarkRow("Best streak", "${me.streakBest} ${if (me.streakBest == 1) "day" else "days"}")
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ATTENDANCE", style = mono(10f, Theme.faint).copy(letterSpacing = 1.6.sp), modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.flame, 12f, Theme.orange); Text("${me.streak}-day streak", style = ui(12f, Bold, Theme.orange))
                }
            }
            Row {
                for (i in 0 until 7) {
                    val done = me.dailyWeek.getOrElse(i) { false }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(26.dp).border(1.5.dp, if (i == me.todayIdx) Theme.lime else Theme.lineStrong, CircleShape).padding(4.dp)) {
                            if (done) Box(Modifier.fillMaxSize().background(Theme.text, CircleShape))
                        }
                        Text(listOf("M", "T", "W", "T", "F", "S", "S")[i], style = mono(10f, Theme.faint))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("REMARKS", style = mono(10f, Theme.faint).copy(letterSpacing = 1.6.sp))
                RedPen(remark, 17f, -2f, Modifier.padding(top = 2.dp))
            }
            RedPen("— Tiko", 14f, -6f)
        }
    }
}

@Composable
private fun MarkRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = ui(14f, Semibold, Theme.soft))
        // The dots between a label and its value.
        Canvas(Modifier.weight(1f).height(1.5.dp).padding(bottom = 0.dp).graphicsLayer { translationY = -4 * density }) {
            drawLine(Theme.lineStrong, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5f * density, StrokeCap.Round,
                PathEffect.dashPathEffect(floatArrayOf(0.1f * density, 5 * density)))
        }
        Text(value, style = mono(15f))
    }
}

