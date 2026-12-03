package com.apticks.app.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.Ease
import com.apticks.app.design.Haptics
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.popSpec
import com.apticks.app.design.rounded
import com.apticks.app.design.sticker
import com.apticks.app.design.trimPath
import com.apticks.app.design.ui
import com.apticks.app.tiko.TikoHop
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.TikoMove
import com.apticks.app.tiko.TikoPlay
import com.apticks.app.tiko.tikoHeight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: Hello
// Tiko swings in on a trapeze, lets go at the top of a forward swing,
// backflips through the air and lands on a platform with a squash and a
// puff of dust. The swing is a real damped pendulum, and the flight a rigid
// body thrown with the speed it had when it let go.

@Composable
fun SwingScene(start: Double?) {
    val size = 104f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val rig = SwingRig.make(w, h, size)
        SceneHaptics(start, listOf(rig.releaseAt to Haptics.Impact.Light, rig.landAt to Haptics.Impact.Medium))
        SceneTimeline(start, rig.landAt + 1.2) { t ->
            Box(Modifier.fillMaxSize()) {
                Canvas(Modifier.fillMaxSize()) { rig.drawRig(this, t) }
                // The platform Tiko lands on.
                Box(Modifier.position(rig.landFeet.x, rig.ground + 9).size((size * 1.35f).dp, 18.dp).sticker(9.dp, Theme.limePop).background(Theme.lime, rounded(9)))
                Dust(t - rig.landAt, rig.landFeet)
                TikoActor(rig.pose(t), size)
                if (t > rig.hold + 0.25 && t < rig.releaseAt) {
                    val p = rig.pose(t).feet
                    val side = if (p.x > w * 0.55f) -1f else 1f
                    Speech("Wheee!", Theme.lime, Modifier.position(p.x + side * size * 0.75f, p.y - size * 1.25f))
                }
            }
        }
    }
}

class SwingRig private constructor(w: Float, h: Float, val tiko: Float) {
    val anchor = Offset(w * 0.36f, -30f)
    val length = h * 0.5f
    val ground = h * 0.9f
    val hold = 0.2 // a beat before the swing starts
    val releaseAt: Double
    val landAt: Double
    val landFeet: Offset
    private val swing: List<Double> // rope angle, 120 a second, until release
    private val after: List<Double> // the empty trapeze swinging on
    private val launch: Offset
    private val vx: Double
    private val vy: Double
    private val spinFrom: Double
    private val flightTime: Double
    private val tikoH = tikoHeight(tiko)
    // Hands (arms up, holding the bar) to the middle of the body, upright.
    private val handsToCentre = tikoH * (62f - 46f) / 124f

    companion object {
        private const val RATE = 120.0
        private const val G = 2_600.0
        private val cache = HashMap<String, SwingRig>()
        fun make(w: Float, h: Float, tiko: Float) = cache.getOrPut("${w.toInt()}x${h.toInt()}") { SwingRig(w, h, tiko) }
    }

    init {
        // θ'' = −(g/L)·sin θ − c·θ', from far back on the left.
        fun simulate(theta0: Double, omega0: Double, seconds: Double, damping: Double, stopAtRelease: Boolean): Pair<List<Double>, Double> {
            var theta = theta0
            var omega = omega0
            val angles = mutableListOf<Double>()
            var crossings = 0
            val dt = 1 / (RATE * 4)
            var step = 0
            while (step * dt < seconds) {
                if (step % 4 == 0) angles += theta
                val before = theta
                omega += (-(G / length) * sin(theta) - damping * omega) * dt
                theta += omega * dt
                step++
                // Let go the second time it swings up past ~18° going forward.
                if (stopAtRelease && before < 0.32 && theta >= 0.32 && omega > 0) {
                    crossings++
                    if (crossings == 2) { angles += theta; return angles to omega }
                }
            }
            return angles to omega
        }
        val (sw, omega) = simulate(-1.02, 0.0, 4.0, 0.3, true)
        swing = sw
        val theta = sw.last()
        releaseAt = hold + (sw.size - 1) / RATE
        after = simulate(theta, omega, 2.0, 0.9, false).first
        fun centre(th: Double): Offset {
            val bar = Offset((anchor.x + length * sin(th)).toFloat(), (anchor.y + length * cos(th)).toFloat())
            val phi = -th
            return Offset((bar.x - handsToCentre * sin(phi)).toFloat(), (bar.y + handsToCentre * cos(phi)).toFloat())
        }
        val c1 = centre(theta)
        val c0 = centre(if (sw.size > 1) sw[sw.size - 2] else theta)
        launch = c1
        vy = (c1.y - c0.y) * RATE
        spinFrom = -theta * 180 / PI
        // Fall to the ground: ½g·τ² + vy·τ − drop = 0.
        val drop = (ground - tikoH / 2 - c1.y).toDouble()
        val tau = (-vy + sqrt(vy * vy + 2 * G * drop)) / G
        flightTime = tau
        // Land on the platform's spot, whatever the screen width.
        val target = w * 0.7f
        vx = (target - c1.x) / tau
        landAt = releaseAt + tau
        landFeet = Offset(target, ground)
    }

    private fun angleAt(t: Double): Double {
        val i = min(swing.size - 1, max(0, ((t - hold) * RATE).roundToInt()))
        return if (t < hold) swing[0] else swing[i]
    }

    fun pose(t: Double): TikoPose {
        if (t < releaseAt) {
            val theta = angleAt(t)
            val bar = Offset((anchor.x + length * sin(theta)).toFloat(), (anchor.y + length * cos(theta)).toFloat())
            val phi = -theta
            val c = Offset((bar.x - handsToCentre * sin(phi)).toFloat(), (bar.y + handsToCentre * cos(phi)).toFloat())
            return TikoPose(Offset(c.x, c.y + tikoH / 2), TikoMood.Cheer, rotation = phi * 180 / PI)
        }
        if (t < landAt) {
            val tau = t - releaseAt
            val c = Offset((launch.x + vx * tau).toFloat(), (launch.y + vy * tau + 0.5 * G * tau * tau).toFloat())
            // A backflip, finishing upright just before touchdown.
            val spin = spinFrom + (-360 - spinFrom) * Ease.bezier(0.3, 0.6, 0.4, 1.0)(min(1.0, tau / (flightTime * 0.92)))
            return TikoPose(Offset(c.x, c.y + tikoH / 2), TikoMood.Giggle, sx = 0.95, sy = 1.06, rotation = spin)
        }
        val (sx, sy) = Landing.squash(t, landAt)
        return TikoPose(landFeet, if (t > landAt + 0.35) TikoMood.Wave else TikoMood.Cheer, still = t < landAt + 0.4, sx = sx, sy = sy)
    }

    // The ropes and bar, swinging with Tiko and then on their own.
    fun drawRig(s: androidx.compose.ui.graphics.drawscope.DrawScope, t: Double) = with(s) {
        val d = density
        val theta: Double
        var alpha = 1f
        if (t < releaseAt) theta = angleAt(t) else {
            val i = min(after.size - 1, ((t - releaseAt) * RATE).roundToInt())
            theta = after[max(0, i)]
            alpha = max(0.0, 1 - (t - releaseAt) / 1.1).toFloat()
        }
        if (alpha <= 0f) return@with
        val bar = Offset((anchor.x + length * sin(theta)).toFloat(), (anchor.y + length * cos(theta)).toFloat())
        val half = tiko * 0.42f
        val ax = cos(theta).toFloat()
        val ay = -sin(theta).toFloat()
        val left = Offset(bar.x - ax * half, bar.y - ay * half)
        val right = Offset(bar.x + ax * half, bar.y + ay * half)
        fun p(o: Offset) = Offset(o.x * d, o.y * d)
        drawLine(Theme.soft.copy(alpha = 0.75f), p(Offset(anchor.x - 10, anchor.y)), p(left), 2 * d, alpha = alpha)
        drawLine(Theme.soft.copy(alpha = 0.75f), p(Offset(anchor.x + 10, anchor.y)), p(right), 2 * d, alpha = alpha)
        drawLine(Theme.ink, p(left), p(right), 9 * d, StrokeCap.Round, alpha = alpha)
        drawLine(Theme.orange, p(left), p(right), 5.5f * d, StrokeCap.Round, alpha = alpha)
    }
}

// MARK: Quick Match
// Tiko hops onto a question card, thinks, tries option A (wrong, so it shakes
// its head), hops over to B, and B lights up with +145 and a burst of
// confetti while the timer stops.

private enum class OptionState { Idle, Wrong, Right }

@Composable
fun DuelScene(start: Double?) {
    val size = 54f
    val enter = 0.15
    val toA = 1.75
    val toB = 2.95
    val done = 6.0
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val cardW = min(w - 48, 340f)
        val cardX = (w - cardW) / 2
        val cardTop = h * 0.2f
        val cardH = h * 0.74f
        val gap = 10f
        val optW = (cardW - 32 - gap) / 2
        val optH = 46f
        val row1 = cardTop + cardH - 16 - 2 * optH - gap
        val optionA = Offset(cardX + 16 + optW / 2, row1)
        val optionB = Offset(cardX + 16 + optW * 1.5f + gap, row1)
        val perch = Offset(cardX + 44, cardTop)
        val hops = listOf(
            TikoHop(Offset(-40f, cardTop - 30), perch, enter, 70f),
            TikoHop(perch, optionA, toA, 60f),
            TikoHop(optionA, optionB, toB, 55f),
        )
        SceneHaptics(start, listOf(hops[0].touchdown to Haptics.Impact.Light, hops[1].touchdown to Haptics.Impact.Soft, hops[2].touchdown to Haptics.Impact.Medium))
        SceneTimeline(start, done) { t ->
            val answered = t > hops[2].touchdown
            val wrong = t > hops[1].touchdown
            Box(Modifier.fillMaxSize()) {
                // The fuse burns while Tiko decides, and stops at the answer.
                val left = if (answered) 0.62f else (1 - 0.38 * phase(t, 0.9, toB + 0.45, Ease.Linear)).toFloat()
                Column(
                    Modifier.position(cardX + cardW / 2, cardTop + cardH / 2).size(cardW.dp, cardH.dp).sticker(20.dp).card(20, border = Theme.line, width = 2.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SceneSubjects(t)
                    Row {
                        Text("Question 1 of 5", style = ui(12f, Semibold, Theme.muted))
                        Spacer(Modifier.weight(1f))
                        Text(if (answered) "You 145" else "You 0", style = mono(12f, if (answered) Theme.lime else Theme.soft))
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).background(Theme.line, CircleShape)) {
                        Box(Modifier.fillMaxWidth(left).height(6.dp).background(Theme.lime, CircleShape))
                    }
                    Text("The cost price of 20 articles equals the selling price of 16. Profit %?", style = ui(15f, Semibold).copy(lineHeight = (15f * 1.2f + 2f).let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) }))
                }
                SceneOption("A", "20%", optionA, optW, optH, if (wrong && !answered) OptionState.Wrong else OptionState.Idle)
                SceneOption("B", "25%", optionB, optW, optH, if (answered) OptionState.Right else OptionState.Idle)
                SceneOption("C", "16%", Offset(optionA.x, row1 + optH + gap), optW, optH, OptionState.Idle)
                SceneOption("D", "30%", Offset(optionB.x, row1 + optH + gap), optW, optH, OptionState.Idle)
                // +145 floats up off the right answer.
                if (answered) {
                    val k = phase(t, hops[2].touchdown, hops[2].touchdown + 1.1, Ease.Out)
                    Text("+145", style = mono(22f, Theme.lime).copy(shadow = Shadow(Theme.lime.copy(alpha = 0.5f), blurRadius = 16f)),
                        modifier = Modifier.position(optionB.x + 46, (row1 - 30 - 60 * k).toFloat()).graphicsLayer {
                            val s = (0.6 + 0.5 * min(1.0, k * 2.5)).toFloat(); scaleX = s; scaleY = s
                            alpha = if (k < 0.75) 1f else (1 - (k - 0.75) / 0.25).toFloat()
                        })
                }
                Burst(t - hops[2].touchdown, Offset(optionB.x, row1), 22, 0.8)
                val pose = when {
                    t < hops[0].end -> TikoPose.on(hops[0], t, TikoMood.Happy)
                    t < hops[1].start -> TikoPose(hops[0].to, TikoMood.Think, still = false)
                    t < hops[1].end -> TikoPose.on(hops[1], t, TikoMood.Point)
                    t < hops[2].start -> TikoPose(hops[1].to, TikoMood.Sad)
                    t < hops[2].end -> TikoPose.on(hops[2], t, TikoMood.Happy)
                    else -> TikoPose(hops[2].to, TikoMood.Cheer, still = false)
                }
                val play = when {
                    t > hops[2].end -> TikoPlay(TikoMove.Boing, 2)
                    t > hops[1].end + 0.05 && t < hops[2].start -> TikoPlay(TikoMove.Droop, 1)
                    else -> null
                }
                TikoActor(pose, size, play)
                if (t > hops[0].end + 0.1 && t < toA) Speech("Hmm…", modifier = Modifier.position(perch.x + 52, perch.y - 70))
                if (wrong && t < toB) Speech("Nope!", Theme.redSoft, Modifier.position(optionA.x + 34, row1 - 72))
            }
        }
    }
}

@Composable
private fun SceneOption(key: String, text: String, top: Offset, width: Float, height: Float, state: OptionState) {
    val (fill, border, bubble, ink) = when (state) {
        OptionState.Idle -> listOf(Theme.raised, Theme.field, Color.Transparent, Theme.muted)
        OptionState.Wrong -> listOf(Theme.redTint, Theme.red, Theme.red, Theme.ink)
        OptionState.Right -> listOf(Theme.limeTint, Theme.lime, Theme.lime, Theme.ink)
    }
    val scale by animateFloatAsState(if (state == OptionState.Right) 1.04f else 1f, popSpec(), label = "opt")
    Row(
        Modifier.position(top.x, top.y + height / 2).graphicsLayer { scaleX = scale; scaleY = scale }
            .size(width.dp, height.dp).card(14, fill, border, 2.dp).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).background(bubble, CircleShape).border(2.dp, if (state == OptionState.Idle) Theme.lineStrong else bubble, CircleShape), contentAlignment = Alignment.Center) {
            if (state == OptionState.Right) SymbolIcon(Sym.check, 10f, ink) else Text(key, style = mono(11f, ink))
        }
        Text(text, style = ui(15f, Semibold))
    }
}

// MARK: Challenges
// Tiko hops in and points, your link flies along an arc to a friend, their
// "?" flips over to show they've accepted, and a VS stamp slams down
// between you.

@Composable
fun ChallengeScene(start: Double?) {
    val size = 66f
    val fly = 0.95
    val arrive = 1.85
    val stamp = 2.45
    val done = 4.5
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val you = Offset(w * 0.2f, h * 0.38f)
        val friend = Offset(w * 0.8f, h * 0.38f)
        val ground = h * 0.9f
        val hopIn = TikoHop(Offset(-50f, ground), Offset(w * 0.5f, ground), 0.1, 90f)
        val control = Offset(w * 0.5f, h * 0.02f)
        val a = Offset(you.x, you.y - 44)
        val b = Offset(friend.x, friend.y - 44)
        SceneHaptics(start, listOf(hopIn.touchdown to Haptics.Impact.Light, arrive to Haptics.Impact.Soft, stamp + 0.3 to Haptics.Impact.Heavy))
        SceneTimeline(start, done) { t ->
            val k = phase(t, fly, arrive)
            Box(Modifier.fillMaxSize()) {
                // The link's trail.
                Canvas(Modifier.fillMaxSize()) {
                    val d = density
                    val p = Path().apply { moveTo(a.x * d, a.y * d); quadraticBezierTo(control.x * d, control.y * d, b.x * d, b.y * d) }
                    if (k > 0) drawPath(trimPath(p, 0f, k.toFloat()), Theme.lime.copy(alpha = 0.55f),
                        style = Stroke(2.5f * d, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 7 * d))))
                }
                ScenePlayer(you, "You", Theme.lime) { Avatar("Player You", 64f) }
                // The friend's side turns over like a card when the link lands.
                val flip = phase(t, arrive, arrive + 0.4)
                val revealed = flip > 0.5
                ScenePlayer(friend, if (revealed) "Riya" else "Friend", if (revealed) Theme.orange else Theme.line) {
                    Box(Modifier.graphicsLayer { scaleX = abs(cos(flip * PI)).toFloat() }) {
                        if (revealed) Avatar("Riya Kapoor", 64f)
                        else Box(Modifier.size(64.dp).background(Theme.orangeTint, CircleShape).drawBehind {
                            drawCircle(Theme.orange.copy(alpha = 0.7f), this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                        }, contentAlignment = Alignment.Center) { Text("?", style = display(24f, Theme.orange)) }
                    }
                }
                if (t > arrive + 0.35) {
                    val s = (0.6 + 0.4 * phase(t, arrive + 0.35, arrive + 0.7, Ease.bezier(0.34, 1.56, 0.64, 1.0))).toFloat()
                    Row(Modifier.position(friend.x, friend.y + 58).graphicsLayer { scaleX = s; scaleY = s }.background(Theme.lime, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SymbolIcon(Sym.check, 11f, Theme.ink)
                        Text("Accepted", style = ui(11f, Bold, Theme.ink))
                    }
                }
                if (t > fly && t < arrive + 0.1) {
                    val p = quad(a, control, b, k)
                    val tan = quad(a, control, b, min(1.0, k + 0.02))
                    val s = (0.8 + 0.3 * sin(k * PI)).toFloat()
                    Row(Modifier.position(p.x, p.y).graphicsLayer {
                        rotationZ = (atan2((tan.y - p.y).toDouble(), (tan.x - p.x).toDouble()) * 0.5 * 180 / PI).toFloat(); scaleX = s; scaleY = s
                    }.background(Theme.lime, CircleShape).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SymbolIcon(Sym.link, 12f, Theme.ink)
                        Text("apticks.app/c/K3Q9", style = mono(11f, Theme.ink, Semibold), softWrap = false)
                    }
                }
                // VS, slammed on like a stamp.
                if (t > stamp) {
                    val s = phase(t, stamp, stamp + 0.35, Ease.bezier(0.34, 1.56, 0.64, 1.0)).toFloat()
                    Text("VS", style = display(26f, Theme.ink), modifier = Modifier.position(w * 0.5f, you.y).graphicsLayer {
                        val sc = 2.2f - 1.2f * s; scaleX = sc; scaleY = sc; rotationZ = -8f; alpha = min(1f, s * 3)
                    }.sticker(10.dp, hex("6b3415")).background(Theme.orange, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp))
                }
                Burst(t - stamp - 0.25, Offset(w * 0.5f, you.y), 24, 0.9)
                val pose = when {
                    t < hopIn.end -> TikoPose.on(hopIn, t, TikoMood.Happy)
                    t < stamp + 0.2 -> TikoPose(hopIn.to, TikoMood.Point)
                    else -> TikoPose(hopIn.to, TikoMood.Cheer, still = false)
                }
                TikoActor(pose, size, if (t > stamp + 0.2) TikoPlay(TikoMove.Boing, 1) else null)
            }
        }
    }
}

private fun quad(a: Offset, c: Offset, b: Offset, k: Double): Offset {
    val u = 1 - k
    return Offset((u * u * a.x + 2 * u * k * c.x + k * k * b.x).toFloat(), (u * u * a.y + 2 * u * k * c.y + k * k * b.y).toFloat())
}

@Composable
private fun ScenePlayer(at: Offset, label: String, ring: Color, avatar: @Composable () -> Unit) {
    Column(Modifier.position(at.x, at.y + 14), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.background(ring, CircleShape).padding(3.dp).background(Theme.ink, CircleShape).padding(3.dp)) { avatar() }
        Text(label, style = ui(13f, Bold))
    }
}


// The three subjects pop in along the top of the duel card, Aptitude picked
// (this card's question), like the tabs on Home (DuelScene.subjects on iOS).
@Composable
private fun SceneSubjects(t: Double) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        com.apticks.app.domain.Subject.entries.forEachIndexed { i, s ->
            val look = com.apticks.app.design.SubjectLook.of(s)
            val on = s == com.apticks.app.domain.Subject.Aptitude
            val k = phase(t, 0.35 + i * 0.12, 0.75 + i * 0.12, Ease.Out).toFloat()
            val ink = if (on) Theme.ink else look.fill
            Row(
                Modifier
                    .graphicsLayer { scaleX = 0.6f + 0.4f * k; scaleY = 0.6f + 0.4f * k; alpha = k }
                    .height(24.dp)
                    .background(if (on) look.fill else look.fill.copy(alpha = 0.12f), CircleShape)
                    .border(1.5.dp, if (on) look.edge else look.fill.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(look.glyph, style = mono(10f, ink))
                Text(s.label, style = ui(11f, Bold, ink))
            }
        }
    }
}
