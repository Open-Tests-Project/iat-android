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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.TestDefinition

/** The label of a pairing order for a test, for example "Male + Career first". */
fun pairingLabel(order: PairingOrder, definition: TestDefinition, language: String, strings: Strings): String {
    if (order == PairingOrder.RANDOM) return strings.random
    val reference = definition.reference
    val attribute = if (order == PairingOrder.REFERENCE_FIRST) {
        reference.attribute
    } else {
        definition.attributes.firstOrNull { it.id != reference.attribute }?.id ?: reference.attribute
    }
    fun label(id: String) = definition.category(id)?.label?.get(language) ?: id
    return Strings.fill(strings.pairingFirst, "pairing" to "${label(reference.target)} + ${label(attribute)}")
}

/** Which test to give, and research mode with what it saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(model: AppModel, research: ResearchModel, onSessions: () -> Unit, onBack: () -> Unit) {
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
