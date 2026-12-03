package com.apticks.app.duel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.apticks.app.design.Continuous
import com.apticks.app.design.FilledButton
import com.apticks.app.design.FitText
import com.apticks.app.design.Mark
import com.apticks.app.design.Semibold
import com.apticks.app.design.Sym
import com.apticks.app.design.SymbolIcon
import com.apticks.app.design.Theme
import com.apticks.app.design.copyToClipboard
import com.apticks.app.design.display
import com.apticks.app.design.mono
import com.apticks.app.design.ui
import com.apticks.app.domain.Links
import com.apticks.app.domain.StoryData
import com.apticks.app.tiko.Tiko
import com.apticks.app.tiko.TikoMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

// A 9:16 picture of your result for an Instagram Story or WhatsApp Status
// (StoryPicture.swift). It's made as soon as the result opens, so the share
// sheet comes up on the first tap. Nobody can tap a Story picture, so the
// address is printed big, and your link is copied for Instagram's Link sticker.
@Composable
fun StoryButton(data: StoryData, modifier: Modifier = Modifier, onShare: () -> Unit) {
    val context = LocalContext.current
    var file by remember(data) { mutableStateOf<File?>(null) }
    val layer = rememberGraphicsLayer()
    // Drawn once, off screen, at 3x: 1080 × 1920.
    Box(Modifier.size(0.dp).wrapContentSize(unbounded = true, align = Alignment.TopStart)) {
        CompositionLocalProvider(LocalDensity provides Density(3f, 1f)) {
            Box(Modifier.requiredSize(360.dp, 640.dp).drawWithContent { layer.record { this@drawWithContent.drawContent() } }) { StoryCanvas(data) }
        }
    }
    LaunchedEffect(data) {
        delay(600) // let Tiko and the fonts draw first
        val bmp = layer.toImageBitmap().asAndroidBitmap()
        file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shares").apply { mkdirs() }
            File(dir, "apticks-story.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }
    FilledButton({
        val f = file ?: return@FilledButton
        copyToClipboard(context, Links.STORY)
        onShare()
        val uri = FileProvider.getUriForFile(context, "com.apticks.app.files", f)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "My Apticks score"))
    }, modifier.graphicsLayer { alpha = if (file == null) 0.6f else 1f }, Theme.surface, Theme.text, Theme.line, height = 56.dp) {
        SymbolIcon(Sym.photo, 15f, Theme.violet)
        Text("Story picture", style = ui(15f, Semibold), maxLines = 1, softWrap = false)
    }
}

// The picture itself, laid out in points on a 360 × 640 canvas. Instagram
// covers about the top and bottom 83 points with its own bars, so
// everything sits between.
@Composable
fun StoryCanvas(data: StoryData) {
    val cardX = 26.7f
    val cardY = 143.3f
    val cardW = 306.6f
    val cardH = 293.3f
    val x = cardX + 21.3f
    Box(Modifier.requiredSize(360.dp, 640.dp).background(Theme.ink)) {
        // The website's dark grid.
        Canvas(Modifier.requiredSize(360.dp, 640.dp)) {
            val step = 30.dp.toPx()
            val w = 0.7f.dp.toPx()
            var gx = step
            while (gx < size.width) { drawLine(Theme.surface, Offset(gx, 0f), Offset(gx, size.height), w); gx += step }
            var gy = step
            while (gy < size.height) { drawLine(Theme.surface, Offset(0f, gy), Offset(size.width, gy), w); gy += step }
        }
        Row(Modifier.offset(32.dp, 87.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Mark(35f)
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = Theme.text)) { append("Ap") }
                withStyle(SpanStyle(color = Theme.lime)) { append("ticks") }
            }, style = display(24f))
        }
        // Raised like a sticker.
        Box(Modifier.offset((cardX + 5.3f).dp, (cardY + 5.3f).dp).size(cardW.dp, cardH.dp).background(Theme.limePop, Continuous(20.dp)))
        Box(Modifier.offset(cardX.dp, cardY.dp).size(cardW.dp, cardH.dp).background(Theme.lime, Continuous(20.dp)))
        Box(Modifier.offset(x.dp, (cardY + 14).dp).graphicsLayer { rotationZ = -3f; transformOrigin = TransformOrigin(0f, 0.5f) }
            .height(21.3f.dp).background(Theme.ink, RoundedCornerShape(4.dp)).padding(horizontal = 7.3f.dp), contentAlignment = Alignment.Center) {
            Text(data.chip, style = mono(11.3f, Theme.lime))
        }
        FitText(data.headline, display(30.7f, Theme.ink), Modifier.offset(x.dp, (cardY + 44).dp).width((cardW - 42.7f).dp), minScale = 0.5f)
        Text("${data.correct}/5", style = display(90f, Theme.ink), modifier = Modifier.offset((cardX + 18.7f).dp, (cardY + 70).dp))
        Text("${data.time} · ${data.score} pts", style = mono(16.7f, Theme.limeInk), modifier = Modifier.offset(x.dp, (cardY + 174).dp))
        Row(Modifier.offset(x.dp, (cardY + 206).dp), horizontalArrangement = Arrangement.spacedBy(7.3f.dp)) {
            data.grid.take(5).forEach { ok ->
                Box(Modifier.size(38.7f.dp).background(if (ok) Theme.ink else Theme.red, Continuous(8.7f.dp)), contentAlignment = Alignment.Center) {
                    SymbolIcon(if (ok) Sym.check else Sym.xmark, 17f, if (ok) Theme.lime else Theme.ink)
                }
            }
        }
        data.extra?.let { FitText(it, ui(15.3f, Semibold, Theme.ink), Modifier.offset(x.dp, (cardY + 259).dp).width((cardW - 42.7f - 76.7f).dp), minScale = 0.6f) }
        // Tiko, cheering on the card's corner.
        Box(Modifier.offset((360 - 122).dp, (cardY + cardH - 78).dp).zIndex(1f)) { Tiko(TikoMood.Cheer, 96f, still = true, interactive = false) }
        // The ask, and where to go.
        Column(Modifier.offset(y = 452.dp).width(360.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) { FitText("Can you beat me?", display(30.7f), minScale = 0.6f) }
            Box(Modifier.padding(top = 0.7f.dp).height(41.3f.dp).border(2.dp, Theme.lime, CircleShape).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text("playapticks.in", style = display(25.3f, Theme.lime))
            }
            Text("5 placement-style questions · 3 minutes · free", style = ui(12.7f, Semibold, Theme.muted), modifier = Modifier.padding(top = 8.dp))
        }
    }
}
