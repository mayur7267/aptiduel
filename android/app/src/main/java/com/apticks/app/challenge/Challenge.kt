package com.apticks.app.challenge

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.core.AppRouter
import com.apticks.app.core.Screen
import com.apticks.app.design.Avatar
import com.apticks.app.design.Bold
import com.apticks.app.design.BouncingDots
import com.apticks.app.design.Chip
import com.apticks.app.design.CloseButton
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.JetBrainsMono
import com.apticks.app.design.LimeButton
import com.apticks.app.design.Logo
import com.apticks.app.design.PressButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.SharePanel
import com.apticks.app.design.Spinner
import com.apticks.app.design.SubjectLook
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.TierBadge
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.easeInOut
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.snappy
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.Challenge
import com.apticks.app.domain.ChallengeFriend
import com.apticks.app.domain.ChallengeMine
import com.apticks.app.domain.ChallengeStatus
import com.apticks.app.domain.DuelMode
import com.apticks.app.domain.DuelOutcome
import com.apticks.app.domain.LivePlayer
import com.apticks.app.domain.LiveState
import com.apticks.app.domain.LiveStatus
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectTab
import com.apticks.app.domain.challengeShareText
import com.apticks.app.domain.clock
import com.apticks.app.domain.inviteShareText
import com.apticks.app.domain.liveInviteText
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.tikoHeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max

// The subject a new friend duel starts in: the tab open on Home's Quick Match card.
fun subjectOpenOnHome(context: Context): Subject =
    SubjectTab.from(context.getSharedPreferences("apticks", Context.MODE_PRIVATE).getString("apticks-subject", null))?.subject ?: Subject.Aptitude

// MARK: Sign in (SignInModel.swift)
// Friend duels are between saved accounts. Create one (this guest, saved
// under an email, keeping its rating) or sign in to one from another device.
class SignInModel(private val api: Api, private val onDone: suspend () -> Unit) {
    var signingIn by mutableStateOf(false)
        private set
    var email by mutableStateOf("")
    var code by mutableStateOf("")
        private set
    var sent by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun updateCode(v: String) { code = v.filter { it.isDigit() }.take(10) }
    private val trimmedEmail get() = email.trim()
    val canSend get() = !busy && trimmedEmail.contains("@")
    val canConfirm get() = !busy && code.length >= 6

    suspend fun sendCode() = run { if (signingIn) api.sendSignInCode(trimmedEmail) else api.sendSaveCode(trimmedEmail); sent = true }
    suspend fun confirm() {
        run { if (signingIn) api.confirmSignInCode(trimmedEmail, code) else api.confirmSaveCode(trimmedEmail, code) }
        if (error == null) onDone()
    }
    fun useDifferentEmail() { sent = false; code = "" }
    fun switchMode() { signingIn = !signingIn; sent = false; code = ""; error = null }

    private suspend fun run(work: suspend () -> Unit) {
        busy = true
        error = null
        try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        busy = false
    }
}

@Composable
fun SignInForm(model: SignInModel) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().card(20).padding(18.dp).animateContentSize(snappy()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (model.signingIn) "Sign in" else "Create your account", style = display(20f))
        Text(if (model.signingIn) "Sign in with the email you used before, on the app or the website."
            else "Friend duels are between real accounts, so you both know who you're playing. Add your email: your rating so far comes with you.", style = ui(14f, color = Theme.muted))
        if (!model.sent) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            InputBox(model.email, { model.email = it }, "you@college.edu", KeyboardType.Email, Modifier.weight(1f))
            LimeButton(if (model.busy) "Sending…" else "Send code", { scope.launch { model.sendCode() } }, enabled = model.canSend)
        } else {
            Text(buildAnnotatedString { append("We sent a code to "); withStyle(SpanStyle(fontWeight = Bold, color = Theme.text)) { append(model.email.trim()) }; append(".") }, style = ui(14f, color = Theme.soft))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                InputBox(model.code, { model.updateCode(it) }, "Code from the email", KeyboardType.NumberPassword, Modifier.weight(1f), code = true)
                LimeButton(if (model.busy) "Checking…" else "Confirm", { scope.launch { model.confirm() } }, enabled = model.canConfirm)
            }
            Text("Use a different email", style = ui(14f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline), modifier = Modifier.plainPress { model.useDifferentEmail() })
        }
        model.error?.let { ErrorNote(it) }
        Text(if (model.signingIn) "New here? Create an account" else "Already have an account? Sign in", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.switchMode() })
    }
}

@Composable
private fun InputBox(value: String, onChange: (String) -> Unit, placeholder: String, type: KeyboardType, modifier: Modifier, code: Boolean = false) {
    Box(modifier.heightIn(min = 48.dp).card(12).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, style = ui(17f, color = Theme.faint))
        BasicTextField(value, onChange, singleLine = true, cursorBrush = SolidColor(Theme.lime),
            textStyle = if (code) mono(16f, Theme.text, FontWeight.Medium).copy(letterSpacing = 3.sp) else ui(17f),
            keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth())
    }
}

// MARK: Opening a room (NewRoomViewModel.swift)

class NewRoomModel(private val api: Api, private val router: AppRouter, private val subject: () -> Subject) {
    sealed interface Step {
        data object Checking : Step
        data object SignIn : Step
        data object Opening : Step
        data class Failed(val message: String) : Step
    }
    var step by mutableStateOf<Step>(Step.Checking)
        private set
    val signIn = SignInModel(api) { open() }

    suspend fun load() {
        val guest = runCatching { api.info() }.getOrNull()?.guest ?: true
        if (guest) step = Step.SignIn else open()
    }

    suspend fun open() {
        step = Step.Opening
        try { router.open(Screen.Challenge(api.createRoom(subject()).code)) } catch (e: CancellationException) { throw e } catch (e: Exception) { step = Step.Failed(e.message ?: "") }
    }

    fun close() = router.close()
}

@Composable
fun NewRoomView(model: NewRoomModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.load() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) { CloseButton({ model.close() }) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            when (val s = model.step) {
                NewRoomModel.Step.Checking, NewRoomModel.Step.Opening -> Spinner("Opening a room", Modifier.padding(top = 80.dp))
                NewRoomModel.Step.SignIn -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                        Tiko(TikoMood.Wave, 72f)
                        Text("One quick step before your first friend duel.", style = display(24f))
                    }
                    SignInForm(model.signIn)
                }
                is NewRoomModel.Step.Failed -> ErrorNote(s.message) { scope.launch { model.open() } }
            }
        }
    }
}

// MARK: A challenge link (ChallengeViewModel.swift)
// A live room shows its lobby to players in it, and the invite (with a
// sign-in step for guests) to anyone else. A recorded challenge shows the
// invite to friends and the challenger's own side to the challenger.

class ChallengeModel(val code: String, private val api: Api, private val router: AppRouter) {
    var status by mutableStateOf<ChallengeStatus?>(null)
        private set
    var challenge by mutableStateOf<Challenge?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var accepting by mutableStateOf(false)
        private set
    var acceptError by mutableStateOf<String?>(null)
        private set
    var lobby by mutableStateOf<LobbyModel?>(null)
        private set
    var guest by mutableStateOf(true)
        private set
    var signIn by mutableStateOf<SignInModel?>(null)
        private set
    var subject by mutableStateOf(Subject.Aptitude)
        private set

    suspend fun load() {
        try {
            val s = api.challengeStatus(code)
            if (s != null) {
                status = s
                subject = runCatching { api.challenge(code) }.getOrNull()?.subject ?: Subject.Aptitude
            } else {
                challenge = api.challenge(code)
                subject = challenge?.subject ?: Subject.Aptitude
            }
            val c = challenge
            if (c != null && c.live == true) {
                guest = runCatching { api.info() }.getOrNull()?.guest ?: true
                // Already in the room (you opened it, or joined before).
                if (c.mySeat != null) joinLive()
            }
            loaded = true
            error = null
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    // Keep the challenger's view fresh as friends play.
    suspend fun poll() {
        while (status != null) {
            delay(10_000)
            runCatching { api.challengeStatus(code) }.getOrNull()?.let { status = it }
        }
    }

    // A live invite you haven't joined: the host can still switch the subject.
    val waitingInvite get() = lobby == null && status == null && challenge?.live == true && challenge?.open == true

    suspend fun followInvite() {
        while (waitingInvite) {
            delay(5000)
            if (!waitingInvite) return
            val c = runCatching { api.challenge(code) }.getOrNull()
            if (c != null && lobby == null) { challenge = c; subject = c.subject ?: Subject.Aptitude }
        }
    }

    suspend fun accept() {
        accepting = true
        acceptError = null
        try { router.open(Screen.Duel(api.joinChallenge(code).duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { acceptError = e.message; accepting = false }
    }

    // Join a live room. One nobody waited for is an ordinary challenge now.
    suspend fun joinLive() {
        accepting = true
        acceptError = null
        try {
            val joined = api.joinRoom(code)
            if (joined.mode == DuelMode.Challenge) router.open(Screen.Duel(joined.duelId))
            else lobby = LobbyModel(joined.duelId, code.uppercase(), challenge?.challenger?.name ?: "", api, router)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { acceptError = e.message }
        accepting = false
    }

    fun startSignIn() {
        signIn = SignInModel(api) {
            guest = false
            signIn = null
            router.reload()
            joinLive()
        }
    }

    val ownerTitle: String get() {
        val friends = status?.friends.orEmpty()
        return if (friends.isEmpty()) "Waiting for your friend" else if (friends.size == 1) "${friends[0].name} is in" else "${friends.size} friends are in"
    }

    // The challenger's Tiko waits with you, points you to your turn, then cheers or sulks.
    val ownerMood: TikoMood get() {
        val s = status ?: return TikoMood.Think
        val me = s.me
        val settled = s.friends.filter { it.finished && me.finished }
        val lostOne = settled.any { DuelOutcome.of(me.score, me.totalMs, it.score, it.totalMs) == DuelOutcome.Loss }
        if (s.friends.isEmpty()) return TikoMood.Think
        if (!me.finished) return TikoMood.Point
        return if (settled.isEmpty()) TikoMood.Think else if (lostOne) TikoMood.Sad else TikoMood.Cheer
    }

    val shareText: String get() {
        val me = status?.me ?: return ""
        return if (me.finished) challengeShareText(me.name, me.correct, me.totalMs, code, subject) else inviteShareText(me.name, code, subject)
    }

    fun open(s: Screen) = router.open(s)
    fun close() = router.close()
}

@Composable
fun ChallengeView(model: ChallengeModel) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.load() }
    LaunchedEffect(model.status != null) { model.poll() }
    LaunchedEffect(model.lobby?.duelId) { model.lobby?.poll() }
    LaunchedEffect(model.waitingInvite) { model.followInvite() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CloseButton({ model.close() })
            Spacer(Modifier.weight(1f))
            Logo()
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 40.dp).animateContentSize(snappy())) {
            val lobby = model.lobby
            val e = model.error
            val status = model.status
            val c = model.challenge
            when {
                lobby != null -> LobbyView(lobby)
                e != null -> ErrorNote(e) { scope.launch { model.load() } }
                status != null -> OwnerView(model, status)
                c != null && c.live == true -> LiveInviteView(model, c)
                c != null -> FriendView(model, c)
                model.loaded -> Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tiko(TikoMood.Confused, 96f)
                    Text("Challenge not found", style = display(22f))
                    Text("This link doesn't match any challenge. Check it with your friend, or start your own.", style = ui(15f, color = Theme.muted), textAlign = TextAlign.Center)
                    LimeButton("Start your own", { model.close() }, Modifier.padding(top = 8.dp))
                }
                else -> Spinner("Opening the challenge")
            }
        }
    }
}

// What the duel is, for the invite (SubjectChip.swift).
object SubjectLines {
    fun line(s: Subject) = when (s) {
        Subject.Coding -> "You race through the same 5 short programs, starting together: say what each one prints. Fast and right wins. About 4 minutes."
        Subject.English -> "You race through the same 5 English questions, starting together: vocabulary, grammar and usage. Fast and right wins. About 3 minutes."
        Subject.Aptitude -> "You race through the same 5 placement questions, starting together. Fast and right wins. About 3 minutes."
        Subject.Gk -> "You race through the same 5 general knowledge questions, starting together: India, science, history, sport. Fast and right wins. About 2 minutes."
    }
    fun intro(s: Subject) = when (s) {
        Subject.Coding -> "5 short programs: say what each one prints. About 4 minutes. No sign-up. Just tap play."
        Subject.English -> "5 English questions: vocabulary, grammar and usage. About 3 minutes. No sign-up. Just tap play."
        Subject.Aptitude -> "5 placement-style questions. About 3 minutes. No sign-up. Just tap play."
        Subject.Gk -> "5 general knowledge questions: India, science, history, sport. About 2 minutes. No sign-up. Just tap play."
    }
    fun points(s: Subject) = when (s) {
        Subject.Coding -> "C, C++, Java, Python or pseudocode"
        Subject.English -> "Vocabulary, grammar, usage"
        Subject.Aptitude -> "Quant and reasoning"
        Subject.Gk -> "India, science, history, sport"
    }
}

// Which subject a friend duel is in, in its colour.
@Composable
fun SubjectChip(subject: Subject) {
    val look = SubjectLook.of(subject)
    Row(Modifier.height(36.dp).background(look.fill, Continuous(11.dp)).border(2.dp, look.edge, Continuous(11.dp)).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(look.glyph, style = mono(14f, Theme.ink))
        Text("${subject.label} duel", style = ui(14f, Bold, Theme.ink))
    }
}

// The host's choice while waiting: the friend sees it change.
@Composable
private fun SubjectPicker(subject: Subject, onPick: (Subject) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("SUBJECT", style = mono(11f, Theme.faint).copy(letterSpacing = 1.2.sp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Subject.entries.forEach { s ->
                val look = SubjectLook.of(s)
                val on = s == subject
                Row(Modifier.height(44.dp).background(if (on) look.fill else Theme.surface, Continuous(12.dp)).border(2.dp, if (on) look.edge else Theme.line, Continuous(12.dp))
                    .plainPress { onPick(s) }.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(look.glyph, style = mono(15f, if (on) Theme.ink else look.fill))
                    Text(s.label, style = ui(15f, Bold, if (on) Theme.ink else look.fill))
                }
            }
        }
    }
}

// A pulsing dot before a label (PulseDot).
@Composable
private fun PulseLabel(text: String, color: Color, bg: Color, dot: Boolean = true) {
    val a by rememberInfiniteTransition(label = "pulse").animateFloat(1f, 0.35f, infiniteRepeatable(easeOut(0.75), RepeatMode.Reverse), label = "a")
    Row(Modifier.background(bg, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).graphicsLayer { alpha = if (dot) a else 1f }.background(color, CircleShape))
        Text(text, style = ui(13f, Bold, color))
    }
}

// What a friend sees: who challenged them, the score to beat, and Accept.
@Composable
private fun FriendView(model: ChallengeModel, ch: Challenge) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.background(Theme.limeTint, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(Sym.bolt, 13f, Theme.lime); Text("You've been challenged", style = ui(13f, Bold, Theme.lime))
        }
        Text("${ch.challenger.name} challenged you to ${model.subject.duelPhrase}.", style = display(30f))
        Text(SubjectLines.intro(model.subject), style = ui(17f, color = Theme.muted))
        Row(Modifier.fillMaxWidth().sticker(20.dp).card(20, border = Theme.line, width = 2.dp).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(Theme.violet, CircleShape).padding(2.dp)) { Avatar(ch.challenger.name, 52f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ch.challenger.name, style = ui(15f, Bold))
                ch.challenger.college?.let { co -> Text(co + (ch.challenger.gradYear?.let { " · ’${it.toString().takeLast(2)}" } ?: ""), style = ui(13f, color = Theme.muted)) }
                Box(Modifier.padding(top = 2.dp)) { TierBadge(ch.challenger.rating, true) }
            }
            if (ch.challengerFinished) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Score to beat", style = ui(12f, color = Theme.muted))
                Text("${ch.correct}/5", style = mono(24f))
                Text("in ${clock(ch.totalMs)}", style = mono(12f, Theme.muted, FontWeight.Normal))
            }
        }
        if (ch.open) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PressButton({ scope.launch { model.accept() } }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, radius = 16.dp, height = 58.dp, enabled = !model.accepting, font = ui(17f, Bold)) {
                SymbolIcon(Sym.play, 17f, Theme.ink); Text(if (model.accepting) "Starting…" else "Accept challenge", style = ui(17f, Bold, Theme.ink))
            }
            model.acceptError?.let { Text(it, style = ui(14f, color = Theme.redSoft)) }
        } else Text("This challenge has expired. Start a new one from home.", style = ui(14f, color = Theme.muted), modifier = Modifier.fillMaxWidth().card(16).padding(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Free", SubjectLines.points(model.subject)).forEach { t ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { SymbolIcon(Sym.check, 13f, Theme.lime); Text(t, style = ui(13f, color = Theme.muted)) }
            }
            if (ch.acceptedCount > 0) Text("${ch.acceptedCount} already played", style = ui(13f, color = Theme.muted))
        }
        // Tiko perches on a picture of the duel screen, waving the friend in.
        Box(Modifier.padding(top = 72.dp)) {
            DuelPreview()
            Box(Modifier.offset(x = (-6).dp, y = (-74).dp)) { Tiko(TikoMood.Wave, 84f) }
        }
        Text("How a duel works", style = display(22f), modifier = Modifier.padding(top = 20.dp))
        listOf(
            Triple("01", "Same 5 questions", "You get exactly the questions your friend played. 25 to 75 seconds each."),
            Triple("02", "Beat the score", "100 points for every correct answer, plus up to 50 for speed."),
            Triple("03", "Earn your rating", "Win to climb from Fresher to Architect, and put your college on the board."),
        ).forEach { (n, title, body) ->
            Column(Modifier.fillMaxWidth().card(20).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(n, style = display(22f, Theme.lime)); Text(title, style = ui(17f, Bold)); Text(body, style = ui(15f, color = Theme.muted))
            }
        }
    }
}

// A static picture of the duel screen, so first-time players know what they're about to play.
@Composable
private fun DuelPreview() {
    Column(Modifier.graphicsLayer { rotationZ = 1f }.fillMaxWidth().sticker(28.dp, Theme.limePop).card(28, border = Theme.line, width = 2.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Question 1 of 5", style = ui(14f, Semibold), modifier = Modifier.weight(1f))
            Text("0:40", style = ui(14f, Semibold).copy(fontFeatureSettings = "tnum"), modifier = Modifier.background(Theme.ink, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(Theme.lime, CircleShape))
        Text("The cost price of 20 articles equals the selling price of 16. What is the profit percentage?", style = ui(17f, Semibold).copy(lineHeight = (17f * 1.21f + 3f).sp))
        listOf("20%", "25%", "16%", "30%").chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, o ->
                    val i = r * 2 + c
                    Row(Modifier.weight(1f).heightIn(min = 52.dp).card(14, if (i == 1) Theme.limeTint else Theme.raised, if (i == 1) Theme.lime else Theme.field).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(26.dp).background(if (i == 1) Theme.lime else Theme.line, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                            Text(listOf("A", "B", "C", "D")[i], style = ui(12f, Bold, if (i == 1) Theme.ink else Theme.muted))
                        }
                        Text(o, style = ui(15f, Semibold))
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRow(f: ChallengeFriend, me: ChallengeMine) {
    var chip = Triple("Playing now", Theme.muted, Theme.raised)
    if (f.finished && !me.finished) chip = Triple("Done · ${f.correct}/5 in ${clock(f.totalMs)}", Theme.soft, Theme.raised)
    else if (f.finished) {
        val o = DuelOutcome.of(me.score, me.totalMs, f.score, f.totalMs)
        chip = when (o) {
            DuelOutcome.Draw -> Triple("Tie", Theme.soft, Theme.raised)
            DuelOutcome.Win -> Triple("You won", Theme.lime, Theme.limeTint)
            DuelOutcome.Loss -> Triple("${f.name.split(" ").first()} won", Theme.redSoft, Theme.redTint)
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(f.name, 36f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(f.name, style = ui(14f, Semibold), maxLines = 1)
            f.college?.let { Text(it, style = ui(12f, color = Theme.muted), maxLines = 1) }
        }
        Chip(chip.first, chip.second, chip.third)
    }
}

// What the challenger sees on their own link.
@Composable
private fun OwnerView(model: ChallengeModel, status: ChallengeStatus) {
    val me = status.me
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Tiko(model.ownerMood, 88f)
        Text(buildAnnotatedString { append("Your challenge · "); withStyle(SpanStyle(fontFamily = JetBrainsMono)) { append(status.code) } }, style = ui(13f, Bold, Theme.orange),
            modifier = Modifier.background(Theme.orangeTint, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
        Text(model.ownerTitle, style = display(30f))
        Text(if (me.finished) "You scored ${me.correct}/5 in ${clock(me.totalMs)}. Everyone who opens this link races your run."
            else "You haven't played your turn yet. Play now or after your friend: whoever goes second races the other's run.", style = ui(17f, color = Theme.muted))
        if (status.open) {
            if (!me.finished) PressButton({ model.open(Screen.Duel(status.duelId)) }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, radius = 16.dp, height = 56.dp, fullWidth = false, font = ui(17f, Bold)) {
                SymbolIcon(Sym.play, 17f, Theme.ink); Text("Play your turn", style = ui(17f, Bold, Theme.ink))
            }
            SharePanel(status.code, model.shareText)
        } else Text("This link has expired, so new friends can't join. Start a new challenge from home.", style = ui(14f, color = Theme.muted), modifier = Modifier.fillMaxWidth().card(16).padding(16.dp))
        Column(Modifier.fillMaxWidth().card(20).padding(16.dp)) {
            Text("Friends", style = ui(15f, Bold), modifier = Modifier.padding(bottom = 8.dp))
            if (status.friends.isEmpty()) Text("Nobody has opened your link yet. It stays open for 7 days.", style = ui(14f, color = Theme.muted))
            status.friends.forEachIndexed { i, f ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.line))
                // Before you've played, every row leads to your own turn.
                Box(Modifier.plainPress { model.open(if (me.finished) Screen.Result(f.duelId) else Screen.Duel(status.duelId)) }) { FriendRow(f, me) }
            }
        }
        Text("Back to home", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.close() })
    }
}

// A live room you're not in yet: who's inviting you, and Join (after signing in, for a guest).
@Composable
private fun LiveInviteView(model: ChallengeModel, ch: Challenge) {
    val scope = rememberCoroutineScope()
    val closed = !ch.open || ch.started == true || ch.full == true
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PulseLabel("Live duel", Theme.orange, Theme.orangeTint)
        Text("${ch.challenger.name} wants to duel you, live.", style = display(30f))
        SubjectChip(model.subject)
        Text(SubjectLines.line(model.subject), style = ui(17f, color = Theme.muted))
        Row(Modifier.fillMaxWidth().card(20).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(Theme.violet, CircleShape).padding(2.dp)) { Avatar(ch.challenger.name, 52f) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ch.challenger.name, style = ui(15f, Bold))
                ch.challenger.college?.let { Text(it, style = ui(13f, color = Theme.muted)) }
                Box(Modifier.padding(top = 2.dp)) { TierBadge(ch.challenger.rating, true) }
            }
        }
        val signIn = model.signIn
        when {
            closed -> {
                Text(if (ch.started == true || ch.full == true) "${ch.challenger.name} is already in a duel with someone else." else "This duel has closed. Ask your friend for a new link.",
                    style = ui(14f, color = Theme.muted), modifier = Modifier.fillMaxWidth().card(16).padding(16.dp))
                LimeButton("Start your own", { model.close() })
            }
            signIn != null -> SignInForm(signIn)
            model.guest -> {
                FilledButton({ model.startSignIn() }, fill = Theme.lime, foreground = Theme.ink) { SymbolIcon(Sym.play, 15f, Theme.ink); Text("Sign in to join", style = ui(15f, Bold, Theme.ink)) }
                Text("Friend duels are between real accounts, so you both know who you're playing. It takes a code from your email, nothing else.", style = ui(14f, color = Theme.muted))
            }
            else -> FilledButton({ scope.launch { model.joinLive() } }, fill = Theme.lime, foreground = Theme.ink, enabled = !model.accepting) {
                SymbolIcon(Sym.play, 15f, Theme.ink); Text(if (model.accepting) "Joining…" else "Join the duel", style = ui(15f, Bold, Theme.ink))
            }
        }
        model.acceptError?.let { ErrorNote(it) }
    }
}

// MARK: The lobby (LobbyViewModel.swift)
// Waiting together in a live room. The duel starts by itself once both
// players are here, and the live screen takes over.

class LobbyModel(val duelId: String, val code: String, val hostName: String, private val api: Api, private val router: AppRouter) {
    enum class Busy { PlayNow, Close }
    var state by mutableStateOf<LiveState?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf<Busy?>(null)
        private set
    val since = System.currentTimeMillis()
    // The host's pick, shown at once (the server agrees on the next poll).
    var picked by mutableStateOf<Subject?>(null)
        private set
    var pickError by mutableStateOf<String?>(null)
        private set

    // About once a second: tells the server you're here, and follows the room.
    suspend fun poll() {
        while (true) {
            refresh()
            val s = state?.status
            if (s != null && s != LiveStatus.Waiting) return
            delay(1000)
        }
    }

    private suspend fun refresh() {
        try {
            val s = api.liveState(duelId)
            state = s
            error = null
            if (s.status == LiveStatus.Starting || s.status == LiveStatus.Playing || s.status == LiveStatus.Done) router.open(Screen.Live(duelId))
        } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
    }

    suspend fun playNow() {
        busy = Busy.PlayNow
        try { router.open(Screen.Duel(api.livePlayNow(duelId).duelId)) } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message; busy = null }
    }

    suspend fun close() {
        busy = Busy.Close
        // Leaving anyway; an unused room just closes after a week.
        runCatching { api.liveCancel(duelId) }
        router.close()
    }

    // The host switches the subject while waiting for the friend.
    suspend fun pick(s: Subject) {
        if (!canPick || s == subject) return
        picked = s
        pickError = null
        try { api.setRoomSubject(duelId, s) } catch (e: CancellationException) { throw e } catch (e: Exception) { picked = null; pickError = e.message }
    }

    fun playYourTurn() = router.open(Screen.Duel(duelId))
    fun leave() = router.close()

    val opponent: LivePlayer? get() = state?.opponent
    val isHost get() = state?.isHost ?: true
    val subject: Subject get() = (if (opponent == null) picked else null) ?: state?.subject ?: Subject.Aptitude
    val canPick get() = isHost && opponent == null && state?.status == LiveStatus.Waiting

    fun offersPlayNow(now: Long): Boolean {
        if (state?.status != LiveStatus.Waiting) return false
        val o = opponent
        if (o != null && !o.present && !isHost) return true
        return now - since > 45_000
    }

    val title: String get() = when (state?.status) {
        LiveStatus.Async -> "It's a recorded challenge now"
        LiveStatus.Closed -> "This duel was closed"
        else -> opponent?.let { if (it.present) "${it.name} is here!" else "Waiting for ${it.name}" } ?: "Waiting for your friend"
    }

    val line: String get() = when (state?.status) {
        LiveStatus.Async -> "${opponent?.name ?: "Your friend"} couldn't wait, so they played their turn. Play yours whenever you like: you'll race their run."
        LiveStatus.Closed -> "Start a new one from home and send a fresh link."
        else -> {
            val o = opponent
            when {
                o == null -> "Send them the link. The duel starts the moment they join."
                o.present -> "Get ready…"
                isHost -> "${o.name} joined but stepped away. You'll start as soon as they're back."
                else -> "${o.name} isn't here right now. You'll start as soon as they open the duel."
            }
        }
    }

    val shareText get() = liveInviteText(state?.me?.name ?: hostName, code, subject)
}

@Composable
fun LobbyView(model: LobbyModel) {
    val scope = rememberCoroutineScope()
    Column(Modifier.animateContentSize(snappy()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PulseLabel("Live duel · room ${model.code}", Theme.orange, Theme.orangeTint)
        AnimatedContent(model.title, transitionSpec = { fadeIn(snappy()) togetherWith fadeOut(snappy()) }, label = "title") { Text(it, style = display(30f)) }
        Text(model.line, style = ui(17f, color = Theme.muted))
        if (model.canPick) SubjectPicker(model.subject) { s -> scope.launch { model.pick(s) } }
        else if (model.state != null) SubjectChip(model.subject)
        Box(Modifier.padding(top = 36.dp)) { LobbyVersus(model.state?.me?.name ?: model.hostName, if (model.opponent?.present == true) model.opponent?.name else null) }
        when (model.state?.status) {
            LiveStatus.Async -> LimeButton("Play your turn", { model.playYourTurn() })
            LiveStatus.Closed -> LimeButton("Back to home", { model.leave() })
            else -> Waiting(model)
        }
        (model.pickError ?: model.error)?.let { ErrorNote(it) }
    }
}

@Composable
private fun Waiting(model: LobbyModel) {
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    if (model.isHost && model.opponent == null) {
        SharePanel(model.code, model.shareText)
        Text(buildAnnotatedString {
            append("Or tell them the room code: ")
            withStyle(SpanStyle(fontFamily = JetBrainsMono, fontWeight = Bold, fontSize = 15.sp, letterSpacing = 3.sp, color = Theme.text)) { append(model.code) }
        }, style = ui(14f, color = Theme.muted))
    }
    val elapsed = max(0L, (now - model.since) / 1000).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BouncingDots(Theme.orange)
            Text("Waiting ${elapsed / 60}:${String.format("%02d", elapsed % 60)}", style = mono(14f, Theme.faint))
        }
        // Nobody has to wait forever: play now, and the other side races your run later.
        if (model.offersPlayNow(now)) Column(Modifier.fillMaxWidth().card(16).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Can't wait?", style = ui(15f, Semibold))
            Text("Play now and ${model.opponent?.name ?: if (model.isHost) "your friend" else model.hostName} races your run when they open the link. It counts the same.", style = ui(14f, color = Theme.muted))
            FilledButton(if (model.busy == LobbyModel.Busy.PlayNow) "Starting…" else "Play now", { scope.launch { model.playNow() } }, fill = Theme.raised, foreground = Theme.text, enabled = model.busy == null)
        }
    }
    if (model.isHost) Text(if (model.busy == LobbyModel.Busy.Close) "Closing…" else "Close this room", style = ui(14f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline),
        modifier = Modifier.plainPress(model.busy == null) { scope.launch { model.close() } })
}

// You against the friend, who is a question mark until they arrive.
@Composable
private fun LobbyVersus(me: String, friend: String?) {
    Box {
        Row(Modifier.fillMaxWidth().sticker(28.dp, hex("4a2612")).card(28).padding(22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Seat(me, "You", Modifier.weight(1f))
            Text("VS", style = display(14f, Theme.soft), modifier = Modifier.graphicsLayer { rotationZ = -6f }.background(Theme.raised, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
            if (friend != null) Seat(friend, "Friend", Modifier.weight(1f))
            else {
                val a by rememberInfiniteTransition(label = "wait").animateFloat(0.45f, 1f, infiniteRepeatable(easeInOut(1.0), RepeatMode.Reverse), label = "a")
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(64.dp).graphicsLayer { alpha = a }.drawBehind {
                        val w = 2.dp.toPx()
                        drawCircle(Theme.lineStrong, size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                    }, contentAlignment = Alignment.Center) { Text("?", style = display(26f, Theme.faint)) }
                    Text("Waiting…", style = ui(12f, Semibold, Theme.faint))
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = (-tikoHeight(72f) + 10).dp)) { Tiko(if (friend == null) TikoMood.Think else TikoMood.Cheer, 72f) }
    }
}

@Composable
private fun Seat(name: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Avatar(name, 64f)
        Text(name, style = ui(14f, Bold), maxLines = 1)
        Text(label.uppercase(), style = mono(10f, Theme.faint).copy(letterSpacing = 1.2.sp))
    }
}

// MARK: The countdown (LiveStartViewModel.swift)
// Both players are in: see each other, count down together, then the race
// starts on the duel screen at the same moment for both.

class LiveStartModel(val duelId: String, private val api: Api, private val router: AppRouter) {
    var state by mutableStateOf<LiveState?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    private var offset = 0L // server ms minus this phone's
    private var left = false

    private val serverNow get() = System.currentTimeMillis() + offset

    suspend fun poll() { while (!left) { refresh(); delay(700) } }

    suspend fun runClock() { while (!left) { now = serverNow; startIfTime(); delay(100) } }

    private suspend fun refresh() {
        val sentAt = System.currentTimeMillis()
        try {
            val s = api.liveState(duelId)
            // The server read its clock about halfway through the round trip.
            val midway = sentAt + (System.currentTimeMillis() - sentAt) / 2
            offset = s.nowMs - midway
            state = s
            now = serverNow
            error = null
            when (s.status) {
                LiveStatus.Waiting, LiveStatus.Closed -> go(Screen.Challenge(s.code))
                LiveStatus.Async, LiveStatus.Playing -> go(Screen.Duel(duelId))
                LiveStatus.Done -> go(Screen.Result(duelId))
                LiveStatus.Starting -> startIfTime()
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { if (state == null) error = e.message }
    }

    // A moment after the start, so the server has opened the first question.
    private fun startIfTime() {
        val at = state?.startsAtMs ?: return
        if (state?.status == LiveStatus.Starting && now > at + 250) go(Screen.Duel(duelId))
    }

    private fun go(s: Screen) { if (left) return; left = true; router.open(s) }

    suspend fun retry() { error = null; refresh() }
    fun leave() = router.close()

    val secondsLeft: Int get() { val at = state?.startsAtMs ?: return 5; return max(0, ceil((at - now) / 1000.0).toInt()) }
}

@Composable
fun LiveStartView(model: LiveStartModel) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { launch { model.poll() }; model.runClock() }
    val left = model.secondsLeft
    LaunchedEffect(left) { haptics.impact(com.apticks.app.design.Haptics.Impact.Medium) }
    val e = model.error
    val s = model.state
    when {
        e != null -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorNote(e) { scope.launch { model.retry() } }
            Text("Back to home", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.leave() })
        }
        s != null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)) {
            val opponent = s.opponent?.name ?: "…"
            Row(Modifier.background(Theme.orangeTint, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SymbolIcon(Sym.circle, 7f, Theme.orange); Text("Live duel", style = ui(13f, Bold, Theme.orange))
            }
            Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                StartSide(s.me.name, "You", Theme.lime, Modifier.weight(1f))
                Text("VS", style = display(16f, Theme.soft), modifier = Modifier.graphicsLayer { rotationZ = -6f }.background(Theme.raised, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
                StartSide(opponent, opponent, Theme.orange, Modifier.weight(1f))
            }
            if (left > 3) Text("Get ready…", style = display(24f))
            else AnimatedContent(max(1, left), transitionSpec = { (slideInVertically(snappy()) { -it / 2 } + fadeIn(snappy())) togetherWith (slideOutVertically(snappy()) { it / 2 } + fadeOut(snappy())) }, label = "n") {
                Text("$it", style = display(96f, Theme.lime))
            }
            Text("Same 5 questions, starting together. Go at your own pace: right and fast wins, and you'll see how $opponent is doing as you play.",
                style = ui(14f, color = Theme.muted), textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        }
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner("Loading duel") }
    }
}

@Composable
private fun StartSide(name: String, label: String, ring: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.background(ring, CircleShape).padding(3.dp)) { Avatar(name, 72f) }
        Text(label, style = ui(15f, Bold), maxLines = 1)
    }
}

