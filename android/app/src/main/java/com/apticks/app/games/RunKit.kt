package com.apticks.app.games

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import com.apticks.app.design.Bold
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlin.random.Random

// Tiko is the rival in every game. In the timed runs Tiko posts a score
// near your best; beat it and Tiko sulks, miss it and Tiko teases. Same
// as iOS (GamesFeature/Shared/RunKit.swift).
object TikoRival {
    // About your best (or `start` on a first run), so there's always a race.
    fun target(c: Context, key: String, start: Int) = maxOf(2, (GameRecords.best(c, key) ?: start) + Random.nextInt(-1, 2))

    val teases = listOf(
        "Is that all? I did that with one eye closed 😴",
        "Too slow! My snack break was longer than that 🍪",
        "Tiko 1, Human 0. Want a rematch? 😏",
        "I'd say good game… but I won 😂",
        "Don't worry, I'll go easy on you next time. Maybe 😜",
        "You blinked. I won. 👀",
    )
    val sulks = listOf(
        "Hmph. Beginner's luck 😤",
        "Okay okay, you're good. Rematch?",
        "Fine. You win this one. I'm not crying, you are 😭",
        "I let you win. Obviously. 🙄",
    )
    val ties = listOf("A tie?! Next time I'm winning 😤", "Same score. Rematch to settle it?")

    fun line(you: Int, tiko: Int, extra: List<String> = emptyList()): String = when {
        you > tiko -> sulks.random()
        you == tiko -> ties.random()
        else -> (teases + extra).random()
    }
}

// How long a run lasts.
object RunLength {
    var override: Double? = null // debug builds: adb --ei run_seconds n
    var gateFirst = false // debug builds: adb --ez code_gate_first true
    fun seconds(normal: Double) = override ?: normal
}

private val Bubble = hex("f4f1ff")

// Tiko with a speech bubble.
@Composable
fun TikoSays(text: String, mood: TikoMood = TikoMood.Giggle, size: Float = 76f, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Tiko(mood, size, interactive = false)
        Box {
            Canvas(Modifier.align(Alignment.CenterStart).offset(x = (-10).dp).size(11.dp, 14.dp)) {
                val w = this.size.width; val h = this.size.height
                drawPath(Path().apply { moveTo(w, 0f); lineTo(w, h); lineTo(0f, h / 2); close() }, Bubble)
            }
            Text(text, style = ui(14f, Bold, Theme.ink), modifier = Modifier.clay(Bubble, 18.dp, 4.dp).padding(horizontal = 14.dp, vertical = 11.dp))
        }
    }
}

// "TIKO 4": Tiko's score to beat, shown during a run.
@Composable
fun RivalChip(tiko: Int, you: Int) {
    val ahead = you > tiko
    Row(
        Modifier.graphicsLayer { alpha = if (ahead) 0.75f else 1f }.clay(if (ahead) Theme.lineStrong else Theme.violet, 10.dp, 3.dp, gloss = false)
            .padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Tiko(if (ahead) TikoMood.Sad else TikoMood.Giggle, 22f, still = true, interactive = false)
        Text("TIKO $tiko", style = mono(11f, Theme.ink, Heavy))
    }
}

// Swallows taps so nothing behind an overlay card reacts.
private fun Modifier.blockTaps() = clickable(MutableInteractionSource(), indication = null) {}

// The card before a timed run: rules, Tiko's score, START.
@Composable
fun RunIntro(title: String, rules: List<Pair<String, String>>, tikoLine: String, best: String?, ready: Boolean, start: () -> Unit, icon: @Composable () -> Unit) {
    val daily = LocalDailyPuzzle.current
    Box(Modifier.fillMaxSize().background(Theme.ink.copy(alpha = 0.92f)).blockTaps(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (daily != null) Text("DAILY PUZZLE · SAME FOR ALL · ONE TRY", style = mono(12f, Theme.ink, Heavy).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.8f, androidx.compose.ui.unit.TextUnitType.Sp)),
                modifier = Modifier.graphicsLayer { rotationZ = -3f }.clay(com.apticks.app.design.Theme.sky, 10.dp, 3.dp).padding(horizontal = 12.dp, vertical = 6.dp))
            Box(Modifier.graphicsLayer { rotationZ = -6f }) { icon() }
            Text(title, style = display(30f, Theme.text, Heavy))
            Column(Modifier.fillMaxWidth().clay(Theme.surface, 20.dp, 5.dp, gloss = false).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((ic, text) in rules) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) { Text(ic, style = ui(18f, Bold)) }
                    Text(text, style = ui(14f, Semibold, Theme.text), modifier = Modifier.weight(1f))
                }
            }
            TikoSays(tikoLine, TikoMood.Point, 62f)
            if (best != null) Text(best, style = ui(13f, Semibold, Theme.muted))
            ClayButton(if (ready) "START ▶" else "Getting ready…", start, enabled = ready)
        }
    }
}

// The card when the clock runs out: how you did against Tiko.
@Composable
fun RunOver(score: Int, tiko: Int, tikoLine: String, stats: List<Triple<String, String, Color>>, newBest: Boolean, best: String?, again: () -> Unit, done: () -> Unit) {
    val won = score > tiko
    val stamp = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(150); stamp.animateTo(1f, swiftSpring(0.35, 0.5)) }
    // Today's Daily Puzzle: one try, so the end card is the day's board.
    val daily = LocalDailyPuzzle.current
    Box(Modifier.fillMaxSize().background(Theme.ink.copy(alpha = 0.92f)).blockTaps(), contentAlignment = Alignment.Center) {
        // Scrolls when the day's board makes it taller than the screen.
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "TIME'S UP!", style = display(34f, Theme.ink, Heavy),
                modifier = Modifier.graphicsLayer {
                    rotationZ = -6f; val s = 2.4f - 1.4f * stamp.value; scaleX = s; scaleY = s; alpha = stamp.value.coerceIn(0f, 1f)
                }.clay(Theme.orange, 18.dp, 6.dp).padding(horizontal = 20.dp, vertical = 10.dp),
            )
            Text(if (won) "You beat Tiko!" else if (score == tiko) "Tie with Tiko!" else "Tiko wins!", style = display(24f, if (won) Theme.lime else Theme.text, Heavy))
            TikoSays(tikoLine, if (won) TikoMood.Sad else if (score == tiko) TikoMood.Confused else TikoMood.Giggle, 84f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((label, value, color) in stats) Column(
                    Modifier.weight(1f).clay(Theme.surface, 16.dp, 4.dp, gloss = false).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(label, style = ui(12f, Semibold, Theme.muted), maxLines = 1)
                    Text(value, style = mono(26f, color, Heavy), maxLines = 1)
                }
            }
            if (newBest) Text("NEW BEST RUN", style = mono(13f, Theme.ink, Heavy), modifier = Modifier.graphicsLayer { rotationZ = -4f }.clay(Sun, 10.dp, 3.dp).padding(horizontal = 12.dp, vertical = 6.dp))
            else if (best != null) Text(best, style = ui(13f, Semibold, Theme.muted))
            if (daily != null) {
                DailyRunResult(score, daily)
                ClayButton("Back to Daily set", daily.backToSheet, height = 56.dp)
            } else {
                ClayButton("Play again", again, height = 56.dp)
                ClayButton("Done", done, color = Theme.raised, foreground = Theme.text, height = 50.dp, size = 16f)
            }
        }
    }
}

// A banner that drops in mid-run, like "You passed Tiko!".
@Composable
fun RunToast(text: String, mood: TikoMood = TikoMood.Sad, modifier: Modifier = Modifier) {
    Row(
        modifier.clay(Theme.lime, 20.dp, 4.dp).padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Tiko(mood, 34f, still = true, interactive = false)
        Text(text, style = display(15f, Theme.ink, Heavy))
    }
}

// The run clock, red and pulsing in the last 10 seconds.
@Composable
fun RunClock(seconds: Double, live: Boolean) {
    val s = kotlin.math.ceil(seconds).toInt().coerceAtLeast(0)
    val hot = seconds <= 10 && live
    val pulse = hot && (seconds * 2).toInt() % 2 == 0
    Text(
        "%d:%02d".format(s / 60, s % 60), style = mono(16f, if (hot) Theme.red else Theme.lime, Heavy),
        modifier = Modifier.graphicsLayer { val k = if (pulse) 1.12f else 1f; scaleX = k; scaleY = k },
    )
}

@Composable fun Gap(h: Int) = Spacer(Modifier.size(h.dp))
