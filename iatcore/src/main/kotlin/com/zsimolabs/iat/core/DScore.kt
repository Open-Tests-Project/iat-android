package com.zsimolabs.iat.core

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
        data class MissingBlock(val number: Int) : ScoringException("block $number has no recorded trials")

        data class NoVariance(val blocks: List<Int>) :
            ScoringException("the trials of blocks $blocks do not differ, so there is nothing to divide by")
    }

    /** Scores latencies (milliseconds) by block number. */
    fun compute(
        latencies: Map<Int, List<Double>>,
        rules: TestDefinition.ScoringRules,
        orientation: Double = 1.0,
    ): Result {
        var kept = mutableMapOf<Int, List<Double>>()
        for (number in rules.pairs.flatten().toSet()) {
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

        fun ratio(first: List<Double>, second: List<Double>, blocks: List<Int>): Double {
            if (first.isEmpty() || second.isEmpty() || first.size + second.size <= 1) {
                throw ScoringException.NoVariance(blocks)
            }
            val sd = standardDeviation(first + second, rules.standardDeviation)
            if (!(sd > 0)) throw ScoringException.NoVariance(blocks)
            return (mean(second) - mean(first)) / sd
        }

        val rawD = when (rules.pooling ?: TestDefinition.ScoringRules.Pooling.PER_PAIR) {
            TestDefinition.ScoringRules.Pooling.PER_PAIR ->
                mean(rules.pairs.map { ratio(kept.getValue(it[0]), kept.getValue(it[1]), it) })
            TestDefinition.ScoringRules.Pooling.POOLED -> ratio(
                first = rules.pairs.flatMap { kept.getValue(it[0]) },
                second = rules.pairs.flatMap { kept.getValue(it[1]) },
                blocks = rules.pairs.flatten(),
            )
        }
        val d = rawD * orientation
        return Result(
            isValid = true, trialCount = scored, fastCount = fast,
            rawD = rawD, d = d, band = band(d, rules.thresholds),
        )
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
