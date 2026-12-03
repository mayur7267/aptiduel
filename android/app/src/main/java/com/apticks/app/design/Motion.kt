package com.apticks.app.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

// MARK: CSS-style keyframe tracks (DesignSystem/Motion/Keyframes.swift), so
// motion matches the website and iOS exactly.

sealed interface Ease {
    data object Linear : Ease
    data object Smooth : Ease // CSS `ease`
    data object In : Ease
    data object Out : Ease
    data object InOut : Ease
    data class Bezier(val x1: Double, val y1: Double, val x2: Double, val y2: Double) : Ease

    operator fun invoke(x: Double): Double = when (this) {
        Linear -> x
        Smooth -> cubic(0.25, 0.1, 0.25, 1.0, x)
        In -> cubic(0.42, 0.0, 1.0, 1.0, x)
        Out -> cubic(0.0, 0.0, 0.58, 1.0, x)
        InOut -> cubic(0.42, 0.0, 0.58, 1.0, x)
        is Bezier -> cubic(x1, y1, x2, y2, x)
    }

    companion object {
        val rise = Bezier(0.25, 0.46, 0.45, 0.94)
        val fall = Bezier(0.55, 0.085, 0.68, 0.53)
        fun bezier(x1: Double, y1: Double, x2: Double, y2: Double) = Bezier(x1, y1, x2, y2)
        fun easeOut(x: Double) = Out(x)
        fun easeIn(x: Double) = In(x)
        fun easeInOut(x: Double) = InOut(x)

        // y for a given x on a CSS cubic-bezier(x1, y1, x2, y2).
        fun cubic(x1: Double, y1: Double, x2: Double, y2: Double, x: Double): Double {
            if (x <= 0) return 0.0
            if (x >= 1) return 1.0
            fun bx(t: Double) = 3 * (1 - t) * (1 - t) * t * x1 + 3 * (1 - t) * t * t * x2 + t * t * t
            fun by(t: Double) = 3 * (1 - t) * (1 - t) * t * y1 + 3 * (1 - t) * t * t * y2 + t * t * t
            fun dx(t: Double) = 3 * (1 - t) * (1 - t) * x1 + 6 * (1 - t) * t * (x2 - x1) + 3 * t * t * (1 - x2)
            var t = x
            repeat(6) {
                val err = bx(t) - x
                if (abs(err) < 1e-5) return by(t)
                val d = dx(t)
                if (abs(d) < 1e-6) return@repeat
                t -= err / d
            }
            var lo = 0.0
            var hi = 1.0
            t = x
            repeat(30) {
                val v = bx(t)
                if (abs(v - x) < 1e-5) return by(t)
                if (v < x) lo = t else hi = t
                t = (lo + hi) / 2
            }
            return by(t)
        }
    }
}

class KF(val at: Double, vararg values: Double, val ease: Ease = Ease.Linear) {
    val v: DoubleArray = values
}

class Track(val frames: List<KF>) {
    constructor(vararg f: KF) : this(f.toList())

    // Values at progress p (0...1).
    fun at(p: Double): DoubleArray {
        val first = frames.first()
        val last = frames.last()
        if (p <= first.at) return first.v
        if (p >= last.at) return last.v
        var i = 0
        while (i < frames.size - 2 && p > frames[i + 1].at) i++
        val a = frames[i]
        val b = frames[i + 1]
        val k = a.ease((p - a.at) / maxOf(b.at - a.at, 1e-9))
        return DoubleArray(a.v.size) { a.v[it] + (b.v[it] - a.v[it]) * k }
    }

    fun loop(t: Double, period: Double) = at(((t / period) % 1.0 + 1.0) % 1.0)
}

fun Ease.easing(): Easing = Easing { invoke(it.toDouble()).toFloat() }

// SwiftUI's timing curves, as Compose specs.
fun <T> curve(x1: Float, y1: Float, x2: Float, y2: Float, seconds: Double, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> =
    tween((seconds * 1000).toInt(), (delay * 1000).toInt(), Easing { Ease.cubic(x1.toDouble(), y1.toDouble(), x2.toDouble(), y2.toDouble(), it.toDouble()).toFloat() })

fun <T> easeOut(seconds: Double, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> = curve(0f, 0f, 0.58f, 1f, seconds, delay)
fun <T> easeIn(seconds: Double, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> = curve(0.42f, 0f, 1f, 1f, seconds, delay)
fun <T> easeInOut(seconds: Double, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> = curve(0.42f, 0f, 0.58f, 1f, seconds, delay)
fun <T> linear(seconds: Double, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> = tween((seconds * 1000).toInt(), (delay * 1000).toInt(), androidx.compose.animation.core.LinearEasing)

// SwiftUI's .spring(response:dampingFraction:): stiffness from the period.
fun <T> swiftSpring(response: Double = 0.55, damping: Double = 0.825, threshold: T? = null): FiniteAnimationSpec<T> {
    val k = (2 * PI / response).let { it * it }.toFloat()
    return spring(dampingRatio = damping.toFloat(), stiffness = k, visibilityThreshold = threshold)
}

// .snappy (response 0.5, damping 0.85 by default) and .bouncy.
fun <T> snappy(duration: Double = 0.5): FiniteAnimationSpec<T> = swiftSpring(duration, 0.85)
fun <T> bouncy(duration: Double = 0.5): FiniteAnimationSpec<T> = swiftSpring(duration, 0.7)
fun <T> smoothSpring(duration: Double = 0.5): FiniteAnimationSpec<T> = swiftSpring(duration, 1.0)

// The website's `pop` overshoot.
fun <T> popSpec(seconds: Double = 0.45, delay: Double = 0.0): androidx.compose.animation.core.TweenSpec<T> = curve(0.34f, 1.56f, 0.64f, 1f, seconds, delay)

// MARK: Clock for TimelineView-style drawing: seconds since it started.

@Composable
fun rememberClock(running: Boolean = true): State<Double> {
    val t = remember { mutableDoubleStateOf(0.0) }
    val start = remember { mutableLongStateOf(0L) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) withFrameNanos { now ->
            if (start.longValue == 0L) start.longValue = now - (t.doubleValue * 1e9).toLong()
            t.doubleValue = (now - start.longValue) / 1e9
        }
    }
    return t
}

// Seconds on a shared wall clock (TimelineView reads the date), so looping
// motions keep their phase across recompositions.
@Composable
fun rememberWallClock(running: Boolean = true): State<Double> {
    val t = remember { mutableDoubleStateOf(System.nanoTime() / 1e9) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) withFrameNanos { t.doubleValue = it / 1e9 }
    }
    return t
}

// MARK: Entrances (DesignSystem/Motion/Transitions.swift)

// Rises into place: 14 up, fading in, after a delay.
fun Modifier.rise(delay: Double = 0.0): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, curve(0.22f, 1f, 0.36f, 1f, 0.5, delay)) }
    graphicsLayer { alpha = p.value; translationY = (1 - p.value) * 14 * density }
}

// Scales in with an overshoot, like the website's `pop`.
fun Modifier.popIn(delay: Double = 0.0): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, popSpec(0.5, delay)) }
    graphicsLayer { val s = 0.6f + 0.4f * p.value; scaleX = s; scaleY = s; alpha = p.value.coerceIn(0f, 1f) }
}

suspend fun sleep(seconds: Double) = delay((seconds * 1000).toLong())

fun clamp01(x: Double) = x.coerceIn(0.0, 1.0)
fun lerp(a: Double, b: Double, x: Double) = a + (b - a) * x
fun Double.f() = toFloat()
fun hypot(a: Double, b: Double) = sqrt(a * a + b * b)

@Suppress("unused")
private val springDefault = Spring.DampingRatioNoBouncy
