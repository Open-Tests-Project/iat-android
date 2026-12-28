package com.zsimolabs.iat.app

import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestDraft
import com.zsimolabs.iat.core.TestFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorTest {
    private val english = EditorWords(Strings.of("en"), "en")
    private val italian = EditorWords(Strings.of("it"), "it")

    private fun EditorSession.fill(category: Int, label: String, vararg words: String) = change {
        setLabel(label, category, language)
        setWords(words.toList(), category, language)
    }

    @Test
    fun `a test is written from a blank one, and the app reads the file it gives`() {
        val session = EditorSession(TestDraft.blank(TestDraft.Kind.SINGLE_TARGET, "en"), "en")
        assertFalse(session.isChanged)
        assertFalse(session.isReady)
        session.change { setName("Tea study", "en") }
        session.fill(0, "Tea", "Assam", "Sencha", "Matcha")
        session.fill(1, "Good", "Joy", "Love")
        session.fill(2, "Bad", "Evil", "Hurt")
        assertTrue(session.isChanged)
        assertTrue(session.isReady)
        assertEquals("tea-study", TestFile.read(session.fileBytes()).id)
        assertEquals(14, session.shortTest().blocks.sumOf { it.trials })
    }

    @Test
    fun `what is still to put right is said in words`() {
        val session = EditorSession(TestDraft.blank(TestDraft.Kind.STANDARD, "en"), "en")
        session.change { setName("Drinks", "en") }
        session.fill(0, "Tea", "Assam", "Joy")
        session.fill(1, "Coffee", "Latte", "Mocha")
        session.fill(2, "Good", "Joy", "Love")
        val sentences = session.issues.map { english.issue(it, session.definition) }
        assertEquals(
            listOf("“Joy” is in both Tea and Good.", "Attribute 2 has no label.", "Attribute 2 has no words."), sentences,
        )
        // Each on the page of the categories it speaks of.
        fun on(category: Int) = EditorWords.issuesOf(category, session.issues, session.definition).size
        assertEquals(listOf(1, 0, 1, 2), (0..3).map(::on))
        assertEquals("Attributo 2 non ha un'etichetta.", italian.issue(session.issues[1], session.definition))

        // With two languages every sentence says which one it means.
        session.change { addLanguage("it") }
        assertTrue("Attribute 2 has no label. (it)" in session.issues.map { english.issue(it, session.definition) })
    }

    @Test
    fun `the language being edited follows when it is taken away`() {
        val session = EditorSession(TestDraft.copyOf(TestDefinition.bundled("flowers-insects")), "it")
        assertEquals("it", session.language)
        session.removeLanguage("it")
        assertEquals("en", session.language)
        assertEquals(listOf("en"), session.definition.languages)
    }

    @Test
    fun `categories and languages have names`() {
        val definition = TestDraft.blank(TestDraft.Kind.SINGLE_TARGET, "en").definition
        assertEquals(listOf("Target", "Attribute 1", "Attribute 2"), (0..2).map { english.role(it, definition) })
        assertEquals("Italian (it)", english.language("it"))
        assertEquals("Italiano (it)", italian.language("it"))
        assertEquals("zzz", english.language("zzz"))
    }

    @Test
    fun `every result text says the scores it is for`() {
        assertEquals(
            listOf("D ≥ 0.65", "0.35 … 0.65", "0.15 … 0.35", "−0.15 … 0.15", "−0.35 … −0.15", "−0.65 … −0.35", "D < −0.65"),
            (0..6).map { EditorWords.scoreRange(it, listOf(0.15, 0.35, 0.65)) },
        )
    }

    @Test
    fun `a name in another script takes Latin letters when the system has them`() {
        fun id(name: String) = TestDraft.blank(TestDraft.Kind.STANDARD, "en").apply { setName(name, "en") }.definition.id
        assertEquals("new-test", id("чай"))
        try {
            TestDraft.latinLetters = { it.replace("чай", "čaj") }
            assertEquals("caj", id("чай"))
        } finally {
            TestDraft.latinLetters = { it }
        }
    }

    @Test
    fun `a picture is made to fit with its proportions`() {
        assertEquals(720 to 480, PictureDecoder.fittedSize(3000, 2000, 720))
        assertEquals(480 to 720, PictureDecoder.fittedSize(2000, 3000, 720))
        assertEquals(300 to 200, PictureDecoder.fittedSize(300, 200, 720), "a small one is left as it is")
        assertEquals(720 to 1, PictureDecoder.fittedSize(5000, 2, 720))
        // Read at a half, a quarter… but never at less than what is asked.
        assertEquals(listOf(1, 1, 2, 4), listOf(700, 1439, 1440, 3000).map { PictureDecoder.sampleSize(it, 720) })
    }

    @Test
    fun `a drawing stays a PNG and a photo becomes a JPEG`() {
        val png = ByteArray(300)
        val jpeg = ByteArray(100)
        assertContentEquals(png, PictureMaker.smaller(png, jpeg, 1000))
        assertContentEquals(jpeg, PictureMaker.smaller(ByteArray(301), jpeg, 1000))
        assertContentEquals(jpeg, PictureMaker.smaller(null, jpeg, 1000))
        assertContentEquals(png, PictureMaker.smaller(png, null, 1000), "with transparency there is no JPEG")
        assertNull(PictureMaker.smaller(png, null, 299))
        assertNull(PictureMaker.smaller(null, jpeg, 99))
    }

    @Test
    fun `a picture is said by what it shows, and by its name when nobody wrote that`() {
        val file = java.io.File("../iatcore/src/test/resources/examples/shapes-pictures.json").readBytes()
        val definition = TestFile.read(file).definition
        val name = definition.pictures!!.entries.first { it.value.description?.get("en") == "A lightning bolt" }.key
        assertEquals("A lightning bolt", definition.spokenText(name, "en"))
        assertEquals("Joy", definition.spokenText("Joy", "en"))
        val bare = definition.copy(pictures = definition.pictures!!.mapValues { it.value.copy(description = null) })
        assertEquals(name, bare.spokenText(name, "en"))
    }
}
