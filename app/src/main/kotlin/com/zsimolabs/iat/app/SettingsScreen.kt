package com.zsimolabs.iat.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestDraft
import com.zsimolabs.iat.core.TestFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The label of a pairing order for a test, for example "Male + Career first". */
fun pairingLabel(order: PairingOrder, definition: TestDefinition, language: String, strings: Strings): String {
    if (order == PairingOrder.RANDOM) return strings.random
    if (order == PairingOrder.BY_PARTICIPANT) return strings.pairingByParticipant
    val reference = definition.reference
    val attribute = if (order == PairingOrder.REFERENCE_FIRST) {
        reference.attribute
    } else {
        definition.attributes.firstOrNull { it.id != reference.attribute }?.id ?: reference.attribute
    }
    fun label(id: String) = definition.category(id)?.label?.get(language) ?: id
    return Strings.fill(strings.pairingFirst, "pairing" to "${label(reference.target)} + ${label(attribute)}")
}

/** Which test to give, the researcher's own tests, and research mode with what it saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    model: AppModel,
    research: ResearchModel,
    library: TestLibrary,
    onOwnTest: (id: String) -> Unit,
    onWrite: (TestDraft) -> Unit,
    onSessions: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = model.strings
    val focus = LocalFocusManager.current
    Scaffold(
        topBar = { TopAppBar(title = { Text(strings.settings, maxLines = 1) }, navigationIcon = { BackButton(strings, onBack) }) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(vertical = 8.dp)) {
                SectionTitle(strings.test)
                Column(Modifier.selectableGroup().testTag("settingsTestPicker")) {
                    for (test in model.tests) {
                        Choice(test.displayName(model.language), chosen = test.id == model.definition.id) { model.select(test.id) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                OwnTests(model, research, library, onOwnTest, onWrite)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))

                SwitchRow(strings.researchMode, research.isEnabled, "researchModeToggle") { research.isEnabled = it }
                Footer(strings.researchModeFooter)

                if (research.isEnabled) {
                    SwitchRow(strings.showScore, research.showsScoreToParticipant, "showScoreToggle") {
                        research.showsScoreToParticipant = it
                    }
                    Footer(strings.showScoreFooter)

                    SectionTitle(strings.firstPairing)
                    Column(Modifier.selectableGroup().testTag("pairingOrderPicker")) {
                        for (order in PairingOrder.entries) {
                            Choice(
                                pairingLabel(order, model.definition, model.language, strings),
                                chosen = order == research.chosenPairingOrder,
                            ) { research.chosenPairingOrder = order }
                        }
                    }
                    Footer(strings.firstPairingFooter)

                    OutlinedTextField(
                        value = research.timePoint,
                        onValueChange = { research.timePoint = it },
                        label = { Text(strings.timePoint) },
                        placeholder = { Text(strings.timePointNone) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("timePointField"),
                    )
                    Footer(strings.timePointFooter)
                }

                if (research.isEnabled || research.sessions.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onSessions)
                            .padding(horizontal = 24.dp).testTag("savedSessionsLink"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(strings.savedSessions, style = MaterialTheme.typography.bodyLarge)
                        Text(research.sessions.size.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** The tests of the researcher's own: each with its page, a new one to write, one to bring in from a file. */
@Composable
private fun OwnTests(
    model: AppModel,
    research: ResearchModel,
    library: TestLibrary,
    onOpen: (id: String) -> Unit,
    onWrite: (TestDraft) -> Unit,
) {
    val strings = model.strings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ImportOutcome?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { address ->
        if (address == null) return@rememberLauncherForActivityResult
        reading = true
        // Seen through to the end also when the settings are left meanwhile,
        // so that the app knows every test the library keeps.
        scope.launch(NonCancellable) {
            val done = withContext(Dispatchers.IO) {
                ImportOutcome.of(library, strings) {
                    PickedFile.of(context, address).size?.let { if (it > TestFile.MAX_FILE_BYTES) throw TestFile.tooLarge(it) }
                    readPicked(context, address, TestFile.MAX_FILE_BYTES)
                }
            }
            model.setImported(library.definitions)
            when (done) {
                is ImportOutcome.Imported -> model.select(done.test.id)
                is ImportOutcome.Study -> model.select(done.test.id)
                is ImportOutcome.Rejected -> Unit
            }
            outcome = done
            reading = false
        }
    }

    SectionTitle(strings.yourTests)
    for (test in library.imported) {
        LinkRow(test.definition.displayName(model.language), "importedTest", test.definition.version) { onOpen(test.id) }
    }
    Box {
        ActionRow(strings.newTest, "newTest", Icons.Filled.Add) { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, offset = DpOffset(24.dp, 0.dp)) {
            fun write(draft: TestDraft) {
                menu = false
                onWrite(draft)
            }
            // A blank test starts in the language the app is showing.
            val language = if (model.language == "it") "it" else "en"
            DropdownMenuItem(
                text = { Text(strings.standardTest) },
                onClick = { write(TestDraft.blank(TestDraft.Kind.STANDARD, language, library.takenIds)) },
            )
            DropdownMenuItem(
                text = { Text(strings.singleTargetTest) },
                onClick = { write(TestDraft.blank(TestDraft.Kind.SINGLE_TARGET, language, library.takenIds)) },
            )
            HorizontalDivider()
            Text(
                strings.copies, Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { heading() },
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
            )
            for (test in model.tests) {
                DropdownMenuItem(
                    text = { Text(Strings.fill(strings.copyOf, "name" to test.displayName(model.language))) },
                    onClick = { write(TestDraft.copyOf(test, strings.copySuffix, library.takenIds)) },
                )
            }
        }
    }
    // Some apps do not know a JSON file for what it is: the contents say it, once it is read.
    ActionRow(strings.importTest, "importTest", Icons.Filled.Add, enabled = !reading) {
        picker.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
    }
    if (reading) BusyRow(strings.importing)
    Footer(strings.yourTestsFooter)

    when (val done = outcome) {
        null -> Unit
        is ImportOutcome.Imported -> Notice(
            strings.imported,
            Strings.fill(strings.importedMessage, "name" to done.test.definition.displayName(model.language)), strings, "importNotice",
        ) { outcome = null }
        is ImportOutcome.Rejected -> Notice(strings.rejected, summary(done.reasons, strings), strings, "importNotice") { outcome = null }
        is ImportOutcome.Study -> AlertDialog(
            onDismissRequest = { outcome = null },
            title = { Text(strings.studyQuestion) },
            text = { Text(summary(done.settings, done.test.definition, model.language, strings), Modifier.testTag("importNotice")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        research.apply(done.settings)
                        outcome = null
                    },
                    modifier = Modifier.testTag("applyStudy"),
                ) { Text(strings.apply) }
            },
            dismissButton = { TextButton(onClick = { outcome = null }) { Text(strings.notNow) } },
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
    )
}

/** The words under a setting that say what it does. */
@Composable
fun Footer(text: String) {
    Text(
        text, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
    )
}

/** One of a few things of which one is chosen. */
@Composable
private fun Choice(text: String, chosen: Boolean, onChoose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = chosen, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A switch with its name, and under the name what there is to say about it. */
@Composable
fun SwitchRow(text: String, on: Boolean, tag: String, detail: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Switch(checked = on, onCheckedChange = null)
    }
}
