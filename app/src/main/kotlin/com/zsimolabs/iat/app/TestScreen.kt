package com.zsimolabs.iat.app

import android.app.Activity
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.SessionPlan
import com.zsimolabs.iat.core.Side
import com.zsimolabs.iat.core.TestDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/** What a session runs with, fixed when Start is pressed. */
class TestLaunch(
    val definition: TestDefinition,
    val language: String,
    val pairingOrder: PairingOrder,
    val participant: String,
    /** The fingerprint of the file the test was read from; nothing for a test that comes with the app. */
    val fileSha256: String? = null,
    /** A run to look at a test, from the editor: the score is shown and nothing is saved. */
    val isTrialRun: Boolean = false,
)

/**
 * The test from the first instructions to the result: instructions before
 * each block, the trials, then the result.
 */
@Composable
fun TestScreen(launch: TestLaunch, model: AppModel, research: ResearchModel, onClose: () -> Unit) {
    val tokens = LocalTokens.current
    val activity = LocalContext.current as Activity
    val view = LocalView.current
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val fontScale = LocalConfiguration.current.fontScale

    val runner = remember(launch) {
        TestRunner(
            launch.definition, launch.language, launch.pairingOrder, launch.participant,
            frames = AndroidFrames(), scheduler = MainThreadScheduler(),
        )
    }
    // The device as it was when the session started.
    val environment = remember(launch) {
        Device.environment(
            displayHz = Device.displayHz(activity),
            // Worked out with doubles: a float would give 411.4285583 for 1080 pixels at 2.625.
            windowDp = window.width / density.density.toDouble() to window.height / density.density.toDouble(),
            fontScale = fontScale,
        )
    }
    // Every picture of the test is ready before its first block, so that no
    // trial waits for one: until then the instructions cannot be left.
    val pictureSide = tokens.picture * if (isTablet()) tokens.tabletScale else 1f
    val pictures by produceState(if (launch.definition.hasPictures) null else emptyMap<String, ImageBitmap>(), launch) {
        if (value == null) {
            value = withContext(Dispatchers.Default) { PictureDecoder.images(launch.definition, pictureSide * density.density) }
        }
    }
    var confirmsStop by remember { mutableStateOf(false) }
    val finished = runner.finishedAt != null

    // Kept only in research mode; does nothing otherwise.
    LaunchedEffect(runner.finishedAt) {
        runner.finishedAt?.takeUnless { launch.isTrialRun }?.let {
            research.save(runner.session, runner.participant, runner.startedAt, it, environment, launch.fileSha256)
        }
    }

    // While the test runs the screen stays on, at its highest refresh rate,
    // without the status bar. The result follows the device again.
    DisposableEffect(finished) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (!finished) {
            view.keepScreenOn = true
            Device.displayHz(activity)?.let { hz ->
                activity.window.attributes = activity.window.attributes.also { it.preferredRefreshRate = hz.toFloat() }
            }
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.isAppearanceLightNavigationBars = true
        }
        onDispose {
            view.keepScreenOn = false
            activity.window.attributes = activity.window.attributes.also { it.preferredRefreshRate = 0f }
            controller.show(WindowInsetsCompat.Type.statusBars())
            (activity as? ComponentActivity)?.enableEdgeToEdge()
        }
    }
    DisposableEffect(runner) { onDispose { runner.stop() } }

    if (finished) {
        BackHandler(onBack = onClose)
        ResultScreen(runner, showsScore = launch.isTrialRun || research.showsScore, strings = Strings.of(launch.language), onDone = onClose)
        return
    }

    // A session is left from the instructions, by the words under them. In
    // the middle of a block the system's back does nothing, so that a thumb
    // that slips cannot end the test.
    BackHandler { if (runner.isShowingInstructions) confirmsStop = true }

    val (index, block) = runner.block ?: return
    val strings = Strings.of(launch.language)
    // From the first instructions to the last trial the screen is light on
    // every device, whatever its setting, so that every participant sees the
    // same screen.
    MaterialTheme(colorScheme = scheme(tokens, dark = false)) {
        Box(
            Modifier.fillMaxSize().background(Color(tokens.instrumentPage)).windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 900.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
                // During the trials the screen grows with the text size up to a
                // point, so that the labels, the word and the answer areas
                // always fit. The instructions scroll, so they follow any size.
                val trialScale = min(fontScale, MAX_TRIAL_TEXT_SCALE)
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, if (runner.isShowingInstructions) fontScale else 1f),
                ) {
                    BlockHeader(
                        index + 1, runner.session.plan.blocks.size, block, runner.texts.or,
                        scale = if (runner.isShowingInstructions) 1f else trialScale,
                    )
                    if (runner.isShowingInstructions) {
                        Instructions(
                            text = block.instructions,
                            continueTitle = runner.texts.continueText,
                            stopTitle = strings.stopTest,
                            ready = pictures != null,
                            onContinue = runner::startBlock,
                            onStop = { confirmsStop = true },
                        )
                    } else {
                        Trial(runner, block, trialScale, strings, pictures.orEmpty(), pictureSide)
                    }
                }
            }
        }
        if (confirmsStop) {
            AlertDialog(
                onDismissRequest = { confirmsStop = false },
                text = { Text(strings.stopTestQuestion) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            runner.stop()
                            onClose()
                        },
                        modifier = Modifier.testTag("confirmStopTest"),
                    ) { Text(strings.stopTest, color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { confirmsStop = false }) { Text(strings.stay) } },
            )
        }
    }
}

/** Above this the trial screen does not follow the system's text size any further. */
private const val MAX_TRIAL_TEXT_SCALE = 1.3f

/** A device as wide as a tablet shows the word, the cross and the labels larger. */
@Composable
private fun isTablet(): Boolean = LocalConfiguration.current.smallestScreenWidthDp >= 600

/**
 * In blocks that combine a target and an attribute on each side, attribute
 * labels and words are green, as the instructions say.
 */
private fun colour(tokens: Tokens, role: TestDefinition.Role, combined: Boolean): Color =
    Color(if (combined && role == TestDefinition.Role.ATTRIBUTE) tokens.instrumentAttribute else tokens.instrumentInk)

/** One line of text that gets smaller, down to [least] of its size, before it is cut. */
@Composable
private fun FittedText(text: String, size: TextUnit, least: Float, style: TextStyle, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(fontSize = size),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = size * least, maxFontSize = size, stepSize = 1.sp),
    )
}

/** Block progress and the category labels of each side. */
@Composable
private fun BlockHeader(number: Int, of: Int, block: SessionPlan.Block, or: String, scale: Float) {
    val tokens = LocalTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(
            "$number/$of",
            Modifier.testTag("blockProgress"),
            style = TextStyle(color = Color(tokens.textSecondary.light), fontSize = 13.sp * scale, fontFeatureSettings = EVEN_DIGITS),
        )
        Row(Modifier.fillMaxWidth()) {
            Labels(block.left, or, block.combinesRoles, Alignment.Start, scale, Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            Labels(block.right, or, block.combinesRoles, Alignment.End, scale, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Labels(
    labels: List<SessionPlan.Label>,
    or: String,
    combined: Boolean,
    alignment: Alignment.Horizontal,
    scale: Float,
    modifier: Modifier,
) {
    val tokens = LocalTokens.current
    val tablet = isTablet()
    val align = if (alignment == Alignment.Start) TextAlign.Start else TextAlign.End
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { index, label ->
            if (index > 0) {
                BasicText(
                    or,
                    style = TextStyle(
                        color = Color(tokens.textSecondary.light), fontSize = (if (tablet) 28 else 20).sp * scale, textAlign = align,
                    ),
                )
            }
            FittedText(
                label.text, size = (if (tablet) 34 else 28).sp * scale, least = 0.4f,
                style = TextStyle(color = colour(tokens, label.role, combined), fontWeight = FontWeight.Medium, textAlign = align),
            )
        }
    }
}

@Composable
private fun Instructions(
    text: String,
    continueTitle: String,
    stopTitle: String,
    ready: Boolean,
    onContinue: () -> Unit,
    onStop: () -> Unit,
) {
    val paragraphs = remember(text) { text.split('\n').map { it.trim() }.filter { it.isNotEmpty() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(top = 16.dp).testTag("instructions"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // One text for each paragraph: a screen reader reads them one at a time.
            for (paragraph in paragraphs) Text(paragraph, style = MaterialTheme.typography.bodyLarge)
        }
        Button(
            onClick = onContinue, enabled = ready,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("continueButton"),
        ) {
            Text(continueTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 6.dp))
        }
        TextButton(onClick = onStop, modifier = Modifier.testTag("stopTest")) {
            Text(stopTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Trial(
    runner: TestRunner,
    block: SessionPlan.Block,
    scale: Float,
    strings: Strings,
    pictures: Map<String, ImageBitmap>,
    pictureSide: Float,
) {
    val tokens = LocalTokens.current
    // Larger on a tablet, so the word takes about as much of the screen as on a phone.
    val larger = if (isTablet()) tokens.tabletScale else 1f
    val stimulusSize = tokens.stimulusText * scale * larger
    val errorSize = tokens.errorMark * scale * larger
    val trial = runner.trial
    // A test with pictures keeps their room for its words too, so that nothing moves.
    val room = if (pictures.isEmpty()) stimulusSize * 1.8f else pictureSide
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
            // The room gives way on a low screen; the cross and the answer areas do not.
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(room.dp), contentAlignment = Alignment.Center) {
                if (runner.isStimulusVisible && trial != null) {
                    // A new piece of the screen for every trial, so that its first
                    // drawing is the stimulus reaching the screen.
                    key(runner.phase) {
                        val drawn = Modifier
                            .drawWithContent {
                                drawContent()
                                runner.stimulusDrawn()
                            }
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("stimulus")
                        val picture = pictures[trial.stimulus]
                        if (picture != null) {
                            // Whole, with its proportions, in a square of the same size for every picture.
                            Image(
                                picture, runner.session.definition.spokenText(trial.stimulus, runner.session.plan.language),
                                drawn.size(pictureSide.dp), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High,
                            )
                        } else {
                            FittedText(
                                trial.stimulus, size = stimulusSize.sp, least = 0.5f,
                                style = TextStyle(
                                    color = colour(tokens, trial.role, block.combinesRoles),
                                    fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                                ),
                                modifier = drawn,
                            )
                        }
                    }
                }
            }
            Box(Modifier.height((errorSize * 1.4f).dp), contentAlignment = Alignment.Center) {
                if (runner.showsError) Cross(errorSize, strings.wrongSide)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(min(tokens.answerArea * scale, MAX_ANSWER_AREA).dp).systemGestureExclusion(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnswerArea(runner.texts.left, "leftButton", scale, Modifier.weight(1f)) { runner.respond(Side.LEFT, it) }
            AnswerArea(runner.texts.right, "rightButton", scale, Modifier.weight(1f)) { runner.respond(Side.RIGHT, it) }
        }
    }
}

/** The answer areas grow with the text size up to this height, in dp. */
private const val MAX_ANSWER_AREA = 200f

/** The mark of a mistake: a cross as well as red, so that colour is not the only sign. */
@Composable
private fun Cross(size: Float, description: String) {
    val colour = Color(LocalTokens.current.instrumentError)
    Canvas(
        Modifier.size((size * 0.72f).dp).testTag("errorX").semantics {
            contentDescription = description
            liveRegion = LiveRegionMode.Assertive
        },
    ) {
        val stroke = this.size.width * 0.19f
        val inset = stroke / 2
        val far = this.size.width - inset
        drawLine(colour, Offset(inset, inset), Offset(far, far), stroke, StrokeCap.Round)
        drawLine(colour, Offset(far, inset), Offset(inset, far), stroke, StrokeCap.Round)
    }
}

/**
 * One of the two answer areas. It reports the moment the finger touches it,
 * with the touch's own time: a button of the system acts when the finger is
 * lifted and carries no time.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AnswerArea(title: String, tag: String, scale: Float, modifier: Modifier, onDown: (Long) -> Unit) {
    val tokens = LocalTokens.current
    var pressed by remember { mutableStateOf(false) }
    val fill = Color(tokens.instrumentAnswer)
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) Color(tokens.instrumentInk).copy(alpha = 0.12f).compositeOver(fill) else fill)
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        pressed = true
                        onDown(Device.nanos(event))
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressed = false
                }
                true
            }
            // A screen reader's double tap is not a touch on the area: answer when it comes.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    onDown(System.nanoTime())
                    true
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        FittedText(
            title, size = min(22f * scale, tokens.answerLabelMax).sp, least = 0.5f,
            style = TextStyle(color = Color(tokens.instrumentOnAnswer), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
