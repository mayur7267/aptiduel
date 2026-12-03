package com.apticks.app.onboarding

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.design.CollegePicker
import com.apticks.app.design.Ease
import com.apticks.app.design.Haptics
import com.apticks.app.design.Heavy
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rounded
import com.apticks.app.design.sticker
import com.apticks.app.design.svgPath
import com.apticks.app.design.tap
import com.apticks.app.design.ui
import com.apticks.app.domain.TIERS
import com.apticks.app.domain.grouped
import com.apticks.app.tiko.TikoHop
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.TikoMove
import com.apticks.app.tiko.TikoPlay
import com.apticks.app.tiko.tikoHeight
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: Rating
// A staircase of the six tiers. Tiko hops up one step at a time, the rating
// counting up as it lands, and a trophy pops at the top.

private val STEP_COLORS = listOf(Theme.raised, Theme.lineStrong, hex("4a4380"), Theme.violetStrong, Theme.violet, Theme.lime)

@Composable
fun ClimbScene(start: Double?) {
    val size = 46f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val count = TIERS.size
        val left = 20f
        val stepW = (w - left * 2 - 20) / count
        val stepH = h * 0.105f
        val base = h * 0.94f
        val x0 = left + 20
        val tops = (0 until count).map { i -> Offset(x0 + stepW * (i + 0.5f), base - stepH * (i + 1)) }
        val hops = tops.mapIndexed { i, top -> TikoHop(if (i == 0) Offset(x0 - 26, base) else tops[i - 1], top, 0.55 + i * 0.5, 42f, 0.42) }
        val landed = hops.last().touchdown
        SceneHaptics(start, hops.mapIndexed { i, hop -> hop.touchdown to if (i == hops.size - 1) Haptics.Impact.Heavy else Haptics.Impact.Light })
        SceneTimeline(start, landed + 2) { t ->
            val reached = hops.indexOfLast { t >= it.touchdown }.takeIf { it >= 0 }
            Box(Modifier.fillMaxSize()) {
                for (i in 0 until count) {
                    val lit = (reached ?: -1) >= i
                    val height = stepH * (i + 1)
                    val fill by animateColorAsState(STEP_COLORS[i].copy(alpha = if (lit) 1f else 0.45f), easeOut(0.2), label = "step")
                    Box(
                        Modifier.position(tops[i].x, tops[i].y + height / 2).size((stepW - 4).dp, height.dp)
                            .background(fill, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 2.dp, bottomEnd = 2.dp)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        // Shrinks to fit the bar like iOS's minimumScaleFactor(0.6).
                        com.apticks.app.design.FitText(TIERS[i].name.uppercase(),
                            style = ui(7.5f, Heavy, if (i == TIERS.size - 1) Theme.ink else Theme.text.copy(alpha = if (lit) 0.95f else 0.6f)).copy(letterSpacing = 0.3.sp),
                            modifier = Modifier.padding(horizontal = 2.dp).padding(top = 7.dp), minScale = 0.6f)
                    }
                }
                val rating = reached?.let { TIERS[it].min } ?: 1_000
                val tier = reached?.let { TIERS[it].name } ?: "Fresher"
                Row(
                    Modifier.position(left + 92, h * 0.1f).card(14, border = Theme.violet.copy(alpha = 0.4f)).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    SymbolIcon(Sym.shieldFill, 17f, Theme.violet)
                    Column {
                        RollingNumber(grouped(rating), mono(18f))
                        Text(tier, style = ui(11f, Semibold, Theme.violet))
                    }
                }
                // A trophy pops up over the top step.
                if (t > landed) {
                    val k = phase(t, landed + 0.05, landed + 0.45, Ease.bezier(0.34, 1.56, 0.64, 1.0)).toFloat()
                    Box(Modifier.position(tops[count - 1].x, (tops[count - 1].y - tikoHeight(size) - 26 - 8 * sin(t * 3)).toFloat()).graphicsLayer { scaleX = k; scaleY = k }) {
                        SymbolIcon(Sym.trophy, 30f, Theme.lime)
                    }
                }
                Burst(t - landed - 0.1, tops[count - 1], 26, 0.85)
                val pose = run {
                    if (t < hops[0].start) return@run TikoPose(Offset(hops[0].values(0.0)[0].toFloat(), hops[0].values(0.0)[1].toFloat()), TikoMood.Happy)
                    hops.forEachIndexed { i, hop ->
                        val next = if (i + 1 < hops.size) hops[i + 1].start else Double.MAX_VALUE
                        if (t < hop.end) return@run TikoPose.on(hop, t, TikoMood.Happy)
                        if (t < next) return@run TikoPose(hop.to, if (i == hops.size - 1) TikoMood.Cheer else TikoMood.Happy, still = i != hops.size - 1)
                    }
                    TikoPose(hops.last().to, TikoMood.Cheer, still = false)
                }
                TikoActor(pose, size, if (t > landed + 0.1) TikoPlay(TikoMove.Boing, 1) else null)
            }
        }
    }
}

// .contentTransition(.numericText()): the digits that change roll in.
@Composable
fun RollingNumber(text: String, style: androidx.compose.ui.text.TextStyle) {
    androidx.compose.animation.AnimatedContent(text, transitionSpec = {
        (androidx.compose.animation.slideInVertically(com.apticks.app.design.snappy()) { it / 2 } + androidx.compose.animation.fadeIn(com.apticks.app.design.snappy())) togetherWith
            (androidx.compose.animation.slideOutVertically(com.apticks.app.design.snappy()) { -it / 2 } + androidx.compose.animation.fadeOut(com.apticks.app.design.snappy()))
    }, label = "number") { Text(it, style = style) }
}


// MARK: About you
// Tiko drops onto a name tag and reacts as you type: thinking while it's
// empty, a happy jump once the name is long enough.

@Composable
fun NameScene(start: Double?, model: OnboardingModel, focus: FocusRequester, focused: Boolean, onFocus: (Boolean) -> Unit) {
    val size = 88f
    var picking by remember { mutableStateOf(false) }
    var cheers by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val valid = model.nameIsValid
    LaunchedEffect(valid) { if (valid) cheers++ }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val tagTop = maxHeight.value * 0.36f
        val perch = Offset(w * 0.5f + 70, tagTop)
        val fall = sqrt(2 * (perch.y + 120.0) / 2_600)
        SceneHaptics(start, listOf(fall to Haptics.Impact.Medium))
        // Tapping around the tag puts the keyboard away.
        Box(Modifier.fillMaxSize().tap { focusManager.clearFocus() })
        Column(
            Modifier.fillMaxWidth().offset(y = tagTop.dp).padding(horizontal = 24.dp).sticker(22.dp).card(22, border = Theme.line, width = 2.dp).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("HELLO, MY NAME IS", style = mono(11f, Theme.ink).copy(letterSpacing = 1.4.sp),
                modifier = Modifier.background(Theme.lime, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
            val underline = if (valid) Theme.lime else Theme.line
            Box(Modifier.fillMaxWidth().drawBehind { drawRect(underline, Offset(0f, this.size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(this.size.width, 2.dp.toPx())) }.padding(vertical = 6.dp)) {
                if (model.name.isEmpty()) Text("Your name", style = display(22f, Theme.faint))
                BasicTextField(
                    model.name, { model.updateName(it) }, singleLine = true, textStyle = display(22f), cursorBrush = SolidColor(Theme.lime),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { scope.launch { model.next() } }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { onFocus(it.isFocused) },
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).card(12, fill = Theme.raised).plainPress(enabled = model.colleges.isNotEmpty()) { picking = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SymbolIcon(Sym.columns, 14f, Theme.violet)
                Text(model.collegeName ?: "Add your college (optional)", style = ui(14f, Semibold, if (model.collegeId == null) Theme.muted else Theme.text), maxLines = 1, modifier = Modifier.weight(1f))
                SymbolIcon(Sym.chevronRight, 12f, Theme.muted)
            }
        }
        SceneTimeline(start, fall + 1) { t ->
            Box(Modifier.fillMaxSize()) {
                Dust(t - fall, perch)
                val mood = if (valid) TikoMood.Happy else if (model.name.isEmpty()) (if (focused) TikoMood.Think else TikoMood.Wave) else TikoMood.Think
                val pose = if (t < fall) {
                    // Dropped in from above the screen, speeding up as it falls.
                    TikoPose(Offset(perch.x, (-120 + 0.5 * 2_600 * t * t).toFloat()), TikoMood.Giggle, sx = 0.94, sy = 1.08)
                } else {
                    val (sx, sy) = Landing.squash(t, fall)
                    TikoPose(perch, mood, still = t < fall + 0.4, sx = sx, sy = sy)
                }
                TikoActor(pose, size, if (cheers > 0) TikoPlay(TikoMove.Boing, cheers) else null)
            }
        }
    }
    if (picking) CollegePicker(
        colleges = model.colleges, selected = model.collegeId, onSelect = { model.collegeId = it },
        search = { model.searchColleges(it) }, add = { n, c, k -> model.addCollege(n, c, k) }, picked = { model.remember(it) },
        onDismiss = { picking = false },
    )
}

// MARK: Ready
// Tiko crouches on a launch pad, rockets off the top of the screen trailing
// stars, and falls back down for a confetti landing. One real ballistic
// arc; the stretch follows its speed, the squash its landing.

private const val CROUCH = 0.35
private const val LAUNCH = 0.8
private const val SPEED = 1_750.0 // pt/s up
private const val GRAV = 2_600.0
private const val LAND = LAUNCH + 2 * SPEED / GRAV
private const val STAR = "M10 0 L12.6 7.4 L20 10 L12.6 12.6 L10 20 L7.4 12.6 L0 10 L7.4 7.4 Z"

@Composable
fun LaunchScene(start: Double?) {
    val size = 96f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val pad = Offset(w / 2, h * 0.86f)
        SceneHaptics(start, listOf(LAUNCH to Haptics.Impact.Rigid, LAND to Haptics.Impact.Heavy))
        SceneTimeline(start, LAND + 1.8) { t ->
            Box(Modifier.fillMaxSize()) {
                // The pad, glowing as it charges.
                val charge = (phase(t, CROUCH, LAUNCH) * if (t < LAUNCH + 0.2) 1.0 else maxOf(0.0, 1 - (t - LAUNCH - 0.2) * 2)).toFloat()
                Box(Modifier.position(pad.x, pad.y + 7).size((size * 1.6f).dp, 14.dp).graphicsLayer {
                    if (charge > 0.05f && android.os.Build.VERSION.SDK_INT >= 31) renderEffect = androidx.compose.ui.graphics.BlurEffect(8 * charge * density, 8 * charge * density, androidx.compose.ui.graphics.TileMode.Decal)
                }.background(Theme.lime.copy(alpha = 0.25f + 0.5f * charge), CircleShape))
                Box(Modifier.position(pad.x, pad.y + 8).size((size * 1.4f).dp, 16.dp).sticker(8.dp, Theme.limePop).background(Theme.surface, rounded(8)).border(2.dp, Theme.lime, rounded(8)))
                Canvas(Modifier.fillMaxSize()) {
                    // Stars shed from Tiko's feet on the way up, drifting and fading.
                    val d = density
                    val star = svgPath(STAR)
                    val colors = listOf(Theme.lime, Theme.orange, Theme.violet, Theme.text)
                    for (j in 0 until 14) {
                        val born = LAUNCH + j * 0.028
                        val age = t - born
                        if (age < 0 || age >= 0.7) continue
                        val tau = born - LAUNCH
                        val y = pad.y - SPEED * tau + 0.5 * GRAV * tau * tau
                        val drift = ((j * 37) % 30) - 15.0
                        val s = (0.6 + 0.5 * (1 - age / 0.7)).toFloat()
                        translate(((pad.x + drift * (1 + age * 2)) * d).toFloat(), ((y + 40 * age) * d).toFloat()) {
                            rotate((age * 300).toFloat(), Offset.Zero) {
                                scale(s * d, s * d, Offset.Zero) {
                                    translate(-10f, -10f) { drawPath(star, colors[j % colors.size], alpha = (1 - age / 0.7).toFloat()) }
                                }
                            }
                        }
                    }
                }
                Dust(t - LAND, pad)
                Burst(t - LAND - 0.05, Offset(pad.x, pad.y - 40), 34, 1.15)
                val pose = when {
                    t < CROUCH -> TikoPose(pad, TikoMood.Happy, still = false)
                    t < LAUNCH -> {
                        // Anticipation: a deep squat.
                        val k = phase(t, CROUCH, LAUNCH, Ease.In)
                        TikoPose(pad, TikoMood.Think, sx = 1 + 0.2 * k, sy = 1 - 0.28 * k)
                    }
                    t < LAND -> {
                        val tau = t - LAUNCH
                        val v = SPEED - GRAV * tau
                        val y = pad.y - SPEED * tau + 0.5 * GRAV * tau * tau
                        // Stretch with speed (keeping volume), snapping out of the squat.
                        val stretch = 1 + 0.3 * abs(v) / SPEED
                        val unsquat = min(1.0, tau / 0.06)
                        val sy = 0.72 + (stretch - 0.72) * unsquat
                        TikoPose(Offset(pad.x, y.toFloat()), TikoMood.Giggle, sx = 1 / sqrt(sy), sy = sy, rotation = 360 * phase(tau, 0.25, 1.1))
                    }
                    else -> {
                        val (sx, sy) = Landing.squash(t, LAND, 0.42)
                        TikoPose(pad, TikoMood.Cheer, still = t < LAND + 0.45, sx = sx, sy = sy)
                    }
                }
                TikoActor(pose, size, if (t > LAND + 0.3) TikoPlay(TikoMove.Boing, 1) else null)
            }
        }
    }
}
