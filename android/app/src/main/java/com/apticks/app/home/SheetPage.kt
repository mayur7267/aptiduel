package com.apticks.app.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.ActivityIndicator
import com.apticks.app.design.Bold
import com.apticks.app.design.CardPress
import com.apticks.app.design.Continuous
import com.apticks.app.design.Heavy
import com.apticks.app.design.SubjectLook
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.DailyRow
import com.apticks.app.domain.DailyToday
import com.apticks.app.domain.Subject
import com.apticks.app.domain.untilIstMidnight
import java.util.Date

// Home's Today deck, Daily page, once the server has a Daily per subject
// (SheetPage.swift): one row of five small tiles, each one tap, no taller
// than the old Daily page, so Quick Match stays in the middle of the
// screen. The whole set is on the Daily tab.
@Composable
fun SheetPage(today: DailyToday, now: Date, busy: Subject?, onSubject: (DailyRow) -> Unit, onPuzzle: () -> Unit, onOpenSheet: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.deckPage(Brush.linearGradient(listOf(hex("1a2030"), Theme.surface)), Theme.lineStrong, Theme.ink), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (today.filled == 5) "Clean sweep!" else "Daily set", style = display(18f))
                Text("Pick one · new in ${untilIstMidnight(now)}", style = mono(11f, Theme.muted, androidx.compose.ui.text.font.FontWeight.Medium))
            }
            Row(
                Modifier.height(30.dp).background(Theme.ink.copy(alpha = 0.5f), CircleShape).border(1.dp, Theme.line, CircleShape)
                    .plainPress(onClick = onOpenSheet).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${today.filled}/5", style = mono(12f, Theme.lime, Heavy))
                SymbolIcon(Sym.chevronRight, 10f, Theme.muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            today.rows.forEach { row -> Tile(row, row.subject == today.main, busy == row.subject, Modifier.weight(1f)) { onSubject(row) } }
            PuzzleTile(today, Modifier.weight(1f), onPuzzle)
        }
    }
}

@Composable
private fun Tile(row: DailyRow, main: Boolean, busy: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val look = SubjectLook.of(row.subject)
    val shape = Continuous(10.dp)
    Column(modifier.plainPress(onClick = onTap), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.fillMaxWidth().height(38.dp).background(if (row.done) look.fill else look.tint, shape)
                .border(if (main) 2.dp else 1.5.dp, if (main) look.fill else look.strong, shape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                busy -> ActivityIndicator(look.fill)
                row.done -> SymbolIcon(Sym.check, 15f, Theme.ink)
                else -> Text(look.glyph, style = mono(if (row.subject == Subject.Coding) 11f else 15f, look.fill, Heavy))
            }
        }
        Text(if (row.done) "#${row.rank ?: 0}" else row.subject.label, style = ui(11f, Bold, if (row.done) look.fill else Theme.soft), maxLines = 1)
    }
}

@Composable
private fun PuzzleTile(today: DailyToday, modifier: Modifier, onTap: () -> Unit) {
    val p = today.puzzle
    Column(modifier.plainPress(onClick = onTap), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.fillMaxWidth().height(38.dp).background(if (p.done) Theme.sun else hex("2a2410"), Continuous(10.dp)).drawBehind {
                val w = 1.5.dp.toPx()
                drawPath(continuousPath(Size(size.width - w, size.height - w), 10.dp.toPx(), Offset(w / 2, w / 2)), hex("6b5a22"),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
            },
            contentAlignment = Alignment.Center,
        ) { SymbolIcon(if (p.done) Sym.check else Sym.star, 15f, if (p.done) Theme.ink else Theme.sun) }
        Text(if (p.done) "#${p.rank ?: 0}" else "Puzzle", style = ui(11f, Bold, if (p.done) Theme.sun else Theme.soft), maxLines = 1)
    }
}

// Sprint (0032): three minutes, as many as you can, combos, a weekly board.
@Composable
fun SprintCard(modifier: Modifier = Modifier, action: () -> Unit) {
    val shape = Continuous(20.dp)
    val pulse by rememberInfiniteTransition(label = "flame").animateFloat(1f, 0.55f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "pulse")
    CardPress(action, modifier, radius = 20.dp, pop = hex("4a2612")) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Theme.orangeTint, Theme.surface)), shape).border(2.dp, hex("5a3420"), shape).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(50.dp).graphicsLayer { rotationZ = -6f }.sticker(15.dp, hex("9c4a1f"), 3.dp).background(Theme.orange, Continuous(15.dp)),
                contentAlignment = Alignment.Center) { SymbolIcon(Sym.flame, 24f, Theme.ink, Modifier.graphicsLayer { alpha = pulse }) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sprint", style = display(18f))
                    Text("3 MIN · NEW", style = mono(10f, Theme.orange, Heavy).copy(letterSpacing = 0.8.sp),
                        modifier = Modifier.background(Theme.ink, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Text("As many as you can. Three in a row doubles it, six triples it.", style = ui(12f, color = Theme.muted))
            }
            SymbolIcon(Sym.chevronRight, 14f, Theme.muted)
        }
    }
}

