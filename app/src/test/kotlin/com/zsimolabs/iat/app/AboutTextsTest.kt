package com.zsimolabs.iat.app

import kotlin.test.Test
import kotlin.test.assertEquals

/** The end of the about page: the same sentences, in the same order, in every app of the project. */
class AboutTextsTest {
    private val repository = "https://github.com/Open-Tests-Project/iat-android"

    private fun links(text: String) = pieces(text).filterIsInstance<Piece.Link>().map { it.address }

    @Test
    fun `it links the source, where to report a problem, an address to write to, and the project`() {
        for (strings in listOf(Strings.english, Strings.italian)) {
            assertEquals(listOf(repository), links(strings.openSource))
            assertEquals(listOf("$repository/issues", "$repository/pulls"), links(strings.feedback))
            // For someone who does not use GitHub: the one address that is not a page.
            assertEquals(listOf("mailto:zsimolabs@gmail.com"), links(strings.contact))
            assertEquals(listOf("https://github.com/Open-Tests-Project"), links(strings.partOfProject))
        }
    }

    @Test
    fun `a reader sees the address itself, not a word that hides it`() {
        for (strings in listOf(Strings.english, Strings.italian)) {
            assertEquals(listOf("zsimolabs@gmail.com"), pieces(strings.contact).filterIsInstance<Piece.Link>().map { it.text })
        }
    }
}
