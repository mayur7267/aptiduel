package com.apticks.app.games

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.rounded
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood

// The Games tab: quick brain games beside the duels. Each card shows the
// game, what it trains and your best on this phone. Same as iOS
// (GamesFeature/GamesHubView.swift).
private class HubGame(val id: MiniGame, val title: String, val pitch: String, val color: Color, val tags: List<String>, val record: String, val unit: String)

private val games = listOf(
    HubGame(MiniGame.DartRange, "Dart Range", "Estimate fast and throw. Closer darts score more.", Theme.lime, listOf("APTITUDE", "5-MIN RUN"), "dart", "PTS"),
    HubGame(MiniGame.CodeRunner, "Code Runner", "Tiko runs the code. Pick the gem with the right value. Watch out for gate puzzles!", Theme.cyan, listOf("CODING", "5-MIN RUN"), "code", "PTS"),
    HubGame(MiniGame.WordSlice, "Word Slice", "Swipe through the words that add nothing. Keep the sentence clean.", Pink, listOf("ENGLISH", "3-MIN RUN"), "words", "PTS"),
    HubGame(MiniGame.SeatThem, "Seat Them", "Seat 4 to 10 friends as the clues get trickier.", Theme.violet, listOf("REASONING", "2-MIN RUN"), "seatRun", "TABLE"),
    HubGame(MiniGame.CrackLock, "Crack the Lock", "Read the clues, roll the dials, open the lock.", Theme.orange, listOf("LOGIC", "3-MIN RUN"), "lockRun", "LOCK"),
)

@Composable
fun GamesHubView(open: (MiniGame) -> Unit, refresh: Int = 0) {
    val ctx = rememberContext()
    // Re-read the records whenever the tab comes back from a game.
    val bests = remember(refresh) { games.associate { it.record to (GameRecords.best(ctx, it.record) ?: 0) } }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Games", style = display(30f, Theme.text, Heavy))
                Text("Quick brain games. Beat Tiko, then beat your best.", style = ui(14f, color = Theme.muted))
            }
            Tiko(TikoMood.Wave, 64f)
        }
        games.forEachIndexed { i, g -> GameCard(g, i, bests[g.record] ?: 0) { open(g.id) } }
        Soon()
    }
}

@Composable
private fun GameCard(g: HubGame, i: Int, best: Int, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) 0.97f else 1f, swiftSpring(0.25, 0.7), label = "card")
    Column(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = s; scaleY = s }
            .clay(Theme.surface, 24.dp, 5.dp, gloss = false)
            .border(1.5.dp, g.color.copy(alpha = 0.35f), rounded(24.dp))
            .clickable(source, indication = null, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.graphicsLayer { rotationZ = if (i % 2 == 0) -6f else 5f }) { GameIcon(g.id, 76.dp, g.color) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(g.title, style = display(21f, Theme.text, Heavy))
                Text(g.pitch, style = ui(13.5f, color = Theme.muted))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (t in g.tags) Text(t, style = mono(10f, g.color, Heavy), modifier = Modifier.border(1.5.dp, g.color.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(bestLine(g, best), style = mono(12f, Theme.faint, Bold))
            Spacer(Modifier.weight(1f))
            Text("PLAY ▶", style = display(14f, Theme.ink, Heavy), modifier = Modifier.clay(g.color, 12.dp, 4.dp).padding(horizontal = 16.dp, vertical = 9.dp))
        }
    }
}

private fun bestLine(g: HubGame, b: Int): String {
    if (g.unit == "PTS") return if (b > 0) "BEST $b PTS" else "NO SCORE YET"
    return if (b > 0) "BEST RUN $b ${g.unit}${if (b == 1) "" else "S"}" else "NO RUN YET"
}

@Composable
private fun Soon() {
    Column(Modifier.fillMaxWidth().card(20.dp, Theme.surface.copy(alpha = 0.6f), Theme.line).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("COMING NEXT", style = mono(12f, Theme.faint, Bold).copy(letterSpacing = 1.6.sp))
        for ((icon, title, sub) in listOf(
            Triple("⚔️", "Duel a friend in Dart Range", "Same 10 throws, higher score wins"),
            Triple("📅", "Daily Seat Them", "One puzzle for everyone, fastest time on top"),
            Triple("🏆", "Weekly game leaderboard", "Your college against the rest"),
        )) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(Theme.raised, CircleShape), contentAlignment = Alignment.Center) { Text(icon, style = TextStyle(fontSize = 22.sp)) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ui(14f, Bold, Theme.text))
                Text(sub, style = ui(12f, color = Theme.muted))
            }
        }
    }
}

@Suppress("unused") private val keep = hex("000000")
