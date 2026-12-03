package com.apticks.app.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.apticks.app.R

// The website's palette (web/src/app/globals.css), as in the iOS app.
object Theme {
    val ink = hex("0b0e17")
    val bar = hex("0f131d")
    val surface = hex("151a26")
    val raised = hex("1d2333")
    val line = hex("272e40")
    val lineStrong = hex("3a4256")
    val field = hex("2d3548")
    val text = hex("f2f4f8")
    val soft = hex("d3d8e3")
    val muted = hex("a6aec0")
    val faint = hex("8089a0")

    val lime = hex("c8f135")
    val limeInk = hex("2a3410")
    val limeTint = hex("222a10")
    val limeEdge = hex("9fc41f")
    val limePop = hex("5f7710")
    val orange = hex("ff8a4c")
    val orangeSoft = hex("ffb088")
    val orangeTint = hex("2a1c12")
    val violet = hex("a594ff")
    val violetSoft = hex("dcd5ff")
    val violetTint = hex("241f45")
    val violetStrong = hex("3a3270")
    val violetDeep = hex("251f4a")
    val red = hex("ff6b7a")
    val redSoft = hex("ff8f9b")
    val redTint = hex("3a1e28")
    val cyan = hex("5ce1e6")
    val sky = hex("6cc7ff")
    val skySoft = hex("b5e3ff")
    val skyTint = hex("10222c")
    val skyStrong = hex("1f4a61")
    val skyEdge = hex("3d9fd1")
    val skyPop = hex("1f5f80")
    val sun = hex("ffd66b")

    val pop = hex("2b3247") // default sticker shadow
    val meRow = hex("161d10")
}

fun hex(s: String): Color {
    val h = s.removePrefix("#")
    val v = h.toLong(16)
    return if (h.length == 3) Color(((v shr 8) and 0xF).toInt() * 17, ((v shr 4) and 0xF).toInt() * 17, (v and 0xF).toInt() * 17)
    else Color(((v shr 16) and 0xFF).toInt(), ((v shr 8) and 0xFF).toInt(), (v and 0xFF).toInt())
}

// MARK: Type
// iOS draws with SF Pro, which can't ship on Android. These are the open
// fonts closest to each face: Unbounded (the website's display face, which
// SF Pro Expanded stands in for on iOS), Archivo at its narrowest width for
// SF Pro Compressed, JetBrains Mono (the website's mono), Kalam for
// Noteworthy, and Inter for SF Pro Text.

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int, width: Float? = null) = FontFamily(weights.map { w ->
    Font(res, FontWeight(w), variationSettings = if (width != null) FontVariation.Settings(FontVariation.weight(w), FontVariation.width(width)) else FontVariation.Settings(FontVariation.weight(w)))
})

private val W = intArrayOf(300, 400, 500, 600, 700, 800, 900)
val Unbounded = variable(R.font.unbounded, *W)
val ArchivoCompressed = variable(R.font.archivo, *W, width = 62f)
val JetBrainsMono = variable(R.font.jetbrains_mono, 300, 400, 500, 600, 700, 800)
val Inter = variable(R.font.inter, *W)
val Kalam = FontFamily(Font(R.font.kalam_bold, FontWeight.Bold))

private val tight = PlatformTextStyle(includeFontPadding = false)
private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

// Unbounded runs wider than SF Pro Expanded; this brings each line back to
// the width the iOS layout was designed around.
private const val DISPLAY_SCALE = 0.9f

fun display(size: Float, color: Color = Theme.text, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Unbounded, fontWeight = weight, fontSize = (size * DISPLAY_SCALE).sp, color = color, platformStyle = tight, lineHeightStyle = trim)

// Ligatures off: code shows exactly what was typed (>= stays >=, not ≥), as on the web.
fun mono(size: Float, color: Color = Theme.text, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = JetBrainsMono, fontWeight = weight, fontSize = size.sp, color = color, platformStyle = tight, lineHeightStyle = trim, fontFeatureSettings = "liga 0, calt 0")

fun poster(size: Float, color: Color = Theme.text) =
    TextStyle(fontFamily = ArchivoCompressed, fontWeight = FontWeight.Black, fontSize = size.sp, color = color, platformStyle = tight, lineHeightStyle = trim)

fun hand(size: Float, color: Color = Theme.text) =
    TextStyle(fontFamily = Kalam, fontWeight = FontWeight.Bold, fontSize = size.sp, color = color, platformStyle = tight, lineHeightStyle = trim)

fun ui(size: Float, weight: FontWeight = FontWeight.Normal, color: Color = Theme.text) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, color = color, platformStyle = tight, lineHeightStyle = trim)

val Semibold = FontWeight.SemiBold
val Bold = FontWeight.Bold
val Heavy = FontWeight.ExtraBold
val Black = FontWeight.Black
val Medium = FontWeight.Medium

fun TextUnit.scaled(k: Float) = (value * k).sp

// iOS sizes its text in points and ignores the system text size here, so
// one dp is one point and text doesn't grow with the font-size setting.
@Composable
fun ApticksTheme(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, 1f), content = content)
}
