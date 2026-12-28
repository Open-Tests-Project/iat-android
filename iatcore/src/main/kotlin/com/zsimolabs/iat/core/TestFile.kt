@file:UseSerializers(StrictInt::class, StrictBoolean::class)

package com.zsimolabs.iat.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.security.MessageDigest

/**
 * A study file (`open-tests/iat-study`, version 1): a test definition
 * together with the research settings a study uses, so that every device of
 * a lab can be set up the same way from one file.
 */
@Serializable
data class StudyFile(
    val format: String,
    val formatVersion: Int,
    /** The study's name, for the researcher. Optional. */
    val name: String? = null,
    /** Whether the participant sees the score at the end. Optional. */
    val showScoreToParticipant: Boolean? = null,
    /** Which pairing the first combined blocks show. Optional. */
    val pairingOrder: PairingOrder? = null,
    val definition: TestDefinition,
) {
    val settings: StudySettings
        get() = StudySettings(name, showScoreToParticipant, pairingOrder)

    /** The study file: JSON with its fields in the order of the alphabet, as [TestDefinition.fileBytes]. */
    fun fileBytes(): ByteArray = tidyFile(serializer(), this)

    companion object {
        const val FORMAT = "open-tests/iat-study"
        const val SUPPORTED_FORMAT_VERSION = 1

        /** A test together with research settings, to set other devices up the same way. */
        fun of(definition: TestDefinition, settings: StudySettings) = StudyFile(
            FORMAT, SUPPORTED_FORMAT_VERSION, settings.name, settings.showScoreToParticipant, settings.pairingOrder, definition,
        )
    }
}

/**
 * The research settings a study file asks for. A missing value leaves the
 * device's own setting as it is.
 */
data class StudySettings(
    val name: String? = null,
    val showScoreToParticipant: Boolean? = null,
    val pairingOrder: PairingOrder? = null,
)

/** A test read from a file a researcher supplied. */
data class ImportedTest(
    val definition: TestDefinition,
    /** Present when the file was a study file. */
    val study: StudySettings?,
    /** SHA-256 of the file, in lowercase hexadecimal: what `shasum -a 256` prints. */
    val sha256: String,
) {
    val id: String get() = definition.id
}

/**
 * Why a file cannot be used as a test: every problem found, each with the
 * code of the shared cases and a sentence for the researcher who wrote the
 * file.
 */
class TestFileException(val problems: List<Problem>) : Exception(problems.joinToString("; ") { it.sentence }) {
    val messages: List<String> get() = problems.map { it.sentence }
}

/** Reads a file a researcher supplied: a test definition or a study file. */
object TestFile {
    /** 10 MB: room for a test with pictures. */
    const val MAX_FILE_BYTES = 10_485_760

    /**
     * Reads the file and checks it completely. Throws [TestFileException]
     * with everything that is wrong with it. A file that cannot be read at
     * all, or is of another kind or version, has that one problem.
     *
     * [reservedIds] are ids the file may not use, such as those of the
     * tests that come with the app. [canShow] says whether the device can
     * draw a picture, given its file; see [TestDefinition.problems].
     */
    fun read(
        bytes: ByteArray,
        reservedIds: Set<String> = emptySet(),
        canShow: ((ByteArray) -> Boolean)? = null,
    ): ImportedTest {
        if (bytes.size > MAX_FILE_BYTES) throw tooLarge(bytes.size.toLong())
        val top = try {
            Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true))
        } catch (error: SerializationException) {
            fail(Problem.Code.UNREADABLE, "The file is not valid JSON: ${error.message.orEmpty().lineSequence().first()}")
        } catch (error: CharacterCodingException) {
            fail(Problem.Code.UNREADABLE, "The file is not valid JSON: it is not text in UTF-8")
        }
        if (top !is JsonObject) fail(Problem.Code.UNREADABLE, "The file is not valid JSON: the file must contain one JSON object")

        val format = (top["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val version = (top["formatVersion"] as? JsonPrimitive)?.takeIf { !it.isString }
            ?.let { it.booleanOrNull?.let { flag -> if (flag) 1 else 0 } ?: it.doubleOrNull?.toInt() }

        fun checkVersion(supported: IntRange) {
            if (version == null || version !in supported) {
                val reads = if (supported.first == supported.last) "version ${supported.first}"
                else "versions ${supported.first} and ${supported.last}"
                fail(
                    Problem.Code.UNSUPPORTED_VERSION,
                    "This app reads $reads of “$format”; the file is version ${version ?: 0}.",
                    "format" to format!!, "version" to (version ?: 0),
                )
            }
        }

        val definition: TestDefinition
        var study: StudySettings? = null
        when (format) {
            TestDefinition.FORMAT -> {
                checkVersion(TestDefinition.FORMAT_VERSIONS)
                definition = decode { TestDefinition.json.decodeFromJsonElement(TestDefinition.serializer(), top) }
            }
            StudyFile.FORMAT -> {
                checkVersion(StudyFile.SUPPORTED_FORMAT_VERSION..StudyFile.SUPPORTED_FORMAT_VERSION)
                val file = decode { TestDefinition.json.decodeFromJsonElement(StudyFile.serializer(), top) }
                definition = file.definition
                study = file.settings
            }
            else -> {
                val found = if (format != null) "The file's format is “$format”." else "The file has no “format” value."
                val sentence = "$found Expected “${TestDefinition.FORMAT}” or “${StudyFile.FORMAT}”."
                if (format != null) fail(Problem.Code.NOT_A_TEST, sentence, "format" to format)
                fail(Problem.Code.NOT_A_TEST, sentence)
            }
        }

        val problems = mutableListOf<Problem>()
        if (definition.format != TestDefinition.FORMAT || definition.formatVersion !in TestDefinition.FORMAT_VERSIONS) {
            problems += Problem(
                Problem.Code.STUDY_DEFINITION_FORMAT,
                "the definition inside the study must be “${TestDefinition.FORMAT}” version " +
                    "${TestDefinition.FORMAT_VERSIONS.first} or ${TestDefinition.FORMAT_VERSIONS.last}",
            )
        }
        problems += definition.problems(canShow)
        if (definition.id in reservedIds) {
            problems += Problem(
                Problem.Code.RESERVED_ID,
                "the id “${definition.id}” belongs to a test that comes with the app; choose another id",
                mapOf("id" to definition.id),
            )
        }
        if (problems.isNotEmpty()) throw TestFileException(problems)
        return ImportedTest(definition, study, sha256(bytes))
    }

    /** The refusal of a file of [size] bytes, for an app that knows the size before it reads the file. */
    fun tooLarge(size: Long) = TestFileException(
        listOf(
            Problem(
                Problem.Code.TOO_LARGE,
                "The file is too large (${size / 1024} KB). A test file may be up to ${MAX_FILE_BYTES / 1_048_576} MB.",
            ),
        ),
    )

    /** SHA-256 in lowercase hexadecimal. */
    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fail(code: Problem.Code, sentence: String, vararg values: Pair<String, Any>): Nothing =
        throw TestFileException(listOf(Problem(code, sentence, values.toMap())))

    /** A value that is missing or of the wrong kind, in the reader's own words. */
    private fun <T> decode(read: () -> T): T = try {
        read()
    } catch (error: SerializationException) {
        fail(Problem.Code.UNREADABLE, error.message.orEmpty().lineSequence().first())
    } catch (error: IllegalArgumentException) {
        fail(Problem.Code.UNREADABLE, error.message.orEmpty().lineSequence().first())
    }
}
