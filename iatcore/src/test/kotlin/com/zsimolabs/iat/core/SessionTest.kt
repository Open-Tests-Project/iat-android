package com.zsimolabs.iat.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {
    private val definition = genderCareer

    @Test
    fun responsesBeforeTheStimulusIsShownAreIgnored() {
        val session = Session(definition, plan())
        assertEquals(Session.ResponseOutcome.Ignored, session.respond(Side.LEFT, seconds(1.0)))
        session.startBlock()
        assertEquals(Session.ResponseOutcome.Ignored, session.respond(Side.LEFT, seconds(1.0)))
        assertTrue(!session.isStimulusShown)
        session.stimulusShown(seconds(2.0))
        assertTrue(session.isStimulusShown)
        val side = session.currentTrial!!.correctSide
        assertEquals(Session.ResponseOutcome.Correct(latencyMs = 500.0), session.respond(side, seconds(2.5)))
    }

    @Test
    fun errorsAddToTheLatencyAndAreCounted() {
        val session = Session(definition, plan())
        session.startBlock()
        session.stimulusShown(seconds(10.0))
        val side = session.currentTrial!!.correctSide
        assertEquals(Session.ResponseOutcome.Incorrect, session.respond(side.other, seconds(10.4)))
        assertEquals(Session.ResponseOutcome.Incorrect, session.respond(side.other, seconds(10.6)))
        assertEquals(Session.ResponseOutcome.Correct(latencyMs = 1000.0), session.respond(side, seconds(11.0)))
        val record = session.records.single()
        assertEquals(2, record.errors)
        assertEquals(400.0, record.firstLatencyMs)
        assertEquals(1000.0, record.latencyMs)
        assertEquals(0.0, record.onsetMs)
        assertEquals(Session.Phase.Trial(block = 0, trial = 1), session.phase)
    }

    @Test
    fun timesAreKeptToTheNanosecondTheScreenGave() {
        val session = Session(definition, plan())
        session.startBlock()
        session.stimulusShown(5_000_000_123)
        session.respond(session.currentTrial!!.correctSide, 5_612_345_801)
        session.stimulusShown(5_900_000_123)
        // A second report for the same stimulus changes nothing.
        session.stimulusShown(5_999_000_000)
        session.respond(session.currentTrial!!.correctSide, 5_900_000_000)
        assertEquals(612.345678, session.records[0].latencyMs)
        assertEquals(900.0, session.records[1].onsetMs)
        assertEquals(0.0, session.records[1].latencyMs, "a response stamped before its stimulus counts as 0 ms")
    }

    @Test
    fun aFullSessionRecordsEveryTrialAndMovesThroughTheBlocks() {
        val session = Session(definition, plan(seed = 7))
        play(session, wrongFirst = { _, trial -> trial % 9 == 0 }) { _, _, _ -> 0.7 }
        assertTrue(session.isFinished)
        assertNull(session.currentBlock)
        assertNull(session.currentTrial)
        assertEquals(180, session.records.size)
        assertEquals(
            mapOf(1 to 20, 2 to 20, 3 to 20, 4 to 40, 5 to 20, 6 to 20, 7 to 40),
            session.latenciesByBlock.mapValues { it.value.size },
        )
        assertEquals(
            listOf(20, 20, 20, 40, 20, 20, 40).sumOf { (it + 8) / 9 },
            session.records.count { it.errors > 0 },
        )
        assertEquals((1..20).toList(), session.records.filter { it.block == 3 }.map { it.trial })
    }

    /**
     * Slower blocks 6 and 7 mean the block 3/4 pairing was easier. Whether that
     * is "Male with Career" depends on the sides chosen for the session.
     */
    @Test
    fun theScoreIsOrientedToTheReference() {
        val cases = listOf(
            listOf("male", "female") to 0,   // blocks 3/4 pair Male with Career
            listOf("female", "male") to 6,   // blocks 3/4 pair Female with Career
        )
        for ((targets, expectedBand) in cases) {
            val sides = SideAssignment(targets, listOf("career", "family"))
            val session = Session(definition, plan(seed = 3, sides = sides))
            // Slightly different latencies per trial so the blocks have variance.
            play(session) { block, _, answered ->
                (if (block.number == 6 || block.number == 7) 1.0 else 0.6) + (answered % 11) * 0.01
            }
            val result = session.score()
            assertTrue(result.isValid)
            assertTrue(result.rawD!! > 0.65)
            assertEquals(expectedBand, result.band)
            assertEquals(120, result.trialCount)
            assertTrue(session.interpretation(result)!!.endsWith(definition.texts.getValue("en").interpretation[expectedBand]))
        }
    }

    @Test
    fun tooManyFastResponsesIsNotValid() {
        val session = Session(definition, plan())
        play(session) { _, _, _ -> 0.2 }
        val result = session.score()
        assertTrue(!result.isValid)
        assertEquals(120, result.fastCount)
        assertNull(session.interpretation(result))
    }

    @Test
    fun thereIsNoScoreBeforeTheScoredBlocksAreDone() {
        val session = Session(definition, plan())
        assertFailsWith<DScore.ScoringException.MissingBlock> { session.score() }
    }
}
