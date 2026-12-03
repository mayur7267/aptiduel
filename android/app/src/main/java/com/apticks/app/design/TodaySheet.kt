package com.apticks.app.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.domain.DailyRow
import com.apticks.app.domain.DailyToday
import com.apticks.app.domain.PuzzleGame
import com.apticks.app.domain.PuzzleInfo
import com.apticks.app.domain.Subject

// Daily set: every Daily on one OMR-style answer sheet (TodaySheet.swift).
// Each subject is a row of five bubbles that fill in once you've played it
// (right ones in the subject's colour, wrong ones crossed), with your rank;
// the Daily Puzzle is the last row. "Your Daily" (the subject you play
// most) comes first, so playing is still one tap.
@Composable
fun TodaySheet(today: DailyToday, resetsIn: String, busy: Subject?, onSubject: (DailyRow) -> Unit, onPuzzle: () -> Unit, modifier: Modifier = Modifier) {
    val filled = today.filled
    val shape = Continuous(22.dp)
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().sticker(22.dp, Theme.ink)
                .background(Brush.linearGradient(listOf(hex("1a2030"), hex("131824"))), shape)
                // Faint ruled lines, like exam paper, inside the card only.
                .drawBehind {
                    var y = 32.dp.toPx()
                    while (y < size.height) { drawRect(Color.White.copy(alpha = 0.025f), Offset(0f, y), Size(size.width, 1.dp.toPx())); y += 32.dp.toPx() }
                }
                .border(2.dp, Theme.lineStrong, shape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (filled == 5) "Clean sweep!" else "Daily set", style = display(20f))
                    Text("Pick a subject · 5 questions, same for everyone · new in $resetsIn", style = ui(12f, color = Theme.muted))
                }
                SheetMeter(today)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                today.rows.forEachIndexed { i, row ->
                    SubjectRowView(row, row.subject == today.main, busy == row.subject, Modifier.rise(0.15 + i * 0.06)) { onSubject(row) }
                }
                PuzzleRowView(today.puzzle, Modifier.rise(0.15 + today.rows.size * 0.06), onPuzzle)
            }
        }
        if (filled == 5) SweepStamp(Modifier.align(Alignment.TopEnd).padding(top = 70.dp, end = 18.dp))
    }
}

// Five arcs round "2/5": one per row, in its colour once filled.
@Composable
fun SheetMeter(today: DailyToday) {
    val parts = listOf(Subject.Aptitude, Subject.Coding, Subject.English, Subject.Gk).map { (today.row(it)?.done == true) to SubjectLook.of(it).fill } +
        listOf(today.puzzle.done to Theme.sun)
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, swiftSpring(0.6, 0.7)) }
    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(50.dp)) {
            val w = 6.dp.toPx()
            val gap = 0.03f * 360f
            parts.forEachIndexed { i, (on, color) ->
                val s = if (on) shown.value.coerceIn(0f, 1f) else 1f
                drawArc(if (on) color.copy(alpha = s) else Color.White.copy(alpha = 0.1f), -90f + i * 72f + gap / 2, 72f - gap, false,
                    topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = Theme.text)) { append("${today.filled}") }
            withStyle(SpanStyle(color = Theme.faint)) { append("/5") }
        }, style = mono(13f, weight = Heavy))
    }
}

// The answer bubbles: numbered until played, then filled (right) or crossed.
@Composable
fun AnswerBubbles(grid: List<Boolean>?, subject: Subject, size: Float = 18f) {
    val look = SubjectLook.of(subject)
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, swiftSpring(0.4, 0.55)) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 0 until 5) {
            val v = grid?.getOrNull(i)
            val k = if (v != null) shown.value else 1f
            Box(Modifier.size(size.dp).graphicsLayer { scaleX = 0.2f + 0.8f * k; scaleY = 0.2f + 0.8f * k }.let {
                when (v) {
                    true -> it.background(look.fill, CircleShape)
                    false -> it.border(2.dp, Theme.red.copy(alpha = 0.7f), CircleShape)
                    null -> it.border(2.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                }
            }, contentAlignment = Alignment.Center) {
                when (v) {
                    true -> SymbolIcon(Sym.check, size * 0.45f, Theme.ink)
                    false -> SymbolIcon(Sym.xmark, size * 0.38f, Theme.red)
                    null -> Text("${i + 1}", style = mono(size * 0.5f, Theme.faint, Heavy))
                }
            }
        }
    }
}

@Composable
private fun SubjectRowView(row: DailyRow, main: Boolean, busy: Boolean, modifier: Modifier, action: () -> Unit) {
    val look = SubjectLook.of(row.subject)
    val shape = Continuous(16.dp)
    val sub = when {
        row.done && row.rank != null -> "#${row.rank} of ${"%,d".format(row.players)} today"
        row.started -> "In progress · tap to carry on"
        row.players > 0 -> "${"%,d".format(row.players)} played today"
        else -> "Be the first today"
    }
    CardPress(action, modifier, radius = 16.dp, pop = look.strong, enabled = !busy) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(look.tint, Theme.surface)), shape).border(2.dp, look.strong, shape)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).sticker(12.dp, look.pop, 3.dp).background(look.fill, Continuous(12.dp)), contentAlignment = Alignment.Center) {
                Text(look.glyph, style = mono(if (row.subject == Subject.Coding) 12f else 16f, Theme.ink, Heavy))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(row.subject.label, style = display(16f))
                    if (main) Text("YOUR DAILY", style = mono(9f, look.fill, Heavy).copy(letterSpacing = 0.8.sp),
                        modifier = Modifier.background(Theme.ink, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                AnswerBubbles(if (row.done) row.grid else null, row.subject, 18f)
                Text(if (busy) "Opening…" else sub, style = ui(12f, Semibold, if (row.done) look.fill else Theme.muted), maxLines = 1)
            }
            if (row.done) SymbolIcon(Sym.chevronRight, 14f, Theme.muted)
            else Text(if (row.started) "Go" else "Play", style = ui(13f, Bold, Theme.ink),
                modifier = Modifier.background(Theme.text, CircleShape).padding(horizontal = 12.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun PuzzleRowView(p: PuzzleInfo, modifier: Modifier, action: () -> Unit) {
    val shape = Continuous(16.dp)
    val sub = if (p.done && p.rank != null) "#${p.rank} of ${p.players} · ${p.score ?: 0} pts"
        else if (p.players > 0) "${p.players} played · one try" else "Same puzzle for all · one try"
    CardPress(action, modifier, radius = 16.dp, pop = hex("4a3e14")) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(hex("2a2410"), Theme.surface)), shape)
                .drawBehind {
                    val w = 2.dp.toPx()
                    drawPath(continuousPath(Size(size.width - w, size.height - w), 16.dp.toPx(), Offset(w / 2, w / 2)), hex("6b5a22"),
                        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).graphicsLayer { rotationZ = -6f }.sticker(12.dp, hex("4a3e14"), 3.dp).background(puzzleColor(p.game), Continuous(12.dp)),
                contentAlignment = Alignment.Center) { SymbolIcon(puzzleIcon(p.game), 18f, Theme.ink) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Daily Puzzle", style = display(16f))
                Text(p.game.title.uppercase(), style = mono(9f, Theme.sun, Heavy).copy(letterSpacing = 0.8.sp),
                    modifier = Modifier.background(Theme.ink, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                Text(sub, style = ui(12f, Semibold, if (p.done) Theme.sun else Theme.muted), maxLines = 1)
            }
            if (p.done) SymbolIcon(Sym.trophy, 16f, Theme.sun)
            else Text("Play", style = ui(13f, Bold, Theme.ink), modifier = Modifier.background(Theme.sun, CircleShape).padding(horizontal = 12.dp, vertical = 7.dp))
        }
    }
}

fun puzzleIcon(g: PuzzleGame) = when (g) {
    PuzzleGame.Dart -> Sym.scope
    PuzzleGame.Code -> Sym.box
    PuzzleGame.Words -> Sym.scissors
    PuzzleGame.Seat -> Sym.people
    PuzzleGame.Lock -> Sym.lock
}

fun puzzleColor(g: PuzzleGame) = when (g) {
    PuzzleGame.Dart -> Theme.lime
    PuzzleGame.Code -> Theme.cyan
    PuzzleGame.Words -> hex("ff8ad1")
    PuzzleGame.Seat -> Theme.violet
    PuzzleGame.Lock -> Theme.orange
}

// "CLEAN SWEEP", stamped on when every row is filled.
@Composable
fun SweepStamp(modifier: Modifier = Modifier) {
    val down = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(500); down.animateTo(1f, swiftSpring(0.4, 0.55)) }
    Text("CLEAN SWEEP", style = display(17f, Theme.lime, Heavy).copy(letterSpacing = 0.5.sp),
        modifier = modifier.graphicsLayer { rotationZ = -14f; val s = 2.2f - 1.2f * down.value; scaleX = s; scaleY = s; alpha = 0.92f * down.value }
            .border(3.dp, Theme.lime, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
}
