package com.apticks.app.design

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

// Hand-made haptics for the big moments (DesignSystem/Motion/Haptics.swift).
// iOS plays Core Haptics patterns: sharp transients and continuous hums with
// an intensity curve. Here a transient is a composition primitive (crisp,
// on phones that have them) and a hum is an amplitude waveform, so each
// pattern keeps its shape: a thud is a hard hit with a short low rumble
// after it, a fanfare climbs, a rumble shakes and fades.
class Haptics private constructor(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)

    private val main = Handler(Looper.getMainLooper())
    private val amplitude get() = vibrator?.hasAmplitudeControl() == true

    private fun primitives(vararg p: Int) = Build.VERSION.SDK_INT >= 30 && vibrator?.areAllPrimitivesSupported(*p) == true

    // A transient: intensity 0...1, sharpness picks a crisp tick or a dull click.
    private fun hit(intensity: Float, sharpness: Float) {
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= 30) {
            val prim = when {
                sharpness >= 0.7f -> VibrationEffect.Composition.PRIMITIVE_TICK
                sharpness >= 0.4f || Build.VERSION.SDK_INT < 31 -> VibrationEffect.Composition.PRIMITIVE_CLICK
                else -> VibrationEffect.Composition.PRIMITIVE_THUD
            }
            if (primitives(prim)) {
                v.vibrate(VibrationEffect.startComposition().addPrimitive(prim, intensity.coerceIn(0f, 1f)).compose())
                return
            }
            if (primitives(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
                v.vibrate(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, intensity.coerceIn(0f, 1f)).compose())
                return
            }
        }
        if (amplitude) v.vibrate(VibrationEffect.createOneShot(if (sharpness > 0.6f) 12 else 22, (intensity * 255).roundToInt().coerceIn(1, 255)))
        else v.vibrate(VibrationEffect.createPredefined(if (intensity > 0.7f) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK))
    }

    // A continuous hum whose intensity follows (time s, level 0...1) points.
    private fun hum(curve: List<Pair<Double, Float>>, base: Float) {
        val v = vibrator ?: return
        if (!amplitude) return
        val step = 20
        val total = (curve.last().first * 1000).toInt()
        val n = maxOf(1, total / step)
        val timings = LongArray(n) { step.toLong() }
        val amps = IntArray(n) { i ->
            val t = i * step / 1000.0
            val j = curve.indexOfLast { it.first <= t }.coerceAtLeast(0)
            val a = curve[j]
            val b = curve.getOrElse(j + 1) { a }
            val k = if (b.first > a.first) ((t - a.first) / (b.first - a.first)).toFloat() else 0f
            ((a.second + (b.second - a.second) * k) * base * 255).roundToInt().coerceIn(0, 255)
        }
        v.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
    }

    private fun later(seconds: Double, block: () -> Unit) { main.postDelayed(block, (seconds * 1000).toLong()) }

    // A block landing: a heavy, dull hit, then a low rumble that dies away.
    fun thud() {
        hit(1f, 0.25f)
        later(0.03) { hum(listOf(0.0 to 0.9f, 0.22 to 0.25f, 0.4 to 0f), 0.75f) }
    }

    // A light, crisp tap: the number rolling, a floor lighting up.
    fun tick(intensity: Float = 0.5f) = hit(intensity, 0.8f)

    // A sticker slamming down: hard and sharp, with a tiny bounce.
    fun slam() {
        hit(1f, 0.9f)
        later(0.07) { hit(0.45f, 0.6f) }
    }

    // A badge: taps that climb, then a long bright buzz.
    fun fanfare() {
        for (i in 0 until 5) later(i * 0.075) { hit(0.45f + i * 0.12f, 0.5f + i * 0.1f) }
        later(0.4) { hum(listOf(0.0 to 1f, 0.35 to 1f), 0.8f) }
    }

    // A tower falling: a rattle of knocks over a shake that fades.
    fun rumble() {
        hum(listOf(0.0 to 1f, 0.7 to 0f, 0.75 to 0f), 0.6f)
        for (i in 1 until 7) later(i * 0.09) { hit(0.9f - i * 0.1f, 0.3f) }
    }

    // UIImpactFeedbackGenerator styles.
    fun impact(style: Impact = Impact.Medium, intensity: Float = 1f) = when (style) {
        Impact.Light -> hit(0.5f * intensity, 0.7f)
        Impact.Medium -> hit(0.75f * intensity, 0.5f)
        Impact.Heavy -> hit(1f * intensity, 0.3f)
        Impact.Rigid -> hit(0.9f * intensity, 0.95f)
        Impact.Soft -> hit(0.6f * intensity, 0.2f)
    }

    // .sensoryFeedback(.selection): the lightest tick.
    fun selection() = hit(0.35f, 0.9f)

    // UINotificationFeedbackGenerator.
    fun success() { hit(0.6f, 0.7f); later(0.1) { hit(0.9f, 0.8f) } }
    fun warning() { hit(0.9f, 0.5f); later(0.12) { hit(0.6f, 0.5f) } }
    fun error() { hit(0.8f, 0.6f); later(0.08) { hit(0.8f, 0.6f) }; later(0.16) { hit(0.8f, 0.6f) } }

    enum class Impact { Light, Medium, Heavy, Rigid, Soft }

    companion object {
        @Volatile private var shared: Haptics? = null
        fun get(context: Context) = shared ?: synchronized(this) { shared ?: Haptics(context.applicationContext).also { shared = it } }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val c = LocalContext.current
    return remember { Haptics.get(c) }
}
