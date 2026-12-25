package com.zsimolabs.iat.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** The project's picture: its own colour above, a white band, navy below. */
object ProjectMark {
    /** The share of the height the upper band takes, as in the project's picture (391.68 of 1024). */
    const val UPPER = 0.3825f

    /** The share of the height the white band takes (110.08 of 1024). */
    const val BAND = 0.1075f
}

/**
 * The one line that says the app belongs to the Open Tests Project, with
 * the project's picture beside it. The whole line is one link to the
 * project, 48 dp tall: its name alone, in small text, is too thin to
 * touch. The same words in the same place in every app of the project: at
 * the end of the about page, and nowhere a participant is on the way to a
 * test.
 */
@Composable
fun ProjectLine(strings: Strings, modifier: Modifier = Modifier) {
    val tokens = LocalTokens.current
    val shape = RoundedCornerShape(percent = 22)
    val browser = LocalUriHandler.current
    val linkColour = MaterialTheme.colorScheme.primary
    val words = pieces(strings.partOfProject)
    val address = words.filterIsInstance<Piece.Link>().first().address
    Row(
        modifier.testTag("projectLine")
            .clickable {
                // A device with nothing that opens a page: the line then does nothing.
                try { browser.openUri(address) } catch (_: IllegalArgumentException) { }
            }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The picture says nothing the words do not: a screen reader reads the words.
        // Its lower band is almost black, so a hairline keeps its shape on a dark page.
        Canvas(Modifier.size(20.dp).clip(shape).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
            drawRect(Color(tokens.markGround))
            drawRect(Color(tokens.markHub), size = Size(size.width, size.height * ProjectMark.UPPER))
            drawRect(
                Color(tokens.markBand),
                topLeft = Offset(0f, size.height * ProjectMark.UPPER), size = Size(size.width, size.height * ProjectMark.BAND),
            )
        }
        Text(
            buildAnnotatedString {
                for (piece in words) when (piece) {
                    is Piece.Plain -> append(piece.text)
                    is Piece.Italic -> append(piece.text)
                    is Piece.Link -> withStyle(SpanStyle(color = linkColour, textDecoration = TextDecoration.Underline)) { append(piece.text) }
                }
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
