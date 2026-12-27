package com.zsimolabs.iat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SessionPlanTest {
    private val definition = genderCareer

    @Test
    fun blockSizesAndTotal() {
        val p = plan()
        assertEquals(listOf(20, 20, 20, 40, 20, 20, 40), p.blocks.map { it.trials.size })
        assertEquals(180, p.trialCount)
        assertEquals(listOf(false, false, true, true, false, true, true), p.blocks.map { it.isScored })
        assertEquals(listOf(false, false, true, true, false, true, true), p.blocks.map { it.combinesRoles })
    }

    @Test
    fun theSameSeedGivesTheSamePlan() {
        assertEquals(plan(seed = 42), plan(seed = 42))
        assertNotEquals(plan(seed = 42), plan(seed = 43))
    }

    @Test
    fun stimuliAreBalancedAndOnTheRightSide() {
        for (seed in 1..40) {
            for (block in plan(seed = seed).blocks) {
                val shown = block.left + block.right
                val byCategory = block.trials.groupBy { it.categoryId }
                // Every category on screen gets the same number of trials, and no other category appears.
                assertEquals(shown.map { it.categoryId }.toSet(), byCategory.keys)
                assertEquals(setOf(block.trials.size / shown.size), byCategory.values.map { it.size }.toSet())
                for (trial in block.trials) {
                    val expected = if (block.left.any { it.categoryId == trial.categoryId }) Side.LEFT else Side.RIGHT
                    assertEquals(expected, trial.correctSide)
                    assertTrue(trial.stimulus in definition.category(trial.categoryId)!!.stimuli.getValue("en"))
                }
                // A category's words repeat only after all of them have been used.
                for ((id, trials) in byCategory) {
                    val words = trials.map { it.stimulus }
                    val available = definition.category(id)!!.stimuli.getValue("en").size
                    val counts = words.groupingBy { it }.eachCount().values
                    assertTrue(counts.max() - counts.min() <= 1 || words.size < available)
                    assertEquals(minOf(words.size, available), words.toSet().size)
                }
            }
        }
    }

    @Test
    fun theBlockLayoutFollowsTheSideAssignment() {
        val p = plan(sides = SideAssignment(listOf("female", "male"), listOf("career", "family")))
        val ids = p.blocks.map { block -> block.left.map { it.categoryId } to block.right.map { it.categoryId } }
        assertEquals(listOf("female") to listOf("male"), ids[0])
        assertEquals(listOf("career") to listOf("family"), ids[1])
        assertEquals(listOf("female", "career") to listOf("male", "family"), ids[2])
        assertEquals(listOf("male") to listOf("female"), ids[4])
        assertEquals(listOf("male", "career") to listOf("female", "family"), ids[5])
    }

    @Test
    fun labelsAndInstructionsUseTheLanguage() {
        val p = plan(language = "it", sides = SideAssignment(listOf("male", "female"), listOf("career", "family")))
        assertEquals("it", p.language)
        assertEquals(listOf("Maschi", "Lavoro"), p.blocks[2].left.map { it.text })
        assertTrue(p.blocks[0].instructions.startsWith("In alto sono indicate 2 categorie"))
    }

    @Test
    fun aLanguageTheTestDoesNotHaveGivesTheDefaultOne() {
        assertEquals("en", plan(language = "fr").language)
        assertEquals("en", plan(language = null).language)
    }

    @Test
    fun sidesAreCounterbalanced() {
        val seen = (1..200).map { plan(seed = it).sides }.map { it.targets + it.attributes }.toSet()
        assertEquals(4, seen.size)
    }

    /**
     * The 1.x apps always read a positive D as "Male with Career", whichever
     * pairing came first. The plan's orientation fixes that.
     */
    @Test
    fun orientation() {
        val cases = listOf(
            Triple(listOf("male", "female"), listOf("career", "family"), 1.0),
            Triple(listOf("female", "male"), listOf("family", "career"), 1.0),
            Triple(listOf("female", "male"), listOf("career", "family"), -1.0),
            Triple(listOf("male", "female"), listOf("family", "career"), -1.0),
        )
        for ((targets, attributes, expected) in cases) {
            val p = plan(sides = SideAssignment(targets, attributes))
            assertEquals(expected, p.orientation(firstBlock = 3, reference = definition.reference), "$targets $attributes")
            assertEquals(expected > 0, p.pairsReferenceFirst(definition))
        }
    }

    @Test
    fun theResearcherCanFixWhichPairingComesFirst() {
        for (seed in 1..40) {
            assertTrue(plan(seed = seed, order = PairingOrder.REFERENCE_FIRST).pairsReferenceFirst(definition))
            assertTrue(!plan(seed = seed, order = PairingOrder.REFERENCE_LAST).pairsReferenceFirst(definition))
        }
        // Left and right stay random: the reference target is seen on both sides.
        val starts = (1..40).map { plan(seed = it, order = PairingOrder.REFERENCE_FIRST).sides.targets[0] }.toSet()
        assertEquals(setOf("male", "female"), starts)
    }

    @Test
    fun aFixedTestAlwaysStartsTheSameWay() {
        val fixed = definition.copy(counterbalancing = TestDefinition.Counterbalancing.FIXED)
        for (seed in 1..10) {
            assertEquals(SideAssignment(listOf("male", "female"), listOf("career", "family")), plan(fixed, seed).sides)
        }
    }
}
