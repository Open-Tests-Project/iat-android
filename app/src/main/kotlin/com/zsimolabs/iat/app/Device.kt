package com.zsimolabs.iat.app

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.MotionEvent
import androidx.annotation.RequiresApi
import com.zsimolabs.iat.core.SessionExport
import com.zsimolabs.iat.core.SessionRecord
import kotlin.math.roundToInt

/**
 * The frames of the screen, from Android's `Choreographer`. While running it
 * is called at the start of every frame, before anything is drawn, and keeps
 * that frame's time.
 *
 * From Android 13 the time is the one the system expects the frame to reach
 * the screen at. Before, the system does not say, and the time is the start
 * of the frame, which reaches the screen one or two frames later.
 */
class AndroidFrames : FrameSource {
    private val choreographer = Choreographer.getInstance()
    private var running = false

    override var frameNanos: Long = System.nanoTime()
        private set

    private val plain = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            frameNanos = frameTimeNanos
            if (running) choreographer.postFrameCallback(this)
        }
    }

    private val expected: Expected? = if (Build.VERSION.SDK_INT >= 33) Expected() else null

    @RequiresApi(33)
    private inner class Expected : Choreographer.VsyncCallback {
        override fun onVsync(data: Choreographer.FrameData) {
            frameNanos = data.preferredFrameTimeline.expectedPresentationTimeNanos
            if (running) choreographer.postVsyncCallback(this)
        }
    }

    override fun start() {
        if (running) return
        running = true
        if (Build.VERSION.SDK_INT >= 33 && expected != null) {
            choreographer.postVsyncCallback(expected)
        } else {
            choreographer.postFrameCallback(plain)
        }
    }

    override fun stop() {
        if (!running) return
        running = false
        if (Build.VERSION.SDK_INT >= 33 && expected != null) {
            choreographer.removeVsyncCallback(expected)
        } else {
            choreographer.removeFrameCallback(plain)
        }
    }
}

/** Runs a block on the main thread after a while. */
class MainThreadScheduler : Scheduler {
    private val handler = Handler(Looper.getMainLooper())

    override fun after(milliseconds: Long, block: () -> Unit): () -> Unit {
        val task = Runnable(block)
        handler.postDelayed(task, milliseconds)
        return { handler.removeCallbacks(task) }
    }
}

object Device {
    /**
     * When a touch happened, in nanoseconds on the clock of `System.nanoTime()`.
     * From Android 14 the event carries nanoseconds; before, milliseconds.
     */
    fun nanos(event: MotionEvent): Long =
        if (Build.VERSION.SDK_INT >= 34) event.eventTimeNanos else event.eventTime * 1_000_000L

    /** How the test screen timestamps a stimulus, in words, for a saved session. */
    val onsetClock: String
        get() = if (Build.VERSION.SDK_INT >= 33) {
            "Choreographer.FrameData.preferredFrameTimeline.expectedPresentationTimeNanos of the frame that first drew the stimulus (resolution: one display frame)"
        } else {
            "Choreographer frame time of the frame that first drew the stimulus: the start of that frame, which reaches the screen one or two frames later (resolution: one display frame)"
        }

    /** How the test screen timestamps a response, in words. */
    val responseClock: String
        get() = if (Build.VERSION.SDK_INT >= 34) {
            "MotionEvent.getEventTimeNanos at touch-down on the answer area (same time base as the onset)"
        } else {
            "MotionEvent.getEventTime at touch-down on the answer area, in whole milliseconds (same time base as the onset)"
        }

    /** The app as it names itself in a saved session and in an export. */
    val app = SessionExport.App(BuildConfig.APPLICATION_ID, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toString())

    /** The highest refresh rate the screen of [activity] offers, in Hz. */
    @Suppress("DEPRECATION") // Activity.getDisplay needs Android 11; this app runs on 8.
    fun displayHz(activity: Activity): Double? {
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay
        // Android gives the rate as a float, 60.000004 for 60: kept to a thousandth.
        return display?.supportedModes?.maxOfOrNull { Math.round(it.refreshRate * 1000.0) / 1000.0 }
    }

    /**
     * What a saved session says about the device and about how its times
     * were measured. The app's measurement version is added where the
     * session is saved ([ResearchModel.save]).
     *
     * @param windowDp the size of the app's window when the session started, in dp.
     * @param fontScale the system's text size setting when the session started.
     */
    fun environment(displayHz: Double?, windowDp: kotlin.Pair<Double, Double>?, fontScale: Float) = SessionRecord.Environment(
        app = app.name,
        appVersion = app.version,
        appBuild = app.build,
        deviceModel = Build.MODEL,
        system = "Android",
        systemVersion = Build.VERSION.RELEASE,
        displayHz = displayHz,
        onsetClock = onsetClock,
        responseClock = responseClock,
        responseInput = SessionRecord.ResponseInput.TOUCH,
        windowWidth = windowDp?.first,
        windowHeight = windowDp?.second,
        textScale = (fontScale * 100).roundToInt() / 100.0,
    )
}
