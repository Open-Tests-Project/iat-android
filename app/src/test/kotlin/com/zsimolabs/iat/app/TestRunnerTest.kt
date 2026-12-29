package com.zsimolabs.iat.app

import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.Session
import com.zsimolabs.iat.core.Side
import com.zsimolabs.iat.core.TestDefinition
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The runner with a clock and frames a test moves by hand. */
class TestRunnerTest {
    private var clock = 1_000_000_000L
    private val waiting = mutableListOf<Pair<Long, () -> Unit>>()

    private val frames = object : FrameSource {
        var running = false
        override var frameNanos = 0L
        override fun start() { running = true }
        override fun stop() { running = false }
    }
    private val scheduler = Scheduler { milliseconds, block ->
        val entry = (clock + milliseconds * 1_000_000) to block
        waiting += entry
        return@Scheduler { waiting -= entry }
    }

    private fun runner(definition: TestDefinition = TestDefinition.bundled("gender-career")) = TestRunner(
        definition, "en", PairingOrder.REFERENCE_FIRST, " P01 ", frames, scheduler,
        now = { Instant.ofEpochMilli(clock / 1_000_000) }, nanoTime = { clock },
    )

    /** Lets [milliseconds] pass and runs what was waiting for them. */
    private fun pass(milliseconds: Long) {
        clock += milliseconds * 1_000_000
        for (entry in waiting.toList()) {
            if (entry.first <= clock) {
                waiting -= entry
                entry.second()
            }
        }
    }

    /** The screen draws the stimulus in a frame that reaches the screen at [frame]. */
    private fun draw(runner: TestRunner, frame: Long) {
        frames.frameNanos = frame
        runner.stimulusDrawn()
    }

    @Test
    fun `a stimulus comes after the interval, and its onset is the frame that drew it`() {
        val runner = runner()
        assertTrue(runner.isShowingInstructions)
        runner.startBlock()
        assertTrue(frames.running)
        assertFalse(runner.isStimulusVisible)
        pass(249)
        assertFalse(runner.isStimulusVisible, "the interval between trials is 250 ms")
        pass(1)
        assertTrue(runner.isStimulusVisible)

        // An answer before the stimulus was drawn is not an answer.
        val trial = assertNotNull(runner.trial)
        runner.respond(trial.correctSide, clock)
        assertTrue(runner.session.records.isEmpty())

        val onset = clock + 8_000_000
        draw(runner, onset)
        draw(runner, onset + 16_000_000) // a second drawing of the same stimulus changes nothing
        runner.respond(trial.correctSide, onset + 612_345_678)
        val record = runner.session.records.single()
        assertEquals(612.345678, record.latencyMs)
        assertEquals(0, record.errors)
        assertFalse(runner.isStimulusVisible)
    }

    @Test
    fun `a wrong answer shows the cross, and the latency runs to the right one`() {
        val runner = runner()
        runner.startBlock()
        pass(250)
        val trial = assertNotNull(runner.trial)
        val onset = clock
        draw(runner, onset)
        runner.respond(trial.correctSide.other, onset + 400_000_000)
        assertTrue(runner.showsError)
        assertTrue(runner.isStimulusVisible)
        runner.respond(trial.correctSide, onset + 900_000_000)
        assertFalse(runner.showsError)
        val record = runner.session.records.single()
        assertEquals(400.0, record.firstLatencyMs)
        assertEquals(900.0, record.latencyMs)
        assertEquals(1, record.errors)
    }

    @Test
    fun `a whole session ends with a score and a time`() {
        val runner = runner()
        var answered = 0
        while (!runner.session.isFinished) {
            if (runner.isShowingInstructions) {
                assertFalse(frames.running, "no frames are followed during instructions")
                runner.startBlock()
            }
            pass(250)
            val trial = assertNotNull(runner.trial)
            draw(runner, clock)
            // Slower in the blocks that pair Female with Career.
            val block = assertNotNull(runner.block).first
            runner.respond(trial.correctSide, clock + (if (block >= 5) 900 else 600) * 1_000_000L + answered % 7 * 10_000_000L)
            answered += 1
        }
        assertEquals(180, answered)
        assertEquals(Session.Phase.Finished, runner.phase)
        assertFalse(frames.running)
        assertNotNull(runner.finishedAt)
        val score = assertNotNull(runner.score())
        assertTrue(score.isValid)
        assertTrue(assertNotNull(score.d) > 0.65, "Male with Career was the faster pairing")
        assertTrue(waiting.isEmpty())
    }

    @Test
    fun `a session started by participant code has the order the code gives`() {
        fun first(code: String, definition: TestDefinition = TestDefinition.bundled("gender-career")) = TestRunner(
            definition, "en", PairingOrder.BY_PARTICIPANT, code, frames, scheduler,
            now = { Instant.ofEpochMilli(clock / 1_000_000) }, nanoTime = { clock },
        ).let { it.session.plan.pairsReferenceFirst(definition) }
        // The code as it was typed, spaces and all; several times, since the sides are drawn.
        repeat(20) {
            assertTrue(first(" P01 "), "an odd last digit: the reference pairing first")
            assertFalse(first("P02"), "an even one: last")
            assertTrue(first("bruno"), "no digit at the end: the hash decides")
            assertFalse(first("anna"))
            assertTrue(first("P01", TestDefinition.bundled("flowers-insects")), "the same in every test")
        }
    }

    @Test
    fun `stopping calls off the stimulus that was waiting`() {
        val runner = runner()
        runner.startBlock()
        runner.stop()
        assertFalse(frames.running)
        pass(1000)
        assertFalse(runner.isStimulusVisible)
        assertNull(runner.score())
    }

    @Test
    fun `a frame time that is far behind is not taken for the onset`() {
        val runner = runner()
        runner.startBlock()
        pass(250)
        frames.frameNanos = clock - 2_000_000_000 // the frames were not followed
        runner.stimulusDrawn()
        val trial = assertNotNull(runner.trial)
        runner.respond(trial.correctSide, clock + 500_000_000)
        assertEquals(500.0, runner.session.records.single().latencyMs)
    }

    @Test
    fun `an answer on the other area while nothing is shown is ignored`() {
        val runner = runner()
        runner.respond(Side.LEFT, clock)
        runner.startBlock()
        runner.respond(Side.LEFT, clock)
        assertTrue(runner.session.records.isEmpty())
        assertFalse(runner.showsError)
    }
}
