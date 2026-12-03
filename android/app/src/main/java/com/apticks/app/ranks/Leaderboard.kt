package com.apticks.app.ranks

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.COMPANION_SIZE
import com.apticks.app.core.CompanionPage
import com.apticks.app.core.CompanionState
import com.apticks.app.core.Screen
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.Chip
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitText
import com.apticks.app.design.IosSegmented
import com.apticks.app.design.Logo
import com.apticks.app.design.Refreshable
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.SubjectLook
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.copyToClipboard
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.openWhatsApp
import com.apticks.app.design.plainPress
import com.apticks.app.design.rise
import com.apticks.app.design.shareText
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.domain.Board
import com.apticks.app.domain.BoardRow
import com.apticks.app.domain.BoardScope
import com.apticks.app.domain.Links
import com.apticks.app.domain.ShareChannel
import com.apticks.app.domain.ShareKind
import com.apticks.app.domain.Subject
import com.apticks.app.domain.batch
import com.apticks.app.domain.campusShareText
import com.apticks.app.domain.grouped
import com.apticks.app.domain.signed
import com.apticks.app.net.Api
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// LeaderboardViewModel.swift.
class LeaderboardModel(private val api: Api, private val router: AppRouter?) {
    var scope by mutableStateOf(BoardScope.College)
        private set
    var subject by mutableStateOf(Subject.Aptitude)
        private set
    private val boards = mutableStateMapOf<String, Board>()
    var error by mutableStateOf<String?>(null)
        private set
    var collegeId by mutableStateOf<Int?>(null)
        private set

    fun pick(s: BoardScope) { if (s != scope) error = null; scope = s }
    fun pick(s: Subject) { if (s != subject) error = null; subject = s }

    // Someone else's row opens their profile.
    fun open(row: BoardRow) { val id = row.id ?: return; if (!row.isMe) router?.open(Screen.Player(id)) }

    private fun key(s: Subject, b: BoardScope) = "${s.raw}-${b.raw}"
    val board: Board? get() = boards[key(subject, scope)]

    suspend fun load() = coroutineScope {
        val sub = subject
        val s = scope
        try {
            val me = if (s == BoardScope.College) async { runCatching { api.me() }.getOrNull() } else null
            boards[key(sub, s)] = api.leaderboard(s, 50, sub)
            me?.await()?.let { collegeId = it.collegeId }
            error = null
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    // The campus link was shared (share counts).
    fun logInvite(channel: ShareChannel) { MainScope().launch { runCatching { api.logShare(ShareKind.Campus, channel, null) } } }

    val companionPage: CompanionPage get() =
        if (board?.isEmpty == true) CompanionPage(TikoMood.Think, "Nobody's ranked in ${subject.label} here yet. One Quick Match puts you on top!")
        else CompanionPage(TikoMood.Point)
}

@Composable
fun LeaderboardView(model: LeaderboardModel, router: AppRouter, companion: CompanionState) {
    LaunchedEffect(model.subject, model.scope, router.refresh) { model.load() }
    LaunchedEffect(model.board) { companion.pages[AppTab.Ranks] = model.companionPage }
    Box(Modifier.fillMaxSize()) {
        Refreshable({ model.load() }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Logo()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Leaderboard", style = display(24f), modifier = Modifier.weight(1f))
                    Chip("By rating", Theme.muted, Theme.surface, modifier = Modifier.border(1.dp, Theme.line, CircleShape))
                }
                SubjectTabs(model.subject) { model.pick(it) }
                IosSegmented(BoardScope.entries.map { it to it.title }, model.scope) { model.pick(it) }
                model.error?.let { ErrorNote(it) }
                val b = model.board
                if (b == null && model.error == null) Spinner("Loading rankings")
                if (b != null) BoardView(b, model.subject, model.collegeId, { model.open(it) }, { model.logInvite(it) }) { router.tab = AppTab.Profile }
            }
        }
        // Your row, when it isn't already in the list above.
        val pinned = model.board?.pinnedMe
        if (pinned != null) Box(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = (COMPANION_SIZE + 20 + 16).dp, bottom = 8.dp)
            .shadow(12.dp, Continuous(16.dp), ambientColor = Theme.ink, spotColor = Theme.ink)) { LeaderRow(pinned, model.board!!.scope) }
    }
}

// Aptitude, Coding and English, in the subjects' colours.
@Composable
private fun SubjectTabs(selected: Subject, onPick: (Subject) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Subject.entries.forEach { s ->
            val look = SubjectLook.of(s)
            val on = s == selected
            val shape = Continuous(12.dp)
            Row(Modifier.weight(1f).height(42.dp).background(if (on) look.fill else Theme.surface, shape).border(2.dp, if (on) look.edge else Theme.line, shape).plainPress { onPick(s) },
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Text(look.glyph, style = mono(13f, if (on) Theme.ink else look.fill))
                FitText(s.label, ui(14f, Bold, if (on) Theme.ink else look.fill))
            }
        }
    }
}

@Composable
private fun BoardView(board: Board, subject: Subject, collegeId: Int?, open: (BoardRow) -> Unit, invited: (ShareChannel) -> Unit, addCollege: () -> Unit) {
    if (board.needsCollege) {
        Column(Modifier.fillMaxWidth().card(20).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pick your college first", style = ui(18f, Bold))
            Text("Add your college to your profile to see how you rank against your batchmates.", style = ui(14f, color = Theme.muted))
            FilledButton("Add your college", addCollege, fill = Theme.lime, foreground = Theme.ink, radius = 12.dp, height = 42.dp)
        }
        return
    }
    val top = board.rows.take(3)
    val rest = if (board.rows.size >= 3) board.rows.drop(3) else board.rows
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (board.scope == "college") board.college ?: "" else "Everyone", style = ui(17f, Bold))
                Text("${grouped(board.players)} ${if (board.players == 1) "player" else "players"} ranked by ${subject.label} rating · +/− is this week's change", style = ui(12f, color = Theme.muted))
            }
            board.me?.let { me -> Chip("You're #${me.rank}" + if (me.weekDelta != 0) " · ${signed(me.weekDelta)} this week" else "", Theme.lime, Theme.limeTint) }
        }
        val name = board.college
        if (board.scope == "college" && name != null && collegeId != null) InviteCard(name, Links.campus(collegeId, name), invited)
        if (board.rows.isEmpty()) {
            Text("Nobody is ranked in ${subject.label} here yet. Play a ${subject.quickMatchName} to take the top spot.", style = ui(14f, color = Theme.muted),
                modifier = Modifier.fillMaxWidth().drawBehind {
                    drawRoundRect(Theme.line, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                }.padding(24.dp))
        } else {
            if (top.size == 3) Podium(top, open)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rest.forEachIndexed { i, r -> Box(Modifier.rise(minOf(i * 0.03, 0.3)).plainPress { open(r) }) { LeaderRow(r, board.scope) } }
            }
        }
        if (board.me == null) Text("You're not ranked yet. Play a duel to get on the board.", style = ui(14f, color = Theme.muted))
    }
}

@Composable
private fun Podium(rows: List<BoardRow>, onOpen: (BoardRow) -> Unit) {
    // Second, first, third, so the winner stands in the middle.
    val order = listOf(rows[1], rows[0], rows[2])
    data class Style(val height: Float, val fill: Color, val fg: Color, val pop: Color, val ring: Color, val size: Float)
    val styles = listOf(
        Style(80f, Theme.raised, Theme.soft, Theme.surface, Theme.soft, 52f),
        Style(112f, Theme.lime, Theme.ink, Theme.limePop, Theme.lime, 64f),
        Style(64f, Theme.raised, Theme.orange, Theme.surface, Theme.orange, 52f),
    )
    val raised = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(100); raised.animateTo(1f, swiftSpring(0.55, 0.7)) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
        order.forEachIndexed { i, r ->
            val s = styles[i]
            Column(Modifier.weight(1f).plainPress { onOpen(r) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.background(s.ring, CircleShape).padding(3.dp)) { Avatar(r.name, s.size) }
                Text(if (r.isMe) "You" else r.name, style = ui(14f, Semibold), maxLines = 1)
                Text(grouped(r.rating), style = mono(12f, Theme.muted, androidx.compose.ui.text.font.FontWeight.Normal))
                val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                Box(Modifier.fillMaxWidth().height((s.height * raised.value).coerceAtLeast(0f).dp).clipToBounds().drawBehind {
                    drawRoundRect(s.pop, Offset(4.dp.toPx(), 4.dp.toPx()), size, CornerRadius(16.dp.toPx()))
                }.background(s.fill, shape), contentAlignment = Alignment.Center) {
                    Text("${r.rank}", style = display(24f, s.fg))
                }
            }
        }
    }
}

@Composable
private fun LeaderRow(row: BoardRow, scope: String) {
    val meta = if (scope == "india") row.college else batch(row.gradYear)
    Row(
        Modifier.fillMaxWidth().card(16, if (row.isMe) Theme.meRow else Theme.surface, if (row.isMe) Theme.lime else Theme.line, if (row.isMe) 1.5.dp else 1.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${row.rank}", style = mono(14f, if (row.isMe) Theme.lime else Theme.muted), modifier = Modifier.width(28.dp))
        Avatar(row.name, 36f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(row.name + if (row.isMe) " (You)" else "", style = ui(14f, Semibold), maxLines = 1)
            if (meta != null) Text(meta, style = ui(12f, color = Theme.muted), maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(grouped(row.rating), style = mono(14f))
            if (row.weekDelta != 0) Text(signed(row.weekDelta), style = ui(12f, Semibold, if (row.weekDelta > 0) Theme.lime else Theme.red))
        }
    }
}

// The campus link: whoever opens it lands on this board, so one message in
// the class group fills it.
@Composable
private fun InviteCard(college: String, link: String, invited: (ShareChannel) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val text = campusShareText(college, link)
    Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Get your class on this board", style = ui(16f, Bold))
            Text("Share $college's link in your class group. Everyone who opens it lands here.", style = ui(13f, color = Theme.muted))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledButton({ invited(ShareChannel.Whatsapp); openWhatsApp(context, text) }, Modifier.weight(1f), Theme.lime, Theme.ink, radius = 12.dp, height = 44.dp) {
                SymbolIcon(Sym.message, 15f, Theme.ink); Text("Invite on WhatsApp", style = ui(15f, Bold, Theme.ink), maxLines = 1)
            }
            FilledButton({
                invited(ShareChannel.Copy); copyToClipboard(context, link); copied = true
                scope.launch { delay(2000); copied = false }
            }, Modifier.widthIn(min = 44.dp), Theme.raised, Theme.text, Theme.line, 12.dp, 44.dp) {
                if (copied) Text("Copied", style = ui(12f, Semibold)) else SymbolIcon(Sym.copy, 15f, Theme.text)
            }
            Box(Modifier.size(44.dp).card(12, Theme.raised).plainPress { invited(ShareChannel.Share); shareText(context, text) }, contentAlignment = Alignment.Center) {
                SymbolIcon(Sym.share, 17f, Theme.text)
            }
        }
    }
}

