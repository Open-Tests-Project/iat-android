package com.zsimolabs.iat.core

import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Scores the trials of the iOS repository's scoring check and compares the
 * result, session by session, with what the iOS core gave for them. That
 * check holds the iOS core to two R packages written by other researchers,
 * on 88 real and 300 simulated sessions, so this one holds the Kotlin core
 * to the same three.
 *
 * The data is not kept here. The test runs when `IAT_SCORING_CHECK` names
 * the folder that holds `trials.csv` and `core.csv` (in the iOS repository:
 * `validation/scoring-check`, after its check has been run), and is skipped
 * otherwise:
 *
 *     IAT_SCORING_CHECK=../iat-ios/validation/scoring-check ./gradlew test
 */
class ScoringCheckTest {
    private val folder: File? = System.getenv("IAT_SCORING_CHECK")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun rows(name: String): List<List<String>> =
        File(folder, name).readLines().drop(1).filter { it.isNotBlank() }.map { it.split(',') }

    @Test
    fun theKotlinCoreGivesTheScoresOfTheSwiftCore() {
        assumeTrue(folder != null, "IAT_SCORING_CHECK is not set")

        val sessions = linkedMapOf<String, MutableMap<Int, MutableList<Double>>>()
        for ((session, block, latency) in rows("trials.csv")) {
            sessions.getOrPut(session) { mutableMapOf() }.getOrPut(block.toInt()) { mutableListOf() } += latency.toDouble()
        }
        val expected = rows("core.csv")
        assertEquals(expected.map { it[0] }, sessions.keys.toList(), "the same sessions in the same order")

        // The scoring rules of the bundled Gender-Career test, with each of the two divisors.
        val rules = genderCareer.scoring
        val population = rules.copy(standardDeviation = TestDefinition.ScoringRules.StandardDeviation.POPULATION)
        val sample = rules.copy(standardDeviation = TestDefinition.ScoringRules.StandardDeviation.SAMPLE)

        var valid = 0
        var largest = 0.0
        for (row in expected) {
            val (id, isValid, trials, fast) = row
            val latencies = sessions.getValue(id)
            val a = DScore.compute(latencies, population)
            val b = DScore.compute(latencies, sample)
            assertEquals(isValid, if (a.isValid) "1" else "0", "$id: valid")
            assertEquals(trials.toInt(), a.trialCount, "$id: trials")
            assertEquals(fast.toInt(), a.fastCount, "$id: fast")
            for ((written, computed) in listOf(row[4] to a.rawD, row[5] to b.rawD)) {
                if (written == "NA") {
                    assertEquals(null, computed, id)
                } else {
                    // core.csv holds ten decimals.
                    val difference = abs(written.toDouble() - computed!!)
                    assertTrue(difference < 1e-9, "$id: $computed is not $written")
                    largest = maxOf(largest, difference)
                }
            }
            if (a.isValid) valid += 1
        }
        println("Scoring check: ${expected.size} sessions, $valid valid, largest difference from the Swift core $largest")
    }
}
