package com.zsimolabs.iat.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DefinitionTest {
    private val definition = genderCareer

    @Test
    fun theBundledGenderCareerTestIsValid() {
        definition.validate()
        assertEquals("gender-career", definition.id)
        assertEquals(listOf("en", "it"), definition.languages)
        assertEquals(listOf(20, 20, 20, 40, 20, 20, 40), definition.blocks.map { it.trials })
        assertEquals(listOf(listOf(3, 6), listOf(4, 7)), definition.scoring.pairs)
        assertEquals("male", definition.reference.target)
        assertEquals("career", definition.reference.attribute)
    }

    @Test
    fun everyBundledTestIsValidAndListed() {
        // The list is written out in the code, because an Android app cannot
        // list the files inside itself the way a folder can be listed.
        val folder = File("src/main/resources/iat-definitions")
        val files = folder.listFiles { file -> file.extension == "json" }!!.map { it.nameWithoutExtension }.sorted()
        assertEquals(files, TestDefinition.bundledIds)
        for (bundled in TestDefinition.allBundled()) {
            assertEquals(emptyList(), bundled.problems(), bundled.id)
            assertEquals(listOf("en", "it"), bundled.languages, bundled.id)
            assertEquals(2, bundled.targets.size, bundled.id)
        }
    }

    @Test
    fun theSharedExamplesAreValid() {
        val coffeeTea = TestDefinition.load(resource("examples/coffee-tea.json"))
        assertEquals(listOf("coffee", "tea"), coffeeTea.targets.map { it.id })
        // A study file holds a test file and the settings of a study.
        val study = parse(resource("examples/coffee-tea-study.json"))
        assertEquals("open-tests/iat-study", (study.getValue("format") as JsonPrimitive).content)
        val inStudy = TestDefinition.load(study.getValue("definition").toString())
        // The same test under an id of its own.
        assertEquals("example-coffee-tea-study", inStudy.id)
        assertEquals(coffeeTea, inStudy.copy(id = coffeeTea.id))
        assertEquals(emptyList(), coffee.problems())
    }

    @Test
    fun theTextsAreThoseOfTheOriginalApp() {
        assertEquals("Enter the name of the participant:", definition.texts["en"]?.enterParticipantName)
        assertEquals("Start", definition.texts["en"]?.start)
        assertEquals("Inserire il nome del partecipante:", definition.texts["it"]?.enterParticipantName)
        assertEquals("Inizio", definition.texts["it"]?.start)
        assertEquals(
            "a strong automatic association of Male with Career and Female with Family.",
            definition.texts["en"]?.interpretation?.first(),
        )
        assertTrue(definition.texts.getValue("en").continueText.isNotBlank())
    }

    @Test
    fun theLanguageIsTheFirstWantedOneTheTestHas() {
        val wanted = listOf(
            listOf("it-IT") to "it", listOf("it") to "it", listOf("it_CH", "en") to "it",
            listOf("en-GB") to "en", listOf("fr-FR", "it-IT") to "it", listOf("de-DE") to "en",
            emptyList<String>() to "en", listOf("", "-it", "IT") to "it",
        )
        for ((preferred, expected) in wanted) {
            assertEquals(expected, definition.language(preferred), "$preferred")
        }
    }

    @Test
    fun aStimulusInTwoCategoriesIsRefused() {
        val first = definition.categories[0]
        val second = definition.categories[1]
        val words = second.stimuli.getValue("en")
        val copied = second.copy(stimuli = second.stimuli + ("en" to (listOf(first.stimuli.getValue("en")[0]) + words.drop(1))))
        val broken = definition.copy(categories = listOf(first, copied) + definition.categories.drop(2))
        assertFailsWith<DefinitionException.Invalid> { broken.validate() }
    }

    @Test
    fun blocksThatCannotBeSplitEvenlyAreRefused() {
        val blocks = definition.blocks.toMutableList()
        blocks[2] = blocks[2].copy(trials = 22)
        val error = assertFailsWith<DefinitionException.Invalid> { definition.copy(blocks = blocks).validate() }
        assertEquals("block 3: 22 trials can't be split evenly over 4 categories", error.reason)
    }

    @Test
    fun missingInstructionsAreRefused() {
        val italian = definition.texts.getValue("it")
        val broken = definition.copy(texts = definition.texts + ("it" to italian.copy(instructions = italian.instructions.dropLast(1))))
        val problem = broken.problems().single()
        assertEquals(Problem.Code.WRONG_INSTRUCTION_COUNT, problem.code)
        assertEquals(mapOf("language" to "it"), problem.values)
        assertEquals("it needs one instruction text per block (7)", problem.sentence)
    }

    @Test
    fun anotherFormatVersionIsRefused() {
        val file = parse(TestDefinition.bundledBytes("gender-career").decodeToString())
        val error = assertFailsWith<DefinitionException.UnsupportedFormat> {
            TestDefinition.load(file.with("formatVersion" to JsonPrimitive(99)).toString())
        }
        assertEquals(DefinitionException.UnsupportedFormat("open-tests/iat-definition", 99), error)
    }

    @Test
    fun fieldsThisVersionDoesNotKnowArePassedOver() {
        val file = parse(TestDefinition.bundledBytes("gender-career").decodeToString())
        assertEquals(definition, TestDefinition.load(file.with("somethingNew" to JsonPrimitive(true)).toString()))
    }

    @Test
    fun textThatIsNotATestFileIsRefused() {
        assertFailsWith<SerializationException> { TestDefinition.load("not a file") }
        val file = parse(TestDefinition.bundledBytes("gender-career").decodeToString())
        assertFailsWith<SerializationException> { TestDefinition.load(JsonObject(file - "blocks").toString()) }
    }

    @Test
    fun numbersAreReadAsTheSchemaReadsThem() {
        val text = TestDefinition.bundledBytes("gender-career").decodeToString()
        // A whole number may be written with a decimal point.
        val decimal = text.replace("\"interTrialIntervalMs\": 250", "\"interTrialIntervalMs\": 250.0")
        assertTrue(decimal != text)
        assertEquals(definition, TestDefinition.load(decimal))
        // A number in quotes is text, and half a millisecond is not a whole number.
        for (wrong in listOf("\"250\"", "250.5", "true", "null")) {
            val changed = text.replace("\"interTrialIntervalMs\": 250", "\"interTrialIntervalMs\": $wrong")
            assertFailsWith<SerializationException>(wrong) { TestDefinition.load(changed) }
        }
        val quoted = text.replace("\"dropAboveMs\": 10000", "\"dropAboveMs\": \"10000\"")
        assertTrue(quoted != text)
        assertFailsWith<SerializationException> { TestDefinition.load(quoted) }
    }

    @Test
    fun aShortenedTestHasOneTrialForEachCategory() {
        assertEquals(listOf(2, 2, 4, 4, 2, 4, 4), definition.shortened().blocks.map { it.trials })
        assertEquals(listOf(2, 3, 3, 3, 3), coffee.shortened().blocks.map { it.trials })
        assertEquals(emptyList(), coffee.shortened().problems())
    }

    @Test
    fun anUnknownBundledTestIsAnError() {
        assertFailsWith<DefinitionException.Invalid> { TestDefinition.bundled("../secrets") }
    }
}
