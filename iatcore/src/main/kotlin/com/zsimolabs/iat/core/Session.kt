@file:UseSerializers(StrictInt::class, StrictDouble::class)

package com.zsimolabs.iat.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

/**
 * One run of a test, from the first instructions to the score.
 *
 * The session never reads a clock. The screen reports when each stimulus
 * actually appeared and when each response happened, as times on one
 * clock that never goes back, in nanoseconds: on Android the frame time a
 * `Choreographer` gives and the time of the touch event, which both count
 * from the same start as `System.nanoTime()`. That keeps the timing testable
 * and lets the screen use the most precise source it has.
 */
class Session(val definition: TestDefinition, val plan: SessionPlan) {

    sealed interface Phase {
        /** Showing the instructions before a block (index into the plan's blocks). */
        data class Instructions(val block: Int) : Phase

        /** Waiting for the response to a trial. */
        data class Trial(val block: Int, val trial: Int) : Phase

        data object Finished : Phase
    }

    sealed interface ResponseOutcome {
        /** Right side. The trial is over; [latencyMs] runs from stimulus onset to this response. */
        data class Correct(val latencyMs: Double) : ResponseOutcome

        /** Wrong side: show the error mark and wait for the other side. */
        data object Incorrect : ResponseOutcome

        /** No trial is waiting for a response, or the stimulus isn't on screen yet. */
        data object Ignored : ResponseOutcome
    }

    @Serializable
    data class TrialRecord(
        val block: Int,
        val trial: Int,
        val stimulus: String,
        @SerialName("categoryID") val categoryId: String,
        val role: TestDefinition.Role,
        val correctSide: Side,
        /** When the stimulus appeared, in milliseconds since the session's first stimulus. */
        val onsetMs: Double,
        /** From stimulus onset to the first response, right or wrong. */
        val firstLatencyMs: Double,
        /**
         * From stimulus onset to the correct response. This is the latency the
         * D-score uses: it includes the time spent correcting an error.
         */
        val latencyMs: Double,
        /** Wrong responses before the correct one. */
        val errors: Int,
    )

    var phase: Phase = if (plan.blocks.isEmpty()) Phase.Finished else Phase.Instructions(0)
        private set

    private val recorded = mutableListOf<TrialRecord>()

    /** The trials answered so far, in order. */
    val records: List<TrialRecord> get() = recorded

    private var onset: Long? = null
    private var firstOnset: Long? = null
    private var firstResponse: Long? = null
    private var errorsInTrial = 0

    val currentBlock: SessionPlan.Block?
        get() = when (val now = phase) {
            is Phase.Instructions -> plan.blocks[now.block]
            is Phase.Trial -> plan.blocks[now.block]
            Phase.Finished -> null
        }

    val currentTrial: SessionPlan.Trial?
        get() = (phase as? Phase.Trial)?.let { plan.blocks[it.block].trials[it.trial] }

    /** Whether the current trial's stimulus has been reported on screen. */
    val isStimulusShown: Boolean get() = onset != null

    val isFinished: Boolean get() = phase == Phase.Finished

    /** Leaves the instructions and starts the block's first trial. */
    fun startBlock() {
        val now = phase as? Phase.Instructions ?: return
        phase = Phase.Trial(now.block, 0)
        onset = null
        errorsInTrial = 0
    }

    /** The current trial's stimulus became visible at [nanos]. */
    fun stimulusShown(nanos: Long) {
        if (phase !is Phase.Trial || onset != null) return
        onset = nanos
        if (firstOnset == null) firstOnset = nanos
    }

    /** The participant answered [side] at [nanos], on the same clock as [stimulusShown]. */
    fun respond(side: Side, nanos: Long): ResponseOutcome {
        val now = phase as? Phase.Trial ?: return ResponseOutcome.Ignored
        val shownAt = onset ?: return ResponseOutcome.Ignored
        val block = plan.blocks[now.block]
        val current = block.trials[now.trial]
        val first = firstResponse ?: nanos.also { firstResponse = it }
        if (side != current.correctSide) {
            errorsInTrial += 1
            return ResponseOutcome.Incorrect
        }
        val latency = milliseconds(from = shownAt, to = nanos)
        recorded += TrialRecord(
            block = block.number, trial = now.trial + 1,
            stimulus = current.stimulus, categoryId = current.categoryId,
            role = current.role, correctSide = current.correctSide,
            onsetMs = (shownAt - (firstOnset ?: shownAt)) / NANOS_PER_MS,
            firstLatencyMs = milliseconds(from = shownAt, to = first),
            latencyMs = latency, errors = errorsInTrial,
        )
        onset = null
        firstResponse = null
        errorsInTrial = 0
        phase = when {
            now.trial + 1 < block.trials.size -> Phase.Trial(now.block, now.trial + 1)
            now.block + 1 < plan.blocks.size -> Phase.Instructions(now.block + 1)
            else -> Phase.Finished
        }
        return ResponseOutcome.Correct(latency)
    }

    /** The latencies recorded so far, by block number. */
    val latenciesByBlock: Map<Int, List<Double>>
        get() = recorded.groupBy({ it.block }, { it.latencyMs })

    /**
     * The score. Available once every scored block is complete; before that
     * it throws [DScore.ScoringException.MissingBlock].
     */
    fun score(): DScore.Result {
        val first = definition.scoring.pairs.firstOrNull()?.firstOrNull() ?: 1
        return DScore.compute(
            latencies = latenciesByBlock,
            rules = definition.scoring,
            orientation = plan.orientation(first, definition.reference),
        )
    }

    /** The interpretation sentence for a valid result, in the session's language. */
    fun interpretation(result: DScore.Result): String? {
        val band = result.band ?: return null
        val texts = definition.texts[plan.language] ?: return null
        return texts.whichSuggests + texts.interpretation[band]
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0

        /** Never negative: a response stamped before its stimulus counts as 0 ms. */
        fun milliseconds(from: Long, to: Long): Double = maxOf(0L, to - from) / NANOS_PER_MS
    }
}
