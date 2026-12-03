package com.apticks.app.ranks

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.Screen
import com.apticks.app.design.Bold
import com.apticks.app.design.Chip
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitText
import com.apticks.app.design.LimeButton
import com.apticks.app.design.Logo
import com.apticks.app.design.PlayerAvatar
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.SubjectRatingTiles
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.TierBadge
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.ui
import com.apticks.app.domain.CollegeCard
import com.apticks.app.domain.Me
import com.apticks.app.domain.PublicProfile
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.domain.grouped
import com.apticks.app.domain.isGuestName
import com.apticks.app.domain.tierFor
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// MARK: Anyone's profile (PlayerProfileViewModel.swift), as other players see it.

class PlayerModel(val id: String, private val api: Api, private val router: AppRouter) {
    sealed interface Load {
        data object Loading : Load
        data class Loaded(val p: PublicProfile) : Load
        data object Missing : Load
        data class Failed(val message: String) : Load
    }
    var load by mutableStateOf<Load>(Load.Loading)
        private set

    suspend fun fetch() {
        load = try { api.profile(id)?.let { Load.Loaded(it) } ?: Load.Missing } catch (e: CancellationException) { throw e } catch (e: Exception) { Load.Failed(e.message ?: "") }
    }

    fun duel() = router.open(Screen.NewRoom)
    fun quickMatch() = router.open(Screen.Matchmaking(null))
    fun editMine() = router.close(AppTab.Profile)
    fun close() = router.close()

    companion object {
        // A guest is "Player 1234": the whole name, not just "Player".
        fun shortName(name: String) = if (isGuestName(name)) name else name.split(" ").first()
    }
}

@Composable
fun PlayerView(model: PlayerModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.fetch() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) { CloseButton({ model.close() }) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when (val l = model.load) {
                PlayerModel.Load.Loading -> Spinner("Loading player", Modifier.padding(top = 80.dp))
                PlayerModel.Load.Missing -> Column(Modifier.padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tiko(TikoMood.Confused, 84f)
                    Text("Player not found", style = display(22f))
                    Text("They may have deleted their account.", style = ui(14f, color = Theme.muted))
                }
                is PlayerModel.Load.Failed -> ErrorNote(l.message) { scope.launch { model.fetch() } }
                is PlayerModel.Load.Loaded -> Profile(model, l.p)
            }
        }
    }
}

@Composable
private fun Profile(model: PlayerModel, p: PublicProfile) {
    val first = PlayerModel.shortName(p.name)
    // The header shows the overall rating; the tiles below, each subject.
    val overall = SubjectRatings.overall(p.subjects, p.rating)
    val tier = tierFor(overall)
    val d = LocalDensity.current.density
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val shape = Continuous(22.dp)
        Column(Modifier.fillMaxWidth().background(Theme.surface, shape)
            .clip(shape).drawBehind { drawRect(Brush.radialGradient(listOf(Theme.lime.copy(alpha = 0.16f), Color.Transparent), Offset(size.width / 2, 0f), 200 * d)) }
            .border(1.dp, Theme.line, shape).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.background(Theme.lime, CircleShape).padding(3.dp)) { PlayerAvatar(p.name, p.isBot, 84f) }
            Text(p.name, style = display(24f))
            Text(if (p.isBot) p.tagline ?: "Practice bot"
                else listOfNotNull(p.college, p.gradYear?.let { "Batch ’${it.toString().takeLast(2)}" }).joinToString(" · ").ifEmpty { "No college added yet" },
                style = ui(14f, color = Theme.muted), textAlign = TextAlign.Center)
            TierBadge(overall, true)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                p.collegeRank?.let { Text("#$it in their college in Aptitude", style = ui(13f, color = Theme.muted)) }
                tier.next?.let { Text("${it.min - overall} to ${it.name}", style = ui(13f, color = Theme.muted)) }
            }
        }
        // People, and the Coding and English bots, which have a record in their subject.
        p.subjects?.let { r -> if (!p.isBot || r.coding.games > 0 || (r.english?.games ?: 0) > 0) SubjectRatingTiles(r) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Duels", "${p.gamesPlayed}", Modifier.weight(1f))
            Stat("Wins", "${p.wins}", Modifier.weight(1f))
            Stat("Win rate", p.winRate?.let { "$it%" } ?: "—", Modifier.weight(1f))
            Stat("Best streak", "${p.streakBest}d", Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recent form", style = display(16f), modifier = Modifier.weight(1f))
                if (p.streak > 0) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.flame, 12f, Theme.orange); Text("${p.streak}-day streak", style = ui(12f, Bold, Theme.orange))
                }
            }
            if (p.recent.isEmpty()) Text("No finished duels yet.", style = ui(14f, color = Theme.muted))
            // The chips share the row's width, up to 32 each, so the card never grows wider than the phone.
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                p.recent.reversed().forEach { r ->
                    Box(Modifier.weight(1f, fill = false).widthIn(max = 32.dp).width(32.dp).height(32.dp)
                        .background(if (r == "W") Theme.lime else if (r == "L") Theme.redTint else Theme.raised, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        FitText(r, mono(14f, if (r == "W") Theme.ink else if (r == "L") Theme.redSoft else Theme.soft), minScale = 0.7f)
                    }
                }
            }
        }
        p.vsMe?.let { record ->
            Row(Modifier.fillMaxWidth().card(20).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SymbolIcon(Sym.trophy, 17f, Theme.lime)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("You vs $first", style = ui(14f, Semibold))
                    Text(if (record.played > 0) "${record.played} ${if (record.played == 1) "duel" else "duels"} played" else "You haven't played $first yet.", style = ui(12f, color = Theme.muted))
                }
                if (record.played > 0) Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = Theme.lime)) { append("${record.wins}") }
                    withStyle(SpanStyle(color = Theme.faint)) { append(" – ") }
                    withStyle(SpanStyle(color = Theme.orange)) { append("${record.losses}") }
                }, style = mono(24f))
            }
        }
        when {
            p.isMe -> Column(Modifier.fillMaxWidth().card(16).plainPress { model.editMine() }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("This is how others see you", style = ui(14f, Semibold))
                Text("Edit your name and college on your profile.", style = ui(13f, color = Theme.muted))
            }
            p.isBot -> LimeButton("Quick Match", { model.quickMatch() })
            else -> PressButton({ model.duel() }, fill = Theme.orange, foreground = Theme.ink, pop = hex("6b3415")) {
                SymbolIcon(Sym.bolt, 15f, Theme.ink); Text("Duel $first live", style = ui(15f, Bold, Theme.ink))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.card(16).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = mono(18f))
        FitText(label, ui(11f, Semibold, Theme.muted))
    }
}

// MARK: A college's campus link (CampusJoinViewModel.swift)
// That college's page, and one tap to join its board and start a duel.

class CampusModel(private val id: Int, private val api: Api, private val router: AppRouter?) {
    sealed interface Load {
        data object Loading : Load
        data object Missing : Load
        data class Failed(val message: String) : Load
        data class Loaded(val card: CollegeCard, val me: Me) : Load
    }
    var load by mutableStateOf<Load>(Load.Loading)
        private set
    var joining by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    suspend fun fetch() = coroutineScope {
        try {
            val card = async { api.collegeCard(id) }
            val me = async { api.me() }
            val c = card.await()
            load = if (c == null) Load.Missing else Load.Loaded(c, me.await())
        } catch (e: CancellationException) { throw e } catch (e: Exception) { load = Load.Failed(e.message ?: "") }
    }

    val isHere: Boolean get() = (load as? Load.Loaded)?.let { it.me.collegeId == it.card.id } ?: false
    val otherCollege: String? get() = (load as? Load.Loaded)?.let { l -> l.me.collegeId?.takeIf { it != l.card.id }?.let { l.me.college ?: "another college" } }

    // Join, then straight into an Aptitude Quick Match.
    suspend fun join() {
        joining = true
        error = null
        try { api.joinCollege(id); router?.reload(); router?.open(Screen.Matchmaking(null)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        joining = false
    }

    fun play() = router?.open(Screen.Matchmaking(null))
    fun seeBoard() = router?.close(AppTab.Ranks)
    fun close() = router?.close()
}

@Composable
fun CampusView(model: CampusModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.fetch() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CloseButton({ model.close() })
            Spacer(Modifier.weight(1f))
            Logo()
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 40.dp)) {
            when (val l = model.load) {
                CampusModel.Load.Loading -> Spinner("Opening your college", Modifier.padding(top = 80.dp))
                CampusModel.Load.Missing -> Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tiko(TikoMood.Confused, 96f)
                    Text("College not found", style = display(22f))
                    Text("Ask whoever sent the link to send it again.", style = ui(14f, color = Theme.muted))
                }
                is CampusModel.Load.Failed -> ErrorNote(l.message) { scope.launch { model.fetch() } }
                is CampusModel.Load.Loaded -> CampusContent(model, l.card)
            }
        }
    }
}

@Composable
private fun CampusContent(model: CampusModel, c: CollegeCard) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Chip("Your college's leaderboard", Theme.lime, Theme.limeTint)
        Text("Join ${c.name} on Apticks", style = display(if (c.name.length > 28) 26f else 30f))
        Text(if (c.players > 0) "${grouped(c.players)} ${if (c.players == 1) "student plays" else "students play"} for ${c.name}. Play quick 1v1 duels in Aptitude, Coding and English, and see who's #1."
            else "Nobody from ${c.name} is on the board yet. Play one quick 1v1 duel and you're #1.", style = ui(15f, color = Theme.muted))
        // The college's top three, or a #1 spot waiting for its first player.
        Box(Modifier.padding(top = 34.dp)) {
            Column(Modifier.fillMaxWidth().card(24, border = Theme.lime.copy(alpha = 0.4f), width = 2.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${c.college.flagEmoji} ${c.name}", style = ui(16f, Bold))
                    Text(listOf(c.college.place, "${grouped(c.players)} ${if (c.players == 1) "player" else "players"}").filter { it.isNotEmpty() }.joinToString(" · "), style = ui(12f, color = Theme.muted))
                }
                if (c.top.isEmpty()) Row(Modifier.fillMaxWidth().drawBehind {
                    drawRoundRect(Theme.line, cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                }.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("#1", style = display(28f, Theme.lime))
                    Text("is free. The first duel from ${c.name} takes it.", style = ui(14f, color = Theme.muted))
                } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    c.top.forEachIndexed { i, p ->
                        Row(Modifier.fillMaxWidth().card(14, Theme.raised).padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", style = mono(14f, if (i == 0) Theme.lime else Theme.muted), modifier = Modifier.width(18.dp))
                            PlayerAvatar(p.name, false, 32f)
                            Text(p.name, style = ui(15f, Semibold), maxLines = 1, modifier = Modifier.weight(1f))
                            Text(grouped(p.rating), style = mono(14f, Theme.soft))
                        }
                    }
                    if (c.players > 3) Text("and ${grouped(c.players - 3)} more", style = ui(12f, color = Theme.muted), modifier = Modifier.padding(start = 12.dp))
                }
            }
            Box(Modifier.offset(x = (-6).dp, y = (-54).dp)) { Tiko(TikoMood.Wave, 64f) }
        }
        if (model.isHere) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("You're already on ${c.name}'s board.", style = ui(15f, Semibold, Theme.lime))
            FilledButton({ model.play() }, Modifier.fillMaxWidth(), Theme.lime, Theme.ink) { SymbolIcon(Sym.bolt, 15f, Theme.ink); Text("Play a duel", style = ui(15f, Bold, Theme.ink)) }
            FilledButton("See the board", { model.seeBoard() }, Modifier.fillMaxWidth(), Theme.surface, Theme.text, Theme.line)
        } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            model.otherCollege?.let { other ->
                Text(buildAnnotatedString {
                    append("You play for "); withStyle(SpanStyle(fontWeight = Bold)) { append(other) }; append(" now. Joining moves you to ${c.name}'s board.")
                }, style = ui(14f, color = Theme.muted), modifier = Modifier.fillMaxWidth().card(16).padding(14.dp))
            }
            FilledButton({ scope.launch { model.join() } }, Modifier.fillMaxWidth(), Theme.lime, Theme.ink, enabled = !model.joining) {
                SymbolIcon(Sym.bolt, 15f, Theme.ink)
                Text(if (model.joining) "Joining…" else if (model.otherCollege != null) "Switch college and play" else "Join and play a duel", style = ui(15f, Bold, Theme.ink))
            }
            model.error?.let { Text(it, style = ui(13f, color = Theme.redSoft)) }
            Text("Not now", style = ui(14f, Semibold, Theme.muted), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().plainPress { model.close() })
        }
    }
}
