package com.zsimolabs.iat.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.zsimolabs.iat.core.TestDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/** A page of the researcher's: a bar, and under it one column that scrolls and makes room for the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormPage(
    title: String,
    scroll: ScrollState,
    navigation: @Composable () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(title, maxLines = 1) }, navigationIcon = navigation, actions = { actions() }) },
    ) { inner ->
        Box(
            Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding().verticalScroll(scroll).testTag("form"),
            Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(vertical = 8.dp), content = content)
        }
    }
}

/**
 * A text of the test. Every change is handed over as it is typed. In a field
 * that is not of several [lines] a long text still wraps, and Return ends
 * the editing. [plain] is for what is not a sentence, such as an identifier.
 */
@Composable
fun EditorField(
    title: String,
    tag: String,
    value: String,
    lines: Boolean = false,
    least: Int = 1,
    plain: Boolean = false,
    onLeave: () -> Unit = {},
    onEdit: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    // On the edge of the field a caption has room for one line. With a large
    // text it may need two, and goes above the field.
    val above = LocalDensity.current.fontScale > 1.3f
    if (above) {
        Text(
            title, Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp).clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
    }
    OutlinedTextField(
        value = value,
        onValueChange = { typed ->
            val text = if (lines) typed else typed.filterNot { it == '\n' || it == '\r' }
            // A Return on its own changes nothing: an identifier left with it still follows the name.
            if (text != value) onEdit(text)
            if (text != typed) focus.clearFocus()
        },
        label = if (above) null else ({ Text(title) }),
        minLines = least,
        maxLines = if (lines) 12 else 4,
        keyboardOptions = KeyboardOptions(
            capitalization = if (plain) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            autoCorrectEnabled = if (plain) false else null,
            imeAction = if (lines) ImeAction.Default else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp).testTag(tag)
            .semantics { if (above) contentDescription = title }
            .onFocusChanged {
                if (focused && !it.isFocused) onLeave()
                focused = it.isFocused
            },
    )
}

/** A list typed one item on each line. The box keeps the text as it is typed, so that an empty line is not lost. */
@Composable
fun ListField(title: String, tag: String, items: List<String>, least: Int, onEdit: (String) -> Unit) {
    var text by remember { mutableStateOf(items.joinToString("\n")) }
    EditorField(title, tag, text, lines = true, least = least, plain = true) {
        text = it
        onEdit(it)
    }
}

/** A row that opens a page. */
@Composable
fun LinkRow(title: String, tag: String, detail: String? = null, start: (@Composable () -> Unit)? = null, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 24.dp, vertical = 8.dp).testTag(tag).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        start?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A row that does something. */
@Composable
fun ActionRow(title: String, tag: String, icon: ImageVector? = null, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    val colour = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = colour)
        Text(title, color = colour, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A row that offers a choice in a menu, with what is chosen under its name. */
@Composable
fun <T> MenuRow(title: String, tag: String, chosen: T, options: List<Pair<T, String>>, onChoose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.DropdownList) { open = true }
                .padding(horizontal = 24.dp, vertical = 8.dp).testTag(tag).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text(options.firstOrNull { it.first == chosen }?.second.orEmpty(), style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, offset = DpOffset(24.dp, 0.dp)) {
            for ((value, name) in options) {
                DropdownMenuItem(
                    text = { Text(name) },
                    trailingIcon = { if (value == chosen) Icon(Icons.Filled.Check, contentDescription = null) },
                    onClick = {
                        open = false
                        onChoose(value)
                    },
                )
            }
        }
    }
}

/** Something still to put right: a sign as well as a colour, and always a sentence. */
@Composable
fun WarningRow(text: String, tag: String) = SignRow(text, tag, Icons.Filled.Warning, LocalTokens.current.warning)

/** Nothing is left to put right. */
@Composable
fun ReadyRow(text: String, tag: String) = SignRow(text, tag, Icons.Filled.CheckCircle, LocalTokens.current.positive)

@Composable
private fun SignRow(text: String, tag: String, icon: ImageVector, colour: Tokens.Pair) {
    // On a dark screen the page is dark, whichever way the device was asked for it.
    val dark = MaterialTheme.colorScheme.surface == Color(LocalTokens.current.page.dark)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag(tag).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color(colour.of(dark)))
        Text(text)
    }
}

/** Something takes a moment. */
@Composable
fun BusyRow(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A picture of a test, whole, on the page it is shown on in a session. It is decoded away from the main thread. */
@Composable
fun TestPicture(picture: TestDefinition.Picture?, side: Dp, description: String?, modifier: Modifier = Modifier) {
    val pixels = ceil(side.value * LocalDensity.current.density).toInt()
    val image by produceState<ImageBitmap?>(null, picture?.data, pixels) {
        value = withContext(Dispatchers.Default) { picture?.bytes?.let { PictureDecoder.bitmap(it, pixels)?.asImageBitmap() } }
    }
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color(LocalTokens.current.instrumentPage)), Alignment.Center) {
        image?.let { Image(it, description, Modifier.size(side), contentScale = ContentScale.Fit) }
    }
}
