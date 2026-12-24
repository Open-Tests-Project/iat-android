package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The shared cases of a test being written in an editor
 * (`iat/cases/draft-cases.json` of the shared repository, which says how to
 * read them): where a draft starts, what is done to it, and what its id,
 * its issues and its file have to be afterwards.
 */
class DraftCasesTest {
    private val shared = parse(resource("draft-cases.json"))
    private val cases = shared.getValue("cases").jsonArray.map { it.jsonObject }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonObject.texts(key: String) = this[key]?.jsonArray?.map { it.jsonPrimitive.content }

    private fun base(name: String): TestDefinition =
        if ("/" in name) TestDefinition.load(resource("$name.json")) else TestDefinition.bundled(name)

    private fun started(start: JsonObject): TestDraft {
        val taken = start.texts("takenIDs").orEmpty().toSet()
        return when {
            "new" in start -> TestDraft.blank(TestDraft.Kind.entries.single { it.id == start.text("new") }, start.text("language"), taken)
            "copyOf" in start -> {
                val source = base(start.text("copyOf"))
                start["suffix"]?.let { TestDraft.copyOf(source, it.jsonPrimitive.content, taken) } ?: TestDraft.copyOf(source, takenIds = taken)
            }
            else -> TestDraft.editing(base(start.text("editing")))
        }
    }

    /**
     * The bytes of a file as a case gives them: in base64, or the first
     * bytes in hexadecimal, followed by zeros up to "bytes" in all.
     */
    private fun file(given: JsonObject): ByteArray {
        given["base64"]?.let { return java.util.Base64.getDecoder().decode(it.jsonPrimitive.content) }
        val start = given.text("hex").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return start.copyOf(given["bytes"]?.jsonPrimitive?.int ?: start.size)
    }

    /**
     * Carries out one step. What a step answers with is null when it answers
     * nothing; yes or no, or the name a picture has now.
     */
    private fun TestDraft.carryOut(step: JsonObject): JsonElement? {
        fun answer(yes: Boolean) = JsonPrimitive(yes)
        fun answer(name: String?) = name?.let(::JsonPrimitive) ?: JsonPrimitive(false)
        val language = step["language"]?.jsonPrimitive?.content.orEmpty()
        fun place(key: String) = step.getValue(key).jsonPrimitive.int - 1
        when {
            "setName" in step -> setName(step.text("setName"), language)
            "setID" in step -> setId(step.text("setID"))
            "setVersion" in step -> setVersion(step.text("setVersion"))
            "setLicense" in step -> setLicense(step.text("setLicense"))
            "setSources" in step -> setSources(step.texts("setSources")!!)
            "setLabel" in step -> setLabel(step.text("setLabel"), place("category"), language)
            "setWords" in step -> setWords(step.texts("setWords")!!, place("category"), language)
            "setReference" in step -> step.getValue("setReference").jsonObject.let { setReference(it.text("target"), it.text("attribute")) }
            "setText" in step -> setText(step.text("setText"), TestDraft.TextField.entries.single { it.id == step.text("field") }, language)
            "setAbout" in step -> setAbout(step.text("setAbout"), language)
            "setInstructions" in step -> setInstructions(step.text("setInstructions"), place("block"), language)
            "setResultText" in step -> setResultText(step.text("setResultText"), step.getValue("band").jsonPrimitive.int, language)
            "writeResultTexts" in step -> return answer(writeResultTexts(step.text("writeResultTexts")))
            "addLanguage" in step -> return answer(addLanguage(step.text("addLanguage")))
            "removeLanguage" in step -> return answer(removeLanguage(step.text("removeLanguage")))
            "addPicture" in step -> {
                val bytes = file(step.getValue("file").jsonObject)
                // Why a file is refused is asked apart, and said whatever the category.
                assertEquals(step["why"]?.jsonPrimitive?.content, pictureRefusal(bytes)?.code, "$step")
                return answer(addPicture(bytes, step.text("addPicture"), place("category")))
            }
            "removePicture" in step -> return answer(removePicture(step.text("removePicture")))
            "renamePicture" in step -> return answer(renamePicture(step.text("renamePicture"), step.text("to")))
            "setPictureDescription" in step -> setPictureDescription(step.text("setPictureDescription"), step.text("picture"), language)
            "setTakenIDs" in step -> takenIds = step.texts("setTakenIDs")!!.toSet()
            else -> fail("a step this test does not know: $step")
        }
        return null
    }

    /** An issue as the cases write it: categories counted from 1. */
    private fun written(issue: TestDraft.Issue): JsonObject = buildJsonObject {
        put("code", issue.code)
        when (issue) {
            is TestDraft.Issue.NoName -> put("language", issue.language)
            is TestDraft.Issue.NoLabel -> { put("category", issue.category + 1); put("language", issue.language) }
            is TestDraft.Issue.NoWords -> { put("category", issue.category + 1); put("language", issue.language) }
            is TestDraft.Issue.RepeatedWord -> { put("word", issue.word); put("category", issue.category + 1); put("language", issue.language) }
            is TestDraft.Issue.SharedWord -> {
                put("word", issue.word)
                putJsonArray("categories") { issue.categories.forEach { add(JsonPrimitive(it + 1)) } }
                put("language", issue.language)
            }
            is TestDraft.Issue.NoButtonText -> put("language", issue.language)
            is TestDraft.Issue.InvalidLanguage -> put("language", issue.language)
            is TestDraft.Issue.PictureNamedAsWord -> put("picture", issue.picture)
            TestDraft.Issue.InvalidId, TestDraft.Issue.IdTaken, TestDraft.Issue.NoVersion -> Unit
        }
    }

    /** The same JSON value: fields in any order, and 20 the same as 20.0. */
    private fun same(one: JsonElement, other: JsonElement): Boolean = when {
        one is JsonObject && other is JsonObject -> one.keys == other.keys && one.all { same(it.value, other.getValue(it.key)) }
        one is JsonArray && other is JsonArray -> one.size == other.size && one.indices.all { same(one[it], other[it]) }
        one is JsonPrimitive && other is JsonPrimitive && !one.isString && !other.isString && one.doubleOrNull != null ->
            one.doubleOrNull == other.doubleOrNull
        else -> one == other
    }

    /** What a file has at a JSON Pointer, or nothing. */
    private fun at(file: JsonElement, pointer: String): JsonElement? =
        pointer.split("/").drop(1).map { it.replace("~1", "/").replace("~0", "~") }.fold(file as JsonElement?) { found, step ->
            when (found) {
                is JsonObject -> found[step]
                is JsonArray -> step.toIntOrNull()?.let(found::getOrNull)
                else -> null
            }
        }

    @Test
    fun everyDraftEndsAsItsCaseSays() {
        assertEquals(77, cases.size)
        val wrong = mutableListOf<String>()
        for (case in cases) {
            val name = case.text("name")
            val draft = started(case.getValue("start").jsonObject)
            for (step in case["steps"]?.jsonArray.orEmpty().map { it.jsonObject }) {
                val answer = draft.carryOut(step)
                if (answer != step["gives"]) wrong += "$name: ${step.toString().take(200)} gives $answer"
            }
            val file = Json.parseToJsonElement(draft.fileBytes().decodeToString())
            if (draft.definition.id != case.text("id")) wrong += "$name: the id is ${draft.definition.id}, not ${case.text("id")}"
            val issues = JsonArray(draft.issues.map(::written))
            if (!same(issues, case.getValue("issues"))) wrong += "$name: the issues are $issues, not ${case["issues"]}"
            if (draft.isReady != case.getValue("ready").jsonPrimitive.boolean) wrong += "$name: ready is ${draft.isReady}"
            for ((pointer, value) in case["values"]?.jsonObject.orEmpty()) {
                val found = at(file, pointer)
                if (found == null || !same(found, value)) wrong += "$name: $pointer is $found, not $value"
            }
            for (pointer in case.texts("absent").orEmpty()) {
                if ((at(file, pointer) ?: JsonNull) != JsonNull) wrong += "$name: $pointer is there"
            }
            case["file"]?.let { if (!same(file, it)) wrong += "$name: the file is not the one expected" }
            // A draft that is ready gives a file the app would take back, under the same id.
            if (draft.isReady) {
                val read = runCatching { TestFile.read(draft.fileBytes()) }.getOrNull()
                if (read?.id != draft.definition.id) wrong += "$name: its own file is not read back"
            }
        }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun aNameGivesTheIdTheCasesSay() {
        val slugs = shared.getValue("slugs").jsonArray.map { it.jsonObject }
        assertEquals(19, slugs.size)
        assertEquals(slugs.map { it.text("slug") }, slugs.map { TestDraft.slug(it.text("text")) })
    }

    @Test
    fun aTypedListHoldsTheWordsTheCasesSay() {
        val lists = shared.getValue("words").jsonArray.map { it.jsonObject }
        assertEquals(11, lists.size)
        assertEquals(lists.map { it.texts("words") }, lists.map { TestDraft.words(it.text("text")) })
    }

    @Test
    fun theCasesUseEveryStepAndEveryIssueThisCoreHas() {
        val steps = cases.flatMap { it["steps"]?.jsonArray.orEmpty() }.flatMap { it.jsonObject.keys }.toSet()
        assertEquals(shared.getValue("steps").jsonObject.keys, steps intersect shared.getValue("steps").jsonObject.keys)
        val codes = cases.flatMap { it.getValue("issues").jsonArray }.map { it.jsonObject.text("code") }.toSet()
        assertEquals(shared.getValue("issues").jsonObject.keys, codes)
        val fields = cases.flatMap { it["steps"]?.jsonArray.orEmpty() }.mapNotNull { it.jsonObject["field"]?.jsonPrimitive?.content }
        assertTrue(fields.all { name -> TestDraft.TextField.entries.any { it.id == name } })
    }

    @Test
    fun theFileOfADefinitionIsAlwaysTheSameAndInTheOrderOfTheAlphabet() {
        val definition = TestDefinition.bundled("gender-career")
        val file = definition.fileBytes().decodeToString()
        assertEquals(file, TestDefinition.load(file).fileBytes().decodeToString())
        assertTrue(file.endsWith("}\n") && !file.endsWith("\n\n"))
        val keys = Regex("^  \"([A-Za-z]+)\":", RegexOption.MULTILINE).findAll(file).map { it.groupValues[1] }.toList()
        assertEquals(keys.sorted(), keys)
        assertEquals(15, keys.size)
        // Whole numbers have no fraction, as in the files that come with the app.
        assertTrue("\"dropAboveMs\": 10000," in file, file.lines().first { "dropAboveMs" in it })
        assertTrue("\"maxFastProportion\": 0.1," in file)
        assertEquals(definition, TestDefinition.load(file))
        assertTrue(same(parse(file), parse(TestDefinition.bundledBytes("gender-career").decodeToString())))
    }
}
