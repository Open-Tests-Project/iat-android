package com.zsimolabs.iat.core

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportedTestStoreTest {
    private val outside: File = Files.createTempDirectory("iat-tests").toFile()
    private val folder = File(outside, "tests")
    private val store = ImportedTestStore(folder, reservedIds = TestDefinition.bundledIds.toSet())

    @AfterTest
    fun clear() {
        outside.deleteRecursively()
    }

    private fun example(name: String): ByteArray = resource("examples/$name.json").encodeToByteArray()
    private fun names(directory: File = folder) = directory.list().orEmpty().sorted()
    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun aFolderThatIsNotThereHoldsNoTestsAndIsNotMade() {
        assertEquals(emptyList(), store.loadAll())
        assertNull(store.fileOf("example-coffee-tea"))
        store.delete("example-coffee-tea")
        assertFalse(folder.exists())
    }

    @Test
    fun aFileIsKeptWithExactlyTheBytesThatCame() {
        // Spaces and line ends as a researcher's editor left them: not written again in our own way.
        val bytes = ("\r\n  " + resource("examples/coffee-tea.json").replace("\n", "\r\n") + "\r\n\r\n").encodeToByteArray()
        val test = store.add(bytes)
        assertEquals("example-coffee-tea", test.id)
        assertEquals(listOf("example-coffee-tea.json"), names())
        assertContentEquals(bytes, File(folder, "example-coffee-tea.json").readBytes())
        assertEquals(sha256(bytes), test.sha256)
        assertEquals(listOf(test), store.loadAll())
        assertEquals(listOf("tests"), names(outside))
    }

    @Test
    fun aStudyFileKeepsItsSettings() {
        store.add(example("coffee-tea-study"))
        val study = assertNotNull(store.loadAll().single().study)
        assertEquals(PairingOrder.REFERENCE_FIRST, study.pairingOrder)
        assertEquals(false, study.showScoreToParticipant)
    }

    @Test
    fun aFileWithAProblemIsNotKept() {
        val uneven = resource("examples/coffee-tea.json").replaceFirst("\"trials\": 20", "\"trials\": 21").encodeToByteArray()
        val refused = assertFailsWith<TestFileException> { store.add(uneven) }
        assertEquals(listOf(Problem.Code.UNEVEN_TRIALS), refused.problems.map { it.code })
        assertFailsWith<TestFileException> { store.add("hello".encodeToByteArray()) }
        // The id of a test that comes with the app is taken.
        val taken = assertFailsWith<TestFileException> { store.add(TestDefinition.bundledBytes("gender-career")) }
        assertEquals(listOf(Problem.Code.RESERVED_ID), taken.problems.map { it.code })
        assertFalse(folder.exists())
    }

    @Test
    fun bringingATestInAgainReplacesIt() {
        store.add(example("coffee-tea"))
        val changed = resource("examples/coffee-tea.json").replaceFirst("\"version\": \"1.0.0\"", "\"version\": \"1.0.1\"")
        check(changed != resource("examples/coffee-tea.json"))
        store.add(changed.encodeToByteArray())
        assertEquals(listOf("1.0.1"), store.loadAll().map { it.definition.version })
        assertEquals(1, names().size)
    }

    @Test
    fun testsComeInTheOrderOfTheirIds() {
        listOf("coffee-tea-study", "coffee-single-target", "coffee-tea").forEach { store.add(example(it)) }
        assertEquals(
            listOf("example-coffee-single-target", "example-coffee-tea", "example-coffee-tea-study"),
            store.loadAll().map { it.id },
        )
    }

    @Test
    fun aFileThatCannotBeUsedIsSkippedAndLeftWhereItIs() {
        store.add(example("coffee-tea"))
        File(folder, "another-name.json").writeBytes(example("coffee-single-target"))
        File(folder, "damaged.json").writeText("{")
        File(folder, "gender-career.json").writeBytes(TestDefinition.bundledBytes("gender-career"))
        File(folder, "too-large.json").writeBytes(ByteArray(TestFile.MAX_FILE_BYTES + 1) { ' '.code.toByte() })
        File(folder, "notes.txt").writeBytes(example("coffee-tea-study"))
        val before = names()

        assertEquals(listOf("example-coffee-tea"), store.loadAll().map { it.id })
        assertEquals(before, names())
    }

    @Test
    fun aTestsFileCanBeFoundAndDeleted() {
        store.add(example("coffee-tea"))
        store.add(example("coffee-single-target"))
        assertEquals(File(folder, "example-coffee-tea.json"), store.fileOf("example-coffee-tea"))
        assertNull(store.fileOf("example-coffee-tea-study"))

        store.delete("example-coffee-tea")
        store.delete("example-coffee-tea")
        assertEquals(listOf("example-coffee-single-target"), store.loadAll().map { it.id })
    }

    @Test
    fun onlyAnIdNamesAFileSoNothingOutsideTheFolderIsReached() {
        store.add(example("coffee-tea"))
        val secret = File(outside, "secret.json").apply { writeText("{}") }
        for (name in listOf("../secret", "..", "", "Example-Coffee-Tea", "example-coffee-tea.json", "a/b", "/etc/hosts")) {
            assertNull(store.fileOf(name), name)
            store.delete(name)
        }
        assertTrue(secret.isFile)
        assertEquals(listOf("example-coffee-tea.json"), names())
    }
}
