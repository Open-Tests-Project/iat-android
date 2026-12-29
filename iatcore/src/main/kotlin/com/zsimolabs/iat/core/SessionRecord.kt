@file:UseSerializers(
    StrictInt::class, StrictDouble::class, StrictBoolean::class,
    SessionIdSerializer::class, TimestampSerializer::class,
)

package com.zsimolabs.iat.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID

/**
 * A finished session as research data: who took which test, on what device,
 * every trial with its timing, and the score.
 *
 * This is the `open-tests/iat-session` format, version 1, the one the iOS
 * app writes. A record is self-contained: it carries the side assignment,
 * the block layout and the scoring rules, so the score can be recomputed
 * from the trials without the test definition.
 *
 * The shared repository holds saved sessions with the three tables they
 * must give (`iat/export`); the tests hold this code to them.
 */
@Serializable
data class SessionRecord(
    val format: String,
    val formatVersion: Int,
    val id: UUID,
    /** The participant code or name the researcher typed. May be empty. */
    val participant: String,
    /**
     * The researcher's label for when in a study the session took place, for
     * example "before", "after" or "2". Missing when none was set.
     */
    val timePoint: String? = null,
    /**
     * Times of day, kept to the millisecond. They place the session in the
     * day; the trial timings come from a clock that never goes back.
     */
    val startedAt: Instant,
    val finishedAt: Instant,
    val test: Test,
    val sides: SideAssignment,
    /**
     * Whether the first combined blocks paired the reference target with the
     * reference attribute (for Gender–Career: Male with Career).
     */
    val referencePairingFirst: Boolean,
    val blocks: List<Block>,
    val trials: List<Session.TrialRecord>,
    val scoring: TestDefinition.ScoringRules,
    /** Missing when the score could not be computed; [scoreError] says why. */
    val score: DScore.Result? = null,
    val scoreError: String? = null,
    val environment: Environment,
) {
    @Serializable
    data class Test(
        val id: String,
        val version: String,
        val name: String,
        val language: String,
        /** The reference pairing a positive D refers to. */
        val reference: TestDefinition.Reference,
        /**
         * SHA-256 of the definition or study file the test was loaded from, in
         * lowercase hexadecimal, when known. It tells exactly which file
         * produced the data, also for two files with the same id and version.
         */
        @SerialName("fileSHA256") val fileSha256: String? = null,
    )

    @Serializable
    data class Block(
        val number: Int,
        /** Category ids shown on each side. */
        val left: List<String>,
        val right: List<String>,
        val trials: Int,
        val isScored: Boolean,
    )

    /**
     * Where the session ran and how its times were measured. The app fills
     * this in; the core only stores it.
     */
    @Serializable
    data class Environment(
        val app: String,
        val appVersion: String,
        val appBuild: String,
        /**
         * The app's measurement version, a whole number from 1 that the app
         * raises only when a change touches what is measured (see
         * `Measurement.kt`). Missing in records written before the apps
         * saved it.
         */
        val measurementVersion: Int? = null,
        /** The device's model, for example `Pixel 9` or `iPhone17,3`. */
        val deviceModel: String,
        val system: String,
        val systemVersion: String,
        /**
         * The display's highest refresh rate in Hz, when known. One frame at
         * this rate is the resolution of the stimulus onset times.
         */
        val displayHz: Double? = null,
        /** How stimulus onsets were timestamped, in words. */
        val onsetClock: String,
        /** How responses were timestamped, in words. */
        val responseClock: String,
        /**
         * What the participant answered with. Missing in records written
         * before there was a choice, which were all answered on the touch
         * screen: read [input] for the value with that default.
         */
        val responseInput: ResponseInput? = null,
        /**
         * The size of the app's window when the session started, in dp
         * (points on iOS): a size of the layout, not millimetres. Both or
         * neither. Missing in records written before the apps saved it.
         */
        val windowWidth: Double? = null,
        val windowHeight: Double? = null,
        /**
         * The system's text size setting when the session started, as the
         * factor it applies to ordinary body text: 1 when untouched, to two
         * decimals. Larger text may be scaled by less, so this is not how
         * much larger the stimulus was.
         */
        val textScale: Double? = null,
    ) {
        /** What the participant answered with; the touch screen when the record does not say. */
        val input: ResponseInput get() = responseInput ?: ResponseInput.TOUCH
    }

    /** What a participant answers with. */
    @Serializable
    enum class ResponseInput(val id: String) {
        /** The two buttons on the touch screen. */
        @SerialName("touch") TOUCH("touch"),

        /** Two keys of a hardware keyboard. */
        @SerialName("keyboard") KEYBOARD("keyboard"),
    }

    /** Seconds from the start to the end, from whole milliseconds. */
    val durationSeconds: Double get() = (finishedAt.toEpochMilli() - startedAt.toEpochMilli()) / 1000.0

    val errorCount: Int get() = trials.sumOf { it.errors }

    /** +1 when the session's first scored block showed the reference pairing, −1 otherwise. */
    internal val orientation: Double get() = if (referencePairingFirst) 1.0 else -1.0

    // region Quality

    /**
     * Figures a researcher reports next to the scores of a sample: how
     * carefully the session was answered, and scores of parts of the session
     * from which the reliability of the sample's scores is estimated.
     *
     * Nothing here is stored in the record: every value follows from the
     * trials, the block layout and the scoring rules the record carries.
     */
    data class Quality(
        /** Trials of the scored blocks. */
        val trials: Int,
        /** The share of those trials with at least one wrong response, 0 to 1. */
        val errorRate: Double?,
        /** Trials of the scored blocks slower than the rules' upper limit, which the score leaves out. */
        val slowTrials: Int,
        /** Mean latency, in milliseconds, of the trials the score is computed from. */
        val meanLatencyMs: Double?,
        /**
         * D from the odd-numbered trials of each scored block (the first, the
         * third, …) and from the even-numbered ones, in the reference
         * direction. Present when the session's score is valid.
         */
        val dOdd: Double?,
        val dEven: Double?,
        /**
         * The ratio of each pair of blocks on its own, in the order of the
         * scoring rules and in the reference direction. Present when the
         * session's score is valid.
         */
        val dPairs: List<Double?>,
    )

    val quality: Quality
        get() {
            val scoredBlocks = scoring.pairs.flatten().toSet()
            val scored = trials.filter { it.block in scoredBlocks }
            fun latencies(keep: (Session.TrialRecord) -> Boolean): Map<Int, List<Double>> =
                scored.filter(keep).groupBy({ it.block }, { it.latencyMs })
            // In the order of the pairs' blocks, so that the sum is the same everywhere.
            val used = DScore.kept(latencies { true }, scoring).values.flatten()
            val isValid = score?.isValid == true && score.d != null
            fun d(keep: (Session.TrialRecord) -> Boolean): Double? =
                if (isValid) DScore.partial(latencies(keep), scoring, orientation) else null
            return Quality(
                trials = scored.size,
                errorRate = if (scored.isEmpty()) null else scored.count { it.errors > 0 }.toDouble() / scored.size,
                slowTrials = scored.count { it.latencyMs > scoring.dropAboveMs },
                meanLatencyMs = if (used.isEmpty()) null else DScore.mean(used),
                dOdd = d { it.trial % 2 == 1 },
                dEven = d { it.trial % 2 == 0 },
                dPairs = if (isValid) DScore.pairRatios(latencies { true }, scoring, orientation)
                else scoring.pairs.map { null },
            )
        }

    // endregion

    /** The record as a JSON document (times in ISO 8601, UTC, with milliseconds). */
    fun toJson(): String = json.encodeToString(serializer(), this)

    /** One entry of the codebook: what a column of an exported table holds. */
    data class CodebookEntry(val file: File, val column: String, val kind: Kind, val description: String) {
        enum class File(val id: String) { TRIALS("trials"), SESSIONS("sessions") }

        enum class Kind(val id: String) {
            TEXT("text"),
            INTEGER("integer"),

            /** A decimal number with a dot. */
            NUMBER("number"),

            /** 1 for yes, 0 for no. */
            FLAG("flag"),

            /** ISO 8601 in UTC with milliseconds. */
            TIMESTAMP("timestamp"),
        }
    }

    companion object {
        const val FORMAT = "open-tests/iat-session"
        const val CURRENT_FORMAT_VERSION = 1

        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            prettyPrint = true
        }

        /**
         * Builds the record of a session. The session should be finished; an
         * unfinished one is stored with the trials it has and a `scoreError`.
         */
        fun of(
            session: Session,
            participant: String,
            startedAt: Instant,
            finishedAt: Instant,
            environment: Environment,
            testFileSha256: String? = null,
            timePoint: String? = null,
            id: UUID = UUID.randomUUID(),
        ): SessionRecord {
            val definition = session.definition
            val plan = session.plan
            var score: DScore.Result? = null
            var scoreError: String? = null
            try {
                score = session.score()
            } catch (problem: DScore.ScoringException) {
                scoreError = problem.saved
            }
            return SessionRecord(
                format = FORMAT,
                formatVersion = CURRENT_FORMAT_VERSION,
                id = id,
                participant = participant,
                timePoint = timePoint?.trimmed()?.ifEmpty { null },
                startedAt = Timestamp.rounded(startedAt),
                finishedAt = Timestamp.rounded(finishedAt),
                test = Test(
                    id = definition.id, version = definition.version,
                    name = definition.displayName(plan.language), language = plan.language,
                    reference = definition.reference, fileSha256 = testFileSha256,
                ),
                sides = plan.sides,
                referencePairingFirst = plan.pairsReferenceFirst(definition),
                blocks = plan.blocks.map { block ->
                    Block(
                        number = block.number,
                        left = block.left.map { it.categoryId }, right = block.right.map { it.categoryId },
                        trials = block.trials.size, isScored = block.isScored,
                    )
                },
                trials = session.records.toList(),
                scoring = definition.scoring,
                score = score,
                scoreError = scoreError,
                environment = environment,
            )
        }

        /** Reads one record. Throws [SessionRecordException] for a file that is not one this version reads. */
        fun load(text: String): SessionRecord = checked(listOf(decode { json.decodeFromString(serializer(), text) })).single()

        /** Reads an array written by [jsonArray]. */
        fun loadAll(text: String): List<SessionRecord> =
            checked(decode { json.decodeFromString(ListSerializer(serializer()), text) })

        /** Several records as one JSON array, oldest first. */
        fun jsonArray(records: List<SessionRecord>): String =
            json.encodeToString(ListSerializer(serializer()), oldestFirst(records))

        private fun <T> decode(read: () -> T): T = try {
            read()
        } catch (problem: SerializationException) {
            throw SessionRecordException.Unreadable(problem.message ?: "not a saved session")
        } catch (problem: IllegalArgumentException) {
            throw SessionRecordException.Unreadable(problem.message ?: "not a saved session")
        }

        private fun checked(records: List<SessionRecord>): List<SessionRecord> {
            records.firstOrNull { it.format != FORMAT || it.formatVersion != CURRENT_FORMAT_VERSION }?.let {
                throw SessionRecordException.UnsupportedFormat(it.format, it.formatVersion)
            }
            return records
        }

        private fun oldestFirst(records: List<SessionRecord>) = records.sortedBy { it.startedAt }

        // region Tables

        val trialColumns = listOf(
            "session_id", "participant", "test_id", "test_version", "language", "started_at",
            "reference_pairing_first", "block", "block_scored", "block_left", "block_right",
            "trial", "stimulus", "category", "role", "correct_side",
            "onset_ms", "first_latency_ms", "latency_ms", "errors", "time_point", "response_input",
        )

        /**
         * The columns of the sessions file. [pairs] is the largest number of
         * scoring pairs among the sessions: there is one `d_pair_` column for
         * each, and never fewer than two.
         */
        fun sessionColumns(pairs: Int = 2): List<String> = listOf(
            "session_id", "participant", "test_id", "test_version", "language", "started_at", "finished_at",
            "duration_s", "reference_pairing_first", "left_target", "left_attribute",
            "valid", "d_score", "raw_d", "band", "scored_trials", "fast_trials", "errors", "score_error",
            "device_model", "system", "system_version", "display_hz", "app_version", "app_build",
            "window_width", "window_height", "text_scale",
            "test_file_sha256", "time_point", "response_input",
            "error_rate", "slow_trials", "mean_latency_ms", "d_odd", "d_even",
            "measurement_version",
        ) + (1..maxOf(2, pairs)).map { "d_pair_$it" }

        private fun pairColumns(records: List<SessionRecord>): Int =
            maxOf(2, records.maxOfOrNull { it.scoring.pairs.size } ?: 0)

        /**
         * One row per trial, in long format, for R, Python, SPSS or a spreadsheet.
         * UTF-8, comma-separated, with a header row. Sessions are ordered oldest first.
         */
        fun trialsCsv(records: List<SessionRecord>): String {
            val rows = mutableListOf(trialColumns)
            for (record in oldestFirst(records)) {
                val blocks = record.blocks.associateBy { it.number }
                for (trial in record.trials) {
                    val block = blocks[trial.block]
                    rows += listOf(
                        idText(record.id), record.participant, record.test.id, record.test.version,
                        record.test.language, Timestamp.text(record.startedAt),
                        flag(record.referencePairingFirst), trial.block.toString(),
                        block?.let { flag(it.isScored) } ?: "",
                        block?.left?.joinToString("+") ?: "", block?.right?.joinToString("+") ?: "",
                        trial.trial.toString(), trial.stimulus, trial.categoryId, serialName(trial.role),
                        serialName(trial.correctSide),
                        fixed(trial.onsetMs, 1), fixed(trial.firstLatencyMs, 1),
                        fixed(trial.latencyMs, 1), trial.errors.toString(),
                        record.timePoint ?: "", record.environment.input.id,
                    )
                }
            }
            return csv(rows)
        }

        /** One row per session, with the score and the device. */
        fun sessionsCsv(records: List<SessionRecord>): String {
            val pairs = pairColumns(records)
            val rows = mutableListOf(sessionColumns(pairs))
            for (record in oldestFirst(records)) {
                val score = record.score
                val environment = record.environment
                val quality = record.quality
                fun six(value: Double?) = value?.let { fixed(it, 6) } ?: ""
                rows += listOf(
                    idText(record.id), record.participant, record.test.id, record.test.version,
                    record.test.language, Timestamp.text(record.startedAt), Timestamp.text(record.finishedAt),
                    tenths(record.finishedAt.toEpochMilli() - record.startedAt.toEpochMilli()),
                    flag(record.referencePairingFirst),
                    record.sides.targets.firstOrNull() ?: "", record.sides.attributes.firstOrNull() ?: "",
                    score?.let { flag(it.isValid) } ?: "",
                    six(score?.d), six(score?.rawD),
                    score?.band?.toString() ?: "",
                    score?.trialCount?.toString() ?: "", score?.fastCount?.toString() ?: "",
                    record.errorCount.toString(), record.scoreError ?: "",
                    environment.deviceModel, environment.system, environment.systemVersion,
                    environment.displayHz?.let { fixed(it, 0) } ?: "",
                    environment.appVersion, environment.appBuild,
                    environment.windowWidth?.let { fixed(it, 1) } ?: "",
                    environment.windowHeight?.let { fixed(it, 1) } ?: "",
                    environment.textScale?.let { fixed(it, 2) } ?: "",
                    record.test.fileSha256 ?: "", record.timePoint ?: "", environment.input.id,
                    six(quality.errorRate), quality.slowTrials.toString(),
                    quality.meanLatencyMs?.let { fixed(it, 1) } ?: "",
                    six(quality.dOdd), six(quality.dEven),
                    environment.measurementVersion?.toString() ?: "",
                ) + (0 until pairs).map { six(quality.dPairs.getOrNull(it)) }
            }
            return csv(rows)
        }

        private fun flag(value: Boolean) = if (value) "1" else "0"

        /** The id as the iOS app writes it: in capitals. */
        internal fun idText(id: UUID): String = id.toString().uppercase()

        private fun serialName(role: TestDefinition.Role) =
            if (role == TestDefinition.Role.TARGET) "target" else "attribute"

        private fun serialName(side: Side) = if (side == Side.LEFT) "left" else "right"

        /**
         * A fixed number of decimals with a dot, whatever the device's region.
         *
         * The rule is the one the iOS app follows: take the shortest decimal
         * text that reads back as the same number (864.55, not the
         * 864.549999… the number holds), round it to the nearest, and when it
         * lies exactly between two, to the even digit: 864.55 is 864.6 and
         * 498.85 is 498.8. A negative number that rounds to zero keeps its sign.
         * (`String.format` rounds halves upwards, and C rounds from the exact
         * value; each would differ from iOS in some of these cases.)
         */
        internal fun fixed(value: Double, decimals: Int): String {
            if (value.isNaN()) return "nan"
            if (value.isInfinite()) return if (value > 0) "inf" else "-inf"
            val text = shortest(value).setScale(decimals, RoundingMode.HALF_EVEN).toPlainString()
            val negative = value < 0 || (value == 0.0 && 1.0 / value < 0)
            return if (negative && !text.startsWith("-")) "-$text" else text
        }

        /**
         * The decimal number with the fewest digits that reads back as [value].
         * Found by trying, so that it does not depend on how a version of Java
         * or Android writes a number as text.
         */
        internal fun shortest(value: Double): BigDecimal {
            if (value == 0.0) return BigDecimal.ZERO
            val exact = BigDecimal(value)
            for (digits in 1..16) {
                val candidate = exact.round(MathContext(digits, RoundingMode.HALF_EVEN))
                if (candidate.toString().toDouble() == value) return candidate
            }
            return exact.round(MathContext(17, RoundingMode.HALF_EVEN))
        }

        /**
         * Milliseconds as seconds with one decimal. Half a tenth rounds up
         * (265 650 ms is 265.7), worked out in whole numbers.
         */
        internal fun tenths(milliseconds: Long): String {
            val tenths = Math.floorDiv(milliseconds + 50, 100L)
            val size = Math.abs(tenths)
            return (if (tenths < 0) "-" else "") + "${size / 10}.${size % 10}"
        }

        /**
         * RFC 4180: fields with a comma, a quote or a line break are quoted,
         * and quotes inside them doubled.
         */
        internal fun csv(rows: List<List<String>>): String =
            rows.joinToString("\n", postfix = "\n") { row ->
                row.joinToString(",") { field ->
                    if (field.none { it == ',' || it == '"' || it in LINE_BREAKS }) field
                    else "\"" + field.replace("\"", "\"\"") + "\""
                }
            }

        private const val LINE_BREAKS = "\n\r\u000B\u000C\u0085\u2028\u2029"

        // endregion

        // region Codebook

        val codebookColumns = listOf("file", "column", "type", "description")

        private val shared: Map<String, Pair<CodebookEntry.Kind, String>> = mapOf(
            "session_id" to (CodebookEntry.Kind.TEXT to "Identifier of the session (a UUID). The same in the trials file and in the sessions file."),
            "participant" to (CodebookEntry.Kind.TEXT to "The participant code the researcher typed. May be empty."),
            "test_id" to (CodebookEntry.Kind.TEXT to "Identifier of the test that was given."),
            "test_version" to (CodebookEntry.Kind.TEXT to "Version of the test that was given."),
            "language" to (CodebookEntry.Kind.TEXT to "Language the test was given in, as a language code (en, it)."),
            "started_at" to (CodebookEntry.Kind.TIMESTAMP to "When the session started: ISO 8601, UTC, with milliseconds."),
            "reference_pairing_first" to (CodebookEntry.Kind.FLAG to "1 when the first scored block paired the reference target with the reference attribute, 0 when it showed the reversed pairing first."),
            "errors" to (CodebookEntry.Kind.INTEGER to "Wrong responses. In the trials file: before the correct response of this trial. In the sessions file: in the whole session, all blocks."),
            "time_point" to (CodebookEntry.Kind.TEXT to "The researcher's label for when in the study the session took place (for example before, after, 2). Empty when none was set."),
            "response_input" to (CodebookEntry.Kind.TEXT to "What the participant answered with: touch (the two buttons on the screen) or keyboard (two keys of a hardware keyboard)."),
        )

        private val trialsOnly: Map<String, Pair<CodebookEntry.Kind, String>> = mapOf(
            "block" to (CodebookEntry.Kind.INTEGER to "Number of the block, from 1."),
            "block_scored" to (CodebookEntry.Kind.FLAG to "1 when the block counts for the score."),
            "block_left" to (CodebookEntry.Kind.TEXT to "Identifiers of the categories shown on the left in this block, joined by +."),
            "block_right" to (CodebookEntry.Kind.TEXT to "Identifiers of the categories shown on the right in this block, joined by +."),
            "trial" to (CodebookEntry.Kind.INTEGER to "Position of the trial in its block, from 1."),
            "stimulus" to (CodebookEntry.Kind.TEXT to "The word that was shown, or the name of the picture."),
            "category" to (CodebookEntry.Kind.TEXT to "Identifier of the category the word belongs to."),
            "role" to (CodebookEntry.Kind.TEXT to "Whether that category is a target or an attribute."),
            "correct_side" to (CodebookEntry.Kind.TEXT to "The side of the correct response: left or right."),
            "onset_ms" to (CodebookEntry.Kind.NUMBER to "When the word appeared, in milliseconds since the first word of the session."),
            "first_latency_ms" to (CodebookEntry.Kind.NUMBER to "Milliseconds from the word's appearance to the first response, right or wrong."),
            "latency_ms" to (CodebookEntry.Kind.NUMBER to "Milliseconds from the word's appearance to the correct response, including the time taken to correct a wrong one. The score uses this latency."),
        )

        private val sessionsOnly: Map<String, Pair<CodebookEntry.Kind, String>> = mapOf(
            "finished_at" to (CodebookEntry.Kind.TIMESTAMP to "When the session ended: ISO 8601, UTC, with milliseconds."),
            "duration_s" to (CodebookEntry.Kind.NUMBER to "Seconds from the start of the session to its end, to the nearest tenth; half a tenth rounds up."),
            "left_target" to (CodebookEntry.Kind.TEXT to "Identifier of the target category that started on the left."),
            "left_attribute" to (CodebookEntry.Kind.TEXT to "Identifier of the attribute category that started on the left."),
            "valid" to (CodebookEntry.Kind.FLAG to "1 when the session can be scored: not too many of its responses were faster than the fast limit of the scoring rules. Empty when no score could be computed (see score_error)."),
            "d_score" to (CodebookEntry.Kind.NUMBER to "The D score in the reference direction of the test: positive when the reference pairing was answered faster. Empty when the session is not valid."),
            "raw_d" to (CodebookEntry.Kind.NUMBER to "The D score as computed from the blocks, before it is turned to the reference direction: positive when the first block of each pair was answered faster."),
            "band" to (CodebookEntry.Kind.INTEGER to "The interpretation band of d_score: 0 is the strongest association in the reference direction, the middle band is little or none, the last is the strongest in the opposite direction."),
            "scored_trials" to (CodebookEntry.Kind.INTEGER to "Trials the score is computed from: those of the scored blocks that the scoring rules do not leave out."),
            "fast_trials" to (CodebookEntry.Kind.INTEGER to "Trials of the scored blocks faster than the fast limit of the scoring rules."),
            "score_error" to (CodebookEntry.Kind.TEXT to "Why no score could be computed. Empty otherwise."),
            "device_model" to (CodebookEntry.Kind.TEXT to "Hardware identifier of the device, for example iPhone17,3."),
            "system" to (CodebookEntry.Kind.TEXT to "Operating system of the device."),
            "system_version" to (CodebookEntry.Kind.TEXT to "Version of the operating system."),
            "display_hz" to (CodebookEntry.Kind.NUMBER to "Highest refresh rate of the display, in Hz. One frame at this rate is the resolution of the onset times."),
            "app_version" to (CodebookEntry.Kind.TEXT to "Version of the app."),
            "app_build" to (CodebookEntry.Kind.TEXT to "Build number of the app."),
            "window_width" to (CodebookEntry.Kind.NUMBER to "Width of the app's window when the session started, in points on iOS and in dp on Android: a size of the layout, not millimetres. Empty when the session does not say."),
            "window_height" to (CodebookEntry.Kind.NUMBER to "Height of the app's window when the session started, in the same unit as window_width."),
            "text_scale" to (CodebookEntry.Kind.NUMBER to "The system's text size setting when the session started, as the factor it applies to ordinary body text: 1.00 when untouched. Larger text may be scaled by less. Empty when the session does not say."),
            "test_file_sha256" to (CodebookEntry.Kind.TEXT to "SHA-256 of the file the test was loaded from, in lowercase hexadecimal. Empty for the tests that come with the app."),
            "error_rate" to (CodebookEntry.Kind.NUMBER to "Share of the trials of the scored blocks with at least one wrong response, from 0 to 1."),
            "slow_trials" to (CodebookEntry.Kind.INTEGER to "Trials of the scored blocks slower than the upper limit of the scoring rules, which the score leaves out."),
            "mean_latency_ms" to (CodebookEntry.Kind.NUMBER to "Mean latency, in milliseconds, of the trials the score is computed from."),
            "d_odd" to (CodebookEntry.Kind.NUMBER to "D from the odd-numbered trials of each scored block, in the reference direction. With d_even, for the split-half reliability of a sample. Empty when the session is not valid."),
            "d_even" to (CodebookEntry.Kind.NUMBER to "D from the even-numbered trials of each scored block, in the reference direction. Empty when the session is not valid."),
            "measurement_version" to (CodebookEntry.Kind.INTEGER to "The app's measurement version: a whole number the app raises only when a change touches what is measured (the timing, what is shown and where, the procedure, how an answer is taken). Sessions of one app with one number were measured in the same way, whatever the app's version. Empty when the session does not say."),
        )

        /**
         * One entry for every column of the two data files, in the files'
         * order. The words are those of the iOS app, so that a data set reads
         * the same whichever device it came from.
         */
        fun codebook(pairs: Int = 2): List<CodebookEntry> {
            fun entry(
                file: CodebookEntry.File,
                column: String,
                own: Map<String, Pair<CodebookEntry.Kind, String>>,
            ): CodebookEntry {
                if (column.startsWith("d_pair_")) {
                    val number = column.removePrefix("d_pair_")
                    return CodebookEntry(
                        file, column, CodebookEntry.Kind.NUMBER,
                        "The ratio of pair $number of the scored blocks on its own, in the reference direction. With per-pair scoring, d_score is the mean of these. Empty when the session is not valid or the test has fewer pairs.",
                    )
                }
                val (kind, description) = own[column] ?: shared[column] ?: error("no codebook entry for ${file.id}.$column")
                return CodebookEntry(file, column, kind, description)
            }
            return trialColumns.map { entry(CodebookEntry.File.TRIALS, it, trialsOnly) } +
                sessionColumns(pairs).map { entry(CodebookEntry.File.SESSIONS, it, sessionsOnly) }
        }

        /** The codebook as a CSV file, for the columns an export of these records has. */
        fun codebookCsv(records: List<SessionRecord> = emptyList()): String =
            csv(listOf(codebookColumns) + codebook(pairColumns(records)).map {
                listOf(it.file.id, it.column, it.kind.id, it.description)
            })

        // endregion
    }
}

sealed class SessionRecordException(message: String) : Exception(message) {
    data class UnsupportedFormat(val format: String, val version: Int) :
        SessionRecordException("unsupported session format $format version $version")

    data class Unreadable(val reason: String) : SessionRecordException("not a saved session: $reason")
}

/**
 * The split-half reliability of the scores of a sample: the correlation, over
 * the sessions, between D from the odd-numbered trials and D from the
 * even-numbered ones, stepped up to the full length of the test with the
 * Spearman–Brown formula.
 */
data class SplitHalfReliability(
    /** Sessions with both half scores. */
    val sessions: Int,
    /** Pearson's r between the two halves. */
    val correlation: Double,
    /** 2r / (1 + r). */
    val spearmanBrown: Double,
) {
    companion object {
        /** Null with fewer than three sessions that have both half scores, or when a half does not vary. */
        fun of(records: List<SessionRecord>): SplitHalfReliability? = ofHalves(records.mapNotNull { record ->
            val quality = record.quality
            val odd = quality.dOdd ?: return@mapNotNull null
            val even = quality.dEven ?: return@mapNotNull null
            odd to even
        })

        /** From pairs of (odd, even) half scores. */
        fun ofHalves(halves: List<Pair<Double, Double>>): SplitHalfReliability? {
            if (halves.size < 3) return null
            val odd = halves.map { it.first }
            val even = halves.map { it.second }
            val meanOdd = DScore.mean(odd)
            val meanEven = DScore.mean(even)
            var products = 0.0
            var squaresOdd = 0.0
            var squaresEven = 0.0
            for ((x, y) in halves) {
                products += (x - meanOdd) * (y - meanEven)
                squaresOdd += (x - meanOdd) * (x - meanOdd)
                squaresEven += (y - meanEven) * (y - meanEven)
            }
            if (!(squaresOdd > 0) || !(squaresEven > 0)) return null
            val r = products / Math.sqrt(squaresOdd * squaresEven)
            if (!(r > -1)) return null
            return SplitHalfReliability(halves.size, r, 2 * r / (1 + r))
        }
    }
}

/** ISO 8601 in UTC with milliseconds, for example `2027-01-15T08:00:00.000Z`. */
internal object Timestamp {
    private val pattern = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    /** The time to the nearest millisecond, so that it reads back unchanged. */
    fun rounded(time: Instant): Instant {
        val millis = Math.addExact(
            Math.multiplyExact(time.epochSecond, 1000L),
            Math.floorDiv(time.nano + 500_000L, 1_000_000L),
        )
        return Instant.ofEpochMilli(millis)
    }

    fun text(time: Instant): String = pattern.format(rounded(time))

    /** Reads a time with or without a fraction of a second. */
    fun parse(text: String): Instant = try {
        rounded(Instant.parse(text))
    } catch (_: DateTimeParseException) {
        throw SerializationException("not an ISO 8601 date: $text")
    }
}

internal object TimestampSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("com.zsimolabs.iat.core.Timestamp", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(Timestamp.text(value))
    override fun deserialize(decoder: Decoder): Instant = Timestamp.parse(decoder.decodeString())
}

/** A session's id is written in capitals, as the iOS app writes it; any case is read. */
internal object SessionIdSerializer : KSerializer<UUID> {
    override val descriptor = PrimitiveSerialDescriptor("com.zsimolabs.iat.core.SessionId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: UUID) = encoder.encodeString(SessionRecord.idText(value))
    override fun deserialize(decoder: Decoder): UUID {
        val text = decoder.decodeString()
        // UUID.fromString takes shortened groups; a session id has all 36 characters.
        if (text.length != 36) throw SerializationException("not a session id: $text")
        return try {
            UUID.fromString(text)
        } catch (_: IllegalArgumentException) {
            throw SerializationException("not a session id: $text")
        }
    }
}
