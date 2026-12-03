package com.apticks.app.profile

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.AppContainer
import com.apticks.app.core.AppTab
import com.apticks.app.core.ReviewState
import com.apticks.app.core.Screen
import com.apticks.app.design.Bold
import com.apticks.app.design.CloseButton
import com.apticks.app.design.CollegePicker
import com.apticks.app.design.Continuous
import com.apticks.app.design.ErrorNote
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitSheet
import com.apticks.app.design.Haptics
import com.apticks.app.design.IosToggle
import com.apticks.app.design.LimeButton
import com.apticks.app.design.Logo
import com.apticks.app.design.Refreshable
import com.apticks.app.design.SecondaryButton
import com.apticks.app.design.Semibold
import com.apticks.app.design.Spinner
import com.apticks.app.design.SubjectRatingTiles
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.hand
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.rise
import com.apticks.app.design.swiftSpring
import com.apticks.app.design.ui
import com.apticks.app.domain.COMPANIES
import com.apticks.app.domain.Company
import com.apticks.app.domain.FeedbackKind
import com.apticks.app.domain.Links
import com.apticks.app.domain.Me
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.onboarding.rememberTilt
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ProfileSheet { Edit, Account, Tiko, Practice }

// The Profile tab (ProfileView.swift), as a page from a placement student's
// folder: your player card swinging on a lanyard, your rating on graph
// paper, a report card, a sticker book and sticky notes. Editing, the
// account and Tiko's settings open in sheets.
@Composable
fun ProfileView(c: AppContainer, profile: ProfileModel, account: AccountModel) {
    val router = c.router
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<ProfileSheet?>(null) }
    val tilt = rememberTilt()
    suspend fun reload() = kotlinx.coroutines.coroutineScope { launch { profile.load() }; launch { account.load() } }
    // Load afresh each visit, and after the account changes.
    LaunchedEffect(router.refresh) { reload() }

    Refreshable({ reload() }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo()
                Spacer(Modifier.weight(1f))
                RedPen("tap, drag or tilt your card", 13f, -2f)
            }
            val me = profile.me
            val e = profile.error
            when {
                me != null -> Page(c, profile, account, me, tilt) { sheet = it }
                e != null -> ErrorNote(e) { scope.launch { profile.load() } }
                else -> Spinner()
            }
        }
    }

    when (sheet) {
        ProfileSheet.Edit -> FitSheet({ sheet = null }, Theme.surface, large = true) { EditProfileSheet(profile) { sheet = null } }
        ProfileSheet.Account -> FitSheet({ sheet = null }, Theme.surface, large = true) { AccountSheet(account) { sheet = null } }
        ProfileSheet.Tiko -> FitSheet({ sheet = null }, Theme.surface, large = true) { TikoSheet(c) { sheet = null } }
        ProfileSheet.Practice -> FitSheet({ sheet = null }, Theme.surface, medium = true) {
            PracticeSheet({ sheet = null }) { co -> sheet = null; scope.launch { delay(300); router.open(Screen.Matchmaking(co)) } }
        }
        null -> Unit
    }
}

@Composable
private fun Page(c: AppContainer, profile: ProfileModel, account: AccountModel, me: Me, tilt: com.apticks.app.onboarding.Tilt, open: (ProfileSheet) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reminders = c.reminders
    val saved = account.info?.guest == false
    val overall = SubjectRatings.overall(profile.subjects, me.rating)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IDBadge(me, overall, saved, tilt) { open(ProfileSheet.Edit) }
        Column(Modifier.rise(0.1), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            profile.subjects?.let { SubjectRatingTiles(it, profile.subject, mine = true) { s -> profile.subject = s } }
            // The subject picked in the tiles, by name: the card above is overall.
            ProgressGraph(me, "${profile.subject.label.uppercase()} XP", profile.ratingHistory, profile.rating, profile.weekChange, profile.winRate)
        }
        Box(Modifier.rise(0.16)) { StickerBook(Achievement.all(me, overall, saved)) }
        Box(Modifier.rise(0.22)) { ReportCard(me, profile.winRate) }
        Box(Modifier.rise(0.28)) {
            StickyNotes(onReport = { c.feedback.open(FeedbackKind.Bug, mapOf("from" to "profile")) }, onIdea = { c.feedback.open(FeedbackKind.Idea, mapOf("from" to "profile")) })
        }
        Column(Modifier.rise(0.34).fillMaxWidth().card(20)) {
            fun url(u: String) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
            SettingsRow("Tiko & the tour", "Replay the tour or intro, show or hide Tiko", Sym.smile) { open(ProfileSheet.Tiko) }
            Divider()
            SettingsRow(if (saved) "Account" else "Save your progress", if (saved) account.info?.email ?: "Saved" else "Keep your rating on any device",
                if (saved) Sym.checkShield else Sym.lockOpen, accent = !saved) { open(ProfileSheet.Account) }
            Divider()
            SettingsRow("Practise for a company", "11 companies · TCS, Infosys, Cognizant, etc.", Sym.building) { open(ProfileSheet.Practice) }
            Divider()
            val on = reminders.on && !reminders.blocked
            SettingsRow("Daily reminder", if (on) "On: 8 pm, on days you haven't played" else if (reminders.blocked) "Notifications are off in Settings" else "Off",
                if (on) Sym.bell else Sym.bellSlash) {
                if (reminders.blocked) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                else scope.launch { if (reminders.on) reminders.turnOff() else reminders.turnOn() }
            }
            Divider()
            SettingsRow("Rate Apticks", "Tell other students what you think", Sym.star) { url(ReviewState.PLAY_URL) }
            Divider()
            SettingsRow("Help & contact", "Questions, bugs and ideas", Sym.questionCircle) { url(Links.SUPPORT) }
            Divider()
            SettingsRow("Privacy policy", "What we collect and why", Sym.hand) { url(Links.PRIVACY) }
        }
    }
}

@Composable
private fun Divider() = Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(Theme.line))

@Composable
private fun SettingsRow(title: String, detail: String, icon: ImageVector, accent: Boolean = false, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).press(action).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(if (accent) Theme.lime else Theme.limeTint, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            SymbolIcon(icon, 17f, if (accent) Theme.ink else Theme.lime)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = ui(15f, Semibold))
            Text(detail, style = ui(12f, color = Theme.muted), maxLines = 1)
        }
        SymbolIcon(Sym.chevronRight, 13f, Theme.faint)
    }
}

// MARK: Stickers (Stickers.swift)

data class Achievement(val id: String, val title: String, val icon: ImageVector, val color: Color, val earned: Boolean) {
    companion object {
        fun all(me: Me, overall: Int, saved: Boolean) = listOf(
            Achievement("first", "First duel", Sym.bolt, Theme.lime, me.gamesPlayed >= 1),
            Achievement("win", "First win", Sym.trophy, Theme.orange, me.wins >= 1),
            Achievement("streak3", "3-day streak", Sym.flame, Theme.redSoft, me.streakBest >= 3),
            Achievement("analyst", "Analyst", Sym.shieldFill, Theme.violet, overall >= 1100),
            Achievement("college", "College top 3", Sym.columns, Theme.cyan, (me.collegeRank ?: Int.MAX_VALUE) <= 3),
            Achievement("week", "7-day streak", Sym.calendar, Theme.lime, me.streakBest >= 7),
            Achievement("saved", "Account saved", Sym.lock, Theme.violetSoft, saved),
            Achievement("consultant", "Consultant", Sym.star, Theme.orange, overall >= 1300),
        )
    }
}

@Composable
private fun StickerBook(stickers: List<Achievement>) {
    Column(Modifier.fillMaxWidth().card(20).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row {
            Text("STICKER BOOK", style = mono(12f, Theme.muted).copy(letterSpacing = 2.4.sp), modifier = Modifier.weight(1f))
            Text("${stickers.count { it.earned }}/${stickers.size}", style = mono(12f, Theme.faint))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            stickers.forEachIndexed { i, s -> Sticker(s, ((i * 5) % 11 - 5).toFloat()) }
        }
    }
}

// Earned ones peel up and wobble back when tapped; the rest are dashed outlines.
@Composable
private fun Sticker(s: Achievement, tilt: Float) {
    val peel = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    Column(Modifier.plainPress(enabled = s.earned) {
        haptics.impact(Haptics.Impact.Soft)
        scope.launch { peel.animateTo(1f, swiftSpring(0.22, 0.7)); delay(60); peel.animateTo(0f, swiftSpring(0.5, 0.45)) }
    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val p = peel.value
        Box(Modifier.size(64.dp).graphicsLayer {
            rotationZ = tilt
            // Lifted off the page as it peels.
            transformOrigin = TransformOrigin(1f, 1f); rotationX = 38 * p * 0.7f; rotationY = 38 * p * 0.7f; cameraDistance = 8 * density
        }.then(if (s.earned) Modifier.shadow((3 + 8 * p).dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f + 0.25f * p), spotColor = Color.Black.copy(alpha = 0.35f + 0.25f * p)) else Modifier),
            contentAlignment = Alignment.Center) {
            if (s.earned) {
                Box(Modifier.fillMaxSize().background(Color.White, CircleShape).padding(4.dp).background(s.color, CircleShape), contentAlignment = Alignment.Center) {
                    SymbolIcon(s.icon, 24f, Theme.ink)
                }
            } else Box(Modifier.fillMaxSize().drawBehind {
                val w = 2.dp.toPx()
                drawCircle(Theme.lineStrong, size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }, contentAlignment = Alignment.Center) { SymbolIcon(Sym.question, 18f, Theme.faint) }
        }
        Text(s.title, style = ui(11f, Bold, if (s.earned) Theme.soft else Theme.faint), maxLines = 1, softWrap = false)
    }
}

// Two sticky notes, taped on: report a problem, suggest an idea.
@Composable
private fun StickyNotes(onReport: () -> Unit, onIdea: () -> Unit) {
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Note("Found a bug?", "Tell us what broke", Theme.lime, -3f, onReport, Modifier.weight(1f))
        Note("Got an idea?", "We read every one", Theme.violet, 2.5f, onIdea, Modifier.weight(1f))
    }
}

@Composable
private fun Note(title: String, line: String, color: Color, tilt: Float, action: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 3.dp, bottomEnd = 14.dp)
    Box(modifier.press(action).graphicsLayer { rotationZ = tilt }) {
        Column(Modifier.fillMaxWidth().heightIn(min = 112.dp).shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
            .background(color, shape).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = hand(19f, Theme.ink))
            Text(line, style = ui(12f, Semibold, Theme.ink.copy(alpha = 0.7f)))
            Spacer(Modifier.weight(1f))
            Row { Spacer(Modifier.weight(1f)); SymbolIcon(Sym.arrowRight, 14f, Theme.ink) }
        }
        // A strip of tape holding it on.
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-9).dp).size(54.dp, 18.dp).graphicsLayer { rotationZ = -tilt * 1.5f }.background(Color.White.copy(alpha = 0.35f)))
    }
}

// MARK: Sheets (Sheets.swift)

@Composable
private fun SheetHeader(title: String, mood: TikoMood = TikoMood.Happy, onClose: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Tiko(mood, 48f)
        Text(title, style = display(22f), modifier = Modifier.weight(1f))
        CloseButton(onClose)
    }
}

// A section below a divider.
@Composable
private fun ProfileSection(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp).drawBehind { drawRect(Theme.line, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }.padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun Field(label: String, hint: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = ui(14f, Semibold))
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).card(12).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) { content() }
        if (hint != null) Text(hint, style = ui(12f, color = Theme.muted))
    }
}

@Composable
private fun EditProfileSheet(model: ProfileModel, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    var picking by remember { mutableStateOf(false) }
    var years by remember { mutableStateOf(false) }
    LaunchedEffect(model.saved) { if (model.saved) { haptics.success(); delay(600); close() } }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
        SheetHeader("Your profile", TikoMood.Wave, close)
        if (model.me == null) { Spinner(); return@Column }
        Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Field("Name", "Shown on challenges and leaderboards.") {
                if (model.name.isEmpty()) Text("What friends call you", style = ui(15f, color = Theme.faint))
                BasicTextField(model.name, { model.updateName(it) }, singleLine = true, textStyle = ui(15f), cursorBrush = SolidColor(Theme.lime), modifier = Modifier.fillMaxWidth())
            }
            Field("College") {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).plainPress { picking = true }, verticalAlignment = Alignment.CenterVertically) {
                    Text(model.collegeName ?: "Choose your college", style = ui(15f, color = if (model.collegeId == null) Theme.faint else Theme.text), maxLines = 1, modifier = Modifier.weight(1f))
                    SymbolIcon(Sym.upDown, 12f, Theme.muted)
                }
            }
            Field("Graduation year") {
                Box {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).plainPress { years = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text(model.gradYear?.toString() ?: "Choose a year", style = ui(15f, color = if (model.gradYear == null) Theme.faint else Theme.text), modifier = Modifier.weight(1f))
                        SymbolIcon(Sym.upDown, 12f, Theme.muted)
                    }
                    DropdownMenu(years, { years = false }, containerColor = Theme.raised) {
                        DropdownMenuItem({ Text("Choose a year", style = ui(15f)) }, { model.gradYear = null; years = false })
                        ProfileModel.YEARS.forEach { y -> DropdownMenuItem({ Text("$y", style = ui(15f)) }, { model.gradYear = y; years = false }) }
                    }
                }
            }
            model.error?.let { ErrorNote(it) }
            FilledButton({ scope.launch { model.save() } }, Modifier.fillMaxWidth(), Theme.lime, Theme.ink, height = 56.dp, enabled = model.canSave, font = ui(16f, Bold)) {
                if (model.saved) SymbolIcon(Sym.check, 16f, Theme.ink)
                Text(if (model.saving) "Saving…" else if (model.saved) "Saved" else "Save", style = ui(16f, Bold, Theme.ink))
            }
        }
    }
    if (picking) CollegePicker(model.colleges, model.collegeId, { model.collegeId = it }, { model.searchColleges(it) }, { n, ci, co -> model.addCollege(n, ci, co) }, { model.remember(it) }) { picking = false }
}

@Composable
private fun AccountSheet(model: AccountModel, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp).animateContentSize()) {
        SheetHeader("Account", if (model.info?.guest == false) TikoMood.Cheer else TikoMood.Think, close)
        val info = model.info ?: return@Column
        Box(Modifier.offset(y = (-28).dp)) {
            Column {
                ProfileSection {
                    if (info.guest) {
                        // Two ways in: save this guest under an email, or sign in to an
                        // account saved elsewhere (which leaves this guest behind).
                        Text(if (model.signingIn) "Sign in" else "Save your account", style = display(18f))
                        Text(if (model.signingIn) "Sign in to an account you saved on another device or the website. This phone's guest progress will be left behind."
                            else "You're playing as a guest, so your rating lives only on this phone. Add your email to keep it and play on other devices.", style = ui(14f, color = Theme.muted))
                        if (!model.sent) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f).heightIn(min = 48.dp).card(12).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                if (model.email.isEmpty()) Text("you@college.edu", style = ui(17f, color = Theme.faint))
                                BasicTextField(model.email, { model.email = it }, singleLine = true, textStyle = ui(17f), cursorBrush = SolidColor(Theme.lime),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth())
                            }
                            LimeButton(if (model.busy) "Sending…" else "Send code", { scope.launch { model.sendCode() } }, enabled = model.canSend)
                        } else {
                            Text(buildAnnotatedString {
                                append("We sent a code to ")
                                withStyle(SpanStyle(fontWeight = Bold, color = Theme.text)) { append(model.email.trim()) }
                                append(".")
                            }, style = ui(14f, color = Theme.soft))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f).heightIn(min = 48.dp).card(12).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                    if (model.code.isEmpty()) Text("Code from the email", style = ui(17f, color = Theme.faint))
                                    BasicTextField(model.code, { model.updateCode(it) }, singleLine = true, textStyle = mono(16f, Theme.text, androidx.compose.ui.text.font.FontWeight.Medium).copy(letterSpacing = 3.sp),
                                        cursorBrush = SolidColor(Theme.lime), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
                                }
                                LimeButton(if (model.busy) "Checking…" else "Confirm", { scope.launch { model.confirm() } }, enabled = model.canConfirm)
                            }
                            Text("Use a different email", style = ui(14f, color = Theme.muted).copy(textDecoration = TextDecoration.Underline), modifier = Modifier.plainPress { model.useDifferentEmail() })
                        }
                        model.error?.let { ErrorNote(it) }
                        Text(if (model.signingIn) "Save this guest instead" else "Already saved an account? Sign in", style = ui(14f, Semibold, Theme.lime), modifier = Modifier.plainPress { model.switchMode() })
                    } else {
                        Text("Account", style = display(18f))
                        Text(buildAnnotatedString {
                            append("Saved to ")
                            withStyle(SpanStyle(fontWeight = Bold, color = Theme.text)) { append(info.email ?: "") }
                            append(". Sign in with this email to play on any device, including the website.")
                        }, style = ui(14f, color = Theme.muted))
                        model.error?.let { ErrorNote(it) }
                        FilledButton(if (model.busy) "Signing out…" else "Sign out", { scope.launch { model.signOut() } }, fill = Theme.raised, foreground = Theme.text, enabled = !model.busy)
                    }
                }
                ProfileSection {
                    Text("Delete account", style = display(18f))
                    Text("Removes your name, college, email and rating, and signs you out for good. Duels you played stay in your opponents' history as \"Deleted player\". This can't be undone.", style = ui(14f, color = Theme.muted))
                    if (!model.askingToDelete) FilledButton("Delete account", { model.askingToDelete = true }, fill = Theme.raised, foreground = Theme.redSoft)
                    else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledButton(if (model.busy) "Deleting…" else "Delete forever", { scope.launch { model.deleteAccount() } }, fill = Theme.red, foreground = Theme.ink, enabled = !model.busy)
                        FilledButton("Keep my account", { model.askingToDelete = false }, fill = Theme.raised, foreground = Theme.text, enabled = !model.busy)
                    }
                }
            }
        }
    }
}

// Replay the home tour or the intro, or switch Tiko the companion off and on.
@Composable
private fun TikoSheet(c: AppContainer, close: () -> Unit) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SheetHeader("Tiko", onClose = close)
        Text("Your little buddy in the corner. Tap Tiko for a tip, or five times fast for a surprise.", style = ui(15f, color = Theme.muted))
        TikoRow("Replay the app tour", Sym.map) { c.tour.replayRequested = true; c.router.tab = AppTab.Home; close() }
        TikoRow("Replay the intro", Icons.Rounded.AutoAwesome) { close(); c.onboarding.replay() }
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).card(16, Theme.raised).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(Sym.smileFill, 16f, Theme.lime)
            Text("Show Tiko in the corner", style = ui(16f, Semibold), modifier = Modifier.weight(1f))
            IosToggle(!c.companion.off, { c.companion.switchOff(!it) })
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TikoRow(title: String, icon: ImageVector, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).press(action).card(16, Theme.raised).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SymbolIcon(icon, 16f, Theme.lime)
        Text(title, style = ui(16f, Semibold), modifier = Modifier.weight(1f))
        SymbolIcon(Sym.chevronRight, 15f, Theme.muted)
    }
}

// Pick a company to practise for.
@Composable
private fun PracticeSheet(close: () -> Unit, onPick: (Company) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SheetHeader("Practise for…", TikoMood.Think, close)
        Text("A rated duel using only the topics on that company's aptitude test.", style = ui(14f, color = Theme.muted))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            COMPANIES.forEach { co ->
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).press { onPick(co) }.card(16, Theme.raised).padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).background(hex(co.hex).copy(alpha = 0.22f), RoundedCornerShape(10.dp)).border(1.dp, hex(co.hex).copy(alpha = 0.5f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text(co.emoji, style = ui(20f))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(co.name, style = ui(16f, Bold))
                        Text(co.blurb, style = ui(12f, color = Theme.muted))
                    }
                    SymbolIcon(Sym.bolt, 17f, Theme.lime)
                }
            }
        }
    }
}

