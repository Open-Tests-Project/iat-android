package com.zsimolabs.iat.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TokensTest {
    /** The file the app carries, a copy of the shared repository's. */
    private val file = File("src/main/assets/design/open-tests.tokens.json").readText()

    @Test
    fun `every name the app reads is in the file it carries`() {
        // Reading the file gives every value the app uses, or stops at the first that is missing.
        val tokens = Tokens(file)
        assertEquals(0xFF, tokens.instrumentInk ushr 24, "the ink is opaque")
        assertEquals(1.6f, tokens.tabletScale)
    }

    @Test
    fun `a colour is read with its alpha`() {
        val tokens = Tokens(file)
        assertEquals(0xFFFFFFFF.toInt(), tokens.colour("instrument.page"))
        // Half strength: alpha 0.5 is 128 of 255.
        assertEquals(0x80, tokens.colour("instrument.line") ushr 24)
    }

    @Test
    fun `the app's own colour is the IAT's, not another project's`() {
        val tokens = Tokens(file)
        assertEquals(tokens.colour("project.iat.accent.light"), tokens.accent.light)
        assertEquals(tokens.colour("project.iat.accent.dark"), tokens.accent.dark)
    }

    @Test
    fun `a name that is not there says so`() {
        val problem = assertFailsWith<IllegalStateException> { Tokens(file).colour("interface.accent.light") }
        assertEquals("the tokens file has no “interface.accent.light”", problem.message)
    }

    @Test
    fun `the icon is drawn in the colours the tokens give it`() {
        // Resources cannot read the tokens file, so the drawing has the values written in it.
        val tokens = Tokens(file)
        val drawing = File("src/main/res/drawable/ic_launcher_background.xml").readText()
        val written = Regex("""fillColor="#([0-9a-fA-F]{6})"""").findAll(drawing).map { it.groupValues[1].lowercase() }.toList()
        fun hex(name: String) = "%06x".format(tokens.colour(name) and 0xFFFFFF)
        assertEquals(listOf(hex("project.iat.icon.band"), "ffffff", hex("project.iat.icon.field")), written)
    }
}
