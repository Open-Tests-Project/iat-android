package com.zsimolabs.iat.core

import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The pairing order a participant code gives, held to the cases of the
 * shared repository (`iat/cases/pairing-order-cases.json`): every app gives
 * the same order to the same code.
 */
class PairingOrderCasesTest {
    private val file = parse(resource("pairing-order-cases.json"))
    private val cases = file.getValue("cases").jsonArray.map { it.jsonObject }

    @Test
    fun theCasesAreTheVersionThisCoreKnows() {
        assertEquals("open-tests/iat-pairing-order-cases", file.getValue("format").jsonPrimitive.content)
        assertEquals(1, file.getValue("formatVersion").jsonPrimitive.content.toInt())
        // However many cases the file has, every one is held to below; it has all three answers.
        val answers = cases.map { it.getValue("referencePairingFirst").jsonPrimitive.booleanOrNull }.toSet()
        assertEquals(setOf(true, false, null), answers)
    }

    @Test
    fun everyCodeGivesTheOrderItsCaseSays() {
        val wrong = mutableListOf<String>()
        for (case in cases) {
            val expected = when (case.getValue("referencePairingFirst").jsonPrimitive.booleanOrNull) {
                true -> PairingOrder.REFERENCE_FIRST
                false -> PairingOrder.REFERENCE_LAST
                null -> PairingOrder.RANDOM
            }
            val found = PairingOrder.forParticipant(case.getValue("participant").jsonPrimitive.content)
            if (found != expected) wrong += "${case.getValue("name").jsonPrimitive.content}: $found, and the case says $expected"
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} of ${cases.size} cases differ:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun onlyTheOrderByParticipantLooksAtTheCode() {
        assertEquals(PairingOrder.REFERENCE_FIRST, PairingOrder.BY_PARTICIPANT.resolved("P01"))
        assertEquals(PairingOrder.REFERENCE_LAST, PairingOrder.BY_PARTICIPANT.resolved("P02"))
        assertEquals(PairingOrder.RANDOM, PairingOrder.BY_PARTICIPANT.resolved(" "))
        for (order in listOf(PairingOrder.RANDOM, PairingOrder.REFERENCE_FIRST, PairingOrder.REFERENCE_LAST)) {
            assertEquals(order, order.resolved("P01"))
            assertEquals(order, order.resolved("P02"))
        }
    }

    /**
     * The order is met whatever the test leaves to chance: by swapping the
     * targets where the file says `randomPairingOrder`, the attributes
     * otherwise.
     */
    @Test
    fun aSessionHasTheOrderItsParticipantCodeGives() {
        val byTargets = genderCareer.copy(counterbalancing = TestDefinition.Counterbalancing.RANDOM_PAIRING_ORDER)
        val fixed = genderCareer.copy(counterbalancing = TestDefinition.Counterbalancing.FIXED)
        // A code that ends in a digit, and one the hash decides, of each order.
        val codes = mapOf("P01" to true, "P02" to false, "bruno" to true, "anna" to false, "  P01 " to true)
        for (definition in listOf(genderCareer, byTargets, fixed, coffee)) {
            for ((code, first) in codes) {
                for (seed in 1..20) {
                    val made = SessionPlan.create(
                        definition, "en", pairingOrder = PairingOrder.BY_PARTICIPANT,
                        random = kotlin.random.Random(seed), participant = code,
                    )
                    assertEquals(first, made.pairsReferenceFirst(definition), "${definition.counterbalancing} \"$code\" seed $seed")
                }
            }
        }
        // The swap is of the targets in the one, of the attributes in the other.
        val attributes = (1..40).map { plan(byTargets, it, order = PairingOrder.BY_PARTICIPANT, participant = "P01").sides.attributes }
        assertEquals(setOf(listOf("career", "family")), attributes.toSet())
        val targets = (1..40).map { plan(genderCareer, it, order = PairingOrder.BY_PARTICIPANT, participant = "P01").sides.targets[0] }
        assertEquals(setOf("male", "female"), targets.toSet(), "left and right stay random")
    }

    @Test
    fun withoutACodeTheOrderIsDrawn() {
        val orders = (1..40).map {
            plan(seed = it, order = PairingOrder.BY_PARTICIPANT, participant = "  ").pairsReferenceFirst(genderCareer)
        }
        assertEquals(setOf(true, false), orders.toSet())
        // And it is the plan the same seed gives with `random`.
        for (seed in 1..40) {
            assertEquals(plan(seed = seed), plan(seed = seed, order = PairingOrder.BY_PARTICIPANT, participant = ""))
        }
    }
}
