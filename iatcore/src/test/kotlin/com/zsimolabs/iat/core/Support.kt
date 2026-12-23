package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.random.Random

/** The text of a file in the tests' resources. */
fun resource(path: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/$path")) { "no test resource $path" }
        .use { it.readBytes().decodeToString() }

fun parse(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

/** A JSON object with some of its top fields replaced. */
fun JsonObject.with(vararg changes: Pair<String, JsonElement>): JsonObject = JsonObject(this + changes)

val genderCareer: TestDefinition = TestDefinition.bundled("gender-career")

/** The single-target example of the shared repository. */
val coffee: TestDefinition = TestDefinition.load(resource("examples/coffee-single-target.json"))

fun plan(
    definition: TestDefinition = genderCareer,
    seed: Int = 1,
    language: String? = "en",
    sides: SideAssignment? = null,
    order: PairingOrder = PairingOrder.RANDOM,
): SessionPlan = SessionPlan.create(definition, language, sides, order, Random(seed))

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
