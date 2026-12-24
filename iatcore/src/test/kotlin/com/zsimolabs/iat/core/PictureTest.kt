package com.zsimolabs.iat.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.Base64
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pictures as stimuli. Which files with pictures are refused, and for what,
 * is held by the shared cases (`DefinitionCasesTest`); these tests are for
 * what the cases cannot ask of a core: the question an app answers about
 * drawing a picture, what a session shows, and what is saved.
 */
class PictureTest {
    private val example = resource("examples/shapes-pictures.json")
    private val shapes: TestDefinition = TestDefinition.load(example)
    private val outside: File = Files.createTempDirectory("iat-tests").toFile()

    @AfterTest
    fun clear() {
        outside.deleteRecursively()
    }

    private fun codes(problems: List<Problem>) = problems.map { it.code.id to it.values["picture"] }

    @Test
    fun theExampleHasTenPicturesInTwoCategories() {
        assertEquals(2, shapes.formatVersion)
        assertTrue(shapes.hasPictures)
        assertEquals(10, shapes.pictures?.size)
        assertEquals(listOf("circle", "oval", "ring", "cloud", "pill"), shapes.category("round")?.pictures)
        assertNull(shapes.category("good")?.pictures)
        for ((name, picture) in shapes.pictures.orEmpty()) {
            val bytes = assertNotNull(picture.bytes, name)
            assertEquals(TestDefinition.Picture.PNG, TestDefinition.Picture.type(bytes), name)
            assertEquals(picture, TestDefinition.Picture.of(bytes, picture.description), name)
        }
        assertTrue(!genderCareer.hasPictures)
    }

    @Test
    fun aPictureIsMadeFromAPngOrAJpegFileOnly() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertEquals(TestDefinition.Picture("image/jpeg", "/9j/4A=="), TestDefinition.Picture.of(jpeg))
        assertContentEquals(jpeg, TestDefinition.Picture.of(jpeg)?.bytes)
        assertNull(TestDefinition.Picture.of("hello".encodeToByteArray()))
        assertNull(TestDefinition.Picture.of(ByteArray(0)))
        assertNull(TestDefinition.Picture("image/png", "iVBORw0KGgo").bytes, "base64 without its padding is not read")
    }

    @Test
    fun aCategoryShowsItsWordsAndThenItsPictures() {
        val round = shapes.category("round")!!
        assertEquals(listOf("circle", "oval", "ring", "cloud", "pill"), shapes.stimuli(round, "en"))
        val mixed = round.copy(stimuli = mapOf("en" to listOf("Ball"), "it" to emptyList()))
        assertEquals(listOf("Ball", "circle", "oval", "ring", "cloud", "pill"), shapes.stimuli(mixed, "en"))
        assertEquals(listOf("circle", "oval", "ring", "cloud", "pill"), shapes.stimuli(mixed, "it"))
        assertEquals(8, shapes.stimuli(shapes.category("good")!!, "it").size)
        assertNotNull(shapes.picture("circle"))
        assertNull(shapes.picture("Joy"))
    }

    @Test
    fun aSessionShowsThePicturesOfACategoryAndSavesTheirNames() {
        val plan = plan(shapes)
        val pictures = shapes.pictures.orEmpty().keys
        for (block in plan.blocks) {
            for (trial in block.trials) {
                val category = shapes.category(trial.categoryId)!!
                assertTrue(trial.stimulus in shapes.stimuli(category, "en"), "block ${block.number}: ${trial.stimulus}")
                assertEquals(trial.role == TestDefinition.Role.TARGET, trial.stimulus in pictures, trial.stimulus)
            }
        }
        // Every picture of a category is shown before one is shown again.
        val single = plan.blocks.first { block -> block.trials.all { it.role == TestDefinition.Role.TARGET } }
        assertEquals(pictures, single.trials.map { it.stimulus }.toSet())

        val session = Session(shapes, plan)
        play(session) { _, _, answered -> 0.6 + (answered % 5) * 0.02 }
        val environment = SessionRecord.Environment(
            app = "your.zsimolabs.iat", appVersion = "2.0", appBuild = "1",
            deviceModel = "Pixel 9", system = "Android", systemVersion = "16", displayHz = 120.0,
            onsetClock = "frame time", responseClock = "touch time",
        )
        val start = Instant.parse("2027-01-15T08:00:00.000Z")
        val record = SessionRecord.of(
            session, "P-01", start, start.plusSeconds(200), environment,
            testFileSha256 = TestFile.sha256(example.encodeToByteArray()),
            id = UUID.fromString("5b0c1e2a-0001-4a6b-9c3d-1f2e3a4b5c01"),
        )
        assertEquals(record, SessionRecord.load(record.toJson()))
        val rows = csvRows(SessionRecord.trialsCsv(listOf(record)))
        val stimulus = rows[0].indexOf("stimulus")
        val role = rows[0].indexOf("role")
        assertTrue(rows.drop(1).all { (it[role] == "target") == (it[stimulus] in pictures) })
        val codebook = csvRows(SessionRecord.codebookCsv(listOf(record)))
        assertEquals(
            "The word that was shown, or the name of the picture.",
            codebook.first { it[0] == "trials" && it[1] == "stimulus" }.last(),
        )
    }

    @Test
    fun theAppSaysWhetherAPictureCanBeDrawn() {
        // A plain core does not ask.
        assertEquals(emptyList(), shapes.problems())
        assertEquals(emptyList(), shapes.problems { true })

        val asked = mutableListOf<Int>()
        val ring = shapes.pictures!!.getValue("ring").bytes!!
        val problems = shapes.problems { bytes -> asked += bytes.size; !bytes.contentEquals(ring) }
        assertEquals(listOf("unreadablePicture" to "ring"), codes(problems))
        assertEquals(10, asked.size)

        // Not asked for a picture the rules already refuse, or one that is too large.
        val large = Base64.getEncoder().encodeToString(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(1_048_569))
        val changed = shapes.copy(
            pictures = shapes.pictures +
                ("circle" to TestDefinition.Picture("image/png", "aGVsbG8=")) +
                ("oval" to TestDefinition.Picture("image/png", large)),
        )
        asked.clear()
        val found = changed.problems { bytes -> asked += bytes.size; false }
        assertEquals(8, asked.size)
        assertEquals(setOf("invalidPicture" to "circle", "pictureTooLarge" to "oval"), codes(found).filter { it.first != "unreadablePicture" }.toSet())
        assertEquals(8, found.count { it.code == Problem.Code.UNREADABLE_PICTURE })
    }

    @Test
    fun aFileWithAPictureTheDeviceCannotDrawIsNotKept() {
        val store = ImportedTestStore(File(outside, "tests"))
        val error = assertFailsWith<TestFileException> { store.add(example.encodeToByteArray()) { false } }
        assertEquals(10, error.problems.size)
        assertTrue(error.problems.all { it.code == Problem.Code.UNREADABLE_PICTURE && it.sentence.isNotBlank() })
        assertEquals(emptyList(), store.loadAll())

        assertEquals("shapes-pictures", store.add(example.encodeToByteArray()) { true }.id)
        assertEquals(listOf("shapes-pictures"), store.loadAll().map { it.id })
        assertContentEquals(example.encodeToByteArray(), store.fileOf("shapes-pictures")!!.readBytes())
    }

    @Test
    fun theEditorWritesVersionOneForATestWhosePicturesAreAllGone() {
        // Version 2 with empty lists: nothing to show, so the file is of version 1,
        // and without the lists, which a file of version 1 may not have.
        val emptied = genderCareer.copy(
            formatVersion = 2, pictures = emptyMap(),
            categories = genderCareer.categories.map { it.copy(pictures = emptyList()) },
        )
        assertEquals(emptyList(), emptied.problems())
        val draft = TestDraft.editing(emptied)
        assertTrue(draft.isReady)
        val file = parse(draft.fileBytes().decodeToString())
        assertEquals(1, file.getValue("formatVersion").jsonPrimitive.int)
        assertTrue("pictures" !in file)
        assertTrue(file.getValue("categories").jsonArray.none { "pictures" in it.jsonObject })
        assertEquals("gender-career", TestFile.read(draft.fileBytes()).id)

        // And a test with pictures keeps every byte of them.
        val kept = parse(TestDraft.editing(shapes).fileBytes().decodeToString())
        assertEquals(JsonPrimitive(2), kept.getValue("formatVersion"))
        assertEquals(parse(example).getValue("pictures"), kept.getValue("pictures") as JsonObject)
    }
}
