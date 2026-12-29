package com.zsimolabs.iat.core

import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionRecordTest {
    private val environment = SessionRecord.Environment(
        app = "your.zsimolabs.iat", appVersion = "2.0", appBuild = "1",
        deviceModel = "Pixel 9", system = "Android", systemVersion = "16", displayHz = 120.0,
        onsetClock = "frame time", responseClock = "touch time",
    )
    private val start = Instant.parse("2027-01-15T08:00:00.000Z")

    private fun record(
        session: Session,
        participant: String = "P-01",
        timePoint: String? = null,
        finished: Instant = start.plusMillis(265_650),
    ) = SessionRecord.of(
        session, participant, start, finished, environment,
        timePoint = timePoint, id = UUID.fromString("5b0c1e2a-0001-4a6b-9c3d-1f2e3a4b5c01"),
    )

    private fun finished(): Session = Session(genderCareer, plan()).also { session ->
        play(session, wrongFirst = { _, trial -> trial % 9 == 0 }) { block, _, answered ->
            (if (block.number in listOf(3, 4)) 0.6 else 0.8) + (answered % 7) * 0.031
        }
    }

    @Test
    fun aRecordHoldsWhatTheSessionWas() {
        val session = finished()
        val record = record(session, timePoint = "  before ")
        assertEquals(SessionRecord.FORMAT, record.format)
        assertEquals("before", record.timePoint)
        assertEquals(session.records, record.trials)
        assertEquals(session.score(), record.score)
        assertNull(record.scoreError)
        assertEquals(genderCareer.scoring, record.scoring)
        assertEquals(session.plan.blocks.map { it.trials.size }, record.blocks.map { it.trials })
        assertEquals(session.plan.pairsReferenceFirst(genderCareer), record.referencePairingFirst)
        assertEquals(265.65, record.durationSeconds)
        assertNull(record(session, timePoint = "   ").timePoint)
    }

    @Test
    fun aRecordReadsBackAsItWasWritten() {
        val record = record(finished(), participant = "P-02, \"pilot\"", timePoint = "2")
        val text = record.toJson()
        assertEquals(record, SessionRecord.load(text))
        assertTrue("\"id\": \"5B0C1E2A-0001-4A6B-9C3D-1F2E3A4B5C01\"" in text, "the id is written in capitals")
        assertTrue("\"startedAt\": \"2027-01-15T08:00:00.000Z\"" in text)
        assertTrue("\"categoryID\"" in text && "\"timePoint\": \"2\"" in text)
        // What is not there is left out, not written as null.
        assertTrue("null" !in record(finished()).toJson())
        assertTrue("responseInput" !in text, "a record that does not say what it was answered with stays so")

        val later = record.copy(id = UUID.randomUUID(), startedAt = start.plusSeconds(60))
        assertEquals(listOf(record, later), SessionRecord.loadAll(SessionRecord.jsonArray(listOf(later, record))))
    }

    @Test
    fun theMeasurementVersionIsSavedWhenTheAppGivesIt() {
        val session = finished()
        // A record from before the apps saved the number: it is not written, and reads back without it.
        val before = record(session)
        assertTrue("measurementVersion" !in before.toJson())
        assertNull(SessionRecord.load(before.toJson()).environment.measurementVersion)

        val saved = SessionRecord.of(
            session, "P-01", start, start.plusMillis(265_650), environment.copy(measurementVersion = measurementVersion),
        )
        assertTrue("\"appBuild\": \"1\",\n        \"measurementVersion\": 1," in saved.toJson(), saved.toJson().takeLast(900))
        assertEquals(1, SessionRecord.load(saved.toJson()).environment.measurementVersion)

        val columns = SessionRecord.sessionColumns()
        assertEquals(listOf("d_even", "measurement_version", "d_pair_1", "d_pair_2"), columns.takeLast(4))
        assertEquals("", csvRows(SessionRecord.sessionsCsv(listOf(before)))[1][columns.indexOf("measurement_version")])
        assertEquals("1", csvRows(SessionRecord.sessionsCsv(listOf(saved)))[1][columns.indexOf("measurement_version")])
        val row = csvRows(SessionRecord.sessionsCsv(listOf(saved.copy(environment = saved.environment.copy(measurementVersion = 12)))))[1]
        assertEquals("12", row[columns.indexOf("measurement_version")])
        val entry = SessionRecord.codebook().single { it.column == "measurement_version" }
        assertEquals(SessionRecord.CodebookEntry.File.SESSIONS, entry.file)
        assertEquals(SessionRecord.CodebookEntry.Kind.INTEGER, entry.kind)
    }

    @Test
    fun timesAndIdsAreReadInTheFormsOtherAppsMayWrite() {
        val text = record(finished()).toJson()
            .replace("2027-01-15T08:00:00.000Z", "2027-01-15T08:00:00Z")
            .replace("5B0C1E2A-0001-4A6B-9C3D-1F2E3A4B5C01", "5b0c1e2a-0001-4a6b-9c3d-1f2e3a4b5c01")
        val record = SessionRecord.load(text)
        assertEquals(start, record.startedAt)
        assertTrue(SessionRecord.trialsCsv(listOf(record)).lines()[1].startsWith("5B0C1E2A-0001-"))
        // A time is kept to the millisecond, the nearest one.
        assertEquals("2027-01-15T08:00:00.001Z", Timestamp.text(Instant.parse("2027-01-15T08:00:00.000500Z")))
        assertEquals("2027-01-15T08:00:00.000Z", Timestamp.text(Instant.parse("2027-01-15T08:00:00.000499Z")))
    }

    @Test
    fun aFileThatIsNotASessionOfThisVersionIsRefused() {
        val text = record(finished()).toJson()
        assertEquals(
            SessionRecordException.UnsupportedFormat("open-tests/iat-session", 2),
            assertFailsWith<SessionRecordException> {
                SessionRecord.load(text.replace("\"formatVersion\": 1", "\"formatVersion\": 2"))
            },
        )
        assertFailsWith<SessionRecordException.UnsupportedFormat> {
            SessionRecord.load(text.replace("open-tests/iat-session", "open-tests/trail-session"))
        }
        assertFailsWith<SessionRecordException.Unreadable> { SessionRecord.load("hello") }
        assertFailsWith<SessionRecordException.Unreadable> { SessionRecord.load(text.replace("\"participant\"", "\"who\"")) }
        assertFailsWith<SessionRecordException.Unreadable> {
            SessionRecord.load(text.replace("\"errors\": 0", "\"errors\": \"0\""))
        }
        assertFailsWith<SessionRecordException.Unreadable> {
            SessionRecord.load(text.replace("2027-01-15T08:00:00.000Z", "15/01/2027"))
        }
    }

    @Test
    fun aSessionThatWasStoppedHasNoScoreAndSaysWhichBlockIsMissing() {
        val session = Session(genderCareer, plan())
        var clock = seconds(10.0)
        // Blocks 1 to 3, then nothing: blocks 4, 6 and 7 are missing, and the first is named.
        while (session.phase != Session.Phase.Instructions(3)) {
            if (session.phase is Session.Phase.Instructions) session.startBlock()
            clock += seconds(0.25)
            session.stimulusShown(clock)
            clock += seconds(0.6)
            session.respond(session.currentTrial!!.correctSide, clock)
        }
        val record = record(session)
        assertNull(record.score)
        assertEquals("missingBlock(4)", record.scoreError)
        assertEquals(60, record.trials.size)
        val row = SessionRecord.sessionsCsv(listOf(record)).lines()[1].split(",")
        val columns = SessionRecord.sessionColumns()
        assertEquals("", row[columns.indexOf("valid")])
        assertEquals("", row[columns.indexOf("d_score")])
        assertEquals("missingBlock(4)", row[columns.indexOf("score_error")])
        assertEquals("", row[columns.indexOf("d_odd")])
        // Every latency is the same, so there is nothing to divide by.
        assertEquals(
            "noVariance(blocks: [3, 6])",
            record(Session(genderCareer, plan()).also { play(it) { _, _, _ -> 0.5 } }).scoreError,
        )
    }

    /** Each of these was written by the iOS core, on macOS 27.3.1, from the same number. */
    @Test
    fun numbersAreRoundedAsIosRoundsThem() {
        val cases = listOf(
            Triple(864.55, 1, "864.6"), Triple(498.85, 1, "498.8"), Triple(0.35, 1, "0.4"), Triple(0.45, 1, "0.4"),
            Triple(0.25, 1, "0.2"), Triple(0.15, 1, "0.2"), Triple(2.5, 0, "2"), Triple(3.5, 0, "4"),
            Triple(120.5, 0, "120"), Triple(59.94, 0, "60"), Triple(0.125, 2, "0.12"),
            Triple(0.0000005, 6, "0.000000"), Triple(-0.0000004, 6, "-0.000000"), Triple(-0.0, 6, "-0.000000"),
            Triple(1.0000005, 6, "1.000000"), Triple(0.1234565, 6, "0.123456"), Triple(0.1234575, 6, "0.123458"),
            Triple(12345.65, 1, "12345.6"), Triple(0.0, 1, "0.0"), Triple(-0.760991, 6, "-0.760991"),
        )
        for ((value, decimals, expected) in cases) {
            assertEquals(expected, SessionRecord.fixed(value, decimals), "$value to $decimals decimals")
        }
        // The shortest text that reads back as the number, found without Double.toString.
        for (value in listOf(864.55, 0.1, 1.0 / 3, 1e22, 123456789.125, 0.30000000000000004)) {
            assertEquals(value.toBigDecimal().stripTrailingZeros(), SessionRecord.shortest(value).stripTrailingZeros())
        }
        // The smallest number there is: one digit is enough (Java itself writes 4.9E-324).
        assertEquals("5E-324", SessionRecord.shortest(Double.MIN_VALUE).toString())
    }

    @Test
    fun theLengthOfASessionRoundsHalfATenthUp() {
        assertEquals("265.7", SessionRecord.tenths(265_650))
        assertEquals("239.7", SessionRecord.tenths(239_650))
        assertEquals("265.6", SessionRecord.tenths(265_649))
        assertEquals("0.1", SessionRecord.tenths(50))
        assertEquals("0.0", SessionRecord.tenths(49))
        assertEquals("0.0", SessionRecord.tenths(0))
        // A clock that was set back during the session.
        assertEquals("-0.2", SessionRecord.tenths(-250))
        assertEquals("-0.3", SessionRecord.tenths(-251))
    }

    @Test
    fun theTablesSayWhatASessionWasAnsweredWith() {
        val session = finished()
        fun input(environment: SessionRecord.Environment): List<String> {
            val record = SessionRecord.of(session, "P", start, start.plusSeconds(200), environment)
            val trial = SessionRecord.trialsCsv(listOf(record)).lines()[1].split(",")
            val row = SessionRecord.sessionsCsv(listOf(record)).lines()[1].split(",")
            return listOf(
                trial[SessionRecord.trialColumns.indexOf("response_input")],
                row[SessionRecord.sessionColumns().indexOf("response_input")],
            )
        }
        // A session saved before there was a choice was answered by touch.
        assertEquals(listOf("touch", "touch"), input(environment))
        assertEquals(listOf("touch", "touch"), input(environment.copy(responseInput = SessionRecord.ResponseInput.TOUCH)))
        assertEquals(
            listOf("keyboard", "keyboard"),
            input(environment.copy(responseInput = SessionRecord.ResponseInput.KEYBOARD)),
        )
        assertEquals("response_input", SessionRecord.trialColumns.last())
        val text = SessionRecord.of(
            session, "P", start, start.plusSeconds(200),
            environment.copy(responseInput = SessionRecord.ResponseInput.KEYBOARD),
        ).toJson()
        assertTrue("\"responseInput\": \"keyboard\"" in text)
        assertFailsWith<SessionRecordException.Unreadable> {
            SessionRecord.load(text.replace("\"keyboard\"", "\"voice\""))
        }
    }

    @Test
    fun aFieldWithACommaAQuoteOrALineBreakIsQuoted() {
        assertEquals(
            "a,\"b,c\",\"say \"\"hi\"\"\",\"two\nlines\",\"old\rmac\",plain text\n",
            SessionRecord.csv(listOf(listOf("a", "b,c", "say \"hi\"", "two\nlines", "old\rmac", "plain text"))),
        )
    }

    @Test
    fun theQualityFiguresFollowFromTheTrials() {
        val record = record(finished())
        val quality = record.quality
        val scored = record.trials.filter { it.block in listOf(3, 4, 6, 7) }
        assertEquals(120, quality.trials)
        assertEquals(scored.count { it.errors > 0 }.toDouble() / 120, quality.errorRate)
        assertEquals(0, quality.slowTrials)
        assertEquals(DScore.mean(listOf(3, 6, 4, 7).flatMap { block -> scored.filter { it.block == block } }.map { it.latencyMs }),
            quality.meanLatencyMs)
        // With per-pair scoring, D is the mean of the pairs' ratios.
        val pairs = quality.dPairs.map { assertNotNull(it) }
        assertEquals(record.score!!.d!!, (pairs[0] + pairs[1]) / 2, 1e-12)
        val odd = assertNotNull(quality.dOdd)
        val even = assertNotNull(quality.dEven)
        assertTrue(odd != even && odd > 0 == even > 0)
    }

    @Test
    fun theCodebookDescribesEveryColumn() {
        val entries = SessionRecord.codebook(pairs = 3)
        assertEquals(
            SessionRecord.trialColumns.map { "trials.$it" } + SessionRecord.sessionColumns(3).map { "sessions.$it" },
            entries.map { "${it.file.id}.${it.column}" },
        )
        assertTrue(entries.all { it.description.endsWith(".") })
        assertEquals("d_pair_3", SessionRecord.sessionColumns(3).last())
        assertEquals("d_pair_2", SessionRecord.sessionColumns(1).last())
        assertEquals(listOf("file", "column", "type", "description").joinToString(","),
            SessionRecord.codebookCsv().lines().first())
    }

    @Test
    fun theReliabilityOfASampleComesFromItsHalves() {
        // By hand: r = 0.5, and 2r / (1 + r) = 2/3.
        val known = assertNotNull(SplitHalfReliability.ofHalves(listOf(1.0 to 1.0, 2.0 to 3.0, 3.0 to 2.0)))
        assertEquals(3, known.sessions)
        assertEquals(0.5, known.correlation, 1e-12)
        assertEquals(2.0 / 3, known.spearmanBrown, 1e-12)
        assertNull(SplitHalfReliability.ofHalves(listOf(1.0 to 1.0, 2.0 to 3.0)), "fewer than three sessions")
        assertNull(SplitHalfReliability.ofHalves(listOf(1.0 to 1.0, 1.0 to 3.0, 1.0 to 2.0)), "a half that does not vary")
        assertNull(SplitHalfReliability.ofHalves(listOf(1.0 to 3.0, 2.0 to 2.0, 3.0 to 1.0)), "r of -1")
        // Sessions without both half scores are left out.
        val examples = SessionRecord.loadAll(resource("export/sessions.json"))
        assertEquals(3, examples.count { it.quality.dOdd != null })
        assertEquals(3, SplitHalfReliability.of(examples)?.sessions)
    }
}
