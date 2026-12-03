package com.apticks.app.design

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apticks.app.domain.Links
import com.apticks.app.domain.ShareChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun copyToClipboard(context: Context, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Apticks", text))
}

// The system share sheet (ShareLink).
fun shareText(context: Context, text: String) {
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}

// wa.me with the message: WhatsApp, or the browser if it isn't installed.
fun openWhatsApp(context: Context, text: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(text)))) }
}

// WhatsApp first, because that is where college groups live (SharePanel.swift).
// `quiet` is the compact card version; `link` is the address when it isn't a
// challenge's; `copyText` copies and shares the whole message; `beside`
// sits next to the WhatsApp button (the Story picture button).
@Composable
fun SharePanel(
    code: String,
    text: String,
    quiet: Boolean = false,
    link: String? = null,
    label: String = "Challenge on WhatsApp",
    copyText: Boolean = false,
    onShare: ((ShareChannel) -> Unit)? = null,
    beside: (@Composable RowScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val url = link ?: Links.challenge(code)
    fun copy() {
        onShare?.invoke(ShareChannel.Copy)
        copyToClipboard(context, if (copyText) text else url)
        copied = true
        scope.launch { delay(2000); copied = false }
    }
    fun whatsapp() { onShare?.invoke(ShareChannel.Whatsapp); openWhatsApp(context, text) }
    // A whole message already ends with its link, so it isn't sent twice.
    fun more() { onShare?.invoke(ShareChannel.Share); shareText(context, if (copyText) text else "$text") }

    @Composable
    fun linkField(m: Modifier) = Box(m.heightIn(min = 44.dp).card(12, Theme.ink, Theme.field).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
        Text(url.replace("https://", ""), style = ui(14f, color = Theme.soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    @Composable
    fun moreButton(border: androidx.compose.ui.graphics.Color) = Box(Modifier.size(44.dp).card(12, Theme.raised, border).plainPress { more() }, contentAlignment = Alignment.Center) {
        SymbolIcon(Sym.share, 17f, Theme.text)
    }

    if (quiet) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Your duel link", style = ui(12f, Semibold, Theme.muted))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            linkField(Modifier.weight(1f))
            Box(Modifier.widthIn(min = 44.dp).heightIn(min = 44.dp).card(12, Theme.raised, Theme.field).plainPress { copy() }.padding(horizontal = if (copied) 8.dp else 0.dp), contentAlignment = Alignment.Center) {
                if (copied) Text("Copied", style = ui(12f, Semibold)) else SymbolIcon(Sym.copy, 17f, Theme.text)
            }
            moreButton(Theme.field)
        }
        FilledButton({ whatsapp() }, Modifier.fillMaxWidth(), Theme.raised, Theme.text, Theme.field, 14.dp) {
            SymbolIcon(Sym.message, 15f, Theme.text); Text("Share on WhatsApp", style = ui(15f, Bold))
        }
    } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledButton({ whatsapp() }, Modifier.weight(1f), Theme.lime, Theme.ink, height = 56.dp, font = ui(16f, Bold)) {
                SymbolIcon(Sym.message, 16f, Theme.ink); Text(label, style = ui(16f, Bold, Theme.ink), maxLines = 1)
            }
            beside?.invoke(this)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            linkField(Modifier.weight(1f))
            FilledButton({ copy() }, fill = Theme.raised, foreground = Theme.text, border = Theme.line, radius = 12.dp, height = 44.dp) {
                SymbolIcon(Sym.copy, 15f, Theme.text); Text(if (copied) "Copied" else "Copy", style = ui(15f, Bold))
            }
            moreButton(Theme.line)
        }
    }
}
