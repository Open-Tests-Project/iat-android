package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64
import kotlin.random.Random

/** The text of a file in the tests' resources. */
fun resource(path: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/$path")) { "no test resource $path" }
        .use { it.readBytes().decodeToString() }

fun parse(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

/** A JSON object with some of its top fields replaced. */
fun JsonObject.with(vararg changes: Pair<String, JsonElement>): JsonObject = JsonObject(this + changes)

/** The steps of a JSON Pointer (RFC 6901). */
fun pointerSteps(pointer: String): List<String> =
    pointer.split('/').drop(1).map { it.replace("~1", "/").replace("~0", "~") }

fun valueAt(document: JsonElement, path: List<String>): JsonElement = when {
    path.isEmpty() -> document
    document is JsonArray -> valueAt(document[path[0].toInt()], path.drop(1))
    else -> valueAt(document.jsonObject.getValue(path[0]), path.drop(1))
}

/** Puts [new] at the path, or removes what is there when [new] is null. */
fun changedAt(document: JsonElement, path: List<String>, new: JsonElement?): JsonElement {
    val step = path[0]
    val rest = path.drop(1)
    if (document is JsonArray) {
        val items = document.toMutableList()
        val index = step.toInt()
        when {
            rest.isNotEmpty() -> items[index] = changedAt(items[index], rest, new)
            new == null -> items.removeAt(index)
            index == items.size -> items += new
            else -> items[index] = new
        }
        return JsonArray(items)
    }
    val members = document.jsonObject.toMutableMap()
    when {
        rest.isNotEmpty() -> members[step] = changedAt(members.getValue(step), rest, new)
        new == null -> members.remove(step)
        else -> members[step] = new
    }
    return JsonObject(members)
}

/**
 * One change of a shared case: `set` with `to`, `remove`, or `copy` with
 * `to`, each at a JSON Pointer; or `set` with `toBase64`, which puts there
 * the base64 of the bytes written in hexadecimal followed by so many bytes
 * of zero.
 */
fun changed(document: JsonElement, change: JsonObject): JsonElement {
    val copy = change["copy"]
    val set = change["set"]
    val made = change["toBase64"]?.jsonObject
    return when {
        set != null && made != null -> {
            val start = made.getValue("hex").jsonPrimitive.content.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val bytes = start + ByteArray(made.getValue("zeros").jsonPrimitive.int)
            changedAt(document, pointerSteps(set.jsonPrimitive.content), JsonPrimitive(Base64.getEncoder().encodeToString(bytes)))
        }
        copy != null -> changedAt(
            document, pointerSteps(change.getValue("to").jsonPrimitive.content),
            valueAt(document, pointerSteps(copy.jsonPrimitive.content)),
        )
        set != null -> changedAt(document, pointerSteps(set.jsonPrimitive.content), change.getValue("to"))
        else -> changedAt(document, pointerSteps(change.getValue("remove").jsonPrimitive.content), null)
    }
}

/** The rows of a table in CSV, each a list of its fields. */
fun csvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0
    while (index < text.length) {
        val character = text[index]
        when {
            quoted && character == '"' && text.getOrNull(index + 1) == '"' -> { field.append('"'); index++ }
            character == '"' -> quoted = !quoted
            !quoted && character == ',' -> { row += field.toString(); field.clear() }
            !quoted && character == '\n' -> { row += field.toString(); field.clear(); rows += row; row = mutableListOf() }
            !quoted && character == '\r' -> Unit
            else -> field.append(character)
        }
        index++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) rows += row + field.toString()
    return rows
}

val genderCareer: TestDefinition = TestDefinition.bundled("gender-career")

/** The single-target example of the shared repository. */
val coffee: TestDefinition = TestDefinition.load(resource("examples/coffee-single-target.json"))

fun plan(
    definition: TestDefinition = genderCareer,
    seed: Int = 1,
    language: String? = "en",
    sides: SideAssignment? = null,
    order: PairingOrder = PairingOrder.RANDOM,
    participant: String = "",
): SessionPlan = SessionPlan.create(definition, language, sides, order, Random(seed), participant)

/** Times in the tests are written in seconds, as people read them. */
fun seconds(value: Double): Long = Math.round(value * 1_000_000_000)

/**
 * Plays a whole session: each trial is answered correctly [latency] seconds
 * after its stimulus, after one wrong answer when [wrongFirst] says so.
 * [latency] gets the block, the trial and how many trials were answered before.
 */
fun play(
    session: Session,
    wrongFirst: (block: Int, trial: Int) -> Boolean = { _, _ -> false },
    latency: (block: SessionPlan.Block, trial: SessionPlan.Trial, answered: Int) -> Double,
) {
    var clock = seconds(100.0)
    while (!session.isFinished) {
        val phase = session.phase
        if (phase is Session.Phase.Instructions) {
            session.startBlock()
            clock += seconds(5.0)
            continue
        }
        phase as Session.Phase.Trial
        val block = session.currentBlock!!
        val trial = session.currentTrial!!
        clock += seconds(0.25)
        session.stimulusShown(clock)
        if (wrongFirst(block.number, phase.trial)) {
            check(session.respond(trial.correctSide.other, clock + seconds(0.2)) == Session.ResponseOutcome.Incorrect)
        }
        clock += seconds(latency(block, trial, session.records.size))
        session.respond(trial.correctSide, clock)
    }
}
