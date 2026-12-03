package com.apticks.app.onboarding

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.apticks.app.design.Inter
import com.apticks.app.design.Theme
import com.apticks.app.design.rememberWallClock
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Device tilt, smoothed: x and y in about -1...1 (DesignSystem/Motion/Tilt.swift).
class Tilt {
    var x by mutableDoubleStateOf(0.0)
        private set
    var y by mutableDoubleStateOf(0.0)
        private set

    val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            // Android's gravity is m/s² with x to the right and y up the
            // screen; iOS reports g with y the other way.
            val gx = -e.values[0] / SensorManager.GRAVITY_EARTH
            val gy = -e.values[1] / SensorManager.GRAVITY_EARTH
            // Low-pass the gravity vector so the scene drifts, never jitters.
            x += ((gx * 1.6).coerceIn(-1.0, 1.0) - x) * 0.12
            y += (((gy + 0.6) * 1.6).coerceIn(-1.0, 1.0) - y) * 0.12
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    }
}

@Composable
fun rememberTilt(): Tilt {
    val tilt = remember { Tilt() }
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor != null) sm!!.registerListener(tilt.listener, sensor, 33_000)
        onDispose { sm?.unregisterListener(tilt.listener) }
    }
    return tilt
}

// Behind the pages: a slow aurora that changes colour with the page, and
// maths symbols floating at different depths. The symbols move with the
// swipe (parallax) and with the phone's tilt.
val PAGE_GLOW = listOf(Theme.lime, Theme.lime, Theme.orange, Theme.violet, Theme.violet, Theme.lime)
private val GLYPHS = listOf("%", "÷", "√", "π", "×", "+", "?", "∑", "∞", "=", "Δ", "½", "∠", "≈")

@Composable
fun Backdrop(progress: Float, tilt: Tilt) {
    val t by rememberWallClock()
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxSize().background(Theme.ink)) {
        val i = max(0, min(PAGE_GLOW.size - 1, progress.toInt()))
        val j = min(PAGE_GLOW.size - 1, i + 1)
        val k = (progress - i).coerceIn(0f, 1f)
        val c = lerp(PAGE_GLOW[i], PAGE_GLOW[j], k)
        Canvas(Modifier.fillMaxSize()) { aurora(c, t) }
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val w = size.width / d
            val h = size.height / d
            val pages = PAGE_GLOW.size
            for (n in 0 until 30) {
                // Fixed pseudo-random layout, so it's the same every launch.
                val fx = (n * 0.618_034) % 1
                val fy = (n * 0.381_966 + 0.11) % 1
                val depth = 0.15 + ((n * 7 % 10) / 10.0) * 0.55 // near ones move more
                val span = w * (1 + (pages - 1) * depth)
                var x = fx * span - progress * w * depth
                x += tilt.x * 26 * depth * 2
                val y = fy * h * 0.75 + sin(t * (0.4 + depth) + n) * 7 + tilt.y * 20 * depth * 2
                if (x <= -40 || x >= w + 40) continue
                val fontSize = 14 + depth * 30
                val color = listOf(Theme.lime, Theme.violet, Theme.orange, Theme.text)[n % 4]
                val layout = measurer.measure(GLYPHS[n % GLYPHS.size], TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = fontSize.sp, color = color))
                translate((x * d).toFloat(), (y * d).toFloat()) {
                    rotate((sin(t * 0.3 + n) * 14).toFloat(), Offset.Zero) {
                        // Drawn centred on the point, like GraphicsContext.draw(_:at:).
                        drawText(layout, topLeft = Offset(-layout.size.width / 2f, -layout.size.height / 2f), alpha = (0.08 + depth * 0.22).toFloat())
                    }
                }
            }
        }
        // Keep the bottom calm for the buttons.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Theme.ink.copy(alpha = 0.85f))))
    }
}

// The aurora: a 3 × 3 mesh gradient whose middle points drift (MeshGradient
// on iOS 18). Each patch is filled by smooth (Catmull-Rom) interpolation of
// the mesh's points and colours, drawn as a fine grid of coloured triangles.
private fun DrawScope.aurora(c: Color, t: Double) {
    fun s(phase: Double, amount: Double) = (sin(t * 0.35 + phase) * amount).toFloat()
    val pts = arrayOf(
        floatArrayOf(0f, 0f), floatArrayOf(0.5f + s(0.0, 0.12), 0f), floatArrayOf(1f, 0f),
        floatArrayOf(0f, 0.45f + s(1.3, 0.1)), floatArrayOf(0.5f + s(2.1, 0.18), 0.4f + s(0.7, 0.12)), floatArrayOf(1f, 0.5f + s(2.9, 0.1)),
        floatArrayOf(0f, 1f), floatArrayOf(0.5f + s(1.7, 0.15), 1f), floatArrayOf(1f, 1f),
    )
    val ink = Theme.ink
    val cols = arrayOf(
        over(c, 0.32f, ink), ink, over(Theme.violet, 0.18f, ink),
        ink, over(c, 0.22f, ink), ink,
        ink, ink, ink,
    )
    if (Build.VERSION.SDK_INT < 29) {
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.28f), Color.Transparent), Offset(size.width * 0.3f, size.height * 0.15f), size.width))
        drawRect(Brush.radialGradient(listOf(Theme.violet.copy(alpha = 0.14f), Color.Transparent), Offset(size.width * 0.9f, size.height * 0.05f), size.width * 0.8f))
        return
    }
    val n = 24 // cells per side
    val verts = FloatArray((n + 1) * (n + 1) * 2)
    val colors = IntArray((n + 1) * (n + 1))
    fun cr(p0: Float, p1: Float, p2: Float, u: Float): Float {
        // A smooth curve through three values (Catmull-Rom with clamped ends).
        return if (u <= 0.5f) {
            val v = u * 2; hermite(p0, p1, 0f, (p2 - p0) / 2, v)
        } else {
            val v = (u - 0.5f) * 2; hermite(p1, p2, (p2 - p0) / 2, 0f, v)
        }
    }
    for (yi in 0..n) for (xi in 0..n) {
        val u = xi / n.toFloat()
        val v = yi / n.toFloat()
        fun field(f: (Int) -> Float): Float {
            val r0 = cr(f(0), f(1), f(2), u)
            val r1 = cr(f(3), f(4), f(5), u)
            val r2 = cr(f(6), f(7), f(8), u)
            return cr(r0, r1, r2, v)
        }
        val px = field { pts[it][0] } * size.width
        val py = field { pts[it][1] } * size.height
        val idx = yi * (n + 1) + xi
        verts[idx * 2] = px
        verts[idx * 2 + 1] = py
        val r = field { cols[it].red }.coerceIn(0f, 1f)
        val g = field { cols[it].green }.coerceIn(0f, 1f)
        val b = field { cols[it].blue }.coerceIn(0f, 1f)
        colors[idx] = Color(r, g, b).toArgb()
    }
    val indices = ShortArray(n * n * 6)
    var q = 0
    for (yi in 0 until n) for (xi in 0 until n) {
        val a = (yi * (n + 1) + xi).toShort()
        val b = (yi * (n + 1) + xi + 1).toShort()
        val cc = ((yi + 1) * (n + 1) + xi).toShort()
        val dd = ((yi + 1) * (n + 1) + xi + 1).toShort()
        indices[q++] = a; indices[q++] = b; indices[q++] = cc
        indices[q++] = b; indices[q++] = dd; indices[q++] = cc
    }
    drawIntoCanvas {
        it.nativeCanvas.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, verts.size, verts, 0, null, 0, colors, 0, indices, 0, indices.size, android.graphics.Paint())
    }
}

private fun hermite(p0: Float, p1: Float, m0: Float, m1: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * p0 + (t3 - 2 * t2 + t) * m0 + (-2 * t3 + 3 * t2) * p1 + (t3 - t2) * m1
}

// A colour at some opacity, flattened onto the ink behind it.
private fun over(c: Color, a: Float, bg: Color) = lerp(bg, c.copy(alpha = 1f), a)
