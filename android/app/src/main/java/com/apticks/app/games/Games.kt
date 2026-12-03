package com.apticks.app.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// Each mind game, full screen over the tabs (AppContainer's .game(g) on iOS).
@Composable
fun GameScreen(game: MiniGame, close: () -> Unit) = when (game) {
    MiniGame.DartRange -> DartRangeView(close)
    MiniGame.SeatThem -> SeatThemView(close)
    MiniGame.CodeRunner -> CodeRunnerView(close)
    MiniGame.WordSlice -> WordSliceView(close)
    MiniGame.CrackLock -> CrackLockView(close)
}

// You vs Tiko with a bar showing the share of points, as on iOS.
@Composable
fun VsScoreRow(you: Int, bot: Int, tikoMood: com.apticks.app.tiko.TikoMood) {
    val share by androidx.compose.animation.core.animateFloatAsState(if (you + bot == 0) 0.5f else you.toFloat() / (you + bot), com.apticks.app.design.swiftSpring(0.5, 1.0), label = "share")
    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(40.dp).clay(com.apticks.app.design.Theme.lime, 12.dp, 3.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    androidx.compose.material3.Text("★", style = com.apticks.app.design.display(17f, com.apticks.app.design.Theme.ink, com.apticks.app.design.Heavy))
                }
                androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.Text("You", style = com.apticks.app.design.ui(13f, com.apticks.app.design.Bold, com.apticks.app.design.Theme.text))
                    androidx.compose.material3.Text("$you", style = com.apticks.app.design.mono(20f, com.apticks.app.design.Theme.lime))
                }
            }
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
            androidx.compose.material3.Text("VS", style = com.apticks.app.design.display(12f, com.apticks.app.design.Theme.muted, com.apticks.app.design.Heavy))
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                    androidx.compose.material3.Text("Tiko", style = com.apticks.app.design.ui(13f, com.apticks.app.design.Bold, com.apticks.app.design.Theme.text))
                    androidx.compose.material3.Text("$bot", style = com.apticks.app.design.mono(20f, com.apticks.app.design.Theme.violet))
                }
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(40.dp).clay(com.apticks.app.design.Theme.violet, 12.dp, 3.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    com.apticks.app.tiko.Tiko(tikoMood, 34f, still = true, interactive = false)
                }
            }
        }
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(10.dp))
        androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth().height(6.dp).clip(androidx.compose.foundation.shape.CircleShape)) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0.001f, 0.999f)).background(com.apticks.app.design.Theme.lime))
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxHeight().weight(1f).background(com.apticks.app.design.Theme.violet))
        }
    }
}

// A thin bar showing how much of the run's clock is left.
@Composable
fun RunBar(left: Double, total: Double, hot: Boolean, active: Boolean, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    androidx.compose.foundation.layout.Box(modifier.height(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(com.apticks.app.design.Theme.line).graphicsLayer { alpha = if (active) 1f else 0.4f }) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxHeight().fillMaxWidth((left / total).toFloat().coerceIn(0f, 1f)).clip(androidx.compose.foundation.shape.CircleShape).background(if (hot) com.apticks.app.design.Theme.red else com.apticks.app.design.Theme.orange))
    }
}
