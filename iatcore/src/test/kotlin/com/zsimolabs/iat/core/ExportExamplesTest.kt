package com.zsimolabs.iat.core

import java.io.File
import java.time.Instant
import java.util.UUID
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The saved sessions of the shared repository (`iat/export/sessions.json`)
 * and the three tables every app must write from them, byte for byte:
 * `trials.csv`, `sessions.csv` and `codebook.csv`.
 *
 * The sessions were made by the script below, so they can be made again:
 *
 *     IAT_WRITE_EXAMPLES=/some/folder ./gradlew test
 *
 * writes the four files to that folder. They go to `iat/export` of
 * `open-tests-spec`, where a reference written apart from any app has to
 * give the same three tables, and come back here as shared files.
 */
class ExportExamplesTest {
    @Test
    fun theSavedSessionsGiveTheThreeTables() {
        val records = SessionRecord.loadAll(resource("export/sessions.json"))
        assertEquals(5, records.size)
        assertEquals(resource("export/trials.csv"), SessionRecord.trialsCsv(records))
        assertEquals(resource("export/sessions.csv"), SessionRecord.sessionsCsv(records))
        assertEquals(resource("export/codebook.csv"), SessionRecord.codebookCsv(records))
    }

    @Test
    fun theScriptGivesTheSavedSessions() {
        val made = exampleSessions()
        System.getenv("IAT_WRITE_EXAMPLES")?.takeIf { it.isNotEmpty() }?.let { folder ->
            File(folder).mkdirs()
            File(folder, "sessions.json").writeText(SessionRecord.jsonArray(made) + "\n")
            File(folder, "trials.csv").writeText(SessionRecord.trialsCsv(made))
            File(folder, "sessions.csv").writeText(SessionRecord.sessionsCsv(made))
            File(folder, "codebook.csv").writeText(SessionRecord.codebookCsv(made))
            println("Example sessions written to $folder")
        }
        assertEquals(made, SessionRecord.loadAll(resource("export/sessions.json")))
    }

    @Test
    fun theSavedScoresAreThoseOfTheirTrials() {
        for (record in SessionRecord.loadAll(resource("export/sessions.json"))) {
            val latencies = record.trials.groupBy({ it.block }, { it.latencyMs })
            val again = try {
                DScore.compute(latencies, record.scoring, if (record.referencePairingFirst) 1.0 else -1.0)
            } catch (_: DScore.ScoringException) {
                null
            }
            assertEquals(record.score, again, record.participant)
            assertEquals(record.score == null, record.scoreError != null)
            for (block in record.blocks) {
                assertTrue(record.trials.count { it.block == block.number } <= block.trials)
            }
        }
    }

    @Test
    fun theExamplesCoverWhatTheyAreFor() {
        val records = SessionRecord.loadAll(resource("export/sessions.json")).associateBy { it.participant }
        val first = records.getValue("P-01")
        assertEquals("before", first.timePoint)
        assertEquals(64, first.test.fileSha256?.length)
        assertTrue(first.referencePairingFirst)
        assertEquals(1, first.quality.slowTrials)
        assertTrue(first.score!!.let { it.isValid && it.fastCount > 0 })
        assertNull(first.environment.responseInput)
        assertEquals(SessionRecord.ResponseInput.TOUCH, first.environment.input)

        val second = records.getValue("P-02, \"pilot\"")
        assertTrue(!second.referencePairingFirst && second.score!!.isValid)
        assertNull(second.test.fileSha256)
        assertEquals("Android", second.environment.system)
        // The number is one app's: the examples have a 1 from Android and a 2 from an iPad, and three without.
        assertEquals(1, second.environment.measurementVersion)
        assertEquals(listOf(null, 1, null, 2, null), records.values.map { it.environment.measurementVersion })
        assertEquals(239_650, second.finishedAt.toEpochMilli() - second.startedAt.toEpochMilli())

        val tooFast = records.getValue("")
        assertEquals(false, tooFast.score?.isValid)
        assertNull(tooFast.score?.d)
        assertNull(tooFast.environment.displayHz)
        assertNull(tooFast.quality.dOdd)

        val single = records.getValue("P-03")
        assertEquals("", single.sides.targets.first())
        assertEquals(SessionRecord.ResponseInput.KEYBOARD, single.environment.responseInput)
        assertEquals(TestDefinition.ScoringRules.Pooling.POOLED, single.scoring.pooling)
        assertTrue(single.score!!.trialCount < single.quality.trials - single.quality.slowTrials)

        val stopped = records.getValue("P-04")
        assertNull(stopped.score)
        assertEquals("missingBlock(7)", stopped.scoreError)
        assertEquals(140, stopped.trials.size)
        assertEquals(SessionRecord.ResponseInput.TOUCH, stopped.environment.responseInput)
    }
}

/**
 * Its own small generator (SplitMix64), so that the sessions do not depend on
 * the one a version of Kotlin happens to have.
 */
private class Scripted(seed: Long) : Random() {
    private var state = seed

    private fun next(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    override fun nextBits(bitCount: Int): Int = if (bitCount == 0) 0 else (next() ushr (64 - bitCount)).toInt()

    /** A whole number from 0 up to, not including, [until]. */
    fun below(until: Int): Int = ((next() ushr 11) % until).toInt()

    fun chance(percent: Int): Boolean = below(100) < percent
}

private const val MS = 1_000_000L

/** As the iOS app wrote it before a participant could answer with a keyboard: it does not say how. */
private val iPhone = SessionRecord.Environment(
    app = "com.zsimolabs.iat", appVersion = "2.0", appBuild = "14",
    deviceModel = "iPhone17,3", system = "iOS", systemVersion = "26.2", displayHz = 120.0,
    onsetClock = "CADisplayLink.targetTimestamp of the first frame after the stimulus was set (resolution: one display frame)",
    responseClock = "UITouch.timestamp at touch-down on the response button (same time base as the onset)",
)

private val iPadWithKeyboard = SessionRecord.Environment(
    app = "com.zsimolabs.iat", appVersion = "2.1", appBuild = "15", measurementVersion = 2,
    deviceModel = "iPad16,3", system = "iPadOS", systemVersion = "26.2", displayHz = 120.0,
    onsetClock = "CADisplayLink.targetTimestamp of the first frame after the stimulus was set (resolution: one display frame)",
    responseClock = "UIPress.timestamp at key-down of the E or I key of a hardware keyboard (same time base as the onset; the keyboard's own delay is not measured)",
    responseInput = SessionRecord.ResponseInput.KEYBOARD,
    windowWidth = 834.0, windowHeight = 1210.0, textScale = 1.0,
)

/**
 * A Pixel 9 is 1080 by 2424 pixels at 2.625 pixels to the dp, so its sizes in
 * dp are not round: the tables give them to one decimal.
 */
private fun android(displayHz: Double?, sizes: Boolean = false) = SessionRecord.Environment(
    windowWidth = if (sizes) 1080 / 2.625 else null, windowHeight = if (sizes) 2424 / 2.625 else null,
    textScale = if (sizes) 1.15 else null,
    // The session that says the size of its window was saved by an app that also had the number.
    measurementVersion = if (sizes) 1 else null,
    app = "your.zsimolabs.iat", appVersion = "2.0", appBuild = "7",
    deviceModel = "Pixel 9", system = "Android", systemVersion = "16", displayHz = displayHz,
    onsetClock = "Choreographer frame time of the first frame after the stimulus was set (resolution: one display frame)",
    responseClock = "MotionEvent.getEventTimeNanos at touch-down on the response button (same time base as the onset)",
    responseInput = SessionRecord.ResponseInput.TOUCH,
)

/**
 * Plays a session as a participant with these habits would: [fast] and
 * [slow] are the usual latencies, in milliseconds, of the blocks that show
 * the pairing the participant finds easy and the other one. Returns the
 * session and how long it took, in milliseconds.
 */
private fun played(
    definition: TestDefinition,
    plan: SessionPlan,
    seed: Long,
    easyIsReference: Boolean,
    fast: Int,
    slow: Int,
    wrongPercent: Int,
    hastyPercent: Int = 1,
    verySlowAt: Pair<Int, Int>? = null,
    stopAfterBlock: Int? = null,
): Pair<Session, Long> {
    val script = Scripted(seed)
    val session = Session(definition, plan)
    var clock = 5_000_000 * MS + script.below(1_000_000)
    val start = clock
    while (!session.isFinished) {
        val phase = session.phase
        if (phase is Session.Phase.Instructions) {
            if (stopAfterBlock != null && plan.blocks[phase.block].number > stopAfterBlock) break
            session.startBlock()
            clock += (4_000 + script.below(6_000)) * MS
            continue
        }
        phase as Session.Phase.Trial
        val block = session.currentBlock!!
        val trial = session.currentTrial!!
        // The next word appears a quarter of a second later, on a frame of a 120 Hz display.
        clock += 250 * MS
        clock += 8_333_333L - clock % 8_333_333L
        session.stimulusShown(clock)

        val combined = block.left.size > 1
        val showsReference = plan.orientation(block.number, definition.reference) > 0
        val usual = if (!combined) fast - 60 else if (showsReference == easyIsReference) fast else slow
        // Four draws added up: most latencies near the usual one, a few far from it.
        val spread = (0 until 4).sumOf { script.below(usual / 2) } - usual
        var latency = (usual + spread).toLong() * MS + script.below(20) * 50_000L
        if (script.chance(hastyPercent)) latency = (170 + script.below(125)) * MS + script.below(20) * 50_000L
        if (verySlowAt == block.number to phase.trial + 1) latency = 12_345_650_000L
        if (script.chance(wrongPercent)) {
            val firstTry = latency * (45 + script.below(30)) / 100
            check(session.respond(trial.correctSide.other, clock + firstTry) == Session.ResponseOutcome.Incorrect)
            latency += (250 + script.below(300)) * MS
        }
        clock += latency
        session.respond(trial.correctSide, clock)
    }
    return session to (clock - start) / MS + 6_000 + script.below(100) * 10 + 7
}

private fun record(
    played: Pair<Session, Long>,
    participant: String,
    started: String,
    environment: SessionRecord.Environment,
    id: String,
    sha256: String? = null,
    timePoint: String? = null,
    lengthMs: Long? = null,
): SessionRecord {
    val startedAt = Instant.parse(started)
    return SessionRecord.of(
        session = played.first, participant = participant,
        startedAt = startedAt, finishedAt = startedAt.plusMillis(lengthMs ?: played.second),
        environment = environment, testFileSha256 = sha256, timePoint = timePoint, id = UUID.fromString(id),
    )
}

/** The five sessions of `iat/export/sessions.json`, and what each is there for. */
fun exampleSessions(): List<SessionRecord> {
    val study = TestFile.read(resource("examples/coffee-tea-study.json").toByteArray())
    val coffeeTea = TestDefinition.load(resource("examples/coffee-tea.json"))
    val singleTarget = TestDefinition.load(resource("examples/coffee-single-target.json"))

    // 1. An ordinary session of a study file, on an iPhone: the reference
    //    pairing first, a time point, a few wrong and hasty answers, and one
    //    answer slower than ten seconds, which the score leaves out. It was
    //    saved before a session said what it was answered with: the tables
    //    say touch.
    val first = SessionPlan.create(
        study.definition, "en", null, study.study?.pairingOrder ?: PairingOrder.RANDOM, Scripted(11),
    )
    // 2. On Android, the reversed pairing first, and a participant code with
    //    a comma and quotes in it, which the tables have to put in quotes.
    val second = SessionPlan.create(coffeeTea, "en", null, PairingOrder.REFERENCE_LAST, Scripted(12))
    // 3. Too many hasty answers: not valid, no score. No participant code,
    //    and a display whose refresh rate is not known.
    val third = SessionPlan.create(coffeeTea, "en", null, PairingOrder.RANDOM, Scripted(13))
    // 4. A single-target test that starts with the target on the right, so
    //    that the left target is empty. One ratio for all blocks, and answers
    //    under 400 ms left out of the score. Answered on an iPad with a
    //    hardware keyboard.
    val fourth = SessionPlan.create(
        singleTarget, "en", SideAssignment(listOf(SideAssignment.EMPTY_SLOT, "coffee"), listOf("good", "bad")),
        PairingOrder.RANDOM, Scripted(14),
    )
    // 5. Stopped before the last block: no score, and the reason in words.
    val fifth = SessionPlan.create(coffeeTea, "en", null, PairingOrder.REFERENCE_FIRST, Scripted(15))

    return listOf(
        record(
            played(study.definition, first, seed = 21, easyIsReference = true, fast = 640, slow = 860,
                wrongPercent = 6, hastyPercent = 2, verySlowAt = 4 to 17),
            participant = "P-01", started = "2027-01-15T08:00:00.000Z", environment = iPhone,
            id = "5B0C1E2A-0001-4A6B-9C3D-1F2E3A4B5C01", sha256 = study.sha256, timePoint = "  before ",
        ),
        record(
            played(coffeeTea, second, seed = 22, easyIsReference = false, fast = 700, slow = 820, wrongPercent = 9),
            participant = "P-02, \"pilot\"", started = "2027-01-15T09:30:12.480Z", environment = android(90.0, sizes = true),
            id = "5B0C1E2A-0002-4A6B-9C3D-1F2E3A4B5C02",
            // Ends on half a tenth of a second, which the sessions table rounds up.
            lengthMs = 239_650,
        ),
        record(
            played(coffeeTea, third, seed = 23, easyIsReference = true, fast = 520, slow = 560,
                wrongPercent = 20, hastyPercent = 18),
            participant = "", started = "2027-01-16T14:05:59.999Z", environment = android(null),
            id = "5B0C1E2A-0003-4A6B-9C3D-1F2E3A4B5C03",
        ),
        record(
            played(singleTarget, fourth, seed = 24, easyIsReference = true, fast = 560, slow = 640,
                wrongPercent = 5, hastyPercent = 6),
            participant = "P-03", started = "2027-01-17T10:15:00.250Z", environment = iPadWithKeyboard,
            id = "5B0C1E2A-0004-4A6B-9C3D-1F2E3A4B5C04",
        ),
        record(
            played(coffeeTea, fifth, seed = 25, easyIsReference = true, fast = 680, slow = 900,
                wrongPercent = 7, stopAfterBlock = 6),
            participant = "P-04", started = "2027-01-18T16:40:03.000Z",
            environment = iPhone.copy(
                appVersion = "2.1", appBuild = "15", responseInput = SessionRecord.ResponseInput.TOUCH,
                windowWidth = 402.0, windowHeight = 874.0, textScale = 1.35,
            ),
            id = "5B0C1E2A-0005-4A6B-9C3D-1F2E3A4B5C05", timePoint = "2",
        ),
    )
}
