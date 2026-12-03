package com.apticks.app.feedback

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.apticks.app.BuildConfig
import com.apticks.app.core.FeedbackRequest
import com.apticks.app.design.ActivityIndicator
import com.apticks.app.design.Bold
import com.apticks.app.design.CloseButton
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitSheet
import com.apticks.app.design.Heavy
import com.apticks.app.design.IosSegmented
import com.apticks.app.design.PressButton
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.display
import com.apticks.app.design.rememberHaptics
import com.apticks.app.design.snappy
import com.apticks.app.design.ui
import com.apticks.app.domain.FeedbackDraft
import com.apticks.app.domain.FeedbackKind
import com.apticks.app.net.Api
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import com.apticks.app.tiko.TikoMove
import com.apticks.app.tiko.TikoPlay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.sqrt

// The app version and device, sent with feedback (DeviceInfo.swift).
object DeviceInfo {
    val current: Map<String, String> get() = mapOf(
        "app" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        "os" to "Android ${Build.VERSION.RELEASE}",
        "device" to "${Build.MANUFACTURER} ${Build.MODEL}" + if (Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("sdk")) " (emulator)" else "",
    )
}

// The feedback sheet: a problem, an idea, or a report about one question
// (FeedbackViewModel.swift). The screen it came from, the app version and
// the device go along, to help reproduce problems.
class FeedbackModel(val request: FeedbackRequest, private val api: Api) {
    var kind by mutableStateOf(request.kind)
    var message by mutableStateOf("")
        private set
    var email by mutableStateOf("")
    var sending by mutableStateOf(false)
        private set
    var sent by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun updateMessage(v: String) { message = v.take(2000) }

    val draft: FeedbackDraft get() {
        val mail = email.trim()
        return FeedbackDraft(kind, message, mail.ifEmpty { null }, DeviceInfo.current + request.context)
    }
    val canSend get() = !sending && draft.isSendable

    // A saved account's email fills in the reply address.
    suspend fun prefillEmail() {
        if (email.isNotEmpty()) return
        runCatching { api.info().email }.getOrNull()?.let { if (email.isEmpty()) email = it }
    }

    suspend fun send() {
        if (!canSend) return
        sending = true
        error = null
        try { api.sendFeedback(draft); sent = true } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message }
        sending = false
    }
}

private data class Copy(val title: String, val hint: String, val placeholder: String, val mood: TikoMood)

private fun copyFor(kind: FeedbackKind) = when (kind) {
    FeedbackKind.Bug -> Copy("Report a problem", "What went wrong, and what did you expect to happen?", "The timer froze on question 3 when I…", TikoMood.Confused)
    FeedbackKind.Idea -> Copy("Suggest a feature", "What would make Apticks better for you?", "It would be great if I could…", TikoMood.Think)
    FeedbackKind.Question -> Copy("Report this question", "Is the answer wrong, or is something unclear?", "Option B should be right because…", TikoMood.Point)
}

@Composable
fun FeedbackSheet(model: FeedbackModel, onDismiss: () -> Unit) {
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { model.prefillEmail() }
    LaunchedEffect(model.sent) { if (model.sent) haptics.success() }
    FitSheet(onDismiss, Theme.surface, large = true) {
        AnimatedContent(model.sent, transitionSpec = { (fadeIn(snappy()) + scaleIn(snappy(), 0.9f)) togetherWith fadeOut(snappy()) }, label = "sent") { sent ->
            if (sent) Thanks(model, onDismiss) else Form(model, onDismiss)
        }
    }
}

@Composable
private fun Form(model: FeedbackModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val copy = copyFor(model.kind)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Tiko(copy.mood, 56f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(copy.title, style = display(18f))
                Text(copy.hint, style = ui(14f, color = Theme.muted))
            }
            CloseButton(onDismiss)
        }
        if (model.request.kind != FeedbackKind.Question) IosSegmented(listOf(FeedbackKind.Bug to "🐞 Problem", FeedbackKind.Idea to "💡 Idea"), model.kind) { model.kind = it }
        else model.request.context["body"]?.let { body ->
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = Bold, color = Theme.muted)) { append("Q${model.request.context["question"] ?: ""} · ") }
                append(body)
            }, style = ui(14f, color = Theme.soft), modifier = Modifier.fillMaxWidth().card(12, Theme.raised).padding(12.dp))
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 130.dp).card(14, Theme.ink).padding(14.dp)) {
                if (model.message.isEmpty()) Text(copy.placeholder, style = ui(16f, color = Theme.faint))
                BasicTextField(model.message, { model.updateMessage(it) }, textStyle = ui(16f), cursorBrush = SolidColor(Theme.lime), minLines = 5, maxLines = 10,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus))
            }
            Text("${model.message.length}/2000", style = ui(12f, color = Theme.faint).copy(fontFeatureSettings = "tnum"))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = Bold)) { append("Your email ") }
                withStyle(SpanStyle(color = Theme.muted)) { append("(optional, so we can reply)") }
            }, style = ui(14f))
            Box(Modifier.fillMaxWidth().heightIn(min = 46.dp).card(12, Theme.ink).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (model.email.isEmpty()) Text("you@college.edu", style = ui(15f, color = Theme.faint))
                BasicTextField(model.email, { model.email = it }, singleLine = true, textStyle = ui(15f), cursorBrush = SolidColor(Theme.lime),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth())
            }
        }
        model.error?.let { Text(it, style = ui(14f, color = Theme.redSoft)) }
        Box(Modifier.graphicsLayer { alpha = if (model.canSend || model.sending) 1f else 0.55f }) {
            PressButton({ scope.launch { model.send() } }, fill = Theme.lime, foreground = Theme.ink, pop = Theme.limePop, radius = 16.dp, height = 54.dp, enabled = model.canSend, font = ui(16f, Heavy)) {
                if (model.sending) ActivityIndicator(Theme.ink, 18f)
                Text(if (model.sending) "Sending…" else "Send", style = ui(16f, Heavy, Theme.ink))
            }
        }
        Text("The screen you were on, the app version and your phone model are sent along, to help us fix things.", style = ui(12f, color = Theme.faint), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Thanks(model: FeedbackModel, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Tiko(TikoMood.Cheer, 100f, play = TikoPlay(TikoMove.Boing, 1))
        Text("Thank you!", style = display(24f))
        Text(if (model.draft.email == null) "We read every message." else "We read every message, and we'll reply if we need more details.",
            style = ui(15f, color = Theme.muted), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp))
        FilledButton("Done", onDismiss, Modifier.padding(top = 8.dp), Theme.lime, Theme.ink, radius = 14.dp, height = 48.dp)
    }
}

// Shake the phone anywhere to report a problem (the iOS shake gesture).
@Composable
fun ShakeDetector(onShake: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        var last = 0L
        var hits = 0
        var firstHit = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 2.5f) {
                    if (now - firstHit > 1000) { hits = 0; firstHit = now }
                    hits++
                    // A few hard jolts within a second, not one bump.
                    if (hits >= 3 && now - last > 2000) { last = now; hits = 0; onShake() }
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm?.unregisterListener(listener) }
    }
}

