package com.apticks.app.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.rounded.Create
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.Continuous
import com.apticks.app.design.FitText
import com.apticks.app.design.Haptics
import com.apticks.app.design.Mark
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.Unbounded
import com.apticks.app.design.hand
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.popSpec
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.domain.Me
import com.apticks.app.domain.grouped
import com.apticks.app.domain.tierFor
import com.apticks.app.onboarding.Tilt
import com.apticks.app.onboarding.position
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.tikoHeight
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Rows and notes give under the finger: a springy press and a light tap (Press.swift).
fun Modifier.press(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 1f else 0f, swiftSpring(0.28, 0.62), label = "press")
    val haptics = rememberHaptics()
    LaunchedEffect(pressed) { if (pressed) haptics.impact(Haptics.Impact.Light, 0.7f) }
    this.graphicsLayer { val s = 1f - 0.035f * k; scaleX = s; scaleY = s }
        .drawWithContent { drawContent(); if (k > 0f) drawRect(Color.Black.copy(alpha = 0.04f * k), blendMode = BlendMode.SrcAtop) }
        .clickable(source, null, onClick = onClick)
}

// A red-pen remark, slightly askew.
@Composable
fun RedPen(text: String, size: Float = 16f, tilt: Float = -3f, modifier: Modifier = Modifier) {
    Text(text, style = hand(size, Theme.redSoft), modifier = modifier.graphicsLayer { rotationZ = tilt })
}

// The pendulum: θ'' = −k·sin(θ − rest) − c·θ'.
class Swing {
    var theta = 0.3 // hung up a little off-centre, so it swings in
        private set
    private var omega = 0.0
    private var last: Double? = null
    private var held: Double? = null
    private var previousHeld: Double? = null
    private var heldVelocity = 0.0
    private val k = 16.0 // stiffness: about a 1.6 s swing
    private val damping = 0.9

    fun step(now: Double, rest: Double): Double {
        val l = last
        last = now
        if (l == null) return theta
        val dt = min(1.0 / 30, now - l)
        held?.let { h ->
            if (previousHeld != null && dt > 0) heldVelocity = (h - previousHeld!!) / dt
            previousHeld = h
            theta = h
            omega = heldVelocity
            return theta
        }
        // A slow breeze, so it never hangs perfectly still.
        val r = rest + 0.04 * sin(now * 0.9) + 0.015 * sin(now * 2.3 + 1)
        val n = 4
        val hstep = dt / n
        repeat(n) {
            omega += (-k * sin(theta - r) - damping * omega) * hstep
            theta += omega * hstep
        }
        return theta
    }

    // A finger pushing the bottom of the card sideways.
    fun push(offset: Float) { held = max(-0.9, min(0.9, -offset / 220.0)) }

    fun release(velocity: Float) {
        held = null
        previousHeld = null
        omega = max(-6.0, min(6.0, heldVelocity - velocity / 600.0))
    }

    fun flick() { omega += (if (theta >= 0) 1 else -1) * 3.0 }
}

private const val PIVOT_Y = 50f
private const val CARD_HEIGHT = 238f

// Your player card, hung on a lanyard (IDBadge.swift). It swings as a
// damped pendulum: it settles towards real "down" as you tilt the phone, a
// light breeze keeps it moving, a tap flicks it and a finger can push it
// sideways. A holographic seal and a sheen of light move with the swing.
@Composable
fun IDBadge(me: Me, overall: Int, saved: Boolean, tilt: Tilt, onEdit: () -> Unit) {
    val swing = remember { Swing() }
    var theta by remember { mutableDoubleStateOf(swing.theta) }
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { while (true) withFrameNanos { theta = swing.step(it / 1e9, -tilt.x * 0.38) } }
    Box(Modifier.fillMaxWidth().padding(bottom = 30.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height((PIVOT_Y + CARD_HEIGHT + 30).dp).pointerInput(Unit) {
                val tracker = VelocityTracker()
                var total = 0f
                detectHorizontalDragGestures(onDragStart = { tracker.resetTracking(); total = 0f }, onDragEnd = {
                    swing.release(tracker.calculateVelocity().x / density)
                }) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    total += amount
                    swing.push(total / density)
                }
            },
        ) {
            val w = maxWidth.value
            val width = min(w - 40, 320f)
            val pivot = Offset(w / 2, PIVOT_Y)
            // Two straps from above meeting at the clip.
            Canvas(Modifier.fillMaxSize()) {
                val d = density
                for (side in floatArrayOf(-1f, 1f)) {
                    val a = Offset((pivot.x + side * 70) * d, -20 * d)
                    val b = Offset((pivot.x + side * 7) * d, (pivot.y - 8) * d)
                    drawLine(Theme.limeEdge, a, b, 11 * d, StrokeCap.Round)
                    drawLine(Theme.ink.copy(alpha = 0.35f), a, b, 1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * d, 5 * d)))
                }
                drawCircle(hex("c3c9d6"), 9 * d, Offset(pivot.x * d, (pivot.y - 7) * d))
                drawCircle(Theme.ink.copy(alpha = 0.5f), 9 * d - d, Offset(pivot.x * d, (pivot.y - 7) * d), style = Stroke(2 * d))
            }
            Box(Modifier.position(pivot.x, pivot.y + CARD_HEIGHT / 2).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0f); rotationZ = Math.toDegrees(theta).toFloat()
            }) {
                Card(me, overall, saved, width, theta, tilt) { swing.flick(); haptics.impact(Haptics.Impact.Light) }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).offset(y = 26.dp).height(36.dp).background(Theme.surface, CircleShape).border(1.dp, Theme.line, CircleShape)
            .press(onEdit).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            com.apticks.app.design.SymbolIcon(androidx.compose.material.icons.Icons.Rounded.Create, 13f, Theme.text)
            Text("Edit profile", style = ui(13f, Bold))
        }
    }
}

@Composable
private fun Card(me: Me, overall: Int, saved: Boolean, width: Float, theta: Double, tilt: Tilt, onTap: () -> Unit) {
    val tier = tierFor(overall)
    val shape = Continuous(16.dp)
    Box(Modifier.size(width.dp, CARD_HEIGHT.dp)) {
        Column(
            Modifier.fillMaxSize().shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
                .clip(shape).background(Theme.text).clickable(remember { MutableInteractionSource() }, null, onClick = onTap)
                .drawWithContent {
                    drawContent()
                    // A sheen sliding across the laminate as it swings.
                    val sw = size.width * 0.45f
                    val x = size.width / 2 - sw / 2 + ((theta * 420 + tilt.x * 60) * density).toFloat()
                    rotate(20f, Offset(x + sw / 2, size.height / 2)) {
                        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), x, x + sw),
                            Offset(x, -size.height), Size(sw, size.height * 3), blendMode = BlendMode.Softlight)
                    }
                },
        ) {
            Row(Modifier.fillMaxWidth().height(36.dp).background(Theme.ink).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(18f)
                Text("APTICKS", style = mono(12f, Theme.lime).copy(letterSpacing = 2.4.sp))
                Spacer(Modifier.weight(1f))
                Text("PLAYER CARD", style = mono(10f, Theme.lime.copy(alpha = 0.7f), Semibold).copy(letterSpacing = 1.4.sp))
            }
            Row(Modifier.padding(horizontal = 14.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(80.dp, 98.dp).background(Theme.raised, RoundedCornerShape(10.dp)).border(1.dp, Theme.ink.copy(alpha = 0.15f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Avatar(me.name, 64f)
                    Text("PHOTO", style = mono(7f, Theme.muted).copy(letterSpacing = 1.5.sp), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Field("NAME", if (me.hasGuestName) "—" else me.name)
                    Field("COLLEGE", me.college ?: "—")
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Field("BATCH", me.gradYear?.let { "’${it.toString().takeLast(2)}" } ?: "—")
                        Field("TIER", tier.name)
                    }
                    Field("OVERALL", grouped(overall), big = true)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                Barcode(me.id, Modifier.size(120.dp, 26.dp))
                Text("No. " + me.id.replace("-", "").take(8).uppercase(), style = mono(10f, Theme.ink.copy(alpha = 0.6f), Semibold))
                Spacer(Modifier.weight(1f))
                Hologram(theta * 3 + tilt.x * 1.5, Modifier.size(40.dp))
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(top = 58.dp, end = 12.dp)) { CardStamp(if (saved) "VERIFIED" else "GUEST", if (saved) Theme.violetStrong else Theme.red) }
        // The metal clip the card hangs from.
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp).size(46.dp, 22.dp)
            .background(Brush.verticalGradient(listOf(hex("e8ecf3"), hex("8b93a7"), hex("d5dae4"))), RoundedCornerShape(5.dp))
            .border(1.dp, Theme.ink.copy(alpha = 0.35f), RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(24.dp, 5.dp).background(Theme.ink.copy(alpha = 0.55f), CircleShape))
        }
        // Tiko rides on top of the card.
        Box(Modifier.align(Alignment.TopEnd).offset(x = (-26).dp, y = (-tikoHeight(54f) + 6).dp)) { Tiko(TikoMood.Wave, 54f) { onTap() } }
    }
}

@Composable
private fun Field(label: String, value: String, big: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = mono(8f, Theme.ink.copy(alpha = 0.45f)).copy(letterSpacing = 1.4.sp))
        FitText(value, if (big) mono(20f, Theme.ink) else ui(14f, Bold, Theme.ink), minScale = 0.7f)
    }
}

// Bars from the player id, like the code on a hall ticket.
@Composable
private fun Barcode(seed: String, modifier: Modifier) {
    Canvas(modifier) {
        var h = 1469598103934665603uL
        var x = 0f
        val bytes = seed.toByteArray()
        if (bytes.isEmpty()) return@Canvas
        for (i in 0 until 48) {
            h = (h xor bytes[i % bytes.size].toUByte().toULong()) * 1099511628211uL
            val w = (1 + (h % 3uL).toInt()) * density
            if (x + w > size.width) break
            if (h % 5uL != 0uL) drawRect(Theme.ink, Offset(x, 0f), Size(w, size.height))
            x += w + (1 + ((h shr 7) % 2uL).toInt()) * density
        }
    }
}

// A holographic seal whose rainbow turns as the card moves.
@Composable
private fun Hologram(phase: Double, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            rotate(Math.toDegrees(phase).toFloat()) {
                drawCircle(Brush.sweepGradient(listOf(Theme.lime, Theme.cyan, Theme.violet, Theme.redSoft, Theme.orange, Theme.lime), center))
            }
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent),
                Offset(size.width * (0.35f + 0.1f * sin(phase).toFloat()), size.height * 0.3f), 22 * density))
            drawCircle(Color.White.copy(alpha = 0.8f), size.minDimension / 2 - 0.75f * density, style = Stroke(1.5f * density))
        }
        Box(Modifier.graphicsLayer { alpha = 0.85f }) { Mark(22f) }
    }
}

// A rubber stamp, slammed on when the card appears.
@Composable
private fun CardStamp(text: String, color: Color) {
    val landed = remember { Animatable(0f) }
    LaunchedEffect(Unit) { landed.animateTo(1f, popSpec(0.45, 0.6)) }
    val k = landed.value
    Box(Modifier.graphicsLayer { alpha = (0.85f * k).coerceIn(0f, 0.85f); val s = 2.4f - 1.4f * k; scaleX = s; scaleY = s; rotationZ = -14f }
        .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(7.dp)).padding(2.dp)) {
        Text(text, style = androidx.compose.ui.text.TextStyle(fontFamily = Unbounded, fontWeight = androidx.compose.ui.text.font.FontWeight.Black, fontSize = (13f * 0.9f).sp, color = color, letterSpacing = 2.sp),
            modifier = Modifier.border(2.5.dp, color, RoundedCornerShape(5.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

