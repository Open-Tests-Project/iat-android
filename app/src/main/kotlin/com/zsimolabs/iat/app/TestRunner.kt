package com.zsimolabs.iat.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.iat.core.DScore
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.Session
import com.zsimolabs.iat.core.SessionPlan
import com.zsimolabs.iat.core.Side
import com.zsimolabs.iat.core.TestDefinition
import java.time.Instant

/**
 * The frames of the screen, while a block runs. [frameNanos] is the time of
 * the frame being made now, on the clock of `System.nanoTime()`.
 */
interface FrameSource {
    val frameNanos: Long
    fun start()
    fun stop()
}

/** Runs [block] on the main thread after a while. The value returned calls it off. */
fun interface Scheduler {
    fun after(milliseconds: Long, block: () -> Unit): () -> Unit
}

/**
 * Runs one session of a test on screen: shows the stimuli, takes the
 * responses and tells the core's [Session] when each happened.
 *
 * Timing, on one clock (that of `System.nanoTime()`):
 * - onset: the time of the frame in which the stimulus was first drawn, as
 *   the system gives it (see [AndroidFrames]); resolution: one frame;
 * - response: the time of the touch event at touch-down on an answer area.
 * [Device.environment] records the same in every saved session.
 */
class TestRunner(
    definition: TestDefinition,
    language: String,
    pairingOrder: PairingOrder,
    val participant: String,
    private val frames: FrameSource,
    private val scheduler: Scheduler,
    private val now: () -> Instant = Instant::now,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    val session = Session(definition, SessionPlan.create(definition, language, pairingOrder = pairingOrder, participant = participant))
    val startedAt: Instant = now()

    /** Where the session is; the screen follows it. */
    var phase: Session.Phase by mutableStateOf(session.phase)
        private set

    /** The current trial's stimulus is on screen. */
    var isStimulusVisible by mutableStateOf(false)
        private set

    /** The last response was on the wrong side: show the cross. */
    var showsError by mutableStateOf(false)
        private set

    var finishedAt: Instant? by mutableStateOf(null)
        private set

    private val interTrialMs = definition.interTrialIntervalMs.toLong()
    private var pending: (() -> Unit)? = null
    private var awaitsOnset = false

    val texts: TestDefinition.Texts get() = session.definition.texts.getValue(session.plan.language)

    /** The block on screen, with its place in the plan. */
    val block: kotlin.Pair<Int, SessionPlan.Block>?
        get() = when (val now = phase) {
            is Session.Phase.Instructions -> now.block to session.plan.blocks[now.block]
            is Session.Phase.Trial -> now.block to session.plan.blocks[now.block]
            Session.Phase.Finished -> null
        }

    val isShowingInstructions: Boolean get() = phase is Session.Phase.Instructions

    /** The trial whose stimulus is shown or awaited. */
    val trial: SessionPlan.Trial?
        get() = (phase as? Session.Phase.Trial)?.let { session.plan.blocks[it.block].trials[it.trial] }

    /** Leaves the instructions; the first stimulus follows after the interval between trials. */
    fun startBlock() {
        if (!isShowingInstructions) return
        session.startBlock()
        phase = session.phase
        frames.start()
        scheduleStimulus()
    }

    /**
     * The screen drew the stimulus. Called while a frame is being drawn, so
     * the frame's time is the stimulus's onset. Only the first drawing of a
     * stimulus counts.
     */
    fun stimulusDrawn() {
        if (!awaitsOnset) return
        awaitsOnset = false
        // A frame time far in the past means the frames were not followed: take the time it is.
        val at = frames.frameNanos.takeIf { nanoTime() - it < STALE_NANOS } ?: nanoTime()
        session.stimulusShown(at)
    }

    /** An answer area was touched down at [nanos]. */
    fun respond(side: Side, nanos: Long) {
        if (!isStimulusVisible) return
        when (session.respond(side, nanos)) {
            Session.ResponseOutcome.Incorrect -> showsError = true
            is Session.ResponseOutcome.Correct -> {
                isStimulusVisible = false
                showsError = false
                phase = session.phase
                when (phase) {
                    is Session.Phase.Trial -> scheduleStimulus()
                    is Session.Phase.Instructions -> frames.stop()
                    Session.Phase.Finished -> {
                        frames.stop()
                        finishedAt = now()
                    }
                }
            }
            Session.ResponseOutcome.Ignored -> Unit // the stimulus has not reached the screen yet
        }
    }

    /** Stops the timers, when the test is closed before the end. */
    fun stop() {
        pending?.invoke()
        pending = null
        frames.stop()
    }

    /** The score, once the session is finished. Nothing when it cannot be worked out. */
    fun score(): DScore.Result? = if (!session.isFinished) null else try {
        session.score()
    } catch (_: DScore.ScoringException) {
        null
    }

    private fun scheduleStimulus() {
        pending?.invoke()
        pending = scheduler.after(interTrialMs) {
            pending = null
            if (phase is Session.Phase.Trial && !isStimulusVisible) {
                awaitsOnset = true
                showsError = false
                isStimulusVisible = true
                frames.start() // already running during a block; a safeguard
            }
        }
    }

    private companion object {
        const val STALE_NANOS = 250_000_000L
    }
}
