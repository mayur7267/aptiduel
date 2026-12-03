package com.apticks.app.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apticks.app.domain.AnswerMark
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectRatings
import com.apticks.app.domain.grouped
import com.apticks.app.domain.initials
import com.apticks.app.domain.signed
import com.apticks.app.domain.tierFor
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// MARK: SVG

private val pathCache = HashMap<String, Path>()

// An SVG path's `d`, as a Compose path in its own units (SVGPath.path).
fun svgPath(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

// Question figures are SVG strings from our own seed data; anything that
// isn't plain drawing markup is refused.
private val UNSAFE = Regex("<script|<foreignObject|<iframe|<image|<use|\\son\\w+\\s*=|javascript:|href\\s*=", RegexOption.IGNORE_CASE)
private val svgCache = HashMap<String, SVG?>()

fun parseSvg(svg: String, color: Color): SVG? {
    if (!svg.trimStart().startsWith("<svg") || UNSAFE.containsMatchIn(svg)) return null
    val key = svg + color.toArgb()
    return svgCache.getOrPut(key) {
        val hex = String.format("#%06X", color.toArgb() and 0xFFFFFF)
        runCatching { SVG.getFromString(svg.replace("currentColor", hex)) }.getOrNull()
    }
}

// A question or option figure, drawn in the current text colour, fitted to
// its own aspect ratio (SVGFigure).
@Composable
fun SvgFigure(svg: String, modifier: Modifier = Modifier, color: Color = Theme.text) {
    val doc = remember(svg, color) { parseSvg(svg, color) } ?: return
    val box = doc.documentViewBox
    val ratio = if (box != null && box.height() > 0) box.width() / box.height() else 1f
    Canvas(modifier.aspectRatio(ratio)) {
        drawIntoCanvas { doc.renderToCanvas(it.nativeCanvas, RenderOptions().viewPort(0f, 0f, size.width, size.height)) }
    }
}

// MARK: Controls

@Composable
fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(Theme.surface).border(1.dp, Theme.line, CircleShape).plainPress(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { SymbolIcon(Sym.xmark, 16f, Theme.text) }
}

// Right/wrong dots for each question of a run.
@Composable
fun ProgressDots(marks: List<AnswerMark>, current: Int, total: Int, ring: Color = Theme.text) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until total) {
            val m = marks.getOrNull(i)
            AnimatedContent(m, transitionSpec = { (scaleIn(swiftSpring(0.35, 0.6)) + fadeIn(swiftSpring(0.35, 0.6))) togetherWith androidx.compose.animation.fadeOut(linear(0.0)) }, label = "dot") { mark ->
                when (mark) {
                    AnswerMark.Right -> Box(Modifier.size(20.dp).clip(CircleShape).background(Theme.lime), contentAlignment = Alignment.Center) { SymbolIcon(Sym.check, 9f, Theme.ink) }
                    AnswerMark.Wrong -> Box(Modifier.size(20.dp).clip(CircleShape).background(Theme.redTint), contentAlignment = Alignment.Center) { SymbolIcon(Sym.xmark, 8f, Theme.red) }
                    AnswerMark.Unknown -> Box(Modifier.size(20.dp).clip(CircleShape).background(Theme.lineStrong))
                    null -> if (i == current) Box(Modifier.size(20.dp).border(2.dp, ring, CircleShape)) else Box(Modifier.size(20.dp).clip(CircleShape).background(Theme.line))
                }
            }
        }
    }
}

// The little point on a speech bubble, towards whoever is speaking.
@Composable
fun BubbleTail(trailing: Boolean = true, modifier: Modifier = Modifier) {
    Canvas(modifier.size(13.dp).graphicsLayer { rotationZ = 45f }) {
        drawRect(Theme.surface)
        val w = 2.dp.toPx()
        if (trailing) {
            drawRect(Theme.line, Offset(0f, 0f), androidx.compose.ui.geometry.Size(size.width, w))
            drawRect(Theme.line, Offset(size.width - w, 0f), androidx.compose.ui.geometry.Size(w, size.height))
        } else {
            drawRect(Theme.line, Offset(0f, size.height - w), androidx.compose.ui.geometry.Size(size.width, w))
            drawRect(Theme.line, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, size.height))
        }
    }
}

// MARK: Badges

@Composable
fun BotTag() {
    Text("BOT", style = ui(10f, Bold, Theme.lime).copy(letterSpacing = 0.8.sp),
        modifier = Modifier.background(Theme.limeTint, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
fun TierBadge(rating: Int, showRating: Boolean = false) {
    Row(Modifier.background(Theme.violetTint, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        SymbolIcon(Sym.shield, 12f, Theme.violet)
        Text(tierFor(rating).name + if (showRating) " · ${grouped(rating)}" else "", style = ui(13f, Semibold, Theme.violet))
    }
}

// A small rounded label: result chips, topic tags.
@Composable
fun Chip(text: String, fg: Color = Theme.soft, bg: Color = Theme.raised, size: Float = 12f, modifier: Modifier = Modifier) {
    Text(text, style = ui(size, Bold, fg), maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.background(bg, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
}

// A rating change: lime when up, red when down.
@Composable
fun Delta(value: Int?) {
    if (value != null) Text(signed(value), style = mono(14f, if (value >= 0) Theme.lime else Theme.redSoft))
    else Text("—", style = mono(14f, Theme.faint, androidx.compose.ui.text.font.FontWeight.Normal))
}

// MARK: Loading and errors

@Composable
fun Spinner(label: String = "Loading", modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        ActivityIndicator(Theme.lime)
        Text("$label…", style = ui(14f, color = Theme.muted))
    }
}

@Composable
fun ErrorNote(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().card(16, Theme.redTint.copy(alpha = 0.4f), Theme.redTint).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, style = ui(14f, color = Theme.redSoft))
        if (onRetry != null) FilledButton("Try again", onRetry, fill = Theme.raised, foreground = Theme.text, radius = 12.dp, height = 40.dp)
    }
}

// Three dots bouncing in turn, for "Thinking" and "Finding an opponent".
@Composable
fun BouncingDots(color: Color = Theme.lime, size: Float = 6f) {
    val t by rememberWallClock()
    Row(horizontalArrangement = Arrangement.spacedBy((size * 0.6f).dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 3) {
            // 1.2s cycle, peaking at 40%, like the website's `dot`.
            val phase = (((t - i * 0.15) / 1.2) % 1.0 + 1.0) % 1.0
            val k = if (phase < 0.4) phase / 0.4 else if (phase < 0.8) 1 - (phase - 0.4) / 0.4 else 0.0
            val lift = sin(k * PI / 2).toFloat()
            Box(Modifier.size(size.dp).graphicsLayer { alpha = 0.25f + 0.75f * lift; translationY = -3 * lift * density }.background(color, CircleShape))
        }
    }
}

// MARK: Avatars

private val AVATAR_TONES = listOf(
    hex("2b3350") to hex("dbe1f0"), hex("3a2a3f") to hex("f3c4f0"), hex("253a30") to hex("bff0cf"),
    hex("3d2e1f") to hex("ffd2a8"), hex("22344a") to hex("b9dcff"), hex("3d2530") to hex("ffc2cc"), hex("33361c") to hex("e6f5a6"),
)

// The same hash as the website, so a player has the same colour on both.
fun avatarToneIndex(name: String): Int {
    var h = 0
    for (cp in name.codePoints()) {
        val unit = String(Character.toChars(cp))[0].code
        h = h * 31 + unit
    }
    return (abs(h.toLong()) % AVATAR_TONES.size).toInt()
}

@Composable
fun Avatar(name: String, size: Float = 44f, modifier: Modifier = Modifier) {
    val tone = AVATAR_TONES[avatarToneIndex(name)]
    Box(modifier.size(size.dp).background(tone.first, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials(name), style = ui((size * 0.32f).roundToInt().toFloat(), Bold, tone.second))
    }
}

// A player's avatar, or a robot for practice bots.
@Composable
fun PlayerAvatar(name: String, bot: Boolean, size: Float = 44f) {
    if (bot) Box(Modifier.size(size.dp).background(Theme.limeTint, CircleShape), contentAlignment = Alignment.Center) { BotIcon((size * 0.52f).roundToInt().toFloat(), Theme.lime) }
    else Avatar(name, size)
}

private const val BOT_SVG = """<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 8V4H8"/><rect x="4" y="8" width="16" height="12" rx="2"/><path d="M2 14h2"/><path d="M20 14h2"/><path d="M15 13v2"/><path d="M9 13v2"/></svg>"""

@Composable
fun BotIcon(size: Float = 20f, color: Color = Theme.text) = SvgFigure(BOT_SVG, Modifier.size(size.dp), color)

// MARK: Subject rating tiles

object SubjectLook {
    data class Look(val glyph: String, val fill: Color, val edge: Color)
    fun of(s: Subject) = when (s) {
        Subject.Aptitude -> Look("Σ", Theme.lime, Theme.limeEdge)
        Subject.Coding -> Look("</>", Theme.violet, hex("8676e6"))
        Subject.English -> Look("Aa", Theme.orange, hex("d4683a"))
    }
}

// A player's rating in each subject, side by side, in the subjects' colours.
@Composable
fun SubjectRatingTiles(ratings: SubjectRatings, selected: Subject? = null, mine: Boolean = false, onSelect: ((Subject) -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Subject.entries.forEach { s ->
            val r = ratings[s]
            val played = (r?.games ?: 0) > 0
            val on = selected == s
            val look = SubjectLook.of(s)
            val shape = Continuous(12.dp)
            Column(
                Modifier.weight(1f).background(if (on) look.fill else Theme.ink.copy(alpha = 0.5f), shape).border(2.dp, if (on) look.edge else Theme.line, shape)
                    .then(if (onSelect != null) Modifier.tap { onSelect(s) } else Modifier).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(look.glyph, style = mono(10f, if (on) Theme.ink else look.fill), maxLines = 1)
                    Text(s.label.uppercase(), style = mono(10f, if (on) Theme.ink else look.fill), maxLines = 1)
                }
                Text(if (played) grouped(r!!.rating) else "—", style = display(20f, if (on) Theme.ink else Theme.text), maxLines = 1)
                val sub = if (on) Theme.ink.copy(alpha = 0.8f) else Theme.muted
                if (played) Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(tierFor(r!!.rating).name, style = ui(11f, Semibold, sub), maxLines = 1)
                    Text("${r.games} ${if (r.games == 1) "game" else "games"}", style = ui(11f, Semibold, sub), maxLines = 1)
                } else Text(if (mine) "Play your first" else "Not played yet", style = ui(11f, Semibold, sub), maxLines = 2)
            }
        }
    }
}

// MARK: Brand

private val MARK_ORANGE = "M35.66 16.31L27.5 35.5L37 35.5L28.45 58.71A21.5 21.5 0 0 0 35.66 16.31Z"
private val MARK_BOLT = "M35.66 16.31L27.5 35.5L37 35.5L28.45 58.71"

// The Apticks stopwatch: a bolt splits its face into your half (lime) and
// your opponent's (orange).
@Composable
fun Mark(size: Float = 34f, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size.dp)) {
        scale(this.size.width / 64f, this.size.height / 64f, Offset.Zero) {
            drawRoundRect(Theme.text, Offset(26f, 5f), androidx.compose.ui.geometry.Size(12f, 6f), androidx.compose.ui.geometry.CornerRadius(2.5f))
            drawRect(Theme.text, Offset(30f, 10f), androidx.compose.ui.geometry.Size(4f, 6f))
            drawCircle(Theme.lime, 21.5f, Offset(32f, 37.5f))
            drawPath(svgPath(MARK_ORANGE), Theme.orange)
            drawPath(svgPath(MARK_BOLT), Theme.ink, style = Stroke(3.4f))
        }
    }
}

@Composable
fun Logo() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Mark(34f)
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = Theme.text)) { append("Ap") }
            withStyle(SpanStyle(color = Theme.lime)) { append("ticks") }
        }, style = display(18f))
    }
}

// Marker-pen squiggle under a word.
fun scribblePath(w: Float, h: Float): Path {
    val p = Path()
    p.addPath(svgPath("M3 8C28 3 50 10 78 6S128 2 158 7 188 6 197 4"))
    p.transform(androidx.compose.ui.graphics.Matrix().apply { scale(w / 200f, h / 12f) })
    return p
}

@Composable
fun Scribble(color: Color, lineWidth: Float, modifier: Modifier = Modifier, trim: Float = 1f) {
    Canvas(modifier) {
        val p = scribblePath(size.width, size.height)
        if (trim >= 1f) drawPath(p, color, style = Stroke(lineWidth * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
        else drawPath(trimPath(p, 0f, trim), color, style = Stroke(lineWidth * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// path.trimmedPath(from:to:)
fun trimPath(p: Path, from: Float, to: Float): Path {
    val m = androidx.compose.ui.graphics.PathMeasure()
    m.setPath(p, false)
    val out = Path()
    m.getSegment(m.length * from, m.length * to, out, true)
    return out
}

// iOS's activity indicator (ProgressView()): eight rounded ticks, the
// brightest one stepping round the circle.
@Composable
fun ActivityIndicator(color: Color = IOS.secondary, size: Float = 20f, modifier: Modifier = Modifier) {
    val t by rememberWallClock()
    val head = ((t / 0.9) % 1.0 * 8).toInt()
    Canvas(modifier.size(size.dp)) {
        val c = this.size.width / 2
        val w = this.size.width * 0.09f
        for (i in 0 until 8) {
            val age = (head - i + 8) % 8
            val a = 1f - age * 0.1f
            rotate(i * 45f, Offset(c, c)) {
                drawLine(color.copy(alpha = color.alpha * a.coerceIn(0.25f, 1f)), Offset(c, c * 0.32f), Offset(c, c * 0.72f), w, StrokeCap.Round)
            }
        }
    }
}

// Text(...).lineLimit(n).minimumScaleFactor(k): shrinks the font, down to
// k of its size, until the text fits.
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, minScale: Float = 0.8f, maxLines: Int = 1,
            textAlign: androidx.compose.ui.text.style.TextAlign? = null) {
    var scale by androidx.compose.runtime.remember(text) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    Text(text, style = style.copy(fontSize = style.fontSize * scale), maxLines = maxLines, softWrap = maxLines > 1, textAlign = textAlign,
        overflow = if (scale <= minScale) TextOverflow.Ellipsis else TextOverflow.Clip, modifier = modifier,
        onTextLayout = { r -> if ((r.didOverflowWidth || r.didOverflowHeight) && scale > minScale) scale = maxOf(minScale, scale - 0.03f) })
}

@Composable
fun FitText(text: androidx.compose.ui.text.AnnotatedString, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, minScale: Float = 0.8f, maxLines: Int = 1) {
    var scale by androidx.compose.runtime.remember(text) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    Text(text, style = style.copy(fontSize = style.fontSize * scale), maxLines = maxLines, softWrap = maxLines > 1,
        overflow = if (scale <= minScale) TextOverflow.Ellipsis else TextOverflow.Clip, modifier = modifier,
        onTextLayout = { r -> if ((r.didOverflowWidth || r.didOverflowHeight) && scale > minScale) scale = maxOf(minScale, scale - 0.03f) })
}
