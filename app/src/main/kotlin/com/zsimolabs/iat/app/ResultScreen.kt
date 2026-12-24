package com.zsimolabs.iat.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.trimmed
import java.util.Locale
import kotlin.math.abs

/** Digits of one width each, in the system's own font, so that numbers line up. */
const val EVEN_DIGITS = "tnum"

/** A number with a dot, whatever the device's region, as in the exported files. */
fun fixed(value: Double, decimals: Int): String = String.format(Locale.ROOT, "%.${decimals}f", value)

/**
 * The end of the test: the D-score and what it suggests, or, when research
 * mode hides the score, a thank-you for the participant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(runner: TestRunner, showsScore: Boolean, strings: Strings, onDone: () -> Unit) {
    val texts = runner.texts
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(texts.title, maxLines = 1) },
                actions = {
                    IconButton(onClick = onDone, modifier = Modifier.testTag("doneButton")) {
                        Icon(Icons.Filled.Check, contentDescription = strings.done)
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).testTag("resultPage"), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (showsScore) {
                    Score(runner, texts, strings)
                } else {
                    Text(strings.thankYou, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(strings.handBack, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun Score(runner: TestRunner, texts: TestDefinition.Texts, strings: Strings) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val name = runner.participant.trimmed()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(texts.participantName, color = secondary)
        Text(name.ifEmpty { texts.unknownParticipant }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }

    val result = runner.score()
    val d = result?.d
    if (result != null && result.isValid && d != null) {
        val score = fixed(d, 3)
        val scale = ScoreScale(d, runner.session.definition, runner.session.plan.language)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(texts.yourScore, color = secondary)
            Text(
                score, fontSize = 48.sp, fontWeight = FontWeight.Bold,
                style = LocalTextStyle.current.copy(fontFeatureSettings = EVEN_DIGITS), modifier = Modifier.testTag("dScore"),
            )
        }
        ScoreScaleView(
            scale,
            Strings.fill(strings.scaleDescription, "score" to score, "from" to scale.negativeEnd, "to" to scale.positiveEnd),
        )
        runner.session.interpretation(result)?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
        Text(strings.caveat, color = secondary, modifier = Modifier.testTag("caveat"))
    } else {
        Text(texts.notValid, style = MaterialTheme.typography.titleLarge)
        if (result != null) {
            Text(
                Strings.fill(
                    strings.fastResponses,
                    "fast" to result.fastCount.toString(), "total" to result.trialCount.toString(),
                    "limit" to runner.session.definition.scoring.fastBelowMs.toInt().toString(),
                ),
                color = secondary, modifier = Modifier.testTag("fastResponses"),
            )
        }
    }

    if (texts.moreInfo.trimmed().isNotEmpty()) {
        Text(annotated(markdownOf(texts.moreInfo), MaterialTheme.colorScheme.primary), color = secondary)
    }
}

/**
 * The D-score on a scale from -1 to +1, with the bands of the test's
 * thresholds and the pairing each end stands for.
 */
class ScoreScale(val d: Double, definition: TestDefinition, language: String) {
    private val thresholds = definition.scoring.thresholds.sorted()

    /** The pairing a positive score points to, such as "Male + Career". */
    val positiveEnd: String

    /** The pairing a negative score points to, such as "Female + Career". */
    val negativeEnd: String

    init {
        val reference = definition.reference
        fun label(id: String?): String {
            val category = id?.let(definition::category) ?: return ""
            return category.label[language] ?: category.label[definition.defaultLanguage] ?: category.id
        }
        positiveEnd = "${label(reference.target)} + ${label(reference.attribute)}"
        val otherTarget = definition.targets.firstOrNull { it.id != reference.target }
        negativeEnd = if (otherTarget != null) {
            "${label(otherTarget.id)} + ${label(reference.attribute)}"
        } else {
            // A single target: the other end is the target with the other attribute.
            "${label(reference.target)} + ${label(definition.attributes.firstOrNull { it.id != reference.attribute }?.id)}"
        }
    }

    val markerPosition: Double get() = position(d)

    /** The band borders as positions on the scale, left to right. */
    val bandEdges: List<Double> get() = (thresholds.reversed().map { -it } + thresholds).map(::position)

    companion object {
        /** The part of the D range the scale shows; scores beyond it sit at the end. */
        const val LIMIT = 1.0

        /** Where a score sits on the scale, from 0 (left end) to 1 (right end). */
        fun position(value: Double): Double = (value.coerceIn(-LIMIT, LIMIT) + LIMIT) / (2 * LIMIT)
    }
}

@Composable
fun ScoreScaleView(scale: ScoreScale, description: String) {
    val accent = MaterialTheme.colorScheme.primary
    val page = MaterialTheme.colorScheme.surface
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().testTag("scoreScale").clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val width = size.width
            val middle = size.height / 2
            val bar = 14.dp.toPx()
            val gap = 2.dp.toPx()
            val edges = listOf(0.0) + scale.bandEdges + listOf(1.0)
            val bands = edges.size - 1
            val capsule = Path().apply {
                addRoundRect(RoundRect(Rect(0f, middle - bar / 2, width, middle + bar / 2), CornerRadius(bar / 2)))
            }
            // Bands: lightest in the middle, darker towards each end.
            clipPath(capsule) {
                for (index in 0 until bands) {
                    val distance = abs(index - (bands - 1) / 2.0)
                    val left = (edges[index] * width).toFloat() + if (index > 0) gap / 2 else 0f
                    val right = (edges[index + 1] * width).toFloat() - if (index < bands - 1) gap / 2 else 0f
                    drawRect(
                        accent.copy(alpha = (0.12 + 0.22 * distance).toFloat()),
                        topLeft = Offset(left, middle - bar / 2), size = Size(maxOf(0f, right - left), bar),
                    )
                }
            }
            drawRect(secondary, topLeft = Offset(width / 2 - 1.dp.toPx(), middle - 12.dp.toPx()), size = Size(2.dp.toPx(), 24.dp.toPx()))
            val radius = 13.dp.toPx()
            val x = (scale.markerPosition * width).toFloat().coerceIn(radius, width - radius)
            drawCircle(accent, radius, Offset(x, middle))
            drawCircle(page, radius - 1.5.dp.toPx(), Offset(x, middle), style = Stroke(3.dp.toPx()))
        }
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                Text(scale.negativeEnd, Modifier.weight(1f), color = secondary, style = MaterialTheme.typography.labelMedium)
                Text(
                    scale.positiveEnd, Modifier.weight(1f), color = secondary,
                    style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End,
                )
            }
            Text("0", Modifier.align(Alignment.TopCenter), color = secondary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A title inside a page. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}
