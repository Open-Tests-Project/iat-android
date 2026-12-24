package com.zsimolabs.iat.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.zsimolabs.iat.core.SessionRecord
import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The score of a saved session with three decimals, or the words that say why there is none. */
private fun scoreText(record: SessionRecord, strings: Strings): String =
    record.score?.d?.let { fixed(it, 3) } ?: if (record.score == null) strings.notScored else strings.notValid

private fun started(record: SessionRecord, time: FormatStyle): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, time).withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault()).format(record.startedAt)

/**
 * Hands every saved session to the system's share sheet as one zip. The app
 * sends nothing itself: the researcher chooses where the file goes.
 * Says whether there was something to share.
 */
@Throws(IOException::class)
private fun share(context: Context, research: ResearchModel): Boolean {
    val file = research.export(File(context.cacheDir, "exports"), Device.app) ?: return false
    val address = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, address)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, address)
    context.startActivity(Intent.createChooser(send, null))
    return true
}

/** The sessions saved on this device, newest first, and their export. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(model: AppModel, research: ResearchModel, onSession: (UUID) -> Unit, onBack: () -> Unit) {
    val strings = model.strings
    val context = LocalContext.current
    var confirmsDeleteAll by remember { mutableStateOf(false) }
    var failure: String? by remember { mutableStateOf(null) }
    val sessions = research.sessions

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.savedSessions, maxLines = 1) },
                navigationIcon = { BackButton(strings, onBack) },
                actions = {
                    IconButton(
                        onClick = {
                            try {
                                if (!share(context, research)) failure = strings.exportNothing
                            } catch (_: IOException) {
                                failure = strings.exportFailed
                            }
                        },
                        enabled = sessions.isNotEmpty(),
                        modifier = Modifier.testTag("exportSessions"),
                    ) { Icon(Icons.Filled.Share, contentDescription = strings.export) }
                    IconButton(
                        onClick = { confirmsDeleteAll = true },
                        enabled = sessions.isNotEmpty(),
                        modifier = Modifier.testTag("deleteAllSessions"),
                    ) { Icon(Icons.Filled.Delete, contentDescription = strings.deleteAll) }
                },
            )
        },
    ) { inner ->
        if (sessions.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(inner).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(strings.noSessions, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(strings.noSessionsHint, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        } else {
            val reliabilities = research.reliabilities
            Box(Modifier.fillMaxSize().padding(inner), Alignment.TopCenter) {
                LazyColumn(Modifier.widthIn(max = 700.dp).fillMaxWidth().testTag("savedSessionsList")) {
                    items(sessions, key = { it.id }) { record ->
                        SessionRow(record, strings, model.texts.unknownParticipant) { onSession(record.id) }
                        HorizontalDivider()
                    }
                    if (reliabilities.isNotEmpty()) {
                        item { SectionTitle(strings.reliability) }
                        items(reliabilities) { item ->
                            ValueRow(
                                Strings.fill(
                                    strings.reliabilityRow,
                                    "name" to item.name, "sessions" to item.reliability.sessions.toString(),
                                ),
                                fixed(item.reliability.spearmanBrown, 2),
                                Modifier.testTag("reliability"),
                            )
                        }
                        item { Footer(strings.reliabilityFooter) }
                    }
                }
            }
        }
    }

    if (confirmsDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmsDeleteAll = false },
            title = { Text(strings.deleteAllQuestion) },
            text = { Text(strings.deleteAllWarning) },
            confirmButton = {
                TextButton(
                    onClick = {
                        research.deleteAll()
                        confirmsDeleteAll = false
                    },
                    modifier = Modifier.testTag("confirmDeleteAllSessions"),
                ) { Text(strings.deleteAll, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsDeleteAll = false }) { Text(strings.cancel) } },
        )
    }
    failure?.let { message ->
        AlertDialog(
            onDismissRequest = { failure = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { failure = null }) { Text(strings.ok) } },
        )
    }
}

@Composable
private fun SessionRow(record: SessionRecord, strings: Strings, unknown: String, onOpen: () -> Unit) {
    val score = scoreText(record, strings)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 24.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {}.testTag("savedSession"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(record.participant.ifEmpty { unknown }, style = MaterialTheme.typography.titleMedium)
            Text(record.test.name, style = MaterialTheme.typography.bodyMedium)
            Text(started(record, FormatStyle.SHORT), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            score, style = LocalTextStyle.current.copy(fontFeatureSettings = EVEN_DIGITS),
            color = if (record.score?.d == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** A name and its value on one line; the value goes under the name when the two do not fit. */
@Composable
fun ValueRow(name: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Everything a saved session says, for the researcher. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(record: SessionRecord, model: AppModel, research: ResearchModel, onBack: () -> Unit) {
    val strings = model.strings
    var confirmsDelete by remember { mutableStateOf(false) }
    val environment = record.environment
    val quality = record.quality
    val rows = buildList {
        add(strings.participant to record.participant.ifEmpty { model.texts.unknownParticipant })
        add(strings.test to record.test.name)
        add(strings.language to record.test.language)
        add(strings.started to started(record, FormatStyle.MEDIUM))
        val seconds = record.durationSeconds.roundToLong()
        add(strings.duration to String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
        add(strings.firstPairing to firstPairing(record, model))
        record.timePoint?.let { add(strings.timePoint to it) }
        add(strings.answers to strings.answersTouch)
        add(null)
        add(strings.score to scoreText(record, strings))
        record.score?.let {
            add(strings.scoredTrials to it.trialCount.toString())
            add(strings.fastTrials to it.fastCount.toString())
        }
        add(strings.errors to record.errorCount.toString())
        quality.errorRate?.let { add(strings.errorTrials to String.format(Locale.getDefault(), "%.1f%%", it * 100)) }
        quality.meanLatencyMs?.let { add(strings.meanLatency to "${it.roundToInt()} ms") }
        val odd = quality.dOdd
        val even = quality.dEven
        if (odd != null && even != null) add(strings.halves to "${fixed(odd, 3)}, ${fixed(even, 3)}")
        add(null)
        add(strings.device to environment.deviceModel)
        add(environment.system to environment.systemVersion)
        environment.displayHz?.let { add("Display" to "${it.roundToInt()} Hz") }
        add(strings.appVersion to "${environment.appVersion} (${environment.appBuild})")
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.session, maxLines = 1) },
                navigationIcon = { BackButton(strings, onBack) },
                actions = {
                    IconButton(onClick = { confirmsDelete = true }, modifier = Modifier.testTag("deleteSession")) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.delete)
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 700.dp).fillMaxWidth()) {
                items(rows) { row -> if (row == null) HorizontalDivider() else ValueRow(row.first, row.second) }
            }
        }
    }
    if (confirmsDelete) {
        AlertDialog(
            onDismissRequest = { confirmsDelete = false },
            text = { Text(strings.deleteQuestion) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmsDelete = false
                        research.delete(record.id)
                        onBack()
                    },
                    modifier = Modifier.testTag("confirmDeleteSession"),
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsDelete = false }) { Text(strings.cancel) } },
        )
    }
}

/** The pairing the first combined blocks showed, in the words of the test. */
private fun firstPairing(record: SessionRecord, model: AppModel): String {
    val block = record.blocks.firstOrNull { it.isScored }
    val definition = model.tests.firstOrNull { it.id == record.test.id }
    if (block == null || definition == null) return if (record.referencePairingFirst) "reference" else "reversed"
    val side = if (record.test.reference.target in block.left) block.left else block.right
    return side.joinToString(" + ") { definition.category(it)?.label?.get(record.test.language) ?: it }
}
