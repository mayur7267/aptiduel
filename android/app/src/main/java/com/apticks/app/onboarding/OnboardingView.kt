package com.apticks.app.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.LaunchState
import com.apticks.app.design.Heavy
import com.apticks.app.design.Logo
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.continuousPath
import com.apticks.app.design.easeInOut
import com.apticks.app.design.easeOut
import com.apticks.app.design.mono
import com.apticks.app.design.Bold
import com.apticks.app.domain.Subject
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rememberWallClock
import com.apticks.app.design.snappy
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class Copy(val kicker: String, val title: String, val body: String)

private fun copyFor(p: OnboardingModel.Page) = when (p) {
    OnboardingModel.Page.Hello -> Copy("WELCOME TO APTICKS", "Hi, I'm Tiko!", "Your sidekick for placement season. Aptitude, coding and English, all played as quick duels.")
    OnboardingModel.Page.Duel -> Copy("QUICK MATCH", "5 questions. 3 minutes. One winner.", "Pick aptitude, coding or English, then race a player near your rating. Right answers score 100, plus up to 50 for speed.")
    OnboardingModel.Page.Challenge -> Copy("CHALLENGES", "Challenge your friends", "Send a link on WhatsApp. You both get the same 5 questions, and whoever plays second races the other's run.")
    OnboardingModel.Page.Climb -> Copy("YOUR RATING", "Climb from Fresher to Architect", "Each subject has its own rating. Win duels to climb, keep a daily streak going and top your college leaderboard.")
    OnboardingModel.Page.Name -> Copy("ABOUT YOU", "What should friends call you?", "It's shown on challenges and leaderboards. You can change it any time in Profile.")
    OnboardingModel.Page.Ready -> Copy("READY", "You're all set!", "Pick what you're good at. Your first three duels in it are easy ones.")
}

// Clips the sides only, so a neighbour's Tiko never peeks in; the top
// stays open for big jumps.
private object SideClip : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rectangle(Rect(0f, -100_000f, size.width, size.height + 100_000f))
}

// The first-launch intro (OnboardingView.swift). Six pages you can swipe or
// step through; each has a scene that plays when you arrive (and again if
// you come back). While swiping, pages turn in 3D, their text slides at its
// own depth, the backdrop shifts colour and the dots stretch to follow
// your finger.
@Composable
fun OnboardingView(model: OnboardingModel, launch: LaunchState) {
    val tilt = rememberTilt()
    val starts = remember { mutableStateMapOf<Int, Double>() }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var nameFocused by remember { mutableStateOf(false) }
    val pageAnim = remember { Animatable(model.page.ordinal.toFloat()) }
    val drag = remember { Animatable(0f) }
    val pages = OnboardingModel.Page.entries

    LaunchedEffect(Unit) { model.prepare() }
    LaunchedEffect(launch.splashing) {
        if (!launch.splashing && starts[model.page.ordinal] == null) starts[model.page.ordinal] = nowSeconds() + if (starts.isEmpty()) 0.15 else 0.0
    }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(model.page) {
        if (!first) {
            starts[model.page.ordinal] = nowSeconds()
            focusManager.clearFocus()
            haptics.selection()
        }
        first = false
        pageAnim.animateTo(model.page.ordinal.toFloat(), swiftSpring(0.5, 0.86))
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Theme.ink)) {
        val w = maxWidth.value
        val wPx = constraints.maxWidth.toFloat()
        val h = maxHeight.value
        // Past the first and last page the swipe stretches instead of moving.
        fun rubber(p: Float): Float {
            val last = (pages.size - 1).toFloat()
            return if (p < 0) p * 0.3f else if (p > last) last + (p - last) * 0.3f else p
        }
        val progress = rubber(pageAnim.value - drag.value / wPx)

        Backdrop(progress, tilt)
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().x
                        // Where the finger was heading: the swipe plus its momentum.
                        val moved = drag.value + v * 0.25f
                        scope.launch { drag.animateTo(0f, swiftSpring(0.45, 0.86)) }
                        if (moved < -wPx * 0.2f && !model.isLast) scope.launch { model.next() }
                        else if (moved > wPx * 0.2f) model.back()
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f, swiftSpring(0.45, 0.86)) } },
                ) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch { drag.snapTo(drag.value + amount) }
                }
            },
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val ph = maxHeight.value
                    pages.forEach { p ->
                        Box(Modifier.requiredWidth(w.dp).fillMaxSize().graphicsLayer { translationX = (p.ordinal - progress) * wPx }) {
                            Page(p, progress, w, ph, starts[p.ordinal], model, focus, nameFocused) { nameFocused = it }
                        }
                    }
                }
            }
            // The top bar.
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo()
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(!model.isLast, enter = fadeIn(easeInOut(0.35)), exit = fadeOut(easeInOut(0.35))) {
                    Box(Modifier.height(36.dp).background(Theme.surface.copy(alpha = 0.7f), CircleShape).plainPress { scope.launch { model.finish(OnboardingModel.Exit.Explore) } }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text("Skip", style = ui(15f, Semibold, Theme.muted))
                    }
                }
            }
            Controls(model, progress, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun Page(p: OnboardingModel.Page, progress: Float, w: Float, h: Float, start: Double?, model: OnboardingModel, focus: FocusRequester, focused: Boolean, onFocus: (Boolean) -> Unit) {
    val d = p.ordinal - progress // -1...1 for the pages either side
    val near = min(1f, abs(d))
    val copy = copyFor(p)
    val bodyAlpha by animateFloatAsState(if (start != null) 1f else 0f, easeOut(0.5, 0.35), label = "body")
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(64.dp))
        // The scene takes up to half the page but gives way on short phones,
        // so the words never run under the dots and the button. It shrinks
        // evenly (drawn at full size, then scaled) so nothing inside overlaps.
        val sceneH = h * if (p == OnboardingModel.Page.Name) 0.48f else 0.5f
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f, fill = false).height(sceneH.dp)
                .graphicsLayer {
                    shape = SideClip; clip = true
                    // Turning away like a card on a carousel.
                    rotationY = d * -24f
                    transformOrigin = TransformOrigin(if (d > 0) 0f else 1f, 0.5f)
                    cameraDistance = 11f * density
                    val s = 1 - near * 0.1f; scaleX = s; scaleY = s
                    alpha = 1 - near * 0.4f
                },
        ) {
            val k = min(1f, maxHeight.value / sceneH)
            Box(Modifier.requiredWidth(w.dp).requiredHeight(sceneH.dp).graphicsLayer { scaleX = k; scaleY = k }) {
            when (p) {
                OnboardingModel.Page.Hello -> SwingScene(start)
                OnboardingModel.Page.Duel -> DuelScene(start)
                OnboardingModel.Page.Challenge -> ChallengeScene(start)
                OnboardingModel.Page.Climb -> ClimbScene(start)
                OnboardingModel.Page.Name -> NameScene(start, model, focus, focused, onFocus)
                OnboardingModel.Page.Ready -> LaunchScene(start)
            }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(top = 6.dp).graphicsLayer {
                // The words travel faster than the page: depth.
                translationX = d * w * 0.28f * density
                alpha = 1 - near * 0.9f
            },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(copy.kicker, style = mono(11f, PAGE_GLOW[p.ordinal]).copy(letterSpacing = 2.sp))
            KineticText(copy.title, start)
            Text(copy.body, style = ui(16f, color = Theme.muted).copy(lineHeight = (16f * 1.21f + 3f).sp), modifier = Modifier.graphicsLayer { alpha = bodyAlpha })
        }
        // Room for the controls laid over the bottom (dots, button, link;
        // the last page's four subjects are taller).
        Spacer(Modifier.height((if (p == OnboardingModel.Page.Ready) READY_CONTROLS_H else CONTROLS_H).dp))
    }
}

private const val CONTROLS_H = 152f
private const val READY_CONTROLS_H = 262f

@Composable
private fun Controls(model: OnboardingModel, progress: Float, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PageDots(progress, OnboardingModel.Page.entries.size)
        model.error?.let { Text(it, style = ui(13f, color = Theme.redSoft), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        if (model.isLast) {
            // Pick what you're good at: one tap starts that duel (the first
            // three in every subject are easy).
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Text("PICK YOUR FIRST DUEL", style = mono(11f, Theme.faint).copy(letterSpacing = 1.4.sp))
            val pick = { s: Subject ->
                // Home opens on that subject's tab from now on.
                ctx.getSharedPreferences("apticks", android.content.Context.MODE_PRIVATE).edit().putString("apticks-subject", s.raw).apply()
                scope.launch { model.finish(OnboardingModel.Exit.Play(s)) }
                Unit
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubjectButton(Subject.Aptitude, Modifier.weight(1f), pick)
                    SubjectButton(Subject.Coding, Modifier.weight(1f), pick)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubjectButton(Subject.English, Modifier.weight(1f), pick)
                    SubjectButton(Subject.Gk, Modifier.weight(1f), pick)
                }
            }
            Box(Modifier.height(30.dp).plainPress { scope.launch { model.finish(OnboardingModel.Exit.Explore) } }, contentAlignment = Alignment.Center) {
                Text("Explore home first", style = ui(15f, Semibold, Theme.muted))
            }
        } else {
            val label = when (model.page) {
                OnboardingModel.Page.Hello -> "Let's go"
                OnboardingModel.Page.Name -> if (model.name.trim().isEmpty()) "Not now" else "That's me"
                else -> "Next"
            }
            val enabled = !model.saving && !(model.page == OnboardingModel.Page.Name && model.name.isNotEmpty() && !model.nameIsValid)
            PressButton({ scope.launch { model.next() } }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, radius = 18.dp, height = 60.dp, enabled = enabled, font = ui(17f, Heavy)) {
                AnimatedContent(label, transitionSpec = { fadeIn(snappy()) togetherWith fadeOut(snappy()) }, label = "label") { Text(it, style = ui(17f, Heavy, Theme.ink)) }
                if (model.saving) CircularProgressIndicator(Modifier.size(18.dp), color = Theme.ink, strokeWidth = 2.dp)
                else SymbolIcon(Sym.arrowRight, 17f, Theme.ink)
            }
            Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                if (model.page == OnboardingModel.Page.Hello) Text("I already have an account", style = ui(15f, Semibold, Theme.muted),
                    modifier = Modifier.plainPress { scope.launch { model.finish(OnboardingModel.Exit.SignIn) } })
                else Text(" ", style = ui(15f, Semibold, Theme.muted))
            }
        }
    }
}

// One of the four subjects for the first duel, in its colour.
@Composable
private fun SubjectButton(s: Subject, modifier: Modifier, onPick: (Subject) -> Unit) {
    val look = com.apticks.app.design.SubjectLook.of(s)
    val minutes = when (s) { Subject.Coding -> "4 min"; Subject.Gk -> "2 min"; else -> "3 min" }
    Box(modifier) {
        PressButton({ onPick(s) }, fill = look.fill, foreground = Theme.ink, pop = look.pop, radius = 16.dp, height = 62.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).background(Theme.ink.copy(alpha = 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                    Text(look.glyph, style = mono(if (s == Subject.Coding) 11f else 15f, Theme.ink, Heavy))
                }
                Column(Modifier.weight(1f)) {
                    Text(s.label, style = ui(16f, Heavy, Theme.ink), maxLines = 1, softWrap = false)
                    Text(if (s == Subject.Aptitude) "Most popular" else minutes, style = ui(11f, Bold, Theme.ink.copy(alpha = 0.7f)), maxLines = 1, softWrap = false)
                }
            }
        }
        if (s == Subject.Aptitude) Shine(Modifier.matchParentSizeFix())
    }
}

// Dots that stretch into a pill for the page you're on, following the swipe.
@Composable
private fun PageDots(progress: Float, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        for (i in 0 until count) {
            val near = max(0f, 1 - abs(progress - i))
            Box(Modifier.width((8 + 24 * near).dp).height(8.dp).background(Theme.lineStrong, CircleShape)) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = near }.background(Theme.lime, CircleShape))
            }
        }
    }
}

// A sweep of light across the final button.
@Composable
private fun Shine(modifier: Modifier) {
    val t by rememberWallClock()
    Canvas(modifier) {
        val cycle = (t % 2.6) / 2.6
        if (cycle >= 0.45) return@Canvas
        val k = com.apticks.app.design.Ease.easeInOut(min(1.0, cycle / 0.45)).toFloat()
        val bw = size.width * 0.35f
        val x = -size.width * 0.5f + size.width * 1.5f * k
        clipPath(continuousPath(androidx.compose.ui.geometry.Size(size.width, size.height - 4.dp.toPx()), 18.dp.toPx())) {
            rotate(18f, Offset(x + bw / 2, size.height / 2)) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), x, x + bw),
                    Offset(x, -size.height), androidx.compose.ui.geometry.Size(bw, size.height * 3), blendMode = BlendMode.Plus,
                )
            }
        }
    }
}

private fun Modifier.matchParentSizeFix() = this.then(Modifier.fillMaxWidth().height(60.dp))

// .shadow(color:radius:) around the button's shape.
private fun drawIntoGlow(scope: androidx.compose.ui.graphics.drawscope.ContentDrawScope, color: Color, radius: Float) = with(scope) {
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint().apply {
            this.color = Theme.lime.toArgb()
            setShadowLayer(radius, 0f, 0f, color.toArgb())
        }
        val h = size.height - 4.dp.toPx()
        canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, h, 18.dp.toPx(), 18.dp.toPx(), paint)
    }
}
