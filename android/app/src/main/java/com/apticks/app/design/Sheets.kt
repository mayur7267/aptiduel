package com.apticks.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// iOS's own controls in dark mode (sheets, inset grouped lists, search
// bars), drawn with Apple's dark system colours, for the screens where the
// iOS app uses them as they come.
object IOS {
    val groupedRow = hex("1c1c1e") // secondarySystemGroupedBackground
    val separator = Color(0xA6545458)
    val fill = Color(0x3D767680) // tertiarySystemFill
    val secondary = Color(0x99EBEBF5) // secondaryLabel
    val placeholder = Color(0x4DEBEBF5)
    val sheet = hex("1c1c1e")
}

// A sheet at the large detent: slides up over the screen with rounded top corners.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IosSheet(onDismiss: () -> Unit, background: Color = Theme.ink, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = background,
        dragHandle = null,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
        scrimColor = Color.Black.copy(alpha = 0.4f),
        // The keyboard pushes the sheet's content up, as on iOS.
        contentWindowInsets = { WindowInsets.ime },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f).statusBarsPadding(), content = content)
    }
}

// A sheet that fits its content (presentationDetents([.height(h)]) with the
// drag indicator, a custom background and 28pt corners), or opens half
// way (.medium) and drags up to the top (.large).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitSheet(onDismiss: () -> Unit, background: Color = Theme.surface, corner: Float = 28f, medium: Boolean = false, large: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = !medium)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = background,
        dragHandle = {
            // iOS's grabber: 36 × 5, a little below the top edge.
            Box(Modifier.padding(top = 5.dp, bottom = 0.dp).size(36.dp, 5.dp).background(Color(0x66EBEBF5), androidx.compose.foundation.shape.CircleShape))
        },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = corner.dp, topEnd = corner.dp),
        scrimColor = Color.Black.copy(alpha = 0.4f),
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        // .large: the sheet reaches nearly to the top, whatever its content.
        Column(Modifier.fillMaxWidth().then(if (large) Modifier.fillMaxHeight(0.94f) else Modifier), content = content)
    }
}

// The inline navigation bar of a sheet: a centred title, Cancel and Done.
@Composable
fun SheetBar(title: String, leading: Pair<String, () -> Unit>? = null, trailing: Triple<String, () -> Unit, Boolean>? = null) {
    Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp)) {
        leading?.let { (label, action) ->
            Text(label, style = ui(17f, color = Theme.lime), modifier = Modifier.align(Alignment.CenterStart).plainPress(onClick = action))
        }
        Text(title, style = ui(17f, Semibold), modifier = Modifier.align(Alignment.Center))
        trailing?.let { (label, action, enabled) ->
            Text(label, style = ui(17f, Semibold, if (enabled) Theme.lime else IOS.secondary.copy(alpha = 0.3f)),
                modifier = Modifier.align(Alignment.CenterEnd).plainPress(enabled, action))
        }
    }
}

// .searchable: the rounded search field under the title.
@Composable
fun SearchBar(query: String, onChange: (String) -> Unit, prompt: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).height(36.dp).background(IOS.fill, rounded(10)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Search, null, tint = IOS.secondary, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(prompt, style = ui(17f, color = IOS.secondary), maxLines = 1)
            BasicTextField(query, onChange, singleLine = true, textStyle = ui(17f), cursorBrush = SolidColor(Theme.lime),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth())
        }
    }
}

// An inset grouped section: rows on a rounded card, hairlines between them.
@Composable
fun GroupedSection(modifier: Modifier = Modifier, footer: String? = null, rows: List<@Composable RowScope.() -> Unit>, onTap: List<(() -> Unit)?> = emptyList()) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().background(IOS.groupedRow, rounded(10))) {
            rows.forEachIndexed { i, row ->
                val tap = onTap.getOrNull(i)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).then(if (tap != null) Modifier.plainPress(onClick = tap) else Modifier).padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, content = row,
                )
                if (i < rows.size - 1) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(IOS.separator))
            }
        }
        footer?.let { Text(it, style = ui(13f, color = IOS.secondary), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp)) }
    }
}

// A form text field in a grouped row.
@Composable
fun FormField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, words: Boolean = false, style: TextStyle = ui(17f)) {
    Box(modifier) {
        if (value.isEmpty()) Text(placeholder, style = style.copy(color = IOS.placeholder))
        BasicTextField(value, onChange, singleLine = true, textStyle = style, cursorBrush = SolidColor(Theme.lime),
            keyboardOptions = KeyboardOptions(capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.None, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun SpacerH(h: Float) = Spacer(Modifier.height(h.dp))

@Suppress("unused") private val centered = TextAlign.Center

// Picker(...).pickerStyle(.segmented), dark: a grey track with a lighter
// thumb that slides to the chosen segment.
@Composable
fun <T> IosSegmented(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val x by androidx.compose.animation.core.animateFloatAsState(index.toFloat(), swiftSpring(0.3, 0.9), label = "segment")
    val haptics = rememberHaptics()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth().height(32.dp).background(IOS.fill, rounded(9)).padding(2.dp)) {
        val w = maxWidth / options.size
        Box(Modifier.padding(start = w * x).size(w, 28.dp).segmentShadow().background(Color(0xFF636366), rounded(7)))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (value, label) ->
                Box(Modifier.weight(1f).fillMaxHeight().tap { if (value != selected) { haptics.selection(); onSelect(value) } }, contentAlignment = Alignment.Center) {
                    Text(label, style = ui(13f, if (i == index) Semibold else Medium), maxLines = 1)
                }
            }
        }
    }
}

private fun Modifier.segmentShadow() = this.then(Modifier.shadow(3.dp, rounded(7), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f)))

// iOS's switch (Toggle): a 51 × 31 track, a white thumb that slides over,
// the tint filling in behind it.
@Composable
fun IosToggle(on: Boolean, onChange: (Boolean) -> Unit, tint: Color = Theme.lime) {
    val k by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, swiftSpring(0.3, 0.8), label = "toggle")
    val haptics = rememberHaptics()
    Box(Modifier.size(51.dp, 31.dp).background(androidx.compose.ui.graphics.lerp(Color(0x29787880), tint, k), androidx.compose.foundation.shape.CircleShape)
        .tap { haptics.selection(); onChange(!on) }.padding(2.dp)) {
        Box(Modifier.padding(start = (20 * k).dp).size(27.dp).shadow(2.dp, androidx.compose.foundation.shape.CircleShape).background(Color.White, androidx.compose.foundation.shape.CircleShape))
    }
}
