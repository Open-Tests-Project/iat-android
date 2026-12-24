package com.zsimolabs.iat.core

import java.io.File
import java.io.IOException

/**
 * The test files a researcher brought into the app, kept in one folder: one
 * `<id>.json` for each test, with exactly the bytes that came. A file's
 * SHA-256 therefore stays what the researcher can work out from their own
 * copy, and a saved session can say which file its test was read from.
 *
 * [reservedIds] are ids a file may not use, such as those of the tests that
 * come with the app.
 */
class ImportedTestStore(val directory: File, val reservedIds: Set<String> = emptySet()) {
    private fun file(id: String) = File(directory, "$id.json")

    /**
     * Checks the file and keeps it, replacing an earlier one with the same
     * id. A file with a problem is not kept: [TestFileException] says
     * everything that is wrong with it. [canShow] says whether the device
     * can draw a picture, given its file; see [TestFile.read].
     */
    @Throws(IOException::class)
    fun add(bytes: ByteArray, canShow: ((ByteArray) -> Boolean)? = null): ImportedTest {
        val test = TestFile.read(bytes, reservedIds, canShow)
        writeWhole(file(test.id), bytes)
        return test
    }

    /**
     * Every kept test that can still be read, in the order of their ids. A
     * file that no longer passes the checks, or whose name is not its
     * test's id, is skipped and left where it is.
     */
    fun loadAll(): List<ImportedTest> = jsonFiles(directory)
        .mapNotNull { file ->
            try {
                // Not read at all when it is larger than any test file may be.
                if (file.length() > TestFile.MAX_FILE_BYTES) return@mapNotNull null
                TestFile.read(file.readBytes(), reservedIds).takeIf { it.id == file.name.removeSuffix(".json") }
            } catch (_: TestFileException) {
                null
            } catch (_: IOException) {
                null
            }
        }
        .sortedBy { it.id }

    /** Where the file of a kept test is, to share it. Nothing when there is no such test. */
    fun fileOf(id: String): File? = named(id)?.takeIf { it.isFile }

    /** Deletes the file of the test with this id. Nothing happens when there is none. */
    @Throws(IOException::class)
    fun delete(id: String) {
        val file = named(id) ?: return
        if (file.isFile && !file.delete()) throw IOException("could not delete ${file.name}")
    }

    /** Only a real id names a file: nothing with a slash or dots can point out of the folder. */
    private fun named(id: String): File? = if (TestDefinition.ID_PATTERN.matches(id)) file(id) else null
}
