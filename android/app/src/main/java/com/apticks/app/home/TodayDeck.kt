package com.apticks.app.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.companion.tourTarget
import com.apticks.app.core.TourState
import com.apticks.app.design.Black
import com.apticks.app.design.Bold
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitSheet
import com.apticks.app.design.Heavy
import com.apticks.app.design.Medium
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.popIn
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.snappy
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.COMPANIES
import com.apticks.app.domain.Drive
import com.apticks.app.domain.Me
import com.apticks.app.domain.company
import com.apticks.app.domain.untilIstMidnight
import com.apticks.app.onboarding.RollingNumber
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val MONTHS = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")

// A page of the Today deck: pages stretch to the tallest one, so the deck
// keeps its height while you swipe.
fun Modifier.deckPage(fill: Brush, border: Color = Theme.line, pop: Color = Theme.pop, glow: Brush? = null): Modifier {
    val shape = Continuous(22.dp)
    return this.fillMaxSize().sticker(22.dp, pop).background(fill, shape).then(if (glow != null) Modifier.background(glow, shape) else Modifier)
        .border(2.dp, border, shape).padding(16.dp)
}

// .padding(.bottom, -n): the next item moves up by n.
fun Modifier.pullUp(n: Float) = this.then(Modifier.layout { m, c ->
    val p = m.measure(c)
    val cut = n.dp.roundToPx()
    layout(p.width, maxOf(0, p.height - cut)) { p.place(0, 0) }
})

fun Modifier.deckPage(fill: Color, border: Color = Theme.line, pop: Color = Theme.pop) = deckPage(SolidColor(fill), border, pop)

// A deck page's content, with its buttons pinned to the bottom.
@Composable
fun PinnedBottom(top: @Composable ColumnScope.() -> Unit, bottom: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(10.dp), content = top)
        bottom()
    }
}

// A tear-off calendar page showing today's date.
@Composable
fun CalendarPage(date: Date) {
    val cal = Calendar.getInstance().apply { time = date }
    Column(
        Modifier.graphicsLayer { rotationZ = 6f }.width(50.dp).sticker(10.dp, Theme.violetStrong, 3.dp).background(Theme.text, Continuous(10.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 18.dp).background(Theme.violet, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)), contentAlignment = Alignment.Center) {
            Text(MONTHS[cal.get(Calendar.MONTH)], style = mono(9f, Theme.ink).copy(letterSpacing = 1.sp))
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 8.dp).padding(top = 2.dp)) {
                Box(Modifier.size(5.dp).background(Theme.ink.copy(alpha = 0.5f), CircleShape))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(5.dp).background(Theme.ink.copy(alpha = 0.5f), CircleShape))
            }
        }
        Text("${cal.get(Calendar.DAY_OF_MONTH)}", style = display(20f, Theme.ink), modifier = Modifier.padding(vertical = 3.dp))
    }
}

// Today's set, the week as a row of answer-sheet bubbles, and the button.
@Composable
fun DailyPage(me: Me, now: Date, busy: HomeAction?, onPlay: () -> Unit, onCalendar: () -> Unit, modifier: Modifier = Modifier) {
    val doneToday = me.quests.daily > 0
    val haptics = rememberHaptics()
    var was by remember { mutableStateOf(doneToday) }
    LaunchedEffect(doneToday) { if (!was && doneToday) haptics.success(); was = doneToday }
    Box(modifier.deckPage(Brush.linearGradient(0f to Theme.violetDeep, 0.7f to Theme.surface, start = Offset(0f, 0f), end = Offset.Infinite), Theme.violetStrong, hex("2c2660"))) {
        PinnedBottom(top = {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Daily Challenge", style = display(19f))
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Theme.violetSoft.copy(alpha = 0.8f))) { append("Same 5 for everyone · ") }
                        withStyle(SpanStyle(color = Theme.violet, fontFamily = com.apticks.app.design.JetBrainsMono, fontWeight = Medium, fontSize = 12.sp)) { append("new in ${untilIstMidnight(now)}") }
                    }, style = ui(13f))
                }
                Box(Modifier.plainPress(onClick = onCalendar)) { CalendarPage(now) }
            }
            Row(Modifier.pullUp(4f), verticalAlignment = Alignment.CenterVertically) {
                Text("THIS WEEK", style = mono(10f, Theme.violetSoft.copy(alpha = 0.6f)).copy(letterSpacing = 1.2.sp))
                Spacer(Modifier.weight(1f))
                Row(Modifier.plainPress(onClick = onCalendar), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("View all", style = ui(12f, Semibold, Theme.violet))
                    SymbolIcon(Sym.chevronRight, 10f, Theme.violet)
                }
            }
            // The week as an OMR row: a bubble per day, filled in when done.
            Row {
                for (i in 0 until 7) {
                    val done = me.dailyWeek.getOrElse(i) { false }
                    val today = i == me.todayIdx
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (done) Box(Modifier.popIn(i * 0.06).size(28.dp).background(Theme.lime, CircleShape), contentAlignment = Alignment.Center) { SymbolIcon(Sym.check, 11f, Theme.ink) }
                        else Box(Modifier.size(28.dp).drawBehind {
                            val w = 2.dp.toPx()
                            drawCircle(if (today) Theme.lime else Color.White.copy(alpha = 0.15f), size.minDimension / 2 - w / 2,
                                style = Stroke(w, pathEffect = if (today) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null))
                        }, contentAlignment = Alignment.Center) { Text(DAYS[i].take(1), style = mono(11f, if (today) Theme.lime else Theme.faint)) }
                    }
                }
            }
        }, bottom = {
            val label = if (busy == HomeAction.Daily) "Opening…" else if (doneToday) "See today's rank" else "Play today's set"
            if (doneToday) PressButton(label, onPlay, fill = Theme.violetTint, foreground = Theme.violetSoft, pop = hex("2c2660"), border = Theme.violet.copy(alpha = 0.4f), height = 44.dp, enabled = busy == null)
            else PressButton(label, onPlay, fill = Theme.text, foreground = Theme.ink, pop = Theme.violetStrong, height = 44.dp, enabled = busy == null)
        })
    }
}

// Today's goals: a bar filling in thirds, and each goal one tap from done.
@Composable
fun GoalsPage(me: Me, busy: HomeAction?, onAction: (Goal.Action) -> Unit, modifier: Modifier = Modifier) {
    val goals = me.goals
    Column(modifier.deckPage(Theme.surface), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Today's goals", style = display(19f), modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { goals.forEach { g -> Box(Modifier.size(16.dp, 6.dp).background(if (g.done) Theme.lime else Theme.line, CircleShape)) } }
            Text("${me.goalsDone}/${goals.size}", style = mono(14f, Theme.lime))
        }
        goals.forEach { goal ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).plainPress(enabled = !goal.done && busy == null) { onAction(goal.action) },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (goal.done) Box(Modifier.size(24.dp).background(Theme.lime, CircleShape), contentAlignment = Alignment.Center) { SymbolIcon(Sym.check, 11f, Theme.ink) }
                else Box(Modifier.size(24.dp).border(2.dp, Theme.lineStrong, CircleShape))
                Text(goal.title, style = ui(14f, Semibold, if (goal.done) Theme.muted else Theme.text).copy(textDecoration = if (goal.done) TextDecoration.LineThrough else null), modifier = Modifier.weight(1f))
                Text("${minOf(goal.have, goal.need)}/${goal.need}", style = mono(12f, Theme.muted, Semibold))
                if (!goal.done) SymbolIcon(Sym.chevronRight, 12f, Theme.faint)
            }
        }
    }
}

// Today's Daily Challenge, goals and placement test as one swipeable card.
// The tabs above say what's on each page before you swipe to it.
@Composable
fun TodayDeck(
    me: Me, now: Date, busy: HomeAction?, drive: DriveModel, tour: TourState, page: TodayPage, onPage: (TodayPage) -> Unit,
    onDaily: () -> Unit, onCalendar: () -> Unit, onGoal: (Goal.Action) -> Unit,
    // Daily set (0032), shown instead of the one Daily when there is one.
    today: com.apticks.app.domain.DailyToday? = null,
    openingDaily: com.apticks.app.domain.Subject? = null,
    onDailyRow: (com.apticks.app.domain.DailyRow) -> Unit = {},
    onPuzzle: () -> Unit = {},
    onOpenSheet: () -> Unit = {},
) {
    val pager = rememberPagerState(initialPage = page.ordinal) { 3 }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    LaunchedEffect(page) { if (pager.currentPage != page.ordinal) pager.animateScrollToPage(page.ordinal, animationSpec = snappy()) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onPage(TodayPage.entries[it]) } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The tabs, with the selected one's pill sliding between them.
        val frames = remember { mutableStateMapOf<TodayPage, Pair<Float, Float>>() }
        val pillX = remember { Animatable(0f) }
        val pillW = remember { Animatable(0f) }
        var placed by remember { mutableStateOf(false) }
        val density = LocalDensity.current.density
        val sel = TodayPage.entries[pager.currentPage]
        LaunchedEffect(sel, frames[sel]) {
            val f = frames[sel] ?: return@LaunchedEffect
            if (!placed) { pillX.snapTo(f.first); pillW.snapTo(f.second); placed = true; return@LaunchedEffect }
            launch { pillX.animateTo(f.first, snappy()) }
            launch { pillW.animateTo(f.second, snappy()) }
        }
        LaunchedEffect(sel) { haptics.selection() }
        Box {
            if (placed) Box(Modifier.offset(pillX.value.dp).width(pillW.value.dp).height(32.dp).background(Theme.raised, CircleShape).border(1.dp, Theme.lineStrong, CircleShape))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val testDetail = when (val s = drive.stage) { is Drive.Stage.Upcoming -> "${s.days}d"; Drive.Stage.Today -> "today"; else -> null }
                listOf(
                    Triple(TodayPage.Daily, "Daily", today?.let { "${it.filled}/5" }) to (me.quests.daily == 0),
                    Triple(TodayPage.Goals, "Goals", "${me.goalsDone}/${me.goals.size}") to false,
                    Triple(TodayPage.Test, "Test", testDetail) to (drive.stage == Drive.Stage.HowDidItGo),
                ).forEach { (t, dot) ->
                    val (p, title, detail) = t
                    val selected = sel == p
                    Row(
                        Modifier.height(32.dp).onGloballyPositioned { c -> val f = c.positionInParent().x / density to c.size.width / density; if (frames[p] != f) frames[p] = f }
                            .plainPress { onPage(p); scope.launch { pager.animateScrollToPage(p.ordinal, animationSpec = snappy()) } }.padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, style = ui(13f, Bold, if (selected) Theme.text else Theme.muted))
                        if (detail != null) Text(detail, style = mono(12f, if (selected) Theme.lime else Theme.faint, Semibold))
                        if (dot) Box(Modifier.size(6.dp).background(Theme.lime, CircleShape))
                    }
                }
            }
        }
        // Pages a screen wide (less the margins), 24 apart, as tall as the tallest.
        val pages: List<@Composable (Modifier) -> Unit> = listOf(
            { m ->
                if (today != null) SheetPage(today, now, openingDaily, onDailyRow, onPuzzle, onOpenSheet, m.tourTarget("daily", tour))
                else DailyPage(me, now, busy, onDaily, onCalendar, m.tourTarget("daily", tour))
            },
            { m -> GoalsPage(me, busy, onGoal, m.tourTarget("goals", tour)) },
            { m -> TestPage(drive, m) },
        )
        Layout(content = {
            pages.forEach { Box(Modifier.graphicsLayer { alpha = 0f }) { it(Modifier) } }
            HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 24.dp, beyondViewportPageCount = 2, verticalAlignment = Alignment.Top) { i ->
                Box(Modifier.fillMaxSize()) { pages[i](Modifier) }
            }
        }) { ms, c ->
            // The deck reaches past the screen's 16pt padding on both sides.
            val extra = 32.dp.roundToPx()
            val full = c.maxWidth + extra
            val pageW = full - extra
            val heights = ms.take(3).map { it.measure(Constraints(minWidth = pageW, maxWidth = pageW)) }
            val h = heights.maxOf { it.height } + 4.dp.roundToPx() // room for the sticker shadow
            val p = ms[3].measure(Constraints.fixed(full, h))
            layout(c.maxWidth, h) { p.place(-extra / 2, 0) }
        }
    }
}

// The placement test you're preparing for (TestPage.swift): count down to
// it, then say how it went.
@Composable
fun TestPage(model: DriveModel, modifier: Modifier = Modifier) {
    val drive = model.drive
    Column(
        modifier.deckPage(SolidColor(Theme.surface), glow = Brush.radialGradient(listOf(Theme.violet.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 240f * LocalDensity.current.density)), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedContent(Triple(drive, model.stage, model.cleared to model.asksHowItWent), transitionSpec = { fadeIn(snappy()) togetherWith fadeOut(snappy()) }, modifier = Modifier.weight(1f), label = "test") { (d, stage, _) ->
            Box(Modifier.fillMaxSize()) {
                when {
                    d == null || stage == Drive.Stage.Unset -> PinnedBottom(top = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).background(Theme.violetTint, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { SymbolIcon(Sym.calendarClock, 16f, Theme.violet) }
                            Text("When's your placement test?", style = display(16f))
                        }
                        Text("Pick the company and the date. We'll count down and show what to practise.", style = ui(13f, color = Theme.muted))
                    }, bottom = { PressButton("Set my test", { model.startEditing() }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, height = 44.dp) })
                    model.asksHowItWent -> HowDidItGo(model, d)
                    stage == Drive.Stage.Answered -> Thanks(model, d)
                    else -> Countdown(model, d)
                }
            }
        }
        val e = model.error
        if (e != null && !model.editing) ErrorNote(e)
    }
    if (model.editing) DriveForm(model)
}

@Composable
private fun Countdown(model: DriveModel, drive: Drive) {
    val company = drive.company ?: ""
    val today = model.stage == Drive.Stage.Today
    PinnedBottom(top = {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.width(76.dp).background(Theme.violetTint, Continuous(14.dp)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (today) "🍀" else "${drive.daysLeft ?: 0}", style = display(36f, Theme.violet))
                Text(if (today) "today" else if (drive.daysLeft == 1) "day to go" else "days to go", style = ui(11f, Semibold, Theme.muted))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (today) "$company is today. All the best!" else "$company on ${drive.prettyDate ?: ""}", style = ui(16f, Bold))
                val practised = drive.practised ?: 0
                Text(if (practised > 0) "Last 30 days: $practised ${if (practised == 1) "question" else "questions"}, ${drive.accuracy ?: 0}% right."
                    else "No practice on its topics yet. A company duel takes about 3 minutes.", style = ui(13f, color = Theme.muted))
                drive.weakTopics?.takeIf { it.isNotEmpty() }?.let { weak ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SymbolIcon(Sym.scope, 12f, Theme.orange)
                        Text(buildAnnotatedString { append("Work on "); withStyle(SpanStyle(fontWeight = Bold)) { append(weak.joinToString(", ")) } }, style = ui(13f, color = Theme.orange), maxLines = 2)
                    }
                }
            }
        }
    }, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PressButton({ model.practise() }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, height = 44.dp, fullWidth = false) {
                Text(if (today) "Warm up" else "Practise ${company(drive.company)?.name ?: "now"}", style = ui(15f, Bold, Theme.ink), maxLines = 1)
                SymbolIcon(Sym.chevronRight, 15f, Theme.ink)
            }
            if (today) Text("Done? Tell us how it went", style = ui(13f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.startReporting() })
            else Text("Change", style = ui(14f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline), modifier = Modifier.plainPress { model.startEditing() })
        }
    })
}

@Composable
private fun HowDidItGo(model: DriveModel, drive: Drive) {
    val scope = rememberCoroutineScope()
    @Composable
    fun choice(label: String, action: suspend () -> Unit, m: Modifier) = FilledButton({ scope.launch { action() } }, m, Theme.raised, Theme.text, Theme.line, 12.dp, 50.dp, !model.busy, ui(13f, Semibold)) {
        Text(label, style = ui(13f, Semibold), textAlign = TextAlign.Center)
    }
    PinnedBottom(top = {
        Text("How did ${drive.company ?: "your test"} go?", style = display(17f))
        Text("Two taps, kept private. It helps show what a rating means for clearing each test.", style = ui(13f, color = Theme.muted))
    }, bottom = {
        if (model.cleared == null) {
            Text("Did you clear the online test?", style = ui(14f, Semibold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                choice("Cleared it 🎉", { model.answer("yes") }, Modifier.weight(1f))
                choice("Didn't clear", { model.answer("no") }, Modifier.weight(1f))
                choice("Didn't take it", { model.answer("skipped") }, Modifier.weight(1f))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Compared with Apticks, it was…", style = ui(14f, Semibold), modifier = Modifier.weight(1f))
                Text("Back", style = ui(13f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline), modifier = Modifier.plainPress { model.back() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                choice("Easier", { model.finish("easier") }, Modifier.weight(1f))
                choice("About the same", { model.finish("same") }, Modifier.weight(1f))
                choice("Harder", { model.finish("harder") }, Modifier.weight(1f))
            }
        }
    })
}

@Composable
private fun Thanks(model: DriveModel, drive: Drive) {
    val company = drive.company ?: "your test"
    PinnedBottom(top = {
        Text(when (drive.cleared) { "yes" -> "🎉"; "no" -> "💪"; else -> "🙏" }, style = ui(32f))
        Text(when (drive.cleared) { "yes" -> "Congrats on clearing $company!"; "no" -> "$company wasn't your day. The next one will be."; else -> "Thanks for telling us." }, style = ui(16f, Bold))
        Text("Got another test coming? Set it and we'll count down to it.", style = ui(13f, color = Theme.muted))
    }, bottom = { PressButton("Set your next test", { model.startEditing() }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, height = 44.dp) })
}

// Setting or changing the test: company and date.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveForm(model: DriveModel) {
    val scope = rememberCoroutineScope()
    val fresh = model.stage == Drive.Stage.Unset || model.stage == Drive.Stage.Answered
    var picking by remember { mutableStateOf(false) }
    var dating by remember { mutableStateOf(false) }
    FitSheet({ model.cancelEditing() }) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).background(Theme.violetTint, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) { SymbolIcon(Sym.calendarFill, 16f, Theme.violet) }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (model.stage == Drive.Stage.Unset) "When's your placement test?" else if (fresh) "When's your next test?" else "Change your test", style = ui(17f, Bold))
                    Text("We'll count down to it and show what to practise.", style = ui(13f, color = Theme.muted))
                }
            }
            Column(Modifier.fillMaxWidth().card(14, Theme.raised).padding(horizontal = 14.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Company", style = ui(15f, Semibold, Theme.soft), modifier = Modifier.weight(1f))
                    Box {
                        Row(Modifier.plainPress { picking = true }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(model.company, style = ui(15f))
                            SymbolIcon(Sym.upDown, 12f, Theme.text)
                        }
                        DropdownMenu(picking, { picking = false }, containerColor = Theme.raised) {
                            (COMPANIES.map { it.name } + DriveModel.OTHER).forEach { name ->
                                DropdownMenuItem({ Text(name, style = ui(15f)) }, { model.company = name; picking = false },
                                    trailingIcon = if (name == model.company) ({ SymbolIcon(Sym.check, 14f, Theme.text) }) else null)
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line))
                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Test date", style = ui(15f, Semibold, Theme.soft), modifier = Modifier.weight(1f))
                    // iOS's compact date picker: the date in a grey capsule.
                    Text(model.date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("en", "IN"))), style = ui(15f, color = Theme.lime),
                        modifier = Modifier.background(Color(0x3D767680), RoundedCornerShape(6.dp)).plainPress { dating = true }.padding(horizontal = 11.dp, vertical = 6.dp))
                }
            }
            if (model.company == DriveModel.OTHER) {
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).card(14, Theme.raised).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (model.otherCompany.isEmpty()) Text("Company name", style = ui(17f, color = Theme.faint))
                    BasicTextField(model.otherCompany, { model.otherCompany = it }, singleLine = true, textStyle = ui(17f), cursorBrush = SolidColor(Theme.lime), modifier = Modifier.fillMaxWidth())
                }
            }
            model.error?.let { ErrorNote(it) }
            PressButton(if (model.busy) "Saving…" else if (fresh) "Start countdown" else "Save", { scope.launch { model.save() } }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, enabled = model.canSave)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cancel", style = ui(14f, color = Theme.muted), modifier = Modifier.plainPress { model.cancelEditing() })
                Spacer(Modifier.weight(1f))
                if (model.drive?.company != null) Text("I don't have a test coming up", style = ui(13f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline),
                    modifier = Modifier.plainPress { scope.launch { model.clear() } })
            }
        }
    }
    if (dating) {
        val range = model.dateRange
        val state = rememberDatePickerState(
            initialSelectedDateMillis = model.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isBefore(range.start) && !d.isAfter(range.endInclusive)
                }
            },
        )
        val colors = DatePickerDefaults.colors(containerColor = Theme.raised, titleContentColor = Theme.muted, headlineContentColor = Theme.text,
            weekdayContentColor = Theme.faint, dayContentColor = Theme.text, selectedDayContainerColor = Theme.lime, selectedDayContentColor = Theme.ink,
            todayContentColor = Theme.lime, todayDateBorderColor = Theme.lime, navigationContentColor = Theme.text, yearContentColor = Theme.text,
            selectedYearContainerColor = Theme.lime, selectedYearContentColor = Theme.ink, subheadContentColor = Theme.muted, dividerColor = Theme.line)
        DatePickerDialog({ dating = false }, confirmButton = {
            Text("Done", style = ui(17f, Semibold, Theme.lime), modifier = Modifier.padding(16.dp).plainPress {
                state.selectedDateMillis?.let { model.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                dating = false
            })
        }, colors = colors) { DatePicker(state, colors = colors, showModeToggle = false) }
    }
}

// Every day you finished the Daily Challenge, a month at a time. Days in a
// row join into one band, so a run reads at a glance.
@Composable
fun DailyCalendarSheet(model: DailyCalendarModel, me: Me, busy: HomeAction?, onDismiss: () -> Unit, onPlay: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.seed(me.dailyWeek, me.todayIdx); model.load() }
    FitSheet(onDismiss) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Daily calendar", style = display(20f))
                Text("Every day you finished the Daily Challenge.", style = ui(14f, color = Theme.muted))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(model.currentRun, "in a row", Sym.flame, Theme.orange, Modifier.weight(1f))
                Stat(model.bestRun, "best run", Sym.trophy, Theme.violet, Modifier.weight(1f))
                Stat(model.total, "all time", Sym.checkCircle, Theme.lime, Modifier.weight(1f))
            }
            Column(Modifier.fillMaxWidth().card(18, Theme.raised).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Arrow(Sym.chevronLeft, model.canGoBack) { model.previous() }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(model.monthTitle, style = ui(16f, Bold))
                        Text(if (model.doneInMonth == 1) "1 day done" else "${model.doneInMonth} days done", style = ui(12f, color = Theme.muted))
                    }
                    Arrow(Sym.chevronRight, model.canGoForward) { model.next() }
                }
                Row { model.weekdays.forEach { Text(it, style = mono(11f, Theme.faint), textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) } }
                AnimatedContent(model.month, transitionSpec = { fadeIn(snappy()) togetherWith fadeOut(snappy()) }, label = "month",
                    modifier = Modifier.pointerInput(Unit) {
                        var total = 0f
                        detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                            if (total < -40 * density) model.next()
                            if (total > 40 * density) model.previous()
                        }) { _, d -> total += d }
                    }) { _ ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        model.weeks.forEach { week ->
                            Row {
                                week.forEachIndexed { i, day ->
                                    Cell(day, day.done && i > 0 && week[i - 1].done, day.done && i < 6 && week[i + 1].done, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            model.error?.let { e -> ErrorNote(e) { scope.launch { model.load() } } }
            if (me.quests.daily == 0) PressButton(if (busy == HomeAction.Daily) "Opening…" else "Play today's set", onPlay, fill = Theme.text, foreground = Theme.ink, pop = Theme.violetStrong, enabled = busy == null)
        }
    }
}

@Composable
private fun Cell(day: DailyCalendarModel.Day, joinsLeft: Boolean, joinsRight: Boolean, modifier: Modifier) {
    val band = Theme.lime.copy(alpha = 0.3f)
    Box(modifier.heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth().height(28.dp)) {
            Box(Modifier.weight(1f).fillMaxSize().background(if (joinsLeft) band else Color.Transparent))
            Box(Modifier.weight(1f).fillMaxSize().background(if (joinsRight) band else Color.Transparent))
        }
        val n = day.number
        if (n != null) {
            val color = when { day.done -> Theme.ink; day.isToday -> Theme.lime; day.future -> Theme.faint.copy(alpha = 0.45f); else -> Theme.muted }
            Box(Modifier.size(36.dp).then(if (day.done) Modifier.background(Theme.lime, CircleShape) else Modifier).drawBehind {
                if (day.isToday && !day.done) {
                    val w = 2.dp.toPx()
                    drawCircle(Theme.lime, size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                }
            }, contentAlignment = Alignment.Center) {
                Text("$n", style = mono(13f, color, if (day.done) Heavy else Medium))
            }
        }
    }
}

@Composable
private fun Stat(value: Int, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier) {
    Column(modifier.card(16, Theme.raised).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SymbolIcon(icon, 13f, color)
        RollingNumber("$value", mono(22f))
        Text(label, style = ui(12f, color = Theme.muted))
    }
}

@Composable
private fun Arrow(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, action: () -> Unit) {
    Box(Modifier.size(36.dp).background(Theme.surface, CircleShape).plainPress(enabled, action), contentAlignment = Alignment.Center) {
        SymbolIcon(icon, 14f, if (enabled) Theme.text else Theme.faint.copy(alpha = 0.4f))
    }
}
