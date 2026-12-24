package com.zsimolabs.iat.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/** The first screen: who is taking the test, and the way into it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScreen(
    model: AppModel,
    research: ResearchModel,
    onSettings: () -> Unit,
    onInfo: () -> Unit,
    onStart: (participant: String) -> Unit,
) {
    val texts = model.texts
    val strings = model.strings
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val focus = LocalFocusManager.current
    var participant by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onSettings, modifier = Modifier.testTag("settings")) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.settings)
                    }
                },
                actions = {
                    IconButton(onClick = onInfo, modifier = Modifier.testTag("info")) {
                        Icon(Icons.Filled.Info, contentDescription = strings.info)
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 0.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp), Alignment.Center) {
                    Button(
                        onClick = {
                            focus.clearFocus()
                            onStart(participant)
                        },
                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("startButton"),
                    ) {
                        Text(texts.start, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        texts.testType.uppercase(), color = secondary,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        texts.title, Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                    )
                    texts.about?.let { Text(it, color = secondary) }
                    TestPicker(model, strings)
                    if (research.isEnabled) ResearchBadge(research, strings)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(texts.enterParticipantName, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = participant,
                        onValueChange = { participant = it },
                        placeholder = { Text(texts.participantName.trim(':', ' ')) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().testTag("participantName"),
                    )
                }
            }
        }
    }
}

/** A menu to choose which test to give. */
@Composable
private fun TestPicker(model: AppModel, strings: Strings) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.DropdownList) { open = true }.testTag("testPicker"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(strings.chooseTest, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (test in model.tests) {
                DropdownMenuItem(
                    text = { Text(test.displayName(model.language)) },
                    trailingIcon = {
                        if (test.id == model.definition.id) Icon(Icons.Filled.Check, contentDescription = null)
                    },
                    onClick = {
                        model.select(test.id)
                        open = false
                    },
                )
            }
        }
    }
}

/** Tells whoever holds the device that sessions are being saved, and with which time point. */
@Composable
private fun ResearchBadge(research: ResearchModel, strings: Strings) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape, modifier = Modifier.testTag("researchBadge")) {
            Text(
                strings.researchMode, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            )
        }
        research.currentTimePoint?.let {
            Text(
                "${strings.timePoint}: $it", Modifier.testTag("timePointNote"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
