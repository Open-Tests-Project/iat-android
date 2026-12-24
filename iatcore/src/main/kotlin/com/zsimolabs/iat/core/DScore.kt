@file:UseSerializers(StrictInt::class, StrictDouble::class, StrictBoolean::class)

package com.zsimolabs.iat.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * The IAT D-score: the improved scoring algorithm of Greenwald, Nosek &
 * Banaji (2003), with the built-in error penalty (latencies run until the
 * correct response).
 *
 * 1. Drop trials slower than `dropAboveMs` (10,000 ms).
 * 2. Over all scored trials, the test is not valid when more than
 *    `maxFastProportion` (10%) are faster than `fastBelowMs` (300 ms).
 * 3. When the rules give `dropBelowMs`, leave out the trials faster than it.
 * 4. For each pair of blocks (3 with 6, 4 with 7):
 *    (mean of the second − mean of the first) / SD of both blocks together.
 *    The rules say which SD: `sample` divides by n − 1, as the reference
 *    implementations of the algorithm do; `population` divides by n and
 *    gives a D about 1% larger.
 * 5. D is the mean of those ratios. A positive raw D means the first block's
 *    pairing was answered faster. With `pooling: pooled` there is one ratio:
 *    all first blocks together against all second blocks together.
 *
 * The shared file `dscore-vectors.json` holds sessions with the score they
 * must give; the tests hold this code to it, as the iOS tests do theirs.
 */
object DScore {
    @Serializable
    data class Result(
        val isValid: Boolean,
        /**
         * Reaction times the score is computed from: those left after dropping
         * the slow trials and, when the rules say so, the fastest ones.
         */
        val trialCount: Int,
        /** Kept trials faster than the fast limit. */
        val fastCount: Int,
        /** D as computed from the blocks: positive when the first block of each pair was faster. */
        val rawD: Double?,
        /**
         * D in the reference direction of the definition: positive means the
         * reference pairing (for Gender–Career, Male with Career) was easier.
         */
        val d: Double?,
        /**
         * 0 = strong association in the reference direction, the middle band =
         * little or none, the last = strong association in the opposite direction.
         */
        val band: Int?,
    )

    sealed class ScoringException(message: String) : Exception(message) {
        /** The reason as a saved session holds it in `scoreError`: the words the iOS app writes. */
        abstract val saved: String

        data class MissingBlock(val number: Int) : ScoringException("block $number has no recorded trials") {
            override val saved: String get() = "missingBlock($number)"
        }

        data class NoVariance(val blocks: List<Int>) :
            ScoringException("the trials of blocks $blocks do not differ, so there is nothing to divide by") {
            override val saved: String get() = "noVariance(blocks: [${blocks.joinToString(", ")}])"
        }
    }

    /** Scores latencies (milliseconds) by block number. */
    fun compute(
        latencies: Map<Int, List<Double>>,
        rules: TestDefinition.ScoringRules,
        orientation: Double = 1.0,
    ): Result {
        var kept = mutableMapOf<Int, List<Double>>()
        // In order, so that with several blocks missing the error always names the first.
        for (number in rules.pairs.flatten().toSortedSet()) {
            val values = latencies[number] ?: throw ScoringException.MissingBlock(number)
            kept[number] = values.filter { it <= rules.dropAboveMs }
        }

        val all = kept.values.sumOf { it.size }
        val fast = kept.values.sumOf { values -> values.count { it < rules.fastBelowMs } }
        // Whole numbers, as in the original app: with 120 trials and 10%,
        // up to 12 fast trials are allowed.
        val allowed = floor(all * rules.maxFastProportion + 1e-9).toInt()
        if (fast > allowed) {
            return Result(isValid = false, trialCount = all, fastCount = fast, rawD = null, d = null, band = null)
        }

        val low = rules.dropBelowMs
        if (low != null) {
            kept = kept.mapValuesTo(mutableMapOf()) { (_, values) -> values.filter { it >= low } }
        }
        val scored = kept.values.sumOf { it.size }

        val rawD = rawD(kept, rules)
        val d = rawD * orientation
        return Result(
            isValid = true, trialCount = scored, fastCount = fast,
            rawD = rawD, d = d, band = band(d, rules.thresholds),
        )
    }

    /** (mean of the second − mean of the first) / SD of both together. */
    private fun ratio(
        first: List<Double>,
        second: List<Double>,
        blocks: List<Int>,
        rules: TestDefinition.ScoringRules,
    ): Double {
        if (first.isEmpty() || second.isEmpty() || first.size + second.size <= 1) {
            throw ScoringException.NoVariance(blocks)
        }
        val sd = standardDeviation(first + second, rules.standardDeviation)
        if (!(sd > 0)) throw ScoringException.NoVariance(blocks)
        return (mean(second) - mean(first)) / sd
    }

    /** Steps 4 and 5, from latencies that steps 1 and 3 have already been applied to. */
    private fun rawD(kept: Map<Int, List<Double>>, rules: TestDefinition.ScoringRules): Double =
        when (rules.pooling ?: TestDefinition.ScoringRules.Pooling.PER_PAIR) {
            TestDefinition.ScoringRules.Pooling.PER_PAIR ->
                mean(rules.pairs.map { ratio(kept[it[0]].orEmpty(), kept[it[1]].orEmpty(), it, rules) })
            TestDefinition.ScoringRules.Pooling.POOLED -> ratio(
                first = rules.pairs.flatMap { kept[it[0]].orEmpty() },
                second = rules.pairs.flatMap { kept[it[1]].orEmpty() },
                blocks = rules.pairs.flatten(),
                rules = rules,
            )
        }

    /**
     * The latencies the score is computed from: steps 1 and 3 applied to the
     * blocks of the pairs. A block without trials is an empty list.
     */
    fun kept(latencies: Map<Int, List<Double>>, rules: TestDefinition.ScoringRules): Map<Int, List<Double>> {
        val low = rules.dropBelowMs ?: Double.NEGATIVE_INFINITY
        return rules.pairs.flatten().distinct().associateWith { number ->
            latencies[number].orEmpty().filter { it <= rules.dropAboveMs && it >= low }
        }
    }

    /**
     * D of a part of a session's trials (every second trial, for example), in
     * the reference direction. The same steps as [compute], without step 2:
     * whether a session is valid is decided on all its trials, not on a part.
     * Null when the part has too few trials for a score.
     */
    fun partial(
        latencies: Map<Int, List<Double>>,
        rules: TestDefinition.ScoringRules,
        orientation: Double = 1.0,
    ): Double? = try {
        rawD(kept(latencies, rules), rules) * orientation
    } catch (_: ScoringException) {
        null
    }

    /**
     * The ratio of each pair of blocks on its own, in the reference direction,
     * in the order of the rules' pairs. Null for a pair with too few trials.
     * With per-pair scoring, D is the mean of these.
     */
    fun pairRatios(
        latencies: Map<Int, List<Double>>,
        rules: TestDefinition.ScoringRules,
        orientation: Double = 1.0,
    ): List<Double?> {
        val kept = kept(latencies, rules)
        return rules.pairs.map { pair ->
            try {
                ratio(kept[pair[0]].orEmpty(), kept[pair[1]].orEmpty(), pair, rules) * orientation
            } catch (_: ScoringException) {
                null
            }
        }
    }

    /**
     * The interpretation band for a reference-oriented D. For the default
     * thresholds: D ≥ 0.65 strong, ≥ 0.35 moderate, ≥ 0.15 slight,
     * ≥ −0.15 little or none, ≥ −0.35 slight opposite, ≥ −0.65 moderate
     * opposite, below that strong opposite.
     */
    fun band(d: Double, thresholds: List<Double>): Int {
        val descending = thresholds.sortedDescending()
        descending.forEachIndexed { index, limit -> if (d >= limit) return index }
        val middle = descending.size
        val smallest = descending.lastOrNull() ?: return 0
        if (d >= -smallest) return middle
        thresholds.sorted().drop(1).forEachIndexed { index, limit -> if (d >= -limit) return middle + 1 + index }
        return 2 * descending.size
    }

    /** Added up in the order given, so that every platform gets the same last digit. */
    fun mean(values: List<Double>): Double = values.fold(0.0) { sum, value -> sum + value } / values.size

    fun standardDeviation(
        values: List<Double>,
        kind: TestDefinition.ScoringRules.StandardDeviation = TestDefinition.ScoringRules.StandardDeviation.POPULATION,
    ): Double {
        val m = mean(values)
        val squares = values.fold(0.0) { sum, value -> sum + (value - m) * (value - m) }
        val divisor = if (kind == TestDefinition.ScoringRules.StandardDeviation.POPULATION) values.size else values.size - 1
        return sqrt(squares / divisor)
    }
}
