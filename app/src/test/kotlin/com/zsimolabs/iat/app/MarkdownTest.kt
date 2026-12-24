package com.zsimolabs.iat.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownTest {
    @Test
    fun `plain words, italics and a link`() {
        assertEquals(
            listOf(
                Piece.Plain("See the "), Piece.Link("site", "https://example.org/a"), Piece.Plain(", "),
                Piece.Italic("Group Dynamics, 6"), Piece.Plain("(1)."),
            ),
            pieces("See the [site](https://example.org/a), *Group Dynamics, 6*(1)."),
        )
    }

    @Test
    fun `a text of a test file gets its line breaks and its links`() {
        assertEquals(
            "More:\n[https://example.org/x](https://example.org/x)",
            markdownOf("More:<br>https://example.org/x"),
        )
    }

    @Test
    fun `every text of the app reads as pieces, and every link is to https`() {
        for (strings in listOf(Strings.english, Strings.italian)) {
            val texts = strings.about + strings.howItWorks + Strings.references +
                listOf(strings.moreInfo, strings.openSource, strings.feedback)
            for (text in texts) {
                val pieces = pieces(text)
                assertTrue(pieces.isNotEmpty())
                for (piece in pieces) if (piece is Piece.Link) assertTrue(piece.address.startsWith("https://"), piece.address)
            }
        }
    }

    @Test
    fun `the places of a text are filled`() {
        assertEquals("3 of 120 responses", Strings.fill("{fast} of {total} responses", "fast" to "3", "total" to "120"))
        for (strings in listOf(Strings.english, Strings.italian)) {
            assertTrue("{pairing}" in strings.pairingFirst)
            assertTrue("{name}" in strings.reliabilityRow && "{sessions}" in strings.reliabilityRow)
            for (place in listOf("{fast}", "{total}", "{limit}")) assertTrue(place in strings.fastResponses)
            for (place in listOf("{score}", "{from}", "{to}")) assertTrue(place in strings.scaleDescription)
        }
    }
}
