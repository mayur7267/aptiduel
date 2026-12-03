package com.apticks.app.companion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.COMPANION_SIZE
import com.apticks.app.core.CompanionState
import com.apticks.app.core.LaunchState
import com.apticks.app.core.OnboardingState
import com.apticks.app.core.Screen
import com.apticks.app.core.TOUR_STEPS
import com.apticks.app.core.TourState
import com.apticks.app.core.TourStep
import com.apticks.app.design.BubbleTail
import com.apticks.app.design.FilledButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.easeInOut
import com.apticks.app.design.plainPress
import com.apticks.app.design.popIn
import com.apticks.app.design.rise
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoHop
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.tikoHeight
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// Marks something the tour can hop to (.tourTarget): its frame in root dp,
// with a soft lime outline while Tiko talks about it.
fun Modifier.tourTarget(name: String, tour: TourState, outline: Boolean = true): Modifier = composed {
    val density = LocalDensity.current.density
    val on = tour.activeTarget == name
    val a by animateFloatAsState(if (on && outline) 1f else 0f, easeInOut(0.3), label = "outline")
    this
        .onGloballyPositioned { c ->
            val r = c.boundsInRoot()
            val f = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
            if (tour.frames[name] != f) tour.frames[name] = f
        }
        .drawWithContent {
            drawContent()
            if (a > 0f) {
                val p = 5.dp.toPx()
                val w = 2.dp.toPx()
                drawPath(
                    com.apticks.app.design.continuousPath(androidx.compose.ui.geometry.Size(size.width + 2 * p - w, size.height + 2 * p - w), 26.dp.toPx(), Offset(-p + w / 2, -p + w / 2)),
                    Theme.lime, alpha = a, style = androidx.compose.ui.graphics.drawscope.Stroke(w),
                )
            }
        }
}

// Tiko the companion: stays with the player in the bottom corner of the main
// tabs, with a mood that fits the tab, and says the odd helpful thing.
private val ROUTE_MOOD = mapOf(AppTab.Home to TikoMood.Happy, AppTab.Ranks to TikoMood.Point)
private val TIPS = listOf(
    "Right answers score 100, plus up to 50 for speed.",
    "A guess beats a timeout: unanswered questions score nothing.",
    "In a challenge, whoever plays second races the other's run live.",
    "Play the Daily Challenge every day to grow your streak.",
    "Company practice only uses topics from that company's test.",
    "Add your college to climb your college leaderboard.",
    "Tap me five times fast. I dare you.",
)

@Composable
fun CompanionView(app: AppRouter, companion: CompanionState, tour: TourState, onboarding: OnboardingState, launch: LaunchState, modifier: Modifier = Modifier) {
    val routeMood = ROUTE_MOOD[app.tab]
    val visible = routeMood != null && !companion.touring && !companion.off && !onboarding.showing && !launch.splashing
    val page = companion.pages[app.tab]
    val mood = page?.mood ?: routeMood ?: TikoMood.Happy
    val say = if (visible) page?.say else null
    var bubble by remember { mutableStateOf<String?>(null) }
    val seen = remember { mutableSetOf<String>() }
    val scope = rememberCoroutineScope()
    var hide by remember { mutableStateOf<Job?>(null) }
    val density = LocalDensity.current.density

    fun speak(text: String) {
        hide?.cancel()
        bubble = text
        hide = scope.launch { delay(6000); bubble = null }
    }

    LaunchedEffect(say) {
        // A tab's message shows once per visit.
        if (say == null || say in seen) return@LaunchedEffect
        delay(900)
        seen += say
        speak(say)
    }
    LaunchedEffect(visible) { if (!visible) { hide?.cancel(); bubble = null } }

    Row(modifier.padding(end = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val b = bubble
        if (visible && b != null) {
            androidx.compose.runtime.key(b) {
                Box(Modifier.padding(bottom = 16.dp).popIn().widthIn(max = 230.dp).sticker(16.dp).card(16, border = Theme.line, width = 2.dp).plainPress { bubble = null }) {
                    Text(b, style = ui(13f, color = Theme.soft), modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                    BubbleTail(true, Modifier.align(Alignment.BottomEnd).offset(x = 7.dp, y = (-16).dp))
                }
            }
        }
        Box(
            Modifier.size(COMPANION_SIZE.dp, tikoHeight(COMPANION_SIZE).dp).onGloballyPositioned { c ->
                // The dock: the tour's Tiko starts and ends here.
                val r = c.boundsInRoot()
                val f = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
                if (tour.frames["dock"] != f) tour.frames["dock"] = f
            },
        ) {
            if (visible) Box(Modifier.rise()) { Tiko(mood, COMPANION_SIZE) { speak(TIPS.random()) } }
        }
    }
}

// First-run tour of the home tab (TikoTour.swift). Tiko hops from card to
// card along a real arc, sits on each one and explains it in a speech
// bubble. Nothing is dimmed or blocked: the app stays usable and Skip is
// always there.
private const val GAP = 8f

@Composable
fun TikoTour(tour: TourState, app: AppRouter, companion: CompanionState) {
    val size = COMPANION_SIZE
    val height = tikoHeight(size)
    var hop by remember { mutableStateOf<Pair<TikoHop, Double>?>(null) }
    var landed by remember { mutableStateOf(false) }
    var lastSpot by remember { mutableStateOf<Offset?>(null) }
    var clock by remember { mutableDoubleStateOf(0.0) }
    var bubbleHeight by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val topInset = WindowInsets.statusBars.getTop(density) / density.density

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sw = maxWidth.value
        val sh = maxHeight.value

        // On the target's top edge near its right corner, or at the companion's dock.
        fun spot(step: TourStep): Offset {
            val r = step.target?.let { tour.frames[it] }
            if (r != null && r.width > 0 && r.bottom > 0 && r.top < sh) {
                val x = min(max(r.right - size - 14, GAP), sw - size - GAP)
                val y = min(max(r.top - height + 10, topInset + GAP), sh - height - GAP)
                return Offset(x, y)
            }
            tour.frames["dock"]?.takeIf { it.width > 0 }?.let { return it.topLeft }
            return Offset(sw - size - 20, sh - height - 120)
        }

        val currentSpot = if (tour.open && landed && lastSpot != null) spot(TOUR_STEPS[tour.step]) else null

        fun close(done: Boolean) {
            if (done) tour.done = true
            tour.open = false
            tour.step = 0
            tour.scrollTarget = null
            tour.replayRequested = false
            landed = false
            lastSpot = null
            hop = null
        }

        LaunchedEffect(tour.open) { companion.touring = tour.open }
        // The tour belongs to the home tab; leaving it puts the tour away.
        LaunchedEffect(app.tab) { if (app.tab != AppTab.Home && tour.open) close(false) }
        LaunchedEffect(app.flow != null) { if (app.flow != null && tour.open) close(true) }

        // Bring the step's card into view, then hop there.
        LaunchedEffect(if (tour.open) tour.step else -1) {
            if (!tour.open) return@LaunchedEffect
            if (landed) currentSpot?.let { lastSpot = it }
            landed = false
            val s = TOUR_STEPS[tour.step]
            if (s.target != null) tour.scrollTarget = s.target
            delay(if (s.target != null) 450 else 50)
            val to = spot(s)
            val from = lastSpot ?: to
            lastSpot = to
            if (hypot(to.x - from.x, to.y - from.y) < 2) { landed = true; return@LaunchedEffect }
            val h = TikoHop(from, to)
            val began = System.nanoTime() / 1e9
            hop = h to began
            while (System.nanoTime() / 1e9 - began < h.duration) withFrameNanos { clock = it / 1e9 }
            hop = null
            landed = true
        }

        if (tour.open) {
            val s = TOUR_STEPS[tour.step]
            val rest = currentSpot ?: lastSpot ?: Offset.Zero
            val v = hop?.let { (h, began) -> h.values(clock - began) } ?: doubleArrayOf(rest.x.toDouble(), rest.y.toDouble(), 1.0, 1.0)
            Box(Modifier.offset(v[0].toFloat().dp, v[1].toFloat().dp).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = v[2].toFloat(); scaleY = v[3].toFloat()
                alpha = if (lastSpot == null) 0f else 1f
            }) { Tiko(s.mood, size, still = !landed) }

            if (currentSpot != null) {
                val p = currentSpot
                val w = min(300f, sw - 2 * GAP - 16)
                val h = bubbleHeight
                var x: Float
                var y = p.y + height - h
                if (p.x - GAP - w >= GAP) x = p.x - GAP - w
                else if (p.x + size + GAP + w <= sw - GAP) x = p.x + size + GAP
                else {
                    x = min(max(p.x + size / 2 - w / 2, GAP), sw - w - GAP)
                    y = p.y - h - GAP
                    if (y < topInset + GAP) y = p.y + height + GAP
                }
                y = min(max(y, topInset + GAP), sh - h - GAP)
                val last = tour.step == TOUR_STEPS.size - 1
                androidx.compose.runtime.key(tour.step) {
                    Column(
                        Modifier.offset(x.dp, y.dp).popIn().graphicsLayer { alpha = if (h > 0) 1f else 0f }
                            .width(w.dp).sticker(16.dp).card(16, border = Theme.line, width = 2.dp)
                            .onSizeChanged { bubbleHeight = it.height / density.density }.padding(16.dp),
                    ) {
                        Text(s.title, style = display(15f))
                        Text(s.text, style = ui(14f, color = Theme.soft).copy(lineHeight = androidx.compose.ui.unit.TextUnit(14f * 1.21f + 3f, androidx.compose.ui.unit.TextUnitType.Sp)), modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TOUR_STEPS.indices.forEach { i ->
                                    Box(Modifier.size(6.dp).background(if (i == tour.step) Theme.lime else Theme.lineStrong, CircleShape))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.heightIn(min = 34.dp).plainPress { close(true) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                Text(if (last) "Later" else "Skip", style = ui(12f, Semibold, Theme.muted), maxLines = 1)
                            }
                            FilledButton({
                                if (last) { close(true); app.open(Screen.Matchmaking(null)) }
                                else { currentSpot.let { lastSpot = it }; landed = false; tour.step += 1 }
                            }, fill = Theme.lime, foreground = Theme.ink, radius = 10.dp, height = 34.dp, font = ui(12f, com.apticks.app.design.Bold)) {
                                Text(if (last) "Find a match" else if (tour.step == 0) "Show me" else "Next", style = ui(12f, com.apticks.app.design.Bold, Theme.ink), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
