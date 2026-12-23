package com.zsimolabs.iat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The single-target example of the shared repository: Coffee, sorted with Bad and Good. */
class SingleTargetTest {
    private val definition = coffee

    private fun ids(labels: List<SessionPlan.Label>) = labels.map { it.categoryId }

    @Test
    fun theExampleIsASingleTargetTest() {
        assertTrue(definition.isSingleTarget)
        assertEquals(listOf("coffee"), definition.targets.map { it.id })
        assertEquals(listOf("bad", "good"), definition.attributes.map { it.id })
        assertEquals(listOf(20, 48, 48, 48, 48), definition.blocks.map { it.trials })
        assertEquals(listOf(2, 3, 3, 3, 3), definition.blocks.map { definition.categoriesShown(it) })
        assertEquals(emptyList(), definition.problems())
    }

    @Test
    fun oneTargetSlotIsEmptyAndTheAttributesKeepTheirSides() {
        val starts = mutableSetOf<List<String>>()
        for (seed in 1..60) {
            val plan = plan(definition, seed)
            assertEquals(listOf("bad", "good"), plan.sides.attributes)
            assertEquals(listOf("", "coffee"), plan.sides.targets.sorted())
            starts += plan.sides.targets
            for (block in plan.blocks) {
                assertEquals("bad", block.left.last().categoryId)
                assertEquals("good", block.right.last().categoryId)
            }
        }
        assertEquals(setOf(listOf("coffee", ""), listOf("", "coffee")), starts, "both starting sides occur")
    }

    @Test
    fun combinedBlocksShowTheTargetOnOneSideOnly() {
        val plan = plan(definition, seed = 4)
        assertEquals(listOf("bad"), ids(plan.blocks[0].left))
        assertEquals(listOf("good"), ids(plan.blocks[0].right))
        assertTrue(!plan.blocks[0].isScored)
        val targetStartsLeft = plan.sides.targets[0] == "coffee"
        for ((index, block) in plan.blocks.withIndex().drop(1)) {
            val onLeft = (index <= 2) == targetStartsLeft
            assertEquals(if (onLeft) listOf("coffee", "bad") else listOf("bad"), ids(block.left))
            assertEquals(if (onLeft) listOf("good") else listOf("coffee", "good"), ids(block.right))
            assertTrue(block.isScored)
        }
    }

    @Test
    fun everyMiniBlockHasSevenSevenAndTen() {
        for (seed in 1..5) {
            val plan = plan(definition, seed)
            assertEquals(20, plan.blocks[0].trials.size)
            assertEquals(10, plan.blocks[0].trials.count { it.categoryId == "bad" })
            for (block in plan.blocks.drop(1)) {
                assertEquals(48, block.trials.size)
                val targetSide = block.trials.first { it.role == TestDefinition.Role.TARGET }.correctSide
                for (mini in block.trials.chunked(24)) {
                    assertEquals(7, mini.count { it.role == TestDefinition.Role.TARGET })
                    assertEquals(7, mini.count { it.role == TestDefinition.Role.ATTRIBUTE && it.correctSide == targetSide })
                    assertEquals(10, mini.count { it.role == TestDefinition.Role.ATTRIBUTE && it.correctSide != targetSide })
                    // 14 responses on the target's side, 10 on the other: 58% and 42%.
                    assertEquals(14, mini.count { it.correctSide == targetSide })
                }
            }
        }
    }

    @Test
    fun aCategoryUsesAllItsWordsBeforeRepeatingAny() {
        val block = plan(definition, seed = 8).blocks[1]
        // 14 target trials over 8 words: each word once before any comes back.
        val words = block.trials.filter { it.role == TestDefinition.Role.TARGET }.map { it.stimulus }
        assertEquals(14, words.size)
        assertEquals(8, words.toSet().size)
        assertEquals(2, words.groupingBy { it }.eachCount().values.max())
    }

    @Test
    fun theResearcherCanFixWhichPairingComesFirst() {
        for (seed in 1..30) {
            val first = plan(definition, seed, order = PairingOrder.REFERENCE_FIRST)
            assertTrue(first.pairsReferenceFirst(definition))
            assertEquals(listOf("bad", "good"), first.sides.attributes, "the attributes do not move")
            assertEquals(listOf("coffee", "good"), ids(first.blocks[1].right))

            val last = plan(definition, seed, order = PairingOrder.REFERENCE_LAST)
            assertTrue(!last.pairsReferenceFirst(definition))
            assertEquals(listOf("coffee", "bad"), ids(last.blocks[1].left))
        }
    }

    @Test
    fun aPositiveScoreMeansTheTargetWentWithTheReferenceAttribute() {
        for (order in listOf(PairingOrder.REFERENCE_FIRST, PairingOrder.REFERENCE_LAST)) {
            val session = Session(definition, plan(definition, seed = 11, order = order))
            // Slower whenever Coffee shares a side with Bad.
            play(session) { block, _, answered ->
                val withBad = block.left.any { it.categoryId == "coffee" }
                (if (withBad) 0.95 else 0.65) + (answered % 9) * 0.01
            }
            val score = session.score()
            assertTrue(score.isValid)
            assertTrue(score.d!! > 0.65, "$order")
            assertEquals(0, score.band)
            assertEquals(192, score.trialCount)
            assertEquals(
                "which suggests a strong positive automatic attitude toward Coffee.",
                session.interpretation(score),
            )
        }
    }
}
