package com.zsimolabs.iat.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Which of the saved sessions to export: of which tests, of which time
 * points, of which days. Untouched, it exports them all. The page and its
 * words are those of the iOS app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(model: AppModel, research: ResearchModel, onClose: () -> Unit) {
    val strings = model.strings
    val context = LocalContext.current
    val choices = remember { ExportChoices(research.sessions) }
    var failed by remember { mutableStateOf(false) }
    val held = choices.held

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.export, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("exportCancel")) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            try {
                                if (share(context, research, choices.selection)) onClose()
                            } catch (_: IOException) {
                                failed = true
                            }
                        },
                        enabled = held > 0,
                        modifier = Modifier.testTag("exportConfirm"),
                    ) { Text(strings.export) }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(vertical = 8.dp)) {
                if (choices.offersTests) {
                    SectionTitle(strings.tests)
                    for (test in choices.tests) {
                        SwitchRow(test.name, test.id !in choices.testsOff, "exportTest", detail = "${test.id} · ${test.sessions}") { on ->
                            choices.testsOff = if (on) choices.testsOff - test.id else choices.testsOff + test.id
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                }
                if (choices.offersTimePoints) {
                    SectionTitle(strings.timePoints)
                    for (point in choices.timePoints) {
                        SwitchRow(
                            point.name.ifEmpty { strings.timePointNone }, point.id !in choices.timePointsOff, "exportTimePoint",
                            detail = point.sessions.toString(),
                        ) { on ->
                            choices.timePointsOff = if (on) choices.timePointsOff - point.id else choices.timePointsOff + point.id
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                }

                SectionTitle(strings.days)
                SwitchRow(strings.onlySomeDays, choices.onlySomeDays, "exportOnlySomeDays") { choices.onlySomeDays = it }
                if (choices.onlySomeDays) {
                    DayRow(strings.from, choices.from, choices, strings, "exportFrom") { choices.from = it }
                    DayRow(strings.to, choices.to, choices, strings, "exportTo") { choices.to = it }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))

                ValueRow(
                    strings.sessionsInExport,
                    Strings.fill(strings.heldOfSaved, "held" to held.toString(), "saved" to choices.savedCount.toString()),
                    Modifier.testTag("exportCount"),
                )
                Footer(if (held == 0) strings.noMatch else strings.exportFooter)
            }
        }
    }
    if (failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            text = { Text(strings.exportFailed) },
            confirmButton = { TextButton(onClick = { failed = false }) { Text(strings.ok) } },
        )
    }
}

/** A day as Material's calendar counts it: the milliseconds of its midnight in UTC. */
private fun millis(day: LocalDate): Long = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** One of the two days, and the calendar to change it, from the first to the last saved session. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayRow(name: String, value: LocalDate?, choices: ExportChoices, strings: Strings, tag: String, onChange: (LocalDate) -> Unit) {
    var picks by remember { mutableStateOf(false) }
    val first = choices.firstDay
    val last = choices.lastDay
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { picks = true }
            .padding(horizontal = 24.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge)
        Text(
            value?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())).orEmpty(),
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (picks && first != null && last != null) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value?.let(::millis),
            yearRange = first.year..last.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = day(utcTimeMillis) in first..last
                override fun isSelectableYear(year: Int): Boolean = year in first.year..last.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picks = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onChange(day(it)) }
                        picks = false
                    },
                ) { Text(strings.ok) }
            },
            dismissButton = { TextButton(onClick = { picks = false }) { Text(strings.cancel) } },
        ) { DatePicker(state) }
    }
}
