package com.zsimolabs.iat.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.testTag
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
 * the project's picture beside it and a link to the project on its name. The same words in the same place in
 * every app of the project: at the end of the about page, and nowhere a
 * participant is on the way to a test.
 */
@Composable
fun ProjectLine(strings: Strings, modifier: Modifier = Modifier) {
    val tokens = LocalTokens.current
    val shape = RoundedCornerShape(percent = 22)
    Row(
        modifier.testTag("projectLine"),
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
        // The project's name is a link to its page.
        Text(
            annotated(strings.partOfProject, MaterialTheme.colorScheme.primary),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
