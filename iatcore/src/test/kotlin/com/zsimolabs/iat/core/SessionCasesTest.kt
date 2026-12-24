package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The shared cases of a saved session being read, `session-cases.json` of
 * open-tests-spec: which files this core reads and which it refuses, what the
 * trials of a session give when they are scored again, and what the tables
 * hold. The iOS app is held to the same cases.
 */
class SessionCasesTest {
    private val file = parse(resource("session-cases.json"))
    private val cases = file.getValue("cases").jsonArray.map { it.jsonObject }
    private val sessions = Json.parseToJsonElement(resource("export/sessions.json")).jsonArray

    private fun JsonObject.name() = getValue("name").jsonPrimitive.content

    private fun withTrials(document: JsonElement, change: (List<JsonObject>) -> List<JsonObject>): JsonElement =
        JsonObject(document.jsonObject + ("trials" to JsonArray(change(document.jsonObject.getValue("trials").jsonArray.map { it.jsonObject }))))

    private fun JsonObject.isIn(block: Int) = getValue("block").jsonPrimitive.double == block.toDouble()

    /** The file a case describes. */
    private fun text(case: JsonObject): String {
        case["text"]?.let { return it.jsonPrimitive.content }
        var document: JsonElement = sessions[case.getValue("session").jsonPrimitive.int - 1]
        for (change in case["changes"]?.jsonArray.orEmpty().map { it.jsonObject }) {
            val inBlock = change["inBlock"]?.jsonPrimitive?.int
            val removeBlock = change["removeBlock"]?.jsonPrimitive?.int
            val addTrial = change["addTrial"]?.jsonObject
            document = when {
                inBlock != null -> withTrials(document) { trials ->
                    val field = change.getValue("set").jsonPrimitive.content
                    trials.map { if (it.isIn(inBlock)) JsonObject(it + (field to change.getValue("to"))) else it }
                }
                removeBlock != null -> withTrials(document) { trials -> trials.filterNot { it.isIn(removeBlock) } }
                addTrial != null -> withTrials(document) { trials ->
                    val block = addTrial.getValue("block").jsonPrimitive.int
                    val latency = addTrial.getValue("latencyMs")
                    trials + JsonObject(
                        trials.first() + mapOf(
                            "block" to JsonPrimitive(block),
                            "trial" to JsonPrimitive(1 + trials.count { it.isIn(block) }),
                            "latencyMs" to latency,
                            "firstLatencyMs" to latency,
                            "errors" to JsonPrimitive(0),
                        ),
                    )
                }
                else -> changed(document, change)
            }
        }
        return (if (case["asList"]?.jsonPrimitive?.boolean == true) JsonArray(listOf(document)) else document).toString()
    }

    /** What this core makes of a case's file: the record, or why not. */
    private fun read(case: JsonObject): Result<SessionRecord> = runCatching { SessionRecord.load(text(case)) }

    private fun record(case: JsonObject): SessionRecord =
        read(case).getOrElse { fail("${case.name()}: this core does not read the file: ${it.message}") }

    private fun readable() = cases.filter { it.getValue("read").jsonPrimitive.content == "accepts" }

    @Test
    fun theCasesAreTheVersionThisCoreKnows() {
        assertEquals("open-tests/iat-session-cases", file.getValue("format").jsonPrimitive.content)
        assertEquals(1, file.getValue("formatVersion").jsonPrimitive.int)
        assertEquals(51, cases.size)
        assertEquals(cases.size, cases.map { it.name() }.toSet().size, "every case has a name of its own")
    }

    @Test
    fun everyFileIsReadOrRefusedAsItsCaseSays() {
        for (case in cases) {
            val made = read(case)
            val found = when (val problem = made.exceptionOrNull()) {
                null -> "accepts"
                is SessionRecordException.UnsupportedFormat -> {
                    assertEquals(case["format"]?.jsonPrimitive?.content, problem.format, case.name())
                    assertEquals(case["version"]?.jsonPrimitive?.int, problem.version, case.name())
                    "unsupportedFormat"
                }
                is SessionRecordException.Unreadable -> "unreadable"
                else -> throw problem
            }
            assertEquals(case.getValue("read").jsonPrimitive.content, found, case.name())
        }
    }

    @Test
    fun theTrialsGiveWhatTheCaseSaysWhenScoredAgain() {
        var checked = 0
        for (case in readable()) {
            val expected = case["rescored"]?.jsonObject ?: continue
            val record = record(case)
            val latencies = record.trials.groupBy({ it.block }, { it.latencyMs })
            val again = runCatching {
                DScore.compute(latencies, record.scoring, if (record.referencePairingFirst) 1.0 else -1.0)
            }
            val reason = (again.exceptionOrNull() as? DScore.ScoringException)?.saved
            assertEquals(expected["scoreError"]?.jsonPrimitive?.content, reason, case.name())
            expected["score"]?.jsonObject?.let { score ->
                val found = again.getOrThrow()
                assertEquals(score.getValue("isValid").jsonPrimitive.boolean, found.isValid, case.name())
                assertEquals(score.getValue("trialCount").jsonPrimitive.int, found.trialCount, case.name())
                assertEquals(score.getValue("fastCount").jsonPrimitive.int, found.fastCount, case.name())
                assertEquals(score["band"]?.jsonPrimitive?.int, found.band, case.name())
                for ((key, value) in listOf("rawD" to found.rawD, "d" to found.d)) {
                    val wanted = score[key]?.jsonPrimitive?.double
                    assertEquals(wanted == null, value == null, "${case.name()}: $key")
                    if (wanted != null) assertTrue(abs(wanted - value!!) < 1e-9, "${case.name()}: $key is $value, the case says $wanted")
                }
            }
            checked++
        }
        assertEquals(19, checked)
    }

    @Test
    fun theTablesHoldWhatTheCaseSays() {
        var checked = 0
        for (case in readable()) {
            val table = case["table"]?.jsonObject
            val trialRow = case["trialRow"]?.jsonObject
            if (table == null && trialRow == null) continue
            val record = record(case)
            if (table != null) {
                val (header, row) = csvRows(SessionRecord.sessionsCsv(listOf(record)))
                val values = header.zip(row).toMap()
                for ((column, value) in table) {
                    assertEquals(value.jsonPrimitive.content, values[column], "${case.name()}: $column")
                }
            }
            if (trialRow != null) {
                val rows = csvRows(SessionRecord.trialsCsv(listOf(record)))
                val values = rows[0].zip(rows[trialRow.getValue("row").jsonPrimitive.int]).toMap()
                for ((column, value) in trialRow.getValue("values").jsonObject) {
                    assertEquals(value.jsonPrimitive.content, values[column], "${case.name()}: trials table, $column")
                }
            }
            checked++
        }
        assertEquals(20, checked)
    }

    @Test
    fun aSessionThatIsReadIsWrittenBackWithTheSameValues() {
        for (case in readable()) {
            val record = record(case)
            assertEquals(record, SessionRecord.load(record.toJson()), case.name())
        }
    }
}
