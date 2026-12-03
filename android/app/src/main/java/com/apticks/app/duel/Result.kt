package com.apticks.app.duel

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.AppTab
import com.apticks.app.core.FeedbackState
import com.apticks.app.core.ReminderState
import com.apticks.app.core.ReviewState
import com.apticks.app.core.Screen
import com.apticks.app.core.StreakState
import com.apticks.app.design.Bold
import com.apticks.app.design.BotTag
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Ease
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.PlayerAvatar
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.SharePanel
import com.apticks.app.design.Spinner
import com.apticks.app.design.SvgFigure
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.popIn
import com.apticks.app.design.popSpec
import com.apticks.app.design.rememberWallClock
import com.apticks.app.design.snappy
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.Company
import com.apticks.app.domain.Duel
import com.apticks.app.domain.DuelMode
import com.apticks.app.domain.DuelOutcome
import com.apticks.app.domain.Links
import com.apticks.app.domain.Me
import com.apticks.app.domain.Player
import com.apticks.app.domain.ReviewItem
import com.apticks.app.domain.ShareChannel
import com.apticks.app.domain.ShareKind
import com.apticks.app.domain.StoryData
import com.apticks.app.domain.Subject
import com.apticks.app.domain.challengeShareText
import com.apticks.app.domain.clock
import com.apticks.app.domain.company
import com.apticks.app.domain.dailyShareText
import com.apticks.app.domain.grouped
import com.apticks.app.domain.istToday
import com.apticks.app.domain.promoted
import com.apticks.app.domain.signed
import com.apticks.app.domain.tierFor
import com.apticks.app.domain.FeedbackKind
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

// After a duel (DuelResultViewModel.swift).
class ResultModel(val duelId: String, private val api: Api, private val router: AppRouter, private val streak: StreakState?) {
    var duel by mutableStateOf<Duel?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var ownCode by mutableStateOf<String?>(null)
        private set
    var sharing by mutableStateOf(false)
        private set
    var showReview by mutableStateOf(false)
    var rematchId by mutableStateOf<String?>(null)
        private set
    var rematching by mutableStateOf(false)
        private set
    var profile by mutableStateOf<Me?>(null)
        private set
    var savingName by mutableStateOf(false)
        private set
    var nameError by mutableStateOf<String?>(null)
        private set
    var storyShared by mutableStateOf(false)
        private set
    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    val shareCode: String? get() = if (duel?.isCreator == true) duel?.code else ownCode
    val rematch: Company? get() = company(duel?.company)
    val isLive get() = duel?.mode == DuelMode.Live

    suspend fun load() {
        try {
            val d = api.duel(duelId)
            if (d.me.finished) duel = d else router.open(Screen.Duel(duelId))
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        if (duel != null && profile == null) {
            profile = runCatching { api.me() }.getOrNull()
            val me = profile
            if (me != null && streak != null) {
                delay(900)
                streak.check(me)
            }
        }
    }

    val askForName get() = profile?.hasGuestName == true

    suspend fun saveName(name: String) {
        val p = profile ?: return
        if (savingName) return
        savingName = true
        nameError = null
        try {
            profile = api.updateProfile(name.trim(), p.collegeId, p.gradYear)
            runCatching { api.duel(duelId) }.getOrNull()?.let { duel = it }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { nameError = e.message }
        savingName = false
    }

    val story: StoryData? get() = duel?.let { StoryData.of(it) }

    // Today's Daily for WhatsApp: the grid, never the questions.
    val dailyText: String? get() {
        val d = duel ?: return null
        if (d.mode != DuelMode.Daily) return null
        val grid = StoryData.grid(d) ?: return null
        return dailyShareText(istToday(), d.me.correct, d.me.totalMs, grid, profile?.streak ?: 0, d.code, d.subject ?: Subject.Aptitude)
    }

    // Counted in the background; a failed count never gets in the way.
    fun logShare(kind: ShareKind, channel: ShareChannel) { bg.launch { runCatching { api.logShare(kind, channel, duelId) } } }
    fun sharedStory() { storyShared = true; logShare(ShareKind.Story, ShareChannel.Share) }
    suspend fun retry() { error = null; load() }

    // Keep checking while an opponent can still arrive or finish.
    suspend fun poll() {
        while (duel?.awaitingOpponent == true) {
            delay(if (isLive) 2000 else 8000)
            runCatching { api.duel(duelId) }.getOrNull()?.let { duel = it }
        }
    }

    suspend fun makeShareCode() {
        sharing = true
        try { ownCode = api.shareCode(duelId).code } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        sharing = false
    }

    suspend fun watchRematch() {
        while (isLive) {
            runCatching { api.liveState(duelId) }.getOrNull()?.let { rematchId = it.rematchId }
            delay(2500)
        }
    }

    suspend fun rematchLive() {
        rematching = true
        try { router.open(Screen.Challenge(api.liveRematch(duelId).code)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        rematching = false
    }

    fun openPlayer(id: String) = router.open(Screen.Player(id))

    // Again in the same subject: Coding stays Coding.
    fun playAgain() {
        val s = duel?.playedSubject ?: Subject.Aptitude
        router.open(if (s == Subject.Aptitude) Screen.Matchmaking(rematch) else Screen.SubjectMatch(s))
    }

    fun close(to: AppTab? = null) = router.close(to)
}

@Composable
fun ResultView(model: ResultModel, review: ReviewState, reminders: ReminderState, feedback: FeedbackState) {
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity
    LaunchedEffect(Unit) { model.load() }
    LaunchedEffect(model.isLive) { model.watchRematch() }
    LaunchedEffect(model.duel?.awaitingOpponent == true) { model.poll() }
    // After a win, once the player has had a few: Google Play's rating card,
    // a couple of seconds in so the result lands first.
    LaunchedEffect(model.duel?.outcome) {
        val d = model.duel ?: return@LaunchedEffect
        if (d.outcome != DuelOutcome.Win || !review.recordWin(d.id) || activity == null) return@LaunchedEffect
        delay(2000)
        askForPlayReview(activity)
    }
    val d = model.duel
    val e = model.error
    when {
        d != null -> Content(model, d, reminders, feedback)
        e != null -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorNote(e) { scope.launch { model.retry() } }
            Text("Back to home", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.close() })
        }
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner("Loading result") }
    }
}

// Google Play's in-app review card (the requestReview of the Play Store).
fun askForPlayReview(activity: Activity) {
    val manager = com.google.android.play.core.review.ReviewManagerFactory.create(activity)
    manager.requestReviewFlow().addOnCompleteListener { t -> if (t.isSuccessful) manager.launchReviewFlow(activity, t.result) }
}

@Composable
private fun Content(model: ResultModel, duel: Duel, reminders: ReminderState, feedback: FeedbackState) {
    val scope = rememberCoroutineScope()
    val me = duel.me
    val opp = duel.opponent
    val outcome = duel.outcome
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp).animateContentSize(snappy()),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CloseButton({ model.close() })
            Hero(duel, outcome)
            if (opp != null && outcome != null) Scoreboard(me, opp, outcome) { model.openPlayer(it) }
            val delta = me.ratingDelta
            if (delta != null && me.ratingBefore != null && me.ratingAfter != null) {
                RatingChange(me.ratingBefore, me.ratingAfter, delta, duel.playedSubject.ratingLabel)
                if (model.isLive && delta == 0) Text("Friends move each other's rating once a day, so this one was just for fun.", style = ui(13f, color = Theme.muted))
            }
            if (model.isLive && opp != null && opp.finished) {
                PressButton({ scope.launch { model.rematchLive() } }, fill = Theme.orange, foreground = Theme.ink, pop = hex("6b3415"), enabled = !model.rematching) {
                    SymbolIcon(Sym.arrowClockwise, 15f, Theme.ink)
                    Text(if (model.rematching) "Opening the room…" else if (model.rematchId != null) "${opp.name} is ready: join the rematch" else "Rematch ${opp.name}", style = ui(15f, Bold, Theme.ink))
                }
            }
            duel.review?.let { AnswerDots(it) }
            val p = model.profile
            if (model.askForName && p != null) NameForm(p.name, model.savingName, model.nameError) { scope.launch { model.saveName(it) } }
            Actions(model, duel, reminders)
            AnimatedVisibility(model.showReview && duel.review != null, enter = fadeIn(snappy()) + slideInVertically(snappy()) { it / 4 }, exit = fadeOut(snappy())) {
                ReviewList(duel.id, duel.review.orEmpty(), if (opp?.finished == true) opp.name else null, feedback)
            }
        }
        if (outcome == DuelOutcome.Win) WinConfetti()
    }
}

@Composable
private fun Actions(model: ResultModel, duel: Duel, reminders: ReminderState) {
    val scope = rememberCoroutineScope()
    val story: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = { model.story?.let { StoryButton(it) { model.sharedStory() } } }
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val text = model.dailyText
        val code = model.shareCode
        when {
            duel.mode == DuelMode.Daily && text != null ->
                // A grid that gives nothing away: friends see how you did, never which questions.
                SharePanel(duel.code, text, link = Links.daily(duel.code), label = "WhatsApp", copyText = true, onShare = { model.logShare(ShareKind.Daily, it) }, beside = story)
            duel.mode != DuelMode.Daily && code != null ->
                SharePanel(code, challengeShareText(duel.me.name, duel.me.correct, duel.me.totalMs, code, duel.subject ?: Subject.Aptitude), label = "WhatsApp",
                    onShare = { model.logShare(ShareKind.Challenge, it) }, beside = story)
            duel.mode != DuelMode.Daily -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledButton({ scope.launch { model.makeShareCode() } }, Modifier.weight(1f), Theme.lime, Theme.ink, height = 56.dp, enabled = !model.sharing, font = ui(16f, Bold)) {
                    SymbolIcon(Sym.bolt, 16f, Theme.ink); Text(if (model.sharing) "Making link…" else "Challenge friends", style = ui(16f, Bold, Theme.ink), maxLines = 1)
                }
                story()
            }
        }
        if (duel.mode == DuelMode.Daily) ReminderOffer(model, reminders)
        if (model.storyShared) Text("Your link is copied too: add it to your Story with Instagram's Link sticker.", style = ui(13f, color = Theme.muted))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledButton({ model.playAgain() }, Modifier.weight(1f), Theme.surface, Theme.text, Theme.line, height = 52.dp, font = ui(15f, Semibold)) {
                SymbolIcon(Sym.arrowClockwise, 15f, Theme.text); Text(model.rematch?.let { "${it.name} again" } ?: "Quick Match", style = ui(15f, Semibold))
            }
            FilledButton(if (model.showReview) "Hide answers" else "Review answers", { model.showReview = !model.showReview }, Modifier.weight(1f), Theme.surface, Theme.text, Theme.line, height = 52.dp)
        }
        model.error?.let { ErrorNote(it) }
    }
}

// Once, after a finished Daily: an 8 pm nudge on days you haven't played.
@Composable
private fun ReminderOffer(model: ResultModel, reminders: ReminderState) {
    var reminderOn by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (!reminders.shouldOffer && !reminderOn) return
    Column(Modifier.fillMaxWidth().card(16).padding(16.dp).animateContentSize(snappy()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (reminderOn) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(Sym.bell, 14f, Theme.lime); Text("Reminder on: 8 pm, on days you haven't played.", style = ui(14f, Semibold, Theme.lime))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Want a nudge at 8 pm?", style = ui(14f, Semibold))
                Text("Only on days you haven't played the Daily. Turn it off any time in Profile.", style = ui(13f, color = Theme.muted))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledButton("Remind me", { scope.launch { reminderOn = reminders.turnOn(true, model.profile?.streak ?: 0) } }, fill = Theme.lime, foreground = Theme.ink, radius = 12.dp, height = 40.dp)
                Text("Not now", style = ui(14f, Semibold, Theme.muted), modifier = Modifier.plainPress { reminders.dismissOffer() })
            }
        }
    }
}

@Composable
private fun Hero(duel: Duel, outcome: DuelOutcome?) {
    val me = duel.me
    val opp = duel.opponent
    val summary = "${me.correct}/5 correct in ${clock(me.totalMs)} · ${me.score} points"
    var title: String
    var line: String
    var tone = Theme.text
    var mood = TikoMood.Happy
    if (outcome != null && opp != null) {
        val gap = abs(me.score - opp.score)
        when (outcome) {
            DuelOutcome.Win -> { title = "You won!"; line = if (gap > 0) "You beat ${opp.name} by $gap points" else "Same points as ${opp.name}, but you were faster"; tone = Theme.lime; mood = TikoMood.Cheer }
            DuelOutcome.Loss -> { title = "You lost"; line = if (gap > 0) "${opp.name} won by $gap points. Run it back?" else "Same points, but ${opp.name} was faster"; tone = Theme.orange; mood = TikoMood.Sad }
            DuelOutcome.Draw -> { title = "It's a draw"; line = "Same points, same time" }
        }
    } else if (opp != null) {
        title = "Waiting for ${opp.name}"
        line = if (duel.mode == DuelMode.Live) "$summary. ${opp.name} is on question ${minOf(opp.answered + 1, 5)} of 5 with ${opp.score} points." else "$summary. This page updates when they finish."
        mood = TikoMood.Think
    } else if (duel.mode == DuelMode.Daily) {
        title = duel.daily?.let { "#${it.rank} today" } ?: "Daily done"
        line = duel.daily?.let { "$summary. You're #${it.rank} of ${it.players} who played today's set." } ?: summary
        tone = Theme.violetSoft
        mood = if ((duel.daily?.rank ?: 99) <= 3) TikoMood.Cheer else TikoMood.Happy
    } else if (duel.mode == DuelMode.Quick) {
        title = "Run saved"
        line = "$summary. No one near your rating was free, so players who match with you will race this run."
    } else {
        title = "Score set"
        line = "$summary. Your friends get the same 5 questions."
        mood = TikoMood.Wave
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.popIn()) { Tiko(mood, 104f) }
        Text(title, style = display(30f, tone), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Text(line, style = ui(15f, color = Theme.muted), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
    }
}

// Final scores side by side, with the winner called out.
@Composable
private fun Scoreboard(me: Player, opp: Player, outcome: DuelOutcome, onOpponent: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().sticker(20.dp).card(20).padding(horizontal = 12.dp).padding(top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ScoreSide(me, "You", outcome, Modifier.weight(1f))
        Text("VS", style = display(12f, Theme.soft), modifier = Modifier.graphicsLayer { rotationZ = -6f }.background(Theme.raised, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
        ScoreSide(opp, null, outcome.flipped, Modifier.weight(1f).plainPress(enabled = opp.id != null && !opp.isBot) { opp.id?.let(onOpponent) })
    }
}

// A rubber stamp, slammed on at an angle.
@Composable
private fun Stamp(text: String, color: Color, tilt: Float) {
    val landed = remember { Animatable(0f) }
    LaunchedEffect(Unit) { landed.animateTo(1f, popSpec(0.45, 0.3)) }
    val k = landed.value
    Text(text, style = display(10f, color).copy(letterSpacing = 1.5.sp), modifier = Modifier.graphicsLayer {
        alpha = (0.9f * k).coerceIn(0f, 0.9f); val s = 2.2f - 1.2f * k; scaleX = s; scaleY = s; rotationZ = tilt
    }.border(3.dp, color, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
private fun ScoreSide(player: Player, label: String?, outcome: DuelOutcome, modifier: Modifier) {
    val won = outcome == DuelOutcome.Win
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().card(16, if (won) Theme.limeTint else Theme.raised.copy(alpha = 0.6f), if (won) Theme.lime else Color.Transparent, 2.dp).padding(horizontal = 8.dp).padding(top = 40.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PlayerAvatar(player.name, player.isBot, 52f)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label ?: player.name, style = ui(14f, Semibold), maxLines = 1)
                if (player.isBot) BotTag()
            }
            Text("${player.score}", style = mono(40f, if (won) Theme.lime else Theme.text))
            Text("points", style = ui(12f, color = Theme.muted))
            Text("${player.correct}/5 · ${clock(player.totalMs)}", style = mono(12f, Theme.soft, androidx.compose.ui.text.font.FontWeight.Normal), modifier = Modifier.padding(top = 4.dp))
            if (won) Row(Modifier.padding(top = 6.dp).background(Theme.lime, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                SymbolIcon(Sym.trophy, 11f, Theme.ink); Text("WINNER", style = ui(11f, Bold, Theme.ink).copy(letterSpacing = 1.sp))
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            when (outcome) {
                DuelOutcome.Win -> Stamp("CLEARED", Theme.lime, 12f)
                DuelOutcome.Loss -> Stamp("RETRY", Theme.redSoft, -10f)
                DuelOutcome.Draw -> Stamp("TIE", Theme.soft, 8f)
            }
        }
    }
}

private val CONFETTI_COLORS = listOf(Theme.lime, Theme.orange, Theme.violet, Theme.redSoft, Theme.text, Theme.cyan)

// A one-off burst for wins.
@Composable
private fun WinConfetti() {
    val start = remember { System.nanoTime() / 1e9 }
    val now by rememberWallClock()
    val t = now - start
    if (t > 3.3) return
    Canvas(Modifier.fillMaxWidth().height(600.dp)) {
        val d = density
        val ease = Ease.bezier(0.2, 0.6, 0.4, 1.0)
        for (i in 0 until 36) {
            val p = (t - (i % 9) * 0.07) / 2.6
            if (p >= 1) continue
            val k = ease(maxOf(0.0, p)).toFloat()
            val w = if (i % 3 == 0) 6f else 9f
            val h = if (i % 3 == 0) 14f else 9f
            val drift = ((i * 53) % 160 - 80).toFloat()
            val spin = (360 + (i * 97) % 540).toFloat()
            translate(size.width * ((i * 37 + 7) % 100) / 100f + drift * k * d, (-20 + 540 * k) * d) {
                rotate(spin * k, Offset.Zero) {
                    drawRoundRect(CONFETTI_COLORS[i % CONFETTI_COLORS.size], Offset(-w / 2 * d, -h / 2 * d), Size(w * d, h * d), CornerRadius(2 * d), alpha = 1 - k)
                }
            }
        }
    }
}

@Composable
private fun RatingChange(before: Int, after: Int, delta: Int, label: String) {
    val now = tierFor(after)
    Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = ui(13f, color = Theme.muted))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(grouped(before), style = mono(18f, Theme.muted))
                    Text("→", style = ui(17f, color = Theme.muted))
                    Text(grouped(after), style = mono(24f))
                }
            }
            Text(signed(delta), style = ui(15f, Bold, if (delta >= 0) Theme.ink else Theme.redSoft), modifier = Modifier.popIn(0.2).background(if (delta >= 0) Theme.lime else Theme.redTint, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
        }
        if (promoted(before, after)) Row(Modifier.fillMaxWidth().background(Theme.violetTint, RoundedCornerShape(14.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(Theme.violetStrong, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { SymbolIcon(Sym.shieldFill, 17f, Theme.violetSoft) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Promoted to ${now.name}", style = ui(14f, Bold, Theme.violetSoft))
                now.next?.let { Text("Next: ${it.name} at ${grouped(it.min)}", style = ui(12f, color = Theme.violet)) }
            }
        }
    }
}

@Composable
private fun AnswerDots(review: List<ReviewItem>) {
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Your answers", style = ui(13f, color = Theme.muted), modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            review.forEach { r ->
                Box(Modifier.size(26.dp).background(if (r.isCorrect) Theme.lime else Theme.redTint, CircleShape), contentAlignment = Alignment.Center) {
                    SymbolIcon(if (r.isCorrect) Sym.check else Sym.xmark, 11f, if (r.isCorrect) Theme.ink else Theme.red)
                }
            }
        }
    }
}

@Composable
private fun ReviewList(duelId: String, items: List<ReviewItem>, opponentName: String?, feedback: FeedbackState) {
    fun tone(r: ReviewItem, i: Int) = if (i == r.correctIdx) Theme.limeTint to Theme.lime else if (i == r.chosenIdx) Theme.redTint to Theme.red else Color.Transparent to Theme.line
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { r ->
            Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Theme.muted)) { append("Q${r.qIndex + 1} · ${r.topic}") }
                        r.companies?.takeIf { it.isNotEmpty() }?.let { withStyle(SpanStyle(color = Theme.violet)) { append(" · ${it.joinToString(", ")} pattern") } }
                    }, style = ui(12f, Semibold), modifier = Modifier.weight(1f))
                    Text(if (r.isCorrect) "+${r.points} · ${clock(r.ms)}" else if (r.chosenIdx == null) "Time ran out" else "Wrong", style = ui(12f, Bold, if (r.isCorrect) Theme.lime else Theme.redSoft))
                }
                Text(r.body, style = ui(15f, Semibold).copy(lineHeight = (15f * 1.21f + 3f).sp))
                r.code?.let { CodeBlock(it) }
                r.figure?.let { f -> Box(Modifier.card(12).padding(8.dp)) { SvgFigure(f, Modifier.heightIn(max = 200.dp).widthIn(max = 420.dp)) } }
                val figures = r.optionFigures?.takeIf { it.size == r.options.size }
                if (figures != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    figures.forEachIndexed { i, f ->
                        val (fill, border) = tone(r, i)
                        Column(Modifier.weight(1f).card(12, fill, border).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(KEYS[i], style = ui(11f, Bold, Theme.muted))
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) { SvgFigure(f, Modifier.fillMaxSize()) }
                        }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    r.options.forEachIndexed { i, o ->
                        val (fill, border) = tone(r, i)
                        Row(Modifier.fillMaxWidth().card(12, fill, border).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(o, style = if (r.code != null) mono(14f, Theme.text, androidx.compose.ui.text.font.FontWeight.Normal) else ui(14f), modifier = Modifier.weight(1f))
                            Text(if (i == r.correctIdx) "Correct answer" else if (i == r.chosenIdx) "Your answer" else "", style = ui(12f, Semibold, Theme.muted))
                        }
                    }
                }
                Text(r.explanation, style = ui(14f, color = Theme.soft).copy(lineHeight = (14f * 1.21f + 3f).sp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (opponentName != null && r.oppCorrect != null) Text("$opponentName: ${if (r.oppCorrect) "got it right" else "got it wrong"}", style = ui(12f, color = Theme.muted))
                    Spacer(Modifier.weight(1f))
                    Text("Report this question", style = ui(12f, Semibold, Theme.muted), modifier = Modifier.plainPress {
                        feedback.open(FeedbackKind.Question, mapOf("duel" to duelId, "question" to "${r.qIndex + 1}", "topic" to r.topic, "body" to r.body.take(240)))
                    })
                }
            }
        }
    }
}

// A guest is "Player 4821" until they pick a name. Asked here, where
// they're about to share, instead of sending them off to Profile.
@Composable
private fun NameForm(current: String, saving: Boolean, error: String?, save: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val valid = name.trim().length >= 2
    Column(Modifier.fillMaxWidth().card(16).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("What should friends call you?", style = ui(14f, Semibold))
            Text("They'll see “$current” otherwise.", style = ui(14f, color = Theme.muted))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 44.dp).card(12, Theme.ink, Theme.field).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (name.isEmpty()) Text("Your first name", style = ui(15f, color = Theme.faint))
                BasicTextField(name, { name = it.take(24) }, singleLine = true, textStyle = ui(15f), cursorBrush = SolidColor(Theme.lime),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (valid) save(name) }), modifier = Modifier.fillMaxWidth())
            }
            FilledButton(if (saving) "Saving…" else "Save", { focus.clearFocus(); save(name) }, Modifier.graphicsLayer { alpha = if (saving || !valid) 0.6f else 1f },
                Theme.lime, Theme.ink, radius = 12.dp, height = 44.dp, enabled = !saving && valid)
        }
        error?.let { Text(it, style = ui(13f, color = Theme.redSoft)) }
    }
}
