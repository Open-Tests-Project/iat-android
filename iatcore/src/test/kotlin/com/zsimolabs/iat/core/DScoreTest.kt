package com.zsimolabs.iat.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The D-score must match the shared vectors, whose expected values were
 * computed by an independent Python implementation.
 */
class DScoreTest {
    private val vectors = parse(resource("dscore-vectors.json"))
    private val method = vectors.getValue("method").jsonObject
    private val cases = vectors.getValue("cases").jsonArray.map { it.jsonObject }
    private val bands = vectors.getValue("bands").jsonObject
    private val rules = genderCareer.scoring

    private fun JsonObject.doubles(key: String) = getValue(key).jsonArray.map { it.jsonPrimitive.double }
    private fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.double
    private fun latencies(case: JsonObject): Map<Int, List<Double>> =
        case.getValue("latenciesMs").jsonObject.entries.associate { (block, values) ->
            block.toInt() to values.jsonArray.map { it.jsonPrimitive.double }
        }

    @Test
    fun theVectorsAreTheVersionThisCoreKnows() {
        assertEquals("open-tests/iat-dscore-vectors", vectors.getValue("format").jsonPrimitive.content)
        assertEquals(2, vectors.getValue("formatVersion").jsonPrimitive.int)
        assertEquals(9, cases.size)
    }

    @Test
    fun meanAndStandardDeviations() {
        val mean = vectors.getValue("mean").jsonObject
        val values = mean.doubles("values")
        assertTrue(abs(DScore.mean(values) - mean.number("expectedMean")) < 1e-9)
        assertTrue(
            abs(DScore.standardDeviation(values, TestDefinition.ScoringRules.StandardDeviation.POPULATION) -
                mean.number("expectedPopulationSD")) < 1e-9
        )
        assertTrue(
            abs(DScore.standardDeviation(values, TestDefinition.ScoringRules.StandardDeviation.SAMPLE) -
                mean.number("expectedSampleSD")) < 1e-9
        )
    }

    /** The bundled tests divide by n − 1, as the reference implementations do; the vectors are computed that way. */
    @Test
    fun bundledTestsUseTheSampleStandardDeviation() {
        for (definition in TestDefinition.allBundled()) {
            assertEquals(TestDefinition.ScoringRules.StandardDeviation.SAMPLE, definition.scoring.standardDeviation, definition.id)
        }
    }

    @Test
    fun everySharedSessionGivesTheSharedScore() {
        val tolerance = method.number("tolerance")
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val expected = case.getValue("expected").jsonObject
            val result = DScore.compute(latencies(case), rules)

            assertEquals(expected.getValue("valid").jsonPrimitive.boolean, result.isValid, name)
            assertEquals(expected.getValue("trialCount").jsonPrimitive.int, result.trialCount, name)
            assertEquals(expected.getValue("fastCount").jsonPrimitive.int, result.fastCount, name)
            val expectedD = expected["rawD"]?.jsonPrimitive?.doubleOrNull
            if (expectedD != null) {
                val raw = assertNotNull(result.rawD, name)
                assertTrue(abs(raw - expectedD) < tolerance, "$name: $raw is not $expectedD")
            } else {
                assertNull(result.rawD, name)
                assertNull(result.band, name)
            }
        }
    }

    @Test
    fun theRulesAreThoseOfTheVectors() {
        assertEquals(method.number("dropAboveMs"), rules.dropAboveMs)
        assertEquals(method.number("fastBelowMs"), rules.fastBelowMs)
        assertEquals(bands.doubles("thresholds"), rules.thresholds)
    }

    @Test
    fun everySharedScoreFallsInTheSharedBand() {
        val listed = bands.getValue("cases").jsonArray.map { it.jsonObject }
        assertEquals(16, listed.size)
        for (case in listed) {
            val d = case.number("d")
            assertEquals(case.getValue("expectedBand").jsonPrimitive.int, DScore.band(d, rules.thresholds), "D = $d")
        }
    }

    @Test
    fun orientationFlipsTheSign() {
        val asIs = DScore.compute(latencies(cases[0]), rules, orientation = 1.0)
        val flipped = DScore.compute(latencies(cases[0]), rules, orientation = -1.0)
        assertEquals(asIs.rawD, flipped.rawD)
        assertEquals(asIs.d, -flipped.d!!)
        assertEquals(0, asIs.band)
        assertEquals(6, flipped.band)
    }

    @Test
    fun aMissingBlockIsAnError() {
        val error = assertFailsWith<DScore.ScoringException.MissingBlock> {
            DScore.compute(mapOf(3 to listOf(700.0), 4 to listOf(700.0), 6 to listOf(800.0)), rules)
        }
        assertEquals(7, error.number)
    }

    @Test
    fun trialsThatDoNotDifferAreAnError() {
        val same = List(20) { 700.0 }
        val error = assertFailsWith<DScore.ScoringException.NoVariance> {
            DScore.compute(mapOf(3 to same, 4 to same, 6 to same, 7 to same), rules)
        }
        assertEquals(listOf(3, 6), error.blocks)
    }

    // The single-target rules: trials under 400 ms left out, one ratio over all blocks.

    /**
     * The scorer of Project Implicit's ST-IAT script, written out from its
     * source (minno-time, dscore/parcelMng.js, with the settings of
     * stiat6.js: one parcel, errors kept with their latency). It keeps
     * 400...10,000 ms and divides the difference of the two means by the
     * root of: squared deviations of the scored trials, over n - 1. The
     * deviations are taken around the mean of every trial of the parcel,
     * and the practice block belongs to the parcel too.
     */
    private fun scriptD(condition1: List<Double>, condition2: List<Double>, practice: List<Double>): Double {
        fun inLimits(values: List<Double>) = values.filter { it >= 400 && it <= 10_000 }
        val first = inLimits(condition1)
        val second = inLimits(condition2)
        val parcel = first + second + inLimits(practice)
        val mean = parcel.sum() / parcel.size
        val scored = first + second
        val variance = scored.sumOf { (it - mean) * (it - mean) } / (scored.size - 1)
        return (first.sum() / first.size - second.sum() / second.size) / Math.sqrt(variance)
    }

    @Test
    fun theSingleTargetScoreIsTheDifferenceOverTheDeviationOfTheScoredTrials() {
        val random = Random(21)
        fun latencies(count: Int, around: Double) = List(count) { around + random.nextDouble(-250.0, 600.0) }
        // Blocks 2 and 3 are the first pairing, 4 and 5 the second; a few
        // trials fall outside the limits on both ends.
        val blocks = mapOf(
            2 to latencies(48, 700.0) + listOf(120.0, 399.9),
            3 to latencies(48, 720.0) + listOf(10_000.1),
            4 to latencies(48, 860.0) + listOf(401.0),
            5 to latencies(48, 840.0) + listOf(25_000.0, 60.0),
        )
        val result = DScore.compute(blocks, coffee.scoring)
        // In the script condition 1 is the pairing a positive score counts against.
        val slower = blocks.getValue(4) + blocks.getValue(5)
        val faster = blocks.getValue(2) + blocks.getValue(3)

        // Without practice trials the script's divisor is the standard
        // deviation of the scored trials, as Bar-Anan & Nosek (2014) define D.
        val expected = scriptD(slower, faster, practice = emptyList())
        assertTrue(abs(result.rawD!! - expected) < 1e-12)
        assertEquals(193, result.trialCount, "192 inside the limits plus the 401 ms trial")
        assertEquals(2, result.fastCount, "the two trials under 150 ms")
        assertTrue(result.isValid)

        // With them, the script's divisor grows and its score moves toward
        // zero. This core does not follow the script there.
        val withPractice = scriptD(slower, faster, practice = latencies(20, 1500.0))
        assertTrue(withPractice > 0 && withPractice < expected)
    }
}
