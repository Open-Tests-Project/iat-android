package com.zsimolabs.iat.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.iat.core.ImportedTest
import com.zsimolabs.iat.core.ImportedTestStore
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.StudySettings
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestFileException
import java.io.File
import java.io.IOException

/**
 * The tests a researcher brought into the app or wrote in it, kept on this
 * device as the files they came from. [canShow] says whether the device can
 * draw a picture.
 */
class TestLibrary(directory: File, private val canShow: (ByteArray) -> Boolean) {
    private val store = ImportedTestStore(directory, TestDefinition.bundledIds.toSet())

    /** By id. */
    var imported: List<ImportedTest> by mutableStateOf(store.loadAll())
        private set

    val definitions: List<TestDefinition> get() = imported.map { it.definition }

    /** Ids a new test may not take: the tests that come with the app and the ones already here. */
    val takenIds: Set<String> get() = TestDefinition.bundledIds.toSet() + imported.map { it.id }

    /**
     * Checks a file and adds it, replacing an earlier test with the same id.
     * [TestFileException] says everything that keeps it from being used.
     * With pictures this takes a while: not for the main thread.
     */
    @Throws(IOException::class)
    fun add(bytes: ByteArray): ImportedTest {
        val test = store.add(bytes, canShow)
        imported = store.loadAll()
        return test
    }

    /** The file of a test exactly as it is kept, to share it. */
    @Throws(IOException::class)
    fun fileBytes(id: String): ByteArray = store.fileOf(id)?.readBytes() ?: throw IOException("no file for $id")

    /** SHA-256 of the file a test was read from; nothing for the tests that come with the app. */
    fun sha256(id: String): String? = imported.firstOrNull { it.id == id }?.sha256

    fun remove(id: String) {
        try {
            store.delete(id)
        } catch (_: IOException) {
            // It stays in the list, which is read again below.
        }
        imported = store.loadAll()
    }
}

/** What there is to say after a file was picked. */
sealed interface ImportOutcome {
    class Imported(val test: ImportedTest) : ImportOutcome

    /** A study file: the test is in, and its settings wait for a yes or no. */
    class Study(val test: ImportedTest, val settings: StudySettings) : ImportOutcome
    class Rejected(val reasons: List<String>) : ImportOutcome

    companion object {
        /** Adds the file that [read] gives to the library, and says how it went. Not for the main thread. */
        fun of(library: TestLibrary, strings: Strings, read: () -> ByteArray): ImportOutcome = try {
            val test = library.add(read())
            test.study?.let { Study(test, it) } ?: Imported(test)
        } catch (refused: TestFileException) {
            Rejected(refused.messages)
        } catch (_: IOException) {
            Rejected(listOf(strings.cannotRead))
        }
    }
}

/** Reasons, one on each line, as many as someone would read. */
fun summary(reasons: List<String>, strings: Strings, limit: Int = 20): String {
    val lines = reasons.take(limit).map { "• $it" }
    val more = reasons.size - limit
    return (if (more > 0) lines + Strings.fill(strings.moreProblems, "count" to more.toString()) else lines).joinToString("\n")
}

/** What a study file would change, one setting on each line. */
fun summary(study: StudySettings, definition: TestDefinition, language: String, strings: Strings): String = buildList {
    study.name?.let { add(it) }
    add("${strings.researchMode}: ${strings.yes}")
    study.showScoreToParticipant?.let { add("${strings.showScore}: ${if (it) strings.yes else strings.no}") }
    study.pairingOrder?.let { order: PairingOrder ->
        add("${strings.firstPairing}: ${pairingLabel(order, definition, definition.language(listOf(language)), strings)}")
    }
}.joinToString("\n")
