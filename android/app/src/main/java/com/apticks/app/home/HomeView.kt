package com.apticks.app.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.apticks.app.AppContainer
import com.apticks.app.companion.tourTarget
import com.apticks.app.core.AppTab
import com.apticks.app.core.Screen
import com.apticks.app.design.ActivityIndicator
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FitText
import com.apticks.app.design.FitSheet
import com.apticks.app.design.Logo
import com.apticks.app.design.Scribble
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rise
import com.apticks.app.design.smoothSpring
import com.apticks.app.design.ui
import com.apticks.app.domain.Company
import com.apticks.app.domain.DuelSummary
import com.apticks.app.domain.Me
import com.apticks.app.domain.Subject
import com.apticks.app.domain.greeting
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

// Port of HomeView.swift (and web/src/app/(app)/home-client.tsx), laid out
// for a phone: every way to play fits on the first screen, one tap each,
// and today's Daily Challenge, goals and placement test share one
// swipeable deck.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeView(c: AppContainer, model: HomeModel) {
    val router = c.router
    val tour = c.tour
    var now by remember { mutableStateOf(Date()) }
    // The deck page you turned to; until then, the suggested one.
    var page by remember { mutableStateOf<TodayPage?>(null) }
    var choosingCompany by remember { mutableStateOf(false) }
    var showingCalendar by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val density = LocalDensity.current.density
    var viewport by remember { mutableStateOf(0f to 0f) }

    LaunchedEffect(router.refresh) {
        // Back from a duel: show whatever is next.
        page = null
        model.load()
    }
    LaunchedEffect(Unit) { while (true) { delay(20_000); now = Date() } }
    LaunchedEffect(model.me) { c.companion.pages[AppTab.Home] = model.nudge }
    // First visit (or a replay from Profile): the tour, once home has loaded.
    LaunchedEffect(model.me != null, tour.replayRequested, c.onboarding.showing, c.launch.splashing) {
        if (model.me == null || !tour.shouldStart || router.flow != null || c.onboarding.showing || c.launch.splashing) return@LaunchedEffect
        delay(700)
        if (router.tab != AppTab.Home) return@LaunchedEffect
        tour.start()
    }
    // The tour asks for a card: turn the deck to it, and scroll only as far as needed.
    LaunchedEffect(tour.scrollTarget) {
        val target = tour.scrollTarget ?: return@LaunchedEffect
        val deckPage = TodayPage.from(target)
        if (deckPage != null) page = deckPage
        delay(16)
        val r = tour.frames[if (deckPage == null) target else "today"] ?: return@LaunchedEffect
        val (top, bottom) = viewport
        val delta = when {
            r.top < top + 8 -> r.top - top - 8
            r.bottom > bottom - 8 -> minOf(r.bottom - bottom + 8, r.top - top - 8)
            else -> 0f
        }
        if (delta != 0f) scroll.animateScrollBy(delta * density, smoothSpring(0.45))
    }

    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        refreshing,
        onRefresh = {
            // Stay on the page you're looking at.
            page = page ?: model.suggestedPage
            refreshing = true
            scope.launch { model.load(); refreshing = false }
        },
        modifier = Modifier.fillMaxSize().onGloballyPositioned { val b = it.boundsInRoot(); val v = b.top / density to b.bottom / density; if (viewport != v) viewport = v },
        state = pull,
        indicator = {
            // UIRefreshControl: the spinner appears above the content as you pull.
            val f = pull.distanceFraction
            if (refreshing || f > 0f) Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp).graphicsLayer { alpha = if (refreshing) 1f else f.coerceIn(0f, 1f) }) {
                ActivityIndicator(com.apticks.app.design.IOS.secondary, 22f)
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            // A soft wash of lime and violet behind the top of the page.
            Canvas(Modifier.fillMaxWidth().height(420.dp)) {
                drawRect(Brush.radialGradient(listOf(Theme.lime.copy(alpha = 0.07f), Color.Transparent), Offset(size.width * 0.2f, -size.height * 0.2f), 420 * density))
                drawRect(Brush.radialGradient(listOf(Theme.violet.copy(alpha = 0.08f), Color.Transparent), Offset(size.width * 0.95f, -size.height * 0.15f), 360 * density))
            }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding()) {
                val me = model.me
                if (me == null) {
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        Logo()
                        val e = model.error
                        if (e != null) ErrorNote(e) { scope.launch { model.load() } } else Spinner("Loading")
                    }
                } else Content(c, model, me, now, page ?: model.suggestedPage, { page = it }, { choosingCompany = true }, { showingCalendar = true })
            }
        }
    }

    if (choosingCompany) FitSheet({ choosingCompany = false }, medium = true) {
        CompanySheetContent(model.drive.drive?.company) { co: Company ->
            choosingCompany = false
            // A sheet has to close before the duel's full-screen flow opens.
            scope.launch { delay(300); router.open(Screen.Matchmaking(co)) }
        }
    }
    val me = model.me
    if (showingCalendar && me != null) DailyCalendarSheet(model.calendar, me, model.busy, { showingCalendar = false }) {
        showingCalendar = false
        scope.launch { delay(300); model.startDaily() }
    }
}

@Composable
private fun Content(
    c: AppContainer, model: HomeModel, me: Me, now: Date, page: TodayPage, onPage: (TodayPage) -> Unit,
    onCompanies: () -> Unit, onCalendar: () -> Unit,
) {
    val router = c.router
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header(c, model, me, now, Modifier.zIndex(1f)) // Tiko's streak note hangs over the cards below
        if (me.hasGuestName) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).card(14).plainPress { router.tab = AppTab.Profile }.padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolIcon(Sym.personAdd, 17f, Theme.lime)
                FitText(buildAnnotatedString {
                    withStyle(SpanStyle(color = Theme.text, fontWeight = Bold)) { append("Add your name and college") }
                    withStyle(SpanStyle(color = Theme.muted)) { append(" for your college board") }
                }, style = ui(13f), minScale = 0.85f, modifier = Modifier.weight(1f))
                SymbolIcon(Sym.chevronRight, 12f, Theme.muted)
            }
        }
        model.error?.let { ErrorNote(it) }
        Box(Modifier.rise().tourTarget("today", c.tour, outline = false)) {
            TodayDeck(me, now, model.busy, model.drive, c.tour, page, onPage,
                onDaily = { scope.launch { model.startDaily() } }, onCalendar = onCalendar,
                onGoal = { goal ->
                    when (goal) {
                        Goal.Action.Daily -> scope.launch { model.startDaily() }
                        Goal.Action.Quick -> router.open(Screen.Matchmaking(null))
                        Goal.Action.Friend -> model.startChallenge()
                    }
                },
                today = model.today, openingDaily = model.openingDaily,
                onDailyRow = { row -> scope.launch { model.openDaily(row) } },
                onPuzzle = { model.openPuzzle() },
                onOpenSheet = { router.tab = AppTab.Daily })
        }
        Column(Modifier.rise(0.07), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("PLAY", style = mono(12f, Theme.faint).copy(letterSpacing = 1.6.sp))
            Box(Modifier.tourTarget("quick", c.tour)) {
                SubjectPlayCard(me.rating, model.subjects?.coding, model.subjects?.english, model.subjects?.gk, Modifier.tourTarget("subjects", c.tour)) { s ->
                    router.open(if (s == Subject.Aptitude) Screen.Matchmaking(null) else Screen.SubjectMatch(s))
                }
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FriendTile(me, model.busy, Modifier.weight(1f).fillMaxHeight().tourTarget("challenge", c.tour)) { model.startChallenge() }
                CompanyTile(model.drive.drive?.company, Modifier.weight(1f).fillMaxHeight().tourTarget("company", c.tour), onCompanies)
            }
            if (model.today != null) SprintCard(Modifier.rise(0.1)) { router.open(Screen.Sprint) }
            // A challenge from before, or one a friend didn't join live.
            model.latestChallenge(now)?.takeIf { !it.finished }?.let { YourTurn(it) { router.open(Screen.Duel(it.id)) } }
        }
        RecentDuels(model.duels, { line -> router.open(if (line.finished) Screen.Result(line.id) else Screen.Duel(line.id)) }, Modifier.padding(top = 8.dp))
        CollegeCard(me, model.board, { router.tab = AppTab.Profile }, { router.tab = AppTab.Ranks })
    }
}

@Composable
private fun Header(c: AppContainer, model: HomeModel, me: Me, now: Date, modifier: Modifier) {
    val router = c.router
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.plainPress { router.tab = AppTab.Profile }) { Avatar(me.name, 44f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(greeting(now), style = ui(13f, color = Theme.muted))
            Box {
                Text(me.name, style = display(17f), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
                // The marker squiggle under your name, as wide as the name.
                Box(Modifier.matchParentSize()) { Scribble(Theme.lime, 3f, Modifier.fillMaxWidth().height(8.dp).align(Alignment.BottomStart).offset(y = 5.dp)) }
            }
        }
        val evening = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 18
        StreakChip(me.streak, me.streak > 0 && !me.playedToday && evening, model.streakNote, { model.streakNote = null }) { router.open(Screen.Streak) }
        RatingChip(me.rating) { router.tab = AppTab.Profile }
    }
}

private fun Modifier.matchParentWidth() = this.then(Modifier.layout { m, c ->
    val p = m.measure(c.copy(minWidth = c.maxWidth.takeIf { it != androidx.compose.ui.unit.Constraints.Infinity } ?: c.minWidth))
    layout(p.width, p.height) { p.place(0, 0) }
})

@Composable
private fun YourTurn(duel: DuelSummary, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().card(16, border = Theme.orange.copy(alpha = 0.35f)).plainPress(onClick = onOpen).padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).background(Theme.orangeTint, CircleShape), contentAlignment = Alignment.Center) { SymbolIcon(Sym.hourglass, 14f, Theme.orange) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Your last challenge is waiting", style = ui(14f, Bold))
            Text("Play your turn before it expires", style = ui(12f, color = Theme.muted))
        }
        SymbolIcon(Sym.chevronRight, 12f, Theme.orange)
    }
}
