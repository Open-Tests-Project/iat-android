package com.zsimolabs.iat.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The shared cases: test files and study files every app must refuse, each
 * with what is wrong with it, and files every app must accept. The file
 * comes from the shared repository (`iat/cases/definition-cases.json`) and
 * is the same for every platform.
 */
class DefinitionCasesTest {
    private val file = parse(resource("definition-cases.json"))
    private val cases = file.getValue("cases").jsonArray.map { it.jsonObject }

    private fun steps(pointer: String): List<String> =
        pointer.split('/').drop(1).map { it.replace("~1", "/").replace("~0", "~") }

    private fun value(document: JsonElement, path: List<String>): JsonElement = when {
        path.isEmpty() -> document
        document is JsonArray -> value(document[path[0].toInt()], path.drop(1))
        else -> value(document.jsonObject.getValue(path[0]), path.drop(1))
    }

    /** Puts [new] at the path, or removes what is there when [new] is null. */
    private fun change(document: JsonElement, path: List<String>, new: JsonElement?): JsonElement {
        val step = path[0]
        val rest = path.drop(1)
        if (document is JsonArray) {
            val items = document.toMutableList()
            val index = step.toInt()
            when {
                rest.isNotEmpty() -> items[index] = change(items[index], rest, new)
                new == null -> items.removeAt(index)
                index == items.size -> items += new
                else -> items[index] = new
            }
            return JsonArray(items)
        }
        val members = document.jsonObject.toMutableMap()
        when {
            rest.isNotEmpty() -> members[step] = change(members.getValue(step), rest, new)
            new == null -> members.remove(step)
            else -> members[step] = new
        }
        return JsonObject(members)
    }

    /** The file a case describes. */
    private fun bytes(case: JsonObject): ByteArray {
        case["text"]?.let { return it.jsonPrimitive.content.encodeToByteArray() }
        val base = case.getValue("base").jsonPrimitive.content
        var document: JsonElement =
            if (base.startsWith("examples/")) parse(resource("$base.json"))
            else parse(TestDefinition.bundledBytes(base).decodeToString())
        for (step in case.getValue("changes").jsonArray.map { it.jsonObject }) {
            val copy = step["copy"]
            val set = step["set"]
            document = when {
                copy != null -> change(
                    document, steps(step.getValue("to").jsonPrimitive.content),
                    value(document, steps(copy.jsonPrimitive.content)),
                )
                set != null -> change(document, steps(set.jsonPrimitive.content), step.getValue("to"))
                else -> change(document, steps(step.getValue("remove").jsonPrimitive.content), null)
            }
        }
        return document.toString().encodeToByteArray()
    }

    private fun json(value: Any): JsonElement = when (value) {
        is Int -> JsonPrimitive(value)
        is String -> JsonPrimitive(value)
        is List<*> -> JsonArray(value.map { json(it!!) })
        else -> error("a problem's value of an unexpected kind: $value")
    }

    /** A problem as a case writes it: its code, and the values that say where it is. */
    private fun written(problem: Problem): String =
        JsonObject(mapOf("code" to JsonPrimitive(problem.code.id)) + problem.values.mapValues { json(it.value) })
            .entries.sortedBy { it.key }.joinToString(", ") { "${it.key}: ${it.value}" }

    private fun written(problem: JsonObject): String =
        problem.entries.sortedBy { it.key }.joinToString(", ") { "${it.key}: ${it.value}" }

    @Test
    fun theCasesAreTheVersionThisCoreKnows() {
        assertEquals("open-tests/iat-definition-cases", file.getValue("format").jsonPrimitive.content)
        assertEquals(1, file.getValue("formatVersion").jsonPrimitive.content.toInt())
        assertEquals(91, cases.size)
        // Every code of the cases is one this core can give. The one it has
        // beyond them is for a file of more than 1 MB, which is not a case.
        val described = file.getValue("codes").jsonObject.keys
        assertEquals(described + "tooLarge", Problem.Code.entries.map { it.id }.toSet())
    }

    @Test
    fun everyCaseHasTheProblemsItListsAndNoOther() {
        val wrong = mutableListOf<String>()
        var refused = 0
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val reserved = case["reserved"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet().orEmpty()
            val expected = case.getValue("problems").jsonArray.map { it.jsonObject }
            val found = try {
                TestFile.read(bytes(case), reserved)
                emptyList()
            } catch (error: TestFileException) {
                assertTrue(error.problems.isNotEmpty() && error.messages.none { it.isBlank() }, name)
                error.problems
            }
            if (found.isNotEmpty()) refused += 1
            // For a file that could not be read only the code counts.
            val listed = expected.map { written(it) }.sorted()
            val given = found.map { written(it) }.sorted()
            if (listed != given) wrong += "$name\n   the case lists: $listed\n   the core finds: $given"
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} of ${cases.size} cases differ:\n" + wrong.joinToString("\n"))
        assertEquals(71, refused)
    }

    @Test
    fun aStudyFileGivesItsSettingsAndTheFileItsFingerprint() {
        val bytes = resource("examples/coffee-tea-study.json").encodeToByteArray()
        val test = TestFile.read(bytes, reservedIds = TestDefinition.bundledIds.toSet())
        assertEquals("example-coffee-tea-study", test.id)
        assertEquals(StudySettings("Coffee and tea, pilot", false, PairingOrder.REFERENCE_FIRST), test.study)
        assertEquals(64, test.sha256.length)
        assertEquals(TestFile.sha256(bytes), test.sha256)
        // What `shasum -a 256` prints for the three letters abc.
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            TestFile.sha256("abc".encodeToByteArray()),
        )
        // A test file has no study settings.
        val plain = TestFile.read(resource("examples/coffee-tea.json").encodeToByteArray())
        assertEquals(null, plain.study)
    }

    @Test
    fun aFileOfMoreThanOneMegabyteIsRefused() {
        val error = assertFailsWith<TestFileException> { TestFile.read(ByteArray(TestFile.MAX_FILE_BYTES + 1) { ' '.code.toByte() }) }
        assertEquals(listOf(Problem.Code.TOO_LARGE), error.problems.map { it.code })
        assertEquals(
            listOf(Problem.Code.UNREADABLE),
            assertFailsWith<TestFileException> { TestFile.read(byteArrayOf(0xC3.toByte(), 0x28)) }.problems.map { it.code },
        )
    }
}
