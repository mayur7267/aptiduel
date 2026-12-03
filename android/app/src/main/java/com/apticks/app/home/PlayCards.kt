package com.apticks.app.home

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.apticks.app.design.Black
import com.apticks.app.design.Bold
import com.apticks.app.design.CardPress
import com.apticks.app.design.Chip
import com.apticks.app.design.Avatar
import com.apticks.app.design.Continuous
import com.apticks.app.design.FilledButton
import com.apticks.app.design.Heavy
import com.apticks.app.design.Medium
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.card
import com.apticks.app.design.continuousPath
import com.apticks.app.design.curve
import com.apticks.app.design.display
import com.apticks.app.design.easeOut
import com.apticks.app.design.hex
import com.apticks.app.design.mono
import com.apticks.app.design.plainPress
import com.apticks.app.design.sticker
import com.apticks.app.design.ui
import com.apticks.app.domain.COMPANIES
import com.apticks.app.domain.CodeLang
import com.apticks.app.domain.Company
import com.apticks.app.domain.Me
import com.apticks.app.domain.Subject
import com.apticks.app.domain.SubjectRating
import com.apticks.app.domain.SubjectTab
import com.apticks.app.domain.TierInfo
import com.apticks.app.domain.company
import com.apticks.app.domain.tierFor
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

// MARK: Quick Match in a subject (SubjectPlayCard.swift)
// Four binder tabs, one colour each; the open tab lifts into the card
// below it. Picking a tab fills it with its colour from the bottom up, and
// the colour pours down out of the tab into the card with a soft edge,
// first running down like a pour, then widening until it covers the whole
// card. The old card stays underneath until it's covered.

private const val SHOW_COMING_SOON = true
private const val POUR_SECONDS = 0.65
private const val RISE_SECONDS = 0.26
private const val INSET = 20f
private const val GAP = 6f

@Composable
fun SubjectPlayCard(rating: Int, coding: SubjectRating?, english: SubjectRating?, gk: SubjectRating?, tabsModifier: Modifier = Modifier, onPlay: (Subject) -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("apticks", Context.MODE_PRIVATE)
    // GK says "coming soon" until the server has it (null rating).
    val gkSoon = gk == null
    val tabs = SubjectTab.entries.filter { it != SubjectTab.Gk || !gkSoon || SHOW_COMING_SOON }
    var tab by remember { mutableStateOf(SubjectTab.from(prefs.getString("apticks-subject", null))?.takeIf { it in tabs } ?: SubjectTab.Aptitude) }
    var lang by remember { mutableStateOf(CodeLang.from(prefs.getString("apticks-code-lang", null)) ?: CodeLang.C) }
    var under by remember { mutableStateOf<SubjectTab?>(null) }
    val progress = remember { Animatable(1f) }
    var pours by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    fun select(t: SubjectTab) {
        val old = tab
        if (t == old) return
        prefs.edit().putString("apticks-subject", t.raw).apply()
        pours++
        val pour = pours
        under = old
        tab = t
        scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, curve(0.5f, 0f, 0.25f, 1f, POUR_SECONDS))
            // Another tap may have started a newer pour meanwhile.
            if (pours == pour) under = null
        }
    }

    @Composable
    fun panel(t: SubjectTab) = when (t) {
        SubjectTab.Aptitude -> QuickMatchCard(rating) { onPlay(Subject.Aptitude) }
        SubjectTab.Coding -> CodingCard(lang, coding, { onPlay(Subject.Coding) }) { lang = it; prefs.edit().putString("apticks-code-lang", it.raw).apply() }
        SubjectTab.English -> EnglishCard(english) { onPlay(Subject.English) }
        SubjectTab.Gk -> if (gkSoon) SoonCard(t) { select(SubjectTab.Aptitude) } else GKCard(gk) { onPlay(Subject.Gk) }
    }

    Column {
        Row(tabsModifier.padding(horizontal = INSET.dp).zIndex(1f), horizontalArrangement = Arrangement.spacedBy(GAP.dp), verticalAlignment = Alignment.Bottom) {
            tabs.forEach { t -> SubjectTabButton(t, t == tab, t == SubjectTab.Gk && gkSoon, Modifier.weight(1f)) { select(t) } }
        }
        // Every subject's card sets the size: the tallest wins, so all four
        // cards are the same height and switching never jumps.
        val slot = tabs.indexOf(tab)
        Layout(content = {
            tabs.forEach { Box(Modifier.graphicsLayer { alpha = 0f }) { panel(it) } }
            Box { under?.let { panel(it) } }
            Box(Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                val p = progress.value
                if (p < 1f) {
                    // The window the new card shows through: a soft ellipse.
                    val w = size.width
                    val h = size.height
                    val tabW = max(0f, (w - 2 * INSET.dp.toPx() - (tabs.size - 1) * GAP.dp.toPx()) / max(tabs.size, 1))
                    val mid = INSET.dp.toPx() + slot * (tabW + GAP.dp.toPx()) + tabW / 2
                    val s = pourSize(p, w, h, mid, tabW)
                    drawIntoCanvas { c ->
                        val paint = android.graphics.Paint().apply {
                            isAntiAlias = true
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                            maskFilter = BlurMaskFilter(14.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                        }
                        // Everything outside the ellipse goes; inside it stays.
                        c.nativeCanvas.saveLayer(-60f, -60f, w + 60f, h + 60f, paint)
                        val fill = android.graphics.Paint().apply { isAntiAlias = true; color = android.graphics.Color.BLACK }
                        c.nativeCanvas.drawOval(mid - s.width / 2, -s.height / 2, mid + s.width / 2, s.height / 2, fill)
                        c.nativeCanvas.restore()
                    }
                }
            }) { panel(tab) }
        }) { measurables, constraints ->
            val n = tabs.size
            val loose = constraints.copy(minHeight = 0)
            val hidden = measurables.take(n).map { it.measure(loose.copy(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)) }
            val h = hidden.maxOf { it.height }
            val fixed = Constraints.fixed(constraints.maxWidth, h)
            val sized = hidden
            val underP = measurables[n].measure(fixed)
            val top = measurables[n + 1].measure(fixed)
            layout(constraints.maxWidth, h) {
                sized.forEach { it.place(0, 0) }
                underP.place(0, 0)
                top.place(0, 0)
            }
        }
    }
}

// Tall and narrow while it runs down, then wide enough to cover the card.
private fun pourSize(p: Float, w: Float, h: Float, mid: Float, tab: Float): Size {
    val start = Size(tab * 0.6f, 0f)
    val pour = Size(tab * 1.5f, h * 1.3f)
    val full = Size(5.2f * max(mid, w - mid), 5.2f * h)
    fun lerp(a: Size, b: Size, t: Float) = Size(a.width + (b.width - a.width) * t, a.height + (b.height - a.height) * t)
    val t = p.coerceIn(0f, 1f)
    return if (t < 0.38f) lerp(start, pour, t / 0.38f) else lerp(pour, full, (t - 0.38f) / 0.62f)
}

// MARK: Tabs

private data class TabLook(val base: Color, val fill: Color, val onEdge: Color, val offEdge: Color, val onText: Color, val offText: Color)

private val GK_FILL = hex("10222c")
private val GK_EDGE = hex("2f6f8f")
private val GK_ACCENT = hex("6cc7ff")
private val CODING_EDGE = hex("8676e6")
private val CODING_POP = hex("4b3fa6")
private val CODING_INK = hex("241d5c")
private val ENGLISH_EDGE = hex("d4683a")
private val ENGLISH_POP = hex("9c4a1f")
private val ENGLISH_INK = hex("4a1f08")

private fun look(t: SubjectTab) = when (t) {
    SubjectTab.Aptitude -> TabLook(Theme.limeTint, Theme.lime, Theme.limeEdge, hex("3d4a14"), Theme.ink, Theme.lime)
    SubjectTab.Coding -> TabLook(Theme.violetTint, Theme.violet, CODING_EDGE, Theme.violetStrong, Theme.ink, Theme.violet)
    SubjectTab.English -> TabLook(Theme.orangeTint, Theme.orange, ENGLISH_EDGE, hex("5a3420"), Theme.ink, Theme.orange)
    SubjectTab.Gk -> TabLook(hex("0e1a21"), GK_FILL, GK_EDGE, hex("1f3a48"), GK_ACCENT, GK_ACCENT.copy(alpha = 0.8f))
}

// GK once it's live: sky blue like its card.
private fun look(t: SubjectTab, soon: Boolean) =
    if (t == SubjectTab.Gk && !soon) TabLook(Theme.skyTint, Theme.sky, Theme.skyEdge, Theme.skyStrong, Theme.ink, Theme.sky) else look(t)

// A tab's outline: rounded on top, and open at the bottom when stroked.
private fun tabPath(w: Float, h: Float, c: Float, open: Boolean) = Path().apply {
    moveTo(0f, h)
    lineTo(0f, c)
    quadraticTo(0f, 0f, c, 0f)
    lineTo(w - c, 0f)
    quadraticTo(w, 0f, w, c)
    lineTo(w, h)
    if (!open) close()
}

@Composable
private fun SubjectTabButton(tab: SubjectTab, on: Boolean, soon: Boolean, modifier: Modifier, action: () -> Unit) {
    val l = look(tab, soon)
    val k by animateFloatAsState(if (on) 1f else 0f, easeOut(RISE_SECONDS), label = "tab")
    Box(modifier.offset(y = (2 * k).dp)) {
        Column(
            Modifier.fillMaxWidth().height((52 + 8 * k).dp).drawBehind {
                val c = 14.dp.toPx()
                drawPath(tabPath(size.width, size.height, c, false), l.base)
                // The open colour rises from the bottom edge.
                if (k > 0f) clipPath(tabPath(size.width, size.height, c, false)) {
                    drawRect(l.fill, Offset(0f, size.height * (1 - k)), Size(size.width, size.height * k))
                }
                drawPath(tabPath(size.width, size.height, c, true), if (on) l.onEdge else l.offEdge, style = Stroke(2.dp.toPx()))
            }.plainPress(onClick = action),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            val color = if (on) l.onText else l.offText
            Text(tab.glyph, style = mono(17f, color))
            Text(tab.label, style = ui(12f, Bold, color), maxLines = 1)
        }
        if (soon) Text("SOON", style = mono(8f, Theme.soft).copy(letterSpacing = 0.8.sp), modifier = Modifier.align(Alignment.TopEnd).offset(x = (-2).dp, y = (-8).dp)
            .graphicsLayer { rotationZ = 6f }.background(Theme.ink, RoundedCornerShape(5.dp)).border(1.dp, Theme.lineStrong, RoundedCornerShape(5.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
    }
}

// MARK: Cards

// Diagonal stripes, like the website's repeating-linear-gradient(135deg).
fun Modifier.stripes(color: Color, radius: Float) = drawBehind {
    clipPath(continuousPath(size, radius.dp.toPx())) {
        val step = 28 * 1.414f * density
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(color, Offset(x, 0f), Offset(x + size.height, size.height), 14 * density)
            x += step
        }
    }
}

@Composable
private fun RatedTag(text: String) {
    Text(text, style = mono(11f, Theme.lime).copy(letterSpacing = 1.2.sp), modifier = Modifier.padding(bottom = 2.dp).graphicsLayer { rotationZ = -3f }
        .background(Theme.ink, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
}

@Composable
private fun PlayStamp(color: Color, pop: Color) {
    Column(
        Modifier.graphicsLayer { rotationZ = 6f }.size(62.dp).sticker(18.dp, pop).background(Theme.ink, Continuous(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        SymbolIcon(Sym.bolt, 22f, color)
        Text("PLAY", style = display(11f, color))
    }
}

// The main way to play: the whole card is the button.
@Composable
fun QuickMatchCard(rating: Int, onFind: () -> Unit) {
    val tier = tierFor(rating)
    CardPress(onFind, Modifier.fillMaxSize(), 22.dp, Theme.limePop) {
        Column(Modifier.fillMaxSize().background(Theme.lime, Continuous(22.dp)).border(2.dp, Theme.limeEdge, Continuous(22.dp)).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RatedTag("1V1 · RATED")
                    Text("Quick Match", style = display(22f, Theme.ink))
                    Text("Race someone near your rating · 3 min", style = ui(13f, Medium, Theme.limeInk))
                    // Like Coding's line of languages: what the questions cover.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("∑", style = ui(13f, Bold, Theme.limeInk.copy(alpha = 0.8f)))
                        Text("Quant and reasoning", style = ui(12f, Bold, Theme.limeInk.copy(alpha = 0.8f)))
                    }
                }
                PlayStamp(Theme.lime, Theme.limePop)
            }
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            TierRow(tier)
        }
    }
}

// Your tier and how far the next one is, as a bar.
@Composable
private fun TierRow(tier: TierInfo) {
    Row(
        Modifier.fillMaxWidth().height(30.dp).background(Theme.ink.copy(alpha = 0.1f), Continuous(8.dp)).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(Sym.shieldFill, 12f, Theme.ink)
            Text(tier.name, style = ui(12f, Bold, Theme.ink), maxLines = 1)
        }
        Box(Modifier.weight(1f).height(6.dp).background(Theme.ink.copy(alpha = 0.14f), CircleShape)) {
            Box(Modifier.fillMaxWidth(tier.progress.toFloat()).widthAtLeast(6f).height(6.dp).background(Theme.ink, CircleShape))
        }
        Text(tier.next?.let { "${tier.toNext} to ${it.name}" } ?: "Top tier", style = mono(11f, Theme.limeInk), maxLines = 1)
    }
}

private fun Modifier.widthAtLeast(dp: Float) = this.then(Modifier.heightIn()).then(Modifier.layoutMinWidth(dp))
private fun Modifier.layoutMinWidth(dp: Float) = Modifier.layout { m, c ->
    val min = dp.dp.roundToPx()
    val p = m.measure(c.copy(minWidth = min.coerceAtMost(c.maxWidth.coerceAtLeast(min))))
    layout(p.width, p.height) { p.place(0, 0) }
}

// Coding's card: violet, with the language you read code in.
@Composable
fun CodingCard(lang: CodeLang, coding: SubjectRating?, onPlay: () -> Unit, onLang: (CodeLang) -> Unit) {
    val shape = Continuous(22.dp)
    Column(
        Modifier.fillMaxSize().sticker(22.dp, CODING_POP).background(Theme.violet, shape).stripes(Theme.ink.copy(alpha = 0.04f), 22f).border(2.dp, CODING_EDGE, shape).padding(16.dp),
    ) {
        Row(Modifier.plainPress(onClick = onPlay), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RatedTag("1V1 · CODING")
                Text("Quick Match", style = display(22f, Theme.ink))
                Text("Read the code, call the output · 4 min", style = ui(13f, Medium, CODING_INK))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.code, 12f, CODING_INK.copy(alpha = 0.8f))
                    Text(if (coding != null && coding.games > 0) "Coding rating ${coding.rating}" else "C, C++, Java, Python or pseudocode", style = ui(12f, Bold, CODING_INK.copy(alpha = 0.8f)))
                }
            }
            PlayStamp(Theme.violet, CODING_POP)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CodeLang.entries.forEach { l ->
                val on = l == lang
                Box(Modifier.height(30.dp).background(if (on) Theme.ink else Theme.ink.copy(alpha = 0.1f), Continuous(8.dp)).plainPress { onLang(l) }.padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                    Text(l.label, style = mono(12f, if (on) Theme.violet else Theme.ink))
                }
            }
        }
    }
}

// English's card: orange, with what the questions cover along the bottom.
@Composable
fun EnglishCard(english: SubjectRating?, onPlay: () -> Unit) {
    val shape = Continuous(22.dp)
    Column(
        Modifier.fillMaxSize().plainPress(onClick = onPlay).sticker(22.dp, ENGLISH_POP).background(Theme.orange, shape).stripes(Theme.ink.copy(alpha = 0.04f), 22f).border(2.dp, ENGLISH_EDGE, shape).padding(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RatedTag("1V1 · ENGLISH")
                Text("Quick Match", style = display(22f, Theme.ink))
                Text("Words, grammar and usage · 3 min", style = ui(13f, Medium, ENGLISH_INK))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.book, 12f, ENGLISH_INK.copy(alpha = 0.8f))
                    Text(if (english != null && english.games > 0) "English rating ${english.rating}" else "A rating of its own", style = ui(12f, Bold, ENGLISH_INK.copy(alpha = 0.8f)))
                }
            }
            PlayStamp(Theme.orange, ENGLISH_POP)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 30.dp).background(Theme.ink.copy(alpha = 0.1f), Continuous(8.dp)).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            Text("Synonyms · Idioms · Grammar · Voice", style = mono(12f, Theme.ink), maxLines = 1)
        }
    }
}

// GK, the fourth subject (0032_daily_subjects.sql): sky blue, rings like a
// quiz buzzer's.
private val GK_INK = hex("0b2a3a")

@Composable
fun GKCard(gk: SubjectRating?, onPlay: () -> Unit) {
    val shape = Continuous(22.dp)
    Column(
        Modifier.fillMaxSize().plainPress(onClick = onPlay).sticker(22.dp, Theme.skyPop).background(Theme.sky, shape)
            // Rings from the top corner, like a buzzer going off, inside the card only.
            .drawBehind {
                clipPath(continuousPath(size, 22.dp.toPx())) {
                    val c = Offset(size.width - 24.dp.toPx(), 20.dp.toPx())
                    for (i in 1 until 9) drawCircle(Theme.ink.copy(alpha = 0.05f), i * 34.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                }
            }
            .border(2.dp, Theme.skyEdge, shape).padding(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RatedTag("1V1 · GK")
                Text("Quick Match", style = display(22f, Theme.ink))
                Text("India, science, history, sport · 2 min", style = ui(13f, Medium, GK_INK))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SymbolIcon(Sym.globe, 12f, GK_INK.copy(alpha = 0.8f))
                    Text(if (gk != null && gk.games > 0) "GK rating ${gk.rating}" else "A rating of its own", style = ui(12f, Bold, GK_INK.copy(alpha = 0.8f)))
                }
            }
            PlayStamp(Theme.sky, Theme.skyPop)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 30.dp).background(Theme.ink.copy(alpha = 0.1f), Continuous(8.dp)).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            Text("Capitals · Polity · Science · Firsts", style = mono(12f, Theme.ink), maxLines = 1)
        }
    }
}

// GK until it's ready: what's coming, and a way back to play.
@Composable
fun SoonCard(tab: SubjectTab, onBack: () -> Unit) {
    val shape = Continuous(22.dp)
    Column(Modifier.fillMaxSize().sticker(22.dp, hex("0b1a22")).background(GK_FILL, shape).border(2.dp, GK_EDGE, shape).padding(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("COMING SOON", style = mono(11f, GK_ACCENT).copy(letterSpacing = 1.2.sp), modifier = Modifier.graphicsLayer { rotationZ = -3f }
                .background(Theme.ink, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
            Text(tab.label, style = display(22f))
            Text("Static GK and current affairs for bank and government exams.", style = ui(13f, color = Theme.soft))
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        FilledButton(onBack, Modifier.fillMaxWidth(), Theme.ink, Theme.text, Theme.line, 12.dp, 44.dp, font = ui(14f, Bold)) {
            SymbolIcon(Sym.bolt, 14f, Theme.text)
            Text("Play Aptitude meanwhile", style = ui(14f, Bold, Theme.text))
        }
    }
}

// MARK: Tiles

// "You vs ?" shows what a friend duel is before reading any text.
@Composable
fun VersusBadge(name: String, size: Float = 42f) {
    Row(horizontalArrangement = Arrangement.spacedBy((-size * 0.2f).dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.border(3.dp, Theme.surface, CircleShape)) { Avatar(name, size) }
        Text("VS", style = display(size * 0.26f, Theme.ink), softWrap = false, modifier = Modifier.zIndex(1f).graphicsLayer { rotationZ = -6f }
            .background(Theme.orange, RoundedCornerShape(6.dp)).border(2.5.dp, Theme.surface, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 2.dp))
        Box(Modifier.size(size.dp).background(Theme.orangeTint, CircleShape).drawBehind {
            val w = 2.dp.toPx()
            drawCircle(Theme.orange.copy(alpha = 0.7f), this.size.minDimension / 2 - w / 2, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
        }, contentAlignment = Alignment.Center) { Text("?", style = display(size * 0.38f, Theme.orange)) }
    }
}

// A live duel with a friend: tapping opens the room and its link.
@Composable
fun FriendTile(me: Me, busy: HomeAction?, modifier: Modifier = Modifier, onStart: () -> Unit) {
    val shape = Continuous(20.dp)
    CardPress(onStart, modifier, 20.dp, hex("4a2612"), enabled = busy == null) {
        Column(
            Modifier.fillMaxSize().clip(shape).background(Theme.surface)
                .background(Brush.radialGradient(listOf(Theme.orange.copy(alpha = 0.2f), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 180f * LocalDensityValue()))
                .border(2.dp, Theme.orange.copy(alpha = 0.35f), shape).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                VersusBadge(me.name, 32f)
                Spacer(Modifier.weight(1f))
                LiveTag()
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Duel a friend", style = display(15f), maxLines = 1)
                Text("Send a link, race live", style = ui(12f, color = Theme.muted))
            }
        }
    }
}

@Composable
private fun LocalDensityValue() = androidx.compose.ui.platform.LocalDensity.current.density

// A pulsing dot before the label.
@Composable
private fun LiveTag() {
    val a by rememberInfiniteTransition(label = "live").animateFloat(1f, 0.35f, infiniteRepeatable(easeOut(0.75), RepeatMode.Reverse), label = "pulse")
    Row(Modifier.graphicsLayer { rotationZ = 3f }.border(1.dp, Theme.orange.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).graphicsLayer { alpha = a }.background(Theme.orange, CircleShape))
        Text("LIVE", style = mono(10f, Theme.orange).copy(letterSpacing = 1.sp))
    }
}

// Company logos come from the website (Links.SITE/logos/<slug>.png), not
// the app, so one can be taken down without a new build. Loaded once per
// launch; a failed load is tried again next time it's shown.
object CompanyLogos {
    private val images = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()

    fun cached(slug: String) = images[slug]

    suspend fun load(slug: String): androidx.compose.ui.graphics.ImageBitmap? = images[slug] ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val c = java.net.URL("${com.apticks.app.domain.Links.SITE}/logos/$slug.png").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            try {
                if (c.responseCode != 200) null
                else c.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap()
            } finally { c.disconnect() }
        }.getOrNull()?.also { images[slug] = it }
    }
}

// A company's logo on white (a circle, or a tile 1.75× as wide), or until
// it loads, its initials on its brand colour: "TCS", "HCL", "TM", "I".
@Composable
fun CompanyMark(company: Company, size: Float = 36f, wide: Boolean = false) {
    val logo by androidx.compose.runtime.produceState(CompanyLogos.cached(company.slug), company.slug) { if (value == null) value = CompanyLogos.load(company.slug) }
    val img = logo
    if (img != null) {
        val shape = if (wide) RoundedCornerShape((size * 0.28f).dp) else CircleShape
        Box(Modifier.size(if (wide) (size * 1.75f).dp else size.dp, size.dp).background(Color.White, shape)
            .padding(horizontal = (size * if (wide) 0.18f else 0.15f).dp, vertical = (size * if (wide) 0.22f else 0.15f).dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(img, null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        return
    }
    val words = company.name.split(" ")
    val first = words.first()
    val initials = if (first.length <= 4 && first == first.uppercase()) first else words.take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("")
    Box(Modifier.size(size.dp).background(hex(company.hex), CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, style = ui(size * if (initials.length > 2) 0.28f else 0.36f, Heavy, Color.White))
    }
}

// Your test's company first, then the rest in their usual order.
fun companiesFor(test: String?): List<Company> {
    val mine = company(test) ?: return COMPANIES
    return listOf(mine) + COMPANIES.filter { it != mine }
}

// Company practice: opens the list of companies.
@Composable
fun CompanyTile(test: String?, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val shape = Continuous(20.dp)
    val shown = companiesFor(test).take(3)
    CardPress(onOpen, modifier, 20.dp, Theme.violetStrong) {
        Column(
            Modifier.fillMaxSize().clip(shape).background(Theme.surface)
                .background(Brush.radialGradient(listOf(Theme.violet.copy(alpha = 0.18f), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 180f * LocalDensityValue()))
                .border(2.dp, Theme.violet.copy(alpha = 0.35f), shape).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                shown.forEachIndexed { i, c ->
                    Box(Modifier.zIndex((3 - i).toFloat()).border(2.5.dp, Theme.surface, CircleShape)) { CompanyMark(c, 32f) }
                }
                Box(Modifier.height(32.dp).background(Theme.violetTint, CircleShape).border(2.5.dp, Theme.surface, CircleShape).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text("+${COMPANIES.size - shown.size}", style = mono(11f, Theme.violetSoft))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Company prep", style = display(15f), maxLines = 1)
                Text(company(test)?.let { "Your test: ${it.name}" } ?: "Only their tests' topics", style = ui(12f, color = Theme.muted))
            }
        }
    }
}

// Every company, two to a row. Tapping one starts its duel.
@Composable
fun CompanySheetContent(test: String?, onPick: (Company) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Company prep", style = display(20f))
            Text("A rated duel using only the topics on that company's aptitude test.", style = ui(14f, color = Theme.muted))
        }
        companiesFor(test).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    val mine = c.name == test
                    Column(
                        Modifier.weight(1f).card(16, Theme.raised, if (mine) Theme.violet else Theme.line, if (mine) 2.dp else 1.dp).plainPress { onPick(c) }.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            CompanyMark(c, wide = true)
                            Spacer(Modifier.weight(1f))
                            if (mine) Chip("Your test", Theme.violet, Theme.violetTint, 10f)
                        }
                        Text(c.name, style = ui(15f, Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.blurb, style = ui(12f, color = Theme.muted), maxLines = 2, minLines = 2)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Not affiliated with these companies. Logos belong to their owners.", style = ui(11f, color = Theme.muted),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
