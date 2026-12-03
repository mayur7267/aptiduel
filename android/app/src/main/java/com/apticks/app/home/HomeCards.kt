package com.apticks.app.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.BotTag
import com.apticks.app.design.Chip
import com.apticks.app.design.Delta
import com.apticks.app.design.PlayerAvatar
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.snappy
import com.apticks.app.design.ui
import com.apticks.app.domain.Board
import com.apticks.app.domain.BoardRow
import com.apticks.app.domain.DuelMode
import com.apticks.app.domain.DuelOutcome
import com.apticks.app.domain.DuelSummary
import com.apticks.app.domain.Me
import com.apticks.app.domain.Subject
import com.apticks.app.domain.grouped

// Everything a recent-duel line shows, worked out from its summary (DuelLine.swift).
class DuelLine(d: DuelSummary) {
    data class Status(val text: String, val fg: Color, val bg: Color)

    val id = d.id
    val finished = d.finished
    val daily = d.mode == DuelMode.Daily
    val hasOpponent = d.opponentName != null
    val bot = d.opponentIsBot ?: false
    val who: String
    val sub: String
    val status: Status
    val score: String
    val delta: Int? = if (d.ratingBefore != null && d.ratingAfter != null && !d.isReplay) d.ratingAfter - d.ratingBefore else null

    init {
        val settled = d.finished && hasOpponent && d.opponentFinished == true
        val opp = d.opponentScore ?: 0
        val outcome = if (settled) DuelOutcome.of(d.score, d.totalMs, opp, d.opponentTotalMs ?: 0) else null
        var w = d.opponentName ?: ""
        var s = d.company?.let { "$it practice" } ?: d.opponentCollege ?: (if (d.mode == DuelMode.Quick) "Quick Match" else "Challenge")
        when {
            d.mode == DuelMode.Daily -> { w = "Daily Challenge"; s = "Same set for everyone" }
            !hasOpponent && d.mode == DuelMode.Quick -> { w = "Solo run"; s = "Saved for others to race" }
            !hasOpponent -> { w = "Your challenge"; s = "Waiting for a friend" }
            d.isReplay -> s = "Played your challenge"
            bot -> s = d.company?.let { "$it practice · bot" } ?: "Practice bot"
        }
        d.subject?.takeIf { it != Subject.Aptitude }?.let { s = "${it.label} · $s" }
        who = w
        sub = s
        status = when {
            !d.finished -> Status("Unfinished", Theme.orange, Theme.orangeTint)
            d.mode == DuelMode.Daily -> Status("Done", Theme.violet, Theme.violetTint)
            !hasOpponent -> Status("Waiting", Theme.muted, Theme.raised)
            d.opponentFinished != true -> Status("Playing", Theme.muted, Theme.raised)
            outcome == DuelOutcome.Draw -> Status("Tie", Theme.soft, Theme.raised)
            outcome == DuelOutcome.Win -> Status("Won 🏆", Theme.lime, Theme.limeTint)
            else -> Status("Lost", Theme.redSoft, Theme.redTint)
        }
        score = if (settled) "${d.score} – $opp" else if (d.finished) "${d.score}" else "—"
    }
}

// The last few duels; three until you ask for more.
@Composable
fun RecentDuels(duels: List<DuelSummary>, onOpen: (DuelLine) -> Unit, modifier: Modifier = Modifier) {
    var showAll by remember { mutableStateOf(false) }
    val all = remember(duels) { duels.map(::DuelLine) }
    val rows = if (showAll) all else all.take(3)
    Column(modifier.fillMaxWidth().card(22).padding(22.dp).animateContentSize(snappy()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent duels", style = ui(17f, Bold))
            Spacer(Modifier.weight(1f))
            if (all.size > 3) Text(if (showAll) "Show fewer" else "Show all ${all.size}", style = ui(13f, Semibold, Theme.lime), modifier = Modifier.plainPress { showAll = !showAll })
        }
        if (rows.isEmpty()) Text("No duels yet. A Quick Match takes about 3 minutes.", style = ui(14f, color = Theme.muted))
        rows.forEachIndexed { i, r ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line))
            Row(Modifier.fillMaxWidth().plainPress { onOpen(r) }.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (r.daily) Box(Modifier.size(32.dp).background(Theme.violetTint, CircleShape), contentAlignment = Alignment.Center) { SymbolIcon(Sym.calendar, 14f, Theme.violet) }
                else PlayerAvatar(if (r.hasOpponent) r.who else "?", r.bot, 32f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(r.who, style = ui(14f, Semibold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (r.bot) BotTag()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Chip(r.status.text, r.status.fg, r.status.bg, 11f)
                        Text(r.score, style = mono(12f, Theme.muted, androidx.compose.ui.text.font.FontWeight.Normal))
                    }
                }
                Delta(r.delta)
            }
        }
    }
}

@Composable
fun BoardLine(row: BoardRow) {
    val me = row.isMe
    Row(
        Modifier.fillMaxWidth()
            // The highlight reaches 10 past each side, so the text stays in line.
            .then(if (me) Modifier.layout { m, c ->
                val extra = 20.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
                layout(p.width - extra, p.height) { p.place(-extra / 2, 0) }
            }.background(Theme.meRow, RoundedCornerShape(12.dp)).border(1.5.dp, Theme.lime, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp) else Modifier)
            .heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${row.rank}", style = ui(14f, Bold, if (me) Theme.lime else Theme.muted).copy(fontFeatureSettings = "tnum"), modifier = Modifier.width(22.dp))
        Avatar(row.name, 32f)
        Text(if (me) "You" else row.name, style = ui(14f, Semibold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(grouped(row.rating), style = mono(14f))
    }
}

@Composable
fun CollegeCard(me: Me, board: Board?, addCollege: () -> Unit, fullBoard: () -> Unit) {
    Column(Modifier.fillMaxWidth().card(20).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (me.collegeId == null) {
            Text("Your college board", style = ui(17f, Bold))
            Text("Add your college to see where you rank against your batchmates.", style = ui(14f, color = Theme.muted))
            Text("Add your college", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.padding(top = 4.dp).plainPress(onClick = addCollege))
        } else {
            val rows = board?.rows.orEmpty()
            val mine = board?.me
            val showMine = mine != null && rows.none { it.isMe }
            val hidden = mine?.let { it.rank - 1 - rows.size } ?: 0
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(me.college ?: "", style = ui(17f, Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("By rating", style = ui(12f, color = Theme.muted))
            }
            if (rows.isEmpty()) Text("Nobody here is ranked yet. Play a duel to be first.", style = ui(14f, color = Theme.muted))
            else Column { rows.forEach { BoardLine(it) } }
            if (showMine && mine != null) {
                if (hidden > 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(Theme.line))
                    Text("$hidden more", style = ui(12f, color = Theme.faint))
                    Box(Modifier.weight(1f).height(1.dp).background(Theme.line))
                }
                BoardLine(mine)
            }
            Text("Full leaderboard", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.padding(top = 4.dp).plainPress(onClick = fullBoard))
        }
    }
}
