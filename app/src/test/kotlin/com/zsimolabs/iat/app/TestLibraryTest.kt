package com.zsimolabs.iat.app

import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.StudyFile
import com.zsimolabs.iat.core.StudySettings
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestFile
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TestLibraryTest {
    private val folder: File = Files.createTempDirectory("iat-tests").toFile()
    private val strings = Strings.of("en")
    private fun library(canShow: (ByteArray) -> Boolean = { true }) = TestLibrary(folder, canShow)
    private fun example(name: String) = File("../iatcore/src/test/resources/examples/$name.json").readBytes()

    @Test
    fun `an imported test is given like the others, and the choice of it lasts`() {
        val library = library()
        val preferences = Preferences()
        val model = AppModel(preferences, listOf("en"), library.definitions)
        val done = assertIs<ImportOutcome.Imported>(ImportOutcome.of(library, strings) { example("coffee-tea") })
        model.setImported(library.definitions)
        model.select(done.test.id)
        assertEquals(4, model.tests.size)
        assertEquals("example-coffee-tea", model.definition.id)

        // The app is started again.
        val again = AppModel(preferences, listOf("en"), library().definitions)
        assertEquals("example-coffee-tea", again.definition.id)

        // The file is kept as it came, and its fingerprint is that of the bytes.
        assertContentEquals(example("coffee-tea"), library.fileBytes("example-coffee-tea"))
        assertEquals(TestFile.sha256(example("coffee-tea")), library.sha256("example-coffee-tea"))
        assertNull(library.sha256("gender-career"), "a test that comes with the app has no file of the researcher's")
    }

    @Test
    fun `removing the selected test brings the default one back`() {
        val library = library()
        library.add(example("coffee-tea"))
        val model = AppModel(Preferences(), listOf("en"), library.definitions)
        model.select("example-coffee-tea")
        library.remove("example-coffee-tea")
        model.setImported(library.definitions)
        assertEquals("gender-career", model.definition.id)
        assertEquals(3, model.tests.size)
        assertFailsWith<IOException> { library.fileBytes("example-coffee-tea") }
    }

    @Test
    fun `a study file waits for a yes, and what it does not say stays`() {
        val done = assertIs<ImportOutcome.Study>(ImportOutcome.of(library(), strings) { example("coffee-tea-study") })
        val words = summary(done.settings, done.test.definition, "en", strings)
        assertTrue("Show the score to the participant: No" in words, words)
        assertTrue("First pairing: Coffee + Good first" in words, words)

        val research = ResearchModel(Preferences(), File(folder, "Sessions"))
        research.showsScoreToParticipant = true
        research.apply(StudySettings(pairingOrder = PairingOrder.REFERENCE_LAST))
        assertTrue(research.isEnabled)
        assertTrue(research.showsScoreToParticipant, "the study did not speak of it")
        research.apply(done.settings)
        assertEquals(false, research.showsScoreToParticipant)
        assertEquals(PairingOrder.REFERENCE_FIRST, research.chosenPairingOrder)

        // A study may leave the order to the participant code.
        val byCode = StudySettings(pairingOrder = PairingOrder.BY_PARTICIPANT)
        assertEquals(
            "Research mode: Yes\nFirst pairing: From the participant code",
            summary(byCode, done.test.definition, "en", strings),
        )
        research.apply(byCode)
        assertEquals(PairingOrder.BY_PARTICIPANT, research.chosenPairingOrder)
    }

    @Test
    fun `a study written here is read again with its settings`() {
        val settings = StudySettings(showScoreToParticipant = true, pairingOrder = PairingOrder.REFERENCE_LAST)
        val file = StudyFile.of(TestFile.read(example("coffee-tea")).definition, settings).fileBytes()
        val read = TestFile.read(file)
        assertEquals(settings, read.study)
        assertEquals(TestFile.read(example("coffee-tea")).definition, read.definition)

        val byCode = StudyFile.of(read.definition, StudySettings(pairingOrder = PairingOrder.BY_PARTICIPANT)).fileBytes()
        assertTrue("\"pairingOrder\": \"byParticipant\"" in byCode.decodeToString())
        assertEquals(PairingOrder.BY_PARTICIPANT, TestFile.read(byCode).study?.pairingOrder)
    }

    @Test
    fun `a file that cannot be used changes nothing and says why`() {
        val library = library()
        val reserved = assertIs<ImportOutcome.Rejected>(
            ImportOutcome.of(library, strings) { TestDefinition.bundledBytes("gender-career") },
        )
        assertTrue("belongs to a test that comes with the app" in reserved.reasons.single())
        val large = assertIs<ImportOutcome.Rejected>(ImportOutcome.of(library, strings) { throw TestFile.tooLarge(20_971_520) })
        assertEquals("The file is too large (20480 KB). A test file may be up to 10 MB.", large.reasons.single())
        val gone = assertIs<ImportOutcome.Rejected>(ImportOutcome.of(library, strings) { throw IOException() })
        assertEquals(listOf(strings.cannotRead), gone.reasons)
        assertTrue(library.imported.isEmpty())
    }

    @Test
    fun `a picture the device cannot draw refuses the file`() {
        val done = assertIs<ImportOutcome.Rejected>(ImportOutcome.of(library { false }, strings) { example("shapes-pictures") })
        assertEquals(10, done.reasons.size)
        assertTrue(done.reasons.all { "cannot be shown on this device" in it })
    }

    @Test
    fun `a long list of reasons ends with how many are left`() {
        assertEquals("• a\n• b\n…and 1 more.", summary(listOf("a", "b", "c"), strings, limit = 2))
        assertEquals("• a\n• b", summary(listOf("a", "b"), strings, limit = 2))
    }

    @Test
    fun `a file to share takes the place of the one before`() {
        val shared = File(folder, "exports")
        writeToShare(shared, "one.json", byteArrayOf(1))
        writeToShare(shared, "two.json", byteArrayOf(2))
        assertEquals(listOf("two.json"), shared.list()!!.toList())
        // What the app's start does: nothing written to share is left.
        emptyShareFolder(shared)
        assertEquals(emptyList(), shared.list()!!.toList())
        emptyShareFolder(File(folder, "never made"))
    }
}
