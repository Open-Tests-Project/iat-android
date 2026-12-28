package com.zsimolabs.iat.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.zsimolabs.iat.core.ImportedTest
import com.zsimolabs.iat.core.StudyFile
import com.zsimolabs.iat.core.StudySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** What a test on this device contains, and what can be done with it: change it, share it, remove it. */
@Composable
fun ImportedTestScreen(
    test: ImportedTest,
    model: AppModel,
    research: ResearchModel,
    library: TestLibrary,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = model.strings
    val words = EditorWords(strings, model.language)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val definition = test.definition
    val language = definition.language(listOf(model.language))
    var confirmsRemoval by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun shareAs(name: String, bytes: () -> ByteArray) {
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { writeToShare(shareFolder(context), name, bytes()) }
                share(context, file, "application/json")
            } catch (_: IOException) {
                failed = true
            }
        }
    }

    FormPage(definition.displayName(language), rememberScrollState(), { BackButton(strings, onBack) }) {
        ValueRow(strings.identifier, definition.id)
        ValueRow(strings.version, definition.version)
        ValueRow(strings.languages, definition.languages.joinToString(", "))
        ValueRow(strings.blocks, definition.blocks.size.toString())
        ValueRow(strings.trials, definition.blocks.sumOf { it.trials }.toString())
        if (definition.license.isNotBlank()) ValueRow(strings.licence, definition.license)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.categories)
        definition.categories.forEachIndexed { index, category ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
                Text(words.name(index, definition, language), style = MaterialTheme.typography.titleMedium)
                val list = category.stimuli[language].orEmpty()
                if (list.isNotEmpty()) Text(list.joinToString(", "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                val pictures = category.pictures.orEmpty()
                if (pictures.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (name in pictures) {
                            TestPicture(
                                definition.picture(name), 48.dp, definition.spokenText(name, language), Modifier.testTag("picture-$name"),
                            )
                        }
                    }
                }
            }
        }

        if (definition.sources.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle(strings.sources)
            for (source in definition.sources) {
                Text(source, Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.fingerprint)
        SelectionContainer {
            Text(
                test.sha256, Modifier.padding(horizontal = 24.dp, vertical = 4.dp).testTag("testFileFingerprint"),
                style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
            )
        }
        Footer(strings.fingerprintFooter)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        ActionRow(strings.editTest, "editImportedTest", onClick = onEdit)
        ActionRow(strings.shareTest, "shareTestFile") { shareAs("${test.id}.json") { library.fileBytes(test.id) } }
        ActionRow(strings.shareStudy, "shareStudyFile") {
            val settings = StudySettings(
                showScoreToParticipant = research.showsScoreToParticipant, pairingOrder = research.chosenPairingOrder,
            )
            shareAs("${test.id}-study.json") { StudyFile.of(definition, settings).fileBytes() }
        }
        Footer(strings.shareStudyFooter)
        ActionRow(strings.removeTest, "removeImportedTest", danger = true) { confirmsRemoval = true }
    }

    if (confirmsRemoval) {
        AlertDialog(
            onDismissRequest = { confirmsRemoval = false },
            title = { Text(Strings.fill(strings.removeTestQuestion, "name" to definition.displayName(language))) },
            text = { Text(strings.removeTestWarning) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmsRemoval = false
                        onBack()
                        library.remove(test.id)
                        model.setImported(library.definitions)
                    },
                    modifier = Modifier.testTag("confirmRemoveImportedTest"),
                ) { Text(strings.removeTest, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsRemoval = false }) { Text(strings.cancel) } },
        )
    }
    if (failed) Notice(strings.cannotShare, test.id, strings, "cannotShare") { failed = false }
}
