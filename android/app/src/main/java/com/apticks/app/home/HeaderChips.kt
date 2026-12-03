package com.apticks.app.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Ease
import com.apticks.app.design.KF
import com.apticks.app.design.Theme
import com.apticks.app.design.Track
import com.apticks.app.design.display
import com.apticks.app.design.easeIn
import com.apticks.app.design.easeInOut
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rememberWallClock
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.ui
import com.apticks.app.domain.Streak
import com.apticks.app.domain.grouped
import com.apticks.app.domain.tierFor
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The streak flame's wiggle, from globals.css.
private val WIGGLE = Track(
    KF(0.0, 0.0, 1.0, ease = Ease.InOut), KF(0.7, 0.0, 1.0, ease = Ease.InOut), KF(0.78, -12.0, 1.12, ease = Ease.InOut),
    KF(0.86, 10.0, 1.12, ease = Ease.InOut), KF(0.94, -4.0, 1.04, ease = Ease.InOut), KF(1.0, 0.0, 1.0),
)

@Composable
fun Wiggle(active: Boolean, content: @Composable () -> Unit) {
    if (!active) { content(); return }
    val t by rememberWallClock()
    val v = WIGGLE.loop(t, 2.8)
    Box(Modifier.graphicsLayer { rotationZ = v[0].toFloat(); scaleX = v[1].toFloat(); scaleY = v[1].toFloat() }) { content() }
}

// The streak, in the header. Tapping it opens your Streak Tower. In the
// evening, with no duel yet today, it pulses: the tower falls at midnight.
@Composable
fun StreakChip(streak: Int, atRisk: Boolean, note: Int?, noteDone: () -> Unit, action: () -> Unit) {
    val on = streak > 0
    val color = if (on) Theme.orange else Theme.faint
    val pulse = if (atRisk) rememberInfiniteTransition(label = "risk").animateFloat(1f, 1.08f, infiniteRepeatable(easeInOut(0.8), RepeatMode.Reverse), label = "pulse").value else 1f
    Box {
        Row(
            Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }.plainPress(onClick = action).height(38.dp)
                .background(if (on) Theme.orangeTint else Theme.raised, CircleShape)
                .border(if (atRisk) 2.dp else 1.dp, if (on) Theme.orange.copy(alpha = if (atRisk) 1f else 0.3f) else Theme.line, CircleShape)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Wiggle(on) { SymbolIcon(Sym.flame, 14f, color) }
            Text("$streak", style = mono(14f, color))
        }
        if (note != null) Box(Modifier.align(Alignment.TopEnd).overflowTopEnd()) { StreakNote(note, noteDone) }
    }
}

// Lets an overlay be its own size, pinned to the parent's top-trailing corner.
private fun Modifier.overflowTopEnd() = layout { m, c ->
    val p = m.measure(Constraints())
    layout(0, 0) { p.place(-p.width, 0) }
}

// Your rating, with a ring that fills on the way to the next tier.
@Composable
fun RatingChip(rating: Int, action: () -> Unit) {
    val tier = tierFor(rating)
    Row(
        Modifier.plainPress(onClick = action).height(38.dp).background(Theme.violetTint, CircleShape).border(1.dp, Theme.violet.copy(alpha = 0.3f), CircleShape)
            .padding(start = 8.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(22.dp)) {
                val w = 2.5.dp.toPx()
                drawCircle(Theme.violet.copy(alpha = 0.25f), size.minDimension / 2 - w / 2, style = Stroke(w))
                drawArc(Theme.violet, -90f, 360f * tier.progress.toFloat(), false, Offset(w / 2, w / 2),
                    androidx.compose.ui.geometry.Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
            SymbolIcon(Sym.shieldFill, 9f, Theme.violet)
        }
        com.apticks.app.onboarding.RollingNumber(grouped(rating), mono(14f, Theme.violetSoft))
    }
}

// Tiko drops onto the streak chip with a bounce and a short note, then
// leaves after a few seconds or a tap.
@Composable
private fun StreakNote(day: Int, done: () -> Unit) {
    val (title, sub) = Streak.homeNote(day)
    val landed = remember { Animatable(0f) }
    val bubble = remember { Animatable(0f) }
    val leaving = remember { Animatable(0f) }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var gone by remember { mutableStateOf(false) }
    fun leave() {
        if (gone) return
        gone = true
        scope.launch { leaving.animateTo(1f, easeIn(0.3)) }
        scope.launch { delay(320); done() }
    }
    LaunchedEffect(Unit) {
        launch { delay(250); landed.animateTo(1f, swiftSpring(0.45, 0.5)) }
        launch { delay(800); bubble.animateTo(1f, swiftSpring(0.4, 0.62)) }
        delay(640)
        haptics.tick(0.5f)
        delay(5400)
        leave()
    }
    Box(Modifier.wrapContentSize(unbounded = true), contentAlignment = Alignment.TopEnd) {
        val l = landed.value
        Box(Modifier.offset(x = (-64).dp).graphicsLayer {
            translationY = (-110 + 88 * l) * density
            val s = 0.6f + 0.4f * l
            transformOrigin = TransformOrigin(0.5f, 1f); scaleX = s; scaleY = s
            alpha = (if (l > 0.01f) 1f else 0f) * (1 - leaving.value)
        }) { Tiko(TikoMood.Cheer, 34f, still = true, interactive = false) }
        val b = bubble.value
        Box(
            Modifier.offset(y = 52.dp).graphicsLayer {
                val s = 0.85f + 0.15f * b
                transformOrigin = TransformOrigin(1f, 0f); scaleX = s; scaleY = s
                alpha = b.coerceIn(0f, 1f) * (1 - leaving.value)
            }.plainPress { leave() },
        ) {
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.width(236.dp).drawBehind {
                    drawRoundRect(Color.Black, Offset(5.dp.toPx(), 6.dp.toPx()), size, androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()))
                }.background(Color.White, shape).border(3.dp, Theme.ink, shape).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, style = display(15f, Theme.ink))
                Text(sub, style = ui(13f, color = Theme.ink.copy(alpha = 0.7f)))
            }
            // The bubble's point, towards the chip.
            Box(Modifier.align(Alignment.TopEnd).offset(x = (-24).dp, y = (-8).dp).size(14.dp).graphicsLayer { rotationZ = 45f }.background(Color.White).drawBehind {
                drawRect(Theme.ink, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                drawRect(Theme.ink, size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
            })
        }
    }
}
