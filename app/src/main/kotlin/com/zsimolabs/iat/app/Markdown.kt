package com.zsimolabs.iat.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/** One piece of a text of the app: plain, in italics, or a link. */
sealed interface Piece {
    data class Plain(val text: String) : Piece
    data class Italic(val text: String) : Piece
    data class Link(val text: String, val address: String) : Piece
}

/**
 * The little Markdown the app's own texts use: `*italics*` and
 * `[words](address)`. Everything else is plain text.
 */
fun pieces(markdown: String): List<Piece> {
    val found = Regex("""\[([^\]]+)]\(([^)\s]+)\)|\*([^*]+)\*""")
    val pieces = mutableListOf<Piece>()
    var at = 0
    for (match in found.findAll(markdown)) {
        if (match.range.first > at) pieces += Piece.Plain(markdown.substring(at, match.range.first))
        val italic = match.groups[3]
        pieces += if (italic != null) Piece.Italic(italic.value) else Piece.Link(match.groupValues[1], match.groupValues[2])
        at = match.range.last + 1
    }
    if (at < markdown.length) pieces += Piece.Plain(markdown.substring(at))
    return pieces
}

/**
 * A text of a test file as the app's Markdown: `<br>` is a line break and a
 * bare address is a link to itself.
 */
fun markdownOf(definitionText: String): String =
    definitionText.replace("<br>", "\n").replace(Regex("""https?://[^\s<]+""")) { "[${it.value}](${it.value})" }

/** [markdown] with its links in [link], underlined so that colour is not their only sign. */
fun annotated(markdown: String, link: Color): AnnotatedString = buildAnnotatedString {
    val styles = TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline))
    for (piece in pieces(markdown)) {
        when (piece) {
            is Piece.Plain -> append(piece.text)
            is Piece.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(piece.text) }
            is Piece.Link -> withLink(LinkAnnotation.Url(piece.address, styles)) { append(piece.text) }
        }
    }
}
