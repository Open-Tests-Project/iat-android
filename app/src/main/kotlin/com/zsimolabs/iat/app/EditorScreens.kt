package com.zsimolabs.iat.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.zsimolabs.iat.core.ImportedTest
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestDraft
import com.zsimolabs.iat.core.TestFileException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** The pages of the editor besides its first one. */
sealed interface EditorPage {
    data class Category(val index: Int) : EditorPage

    /** The picture at a place in a category's list, so that it stays the same picture when its name changes. */
    data class Picture(val category: Int, val position: Int) : EditorPage
    data object Languages : EditorPage
    data object StartScreen : EditorPage
    data object Instructions : EditorPage
    data object Result : EditorPage
    data object Buttons : EditorPage
}

/** A page of the editor that is reached from another one. */
@Composable
fun EditorPageScreen(page: EditorPage, session: EditorSession, model: AppModel, onOpen: (EditorPage) -> Unit, onBack: () -> Unit) {
    val strings = model.strings
    val words = EditorWords(strings, model.language)
    when (page) {
        is EditorPage.Category -> CategoryPage(page.index, session, strings, words, onOpen, onBack)
        is EditorPage.Picture -> PicturePage(page, session, strings, onBack)
        EditorPage.Languages -> LanguagesPage(session, strings, words, onBack)
        EditorPage.Instructions -> InstructionsPage(session, strings, onBack)
        EditorPage.Result -> ResultPage(session, strings, onBack)
        EditorPage.StartScreen -> TextPage(strings.startScreen, strings, onBack) {
            EditorField(strings.textAbout, "textAbout", session.texts.about.orEmpty(), lines = true) {
                session.change { setAbout(it, session.language) }
            }
            TestText(strings.textTestType, session, TestDraft.TextField.TEST_TYPE)
            TestText(strings.textAskName, session, TestDraft.TextField.ENTER_PARTICIPANT_NAME)
            TestText(strings.textStart, session, TestDraft.TextField.START)
        }
        EditorPage.Buttons -> TextPage(strings.buttons, strings, onBack) {
            TestText(strings.textContinue, session, TestDraft.TextField.CONTINUE)
            TestText(strings.textLeft, session, TestDraft.TextField.LEFT)
            TestText(strings.textRight, session, TestDraft.TextField.RIGHT)
            TestText(strings.textOr, session, TestDraft.TextField.OR)
        }
    }
}

/**
 * Where a researcher writes a test or changes one: its name, categories,
 * words and texts. The blocks and the scoring come from the kind of test.
 */
@Composable
fun EditorScreen(
    session: EditorSession,
    model: AppModel,
    library: TestLibrary,
    onOpen: (EditorPage) -> Unit,
    onTry: (TestDefinition, String) -> Unit,
    onClose: () -> Unit,
) {
    val strings = model.strings
    val words = EditorWords(strings, model.language)
    val definition = session.definition
    val language = session.language
    val scope = rememberCoroutineScope()
    var confirmsDiscard by remember { mutableStateOf(false) }
    var showsWhatIsMissing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<List<String>?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun leave() {
        when {
            saving -> Unit
            session.isChanged -> confirmsDiscard = true
            else -> {
                session.close()
                onClose()
            }
        }
    }

    /** Keeps the test as a file of the library, as if it had been imported, and selects it. */
    fun save() {
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    Result.success(library.add(session.fileBytes()))
                } catch (refused: TestFileException) {
                    Result.failure(refused)
                } catch (problem: IOException) {
                    Result.failure(problem)
                }
            }
            saving = false
            result.onSuccess { test: ImportedTest ->
                model.setImported(library.definitions)
                model.select(test.id)
                session.close()
                onClose()
            }.onFailure { failure = (it as? TestFileException)?.messages ?: listOf(strings.cannotSave) }
        }
    }

    /** Does [action] when nothing is left to put right, and says what is otherwise. */
    fun whenReady(action: () -> Unit) {
        if (saving) return
        if (session.isReady && session.addingTo == null) action() else showsWhatIsMissing = true
    }

    BackHandler(onBack = ::leave)
    FormPage(
        if (session.isNew) strings.newTestTitle else strings.editTestTitle, session.scroll("editor"),
        navigation = {
            IconButton(onClick = ::leave, modifier = Modifier.testTag("cancelEditing")) {
                Icon(Icons.Filled.Close, contentDescription = strings.cancel)
            }
        },
        actions = {
            // Never switched off: a dead button far from the list of what is missing explains nothing.
            IconButton(onClick = { whenReady(::save) }, modifier = Modifier.testTag("saveTest")) {
                Icon(Icons.Filled.Check, contentDescription = strings.save, tint = MaterialTheme.colorScheme.primary)
            }
        },
    ) {
        if (saving) BusyRow(strings.saving)
        EditorField(strings.name, "testName", definition.name[language].orEmpty()) { session.change { setName(it, language) } }
        if (session.isNew) {
            EditorField(strings.identifier, "testIdentifier", definition.id, plain = true) { session.change { setId(it) } }
        } else {
            ValueRow(strings.identifier, definition.id, Modifier.testTag("testIdentifier"))
        }
        EditorField(strings.version, "testVersion", definition.version, plain = true) { session.change { setVersion(it) } }
        Footer(if (session.isNew) strings.identifierFooter else strings.identifierFixedFooter)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        if (definition.languages.size > 1) {
            MenuRow(strings.editedLanguage, "editedLanguage", language, definition.languages.map { it to words.language(it) }) {
                session.language = it
            }
        }
        LinkRow(strings.languages, "editLanguages", definition.languages.joinToString(", ")) { onOpen(EditorPage.Languages) }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.categories)
        definition.categories.forEachIndexed { index, category ->
            val pictures = category.pictures.orEmpty().size
            val parts = listOfNotNull(
                words.role(index, definition), words.words(category.stimuli[language].orEmpty().size),
                if (pictures > 0) words.pictures(pictures) else null,
            )
            LinkRow(words.name(index, definition, language), "editCategory${index + 1}", parts.joinToString(" · ")) {
                onOpen(EditorPage.Category(index))
            }
        }
        Footer(strings.categoriesFooter)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        PositiveScore(session, strings, words)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.texts)
        LinkRow(strings.startScreen, "editStartScreen") { onOpen(EditorPage.StartScreen) }
        LinkRow(strings.instructions, "editInstructions") { onOpen(EditorPage.Instructions) }
        LinkRow(strings.result, "editResult") { onOpen(EditorPage.Result) }
        LinkRow(strings.buttons, "editButtons") { onOpen(EditorPage.Buttons) }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.aboutFile)
        EditorField(strings.licenceField, "testLicence", definition.license, plain = true) { session.change { setLicense(it) } }
        ListField(strings.sourcesField, "testSources", definition.sources, least = 3) { text ->
            session.change { setSources(text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }) }
        }
        Footer(strings.sourcesFooter)
        Footer(
            Strings.fill(
                strings.structure,
                "blocks" to definition.blocks.size.toString(), "trials" to definition.blocks.sumOf { it.trials }.toString(),
            ),
        )

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.check)
        for (issue in session.issues) WarningRow(words.issue(issue, definition), "editorIssue")
        for (problem in session.otherProblems) WarningRow(problem.sentence, "editorIssue")
        if (session.addingTo != null) BusyRow(strings.addingPictures) else if (session.isReady) ReadyRow(strings.ready, "editorReady")
        ActionRow(strings.tryIt, "tryTest", Icons.Filled.PlayArrow) { whenReady { onTry(session.shortTest(), language) } }
        Footer(strings.tryItFooter)
    }

    if (confirmsDiscard) {
        AlertDialog(
            onDismissRequest = { confirmsDiscard = false },
            text = { Text(strings.discardQuestion) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmsDiscard = false
                        session.close()
                        onClose()
                    },
                    modifier = Modifier.testTag("discardChanges"),
                ) { Text(strings.discard, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmsDiscard = false }) { Text(strings.keepEditing) } },
        )
    }
    if (showsWhatIsMissing) {
        val missing = session.issues.map { words.issue(it, definition) } + session.otherProblems.map { it.sentence }
        Notice(strings.notReady, if (missing.isEmpty()) strings.addingPictures else summary(missing, strings), strings, "notReady") {
            showsWhatIsMissing = false
        }
    }
    failure?.let { Notice(strings.cannotSave, summary(it, strings), strings, "cannotSave") { failure = null } }
}

/** Something to read and close. */
@Composable
fun Notice(title: String, text: String, strings: Strings, tag: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState()).testTag(tag)) },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.testTag("closeNotice")) { Text(strings.ok) } },
    )
}

/** Which pairing a positive score stands for. */
@Composable
private fun PositiveScore(session: EditorSession, strings: Strings, words: EditorWords) {
    val definition = session.definition
    val reference = definition.reference
    fun options(role: TestDefinition.Role) = definition.categories.withIndex().filter { it.value.role == role }
        .map { it.value.id to words.name(it.index, definition, session.language) }
    val targets = options(TestDefinition.Role.TARGET)
    val attributes = options(TestDefinition.Role.ATTRIBUTE)
    fun name(options: List<Pair<String, String>>, id: String) = options.firstOrNull { it.first == id }?.second ?: id

    SectionTitle("${strings.positiveScore}: ${name(targets, reference.target)} + ${name(attributes, reference.attribute)}")
    if (targets.size > 1) {
        MenuRow(strings.target, "referenceTarget", reference.target, targets) { session.change { setReference(it, reference.attribute) } }
    }
    MenuRow(strings.attribute, "referenceAttribute", reference.attribute, attributes) {
        session.change { setReference(reference.target, it) }
    }
    Footer(strings.positiveScoreFooter)
}

@Composable
private fun CategoryPage(
    index: Int,
    session: EditorSession,
    strings: Strings,
    words: EditorWords,
    onOpen: (EditorPage) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val definition = session.definition
    val category = definition.categories[index]
    val language = session.language
    val list = category.stimuli[language].orEmpty()
    val pictures = category.pictures.orEmpty()

    /** A photo has no name worth keeping ("picture", "picture-2"…); a file has its own. */
    fun add(addresses: List<Uri>, named: Boolean) = session.addPictures(
        addresses.map { address ->
            val name = if (named) PickedFile.of(context, address).name.orEmpty().substringBeforeLast('.') else ""
            EditorSession.Picked(name) {
                try {
                    readPicked(context, address, MAX_PICKED_BYTES).takeIf { it.size <= MAX_PICKED_BYTES }
                } catch (_: IOException) {
                    null
                }
            }
        },
        index,
    )
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED_PICTURES)) { add(it, named = false) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { add(it, named = true) }

    FormPage(words.role(index, definition), session.scroll("category $index"), { BackButton(strings, onBack) }) {
        EditorField(strings.label, "categoryLabel", category.label[language].orEmpty()) {
            session.change { setLabel(it, index, language) }
        }
        SectionTitle("${strings.words} · ${words.words(list.size)}")
        // A category of pictures needs less room for words, and its pictures more.
        ListField(strings.words, "categoryWords", list, least = if (pictures.isEmpty()) 8 else 3) {
            session.change { setWords(TestDraft.words(it), index, language) }
        }
        Footer(strings.wordsFooter)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("${strings.pictures} · ${words.pictures(pictures.size)}")
        pictures.forEachIndexed { position, name ->
            val picture = definition.pictures?.get(name)
            LinkRow(
                name, "picture-$name", picture?.description?.get(language)?.ifBlank { null } ?: strings.noDescription,
                start = { TestPicture(picture, 48.dp, description = null) },
            ) { onOpen(EditorPage.Picture(index, position)) }
        }
        val free = session.addingTo == null
        ActionRow(strings.addFromPhotos, "addFromPhotos", Icons.Filled.Add, enabled = free) {
            photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        ActionRow(strings.addFromFiles, "addFromFiles", Icons.Filled.Add, enabled = free) { files.launch(arrayOf("image/*")) }
        if (!free) BusyRow(strings.addingPictures)
        session.refused[index]?.let {
            if (it.unreadable > 0) WarningRow(Strings.fill(strings.unreadablePictures, "count" to it.unreadable.toString()), "pictureNotice")
            if (it.leftOut > 0) WarningRow(Strings.fill(strings.noRoomForPictures, "count" to it.leftOut.toString()), "pictureNotice")
        }
        Footer(strings.picturesFooter)
        for (issue in EditorWords.issuesOf(index, session.issues, definition)) WarningRow(words.issue(issue, definition), "editorIssue")
    }
}

/** As many pictures as can be picked at once. */
private const val MAX_PICKED_PICTURES = 30

/** The largest picture file the editor reads, before it is made to fit: far more than a camera of a phone writes. */
private const val MAX_PICKED_BYTES = 64 * 1_048_576

/** One picture of a category: its name in the data, what it shows, and the way to take it out. */
@Composable
private fun PicturePage(page: EditorPage.Picture, session: EditorSession, strings: Strings, onBack: () -> Unit) {
    fun current() = session.definition.categories[page.category].pictures?.getOrNull(page.position)
    val name = current()
    val picture = name?.let { session.definition.pictures?.get(it) }
    var typed by remember { mutableStateOf(name.orEmpty()) }

    // The name the picture had when its name was last at rest: when this page
    // opened, or when the field was last left. A name that is refused leaves
    // the picture with this one.
    var atRest by remember { mutableStateOf(name.orEmpty()) }
    var refused by remember { mutableStateOf(false) }
    val facts = remember(picture?.data) {
        picture?.bytes?.let { file ->
            PictureDecoder.size(file)?.let { (width, height) ->
                Strings.fill(
                    strings.pictureFacts, "width" to width.toString(), "height" to height.toString(),
                    "size" to maxOf(1, file.size / 1024).toString(),
                    "type" to if (picture.type == TestDefinition.Picture.PNG) "PNG" else "JPEG",
                )
            }
        }
    }
    FormPage(strings.picture, rememberScrollState(), { BackButton(strings, onBack) }) {
        if (name == null || picture == null) return@FormPage
        val description = picture.description?.get(session.language).orEmpty()
        TestPicture(
            picture, 220.dp, description.ifBlank { name },
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).testTag("picturePreview"),
        )
        facts?.let { Footer(it) }
        EditorField(
            strings.name, "pictureName", typed, plain = true,
            onLeave = {
                atRest = current().orEmpty()
                typed = atRest
            },
        ) { text ->
            typed = text
            val now = current() ?: return@EditorField
            refused = session.change { renamePicture(now, text) } == null
            // The picture has taken every name on the way to the one refused
            // ("appl" on the way to "apple"). It goes back to the name it had
            // before, not to a piece of a word.
            if (refused && atRest != now) session.change { renamePicture(now, atRest) }
        }
        if (refused) WarningRow(Strings.fill(strings.pictureNameRefused, "name" to name), "pictureNameRefused")
        Footer(Strings.fill(strings.pictureNameFooter, "name" to name))
        EditorField(strings.pictureDescription, "pictureDescription", description) { text ->
            session.change { setPictureDescription(text, name, session.language) }
        }
        Footer(strings.pictureDescriptionFooter)
        ActionRow(strings.removePicture, "removePicture", Icons.Filled.Delete, danger = true) {
            onBack()
            session.change { removePicture(name) }
        }
    }
}

@Composable
private fun TextPage(title: String, strings: Strings, onBack: () -> Unit, content: @Composable () -> Unit) {
    FormPage(title, rememberScrollState(), { BackButton(strings, onBack) }) { content() }
}

/** One of the texts of the test, in the language being edited. */
@Composable
private fun TestText(title: String, session: EditorSession, field: TestDraft.TextField, lines: Boolean = false) {
    val texts = session.texts
    val value = when (field) {
        TestDraft.TextField.TEST_TYPE -> texts.testType
        TestDraft.TextField.ENTER_PARTICIPANT_NAME -> texts.enterParticipantName
        TestDraft.TextField.PARTICIPANT_NAME -> texts.participantName
        TestDraft.TextField.UNKNOWN_PARTICIPANT -> texts.unknownParticipant
        TestDraft.TextField.START -> texts.start
        TestDraft.TextField.CONTINUE -> texts.continueText
        TestDraft.TextField.LEFT -> texts.left
        TestDraft.TextField.RIGHT -> texts.right
        TestDraft.TextField.OR -> texts.or
        TestDraft.TextField.YOUR_SCORE -> texts.yourScore
        TestDraft.TextField.WHICH_SUGGESTS -> texts.whichSuggests
        TestDraft.TextField.NOT_VALID -> texts.notValid
        TestDraft.TextField.MORE_INFO -> texts.moreInfo
    }
    EditorField(title, "text-${field.id}", value, lines = lines) { session.change { setText(it, field, session.language) } }
}

@Composable
private fun InstructionsPage(session: EditorSession, strings: Strings, onBack: () -> Unit) {
    TextPage(strings.instructions, strings, onBack) {
        session.definition.blocks.forEachIndexed { index, block ->
            val title = Strings.fill(strings.textBlock, "number" to (index + 1).toString(), "trials" to block.trials.toString())
            EditorField(title, "instructions${index + 1}", session.texts.instructions[index], lines = true, least = 4) {
                session.change { setInstructions(it, index, session.language) }
            }
        }
        Footer(strings.instructionsFooter)
    }
}

@Composable
private fun ResultPage(session: EditorSession, strings: Strings, onBack: () -> Unit) {
    TextPage(strings.result, strings, onBack) {
        TestText(strings.textYourScore, session, TestDraft.TextField.YOUR_SCORE)
        TestText(strings.textWhichSuggests, session, TestDraft.TextField.WHICH_SUGGESTS)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle(strings.resultTexts)
        session.texts.interpretation.forEachIndexed { band, text ->
            EditorField(
                EditorWords.scoreRange(band, session.definition.scoring.thresholds), "resultText${band + 1}", text, lines = true,
            ) { session.change { setResultText(it, band, session.language) } }
        }
        if (session.canWriteResultTexts()) {
            ActionRow(strings.writeFromNames, "writeResultTexts", Icons.Filled.Refresh) {
                session.change { writeResultTexts(session.language) }
            }
        }
        Footer(strings.resultTextsFooter)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        TestText(strings.textNotValid, session, TestDraft.TextField.NOT_VALID, lines = true)
        TestText(strings.textMoreInfo, session, TestDraft.TextField.MORE_INFO, lines = true)
        TestText(strings.textNameLabel, session, TestDraft.TextField.PARTICIPANT_NAME)
        TestText(strings.textUnknownName, session, TestDraft.TextField.UNKNOWN_PARTICIPANT)
    }
}

@Composable
private fun LanguagesPage(session: EditorSession, strings: Strings, words: EditorWords, onBack: () -> Unit) {
    val definition = session.definition
    var typed by remember { mutableStateOf("") }

    // What there is to say about the last code that could not be added.
    var refused by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(definition.languages) { refused = null }

    TextPage(strings.languages, strings, onBack) {
        for (code in definition.languages) {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(horizontal = 24.dp, vertical = 12.dp)) {
                    Text(words.language(code), style = MaterialTheme.typography.bodyLarge)
                    if (code == definition.defaultLanguage) {
                        Text(strings.defaultLanguage, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (definition.languages.size > 1) {
                    IconButton(onClick = { session.removeLanguage(code) }, modifier = Modifier.testTag("removeLanguage-$code")) {
                        Icon(Icons.Filled.Delete, contentDescription = Strings.fill(strings.removeLanguage, "name" to words.language(code)))
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        EditorField(strings.languageCode, "languageCode", typed, plain = true) { typed = it }
        ActionRow(strings.addLanguage, "addLanguage", Icons.Filled.Add) {
            val code = typed.trim().lowercase()
            if (session.change { addLanguage(code) }) {
                session.language = code
                typed = ""
            } else {
                refused = if (code in definition.texts) {
                    Strings.fill(strings.languageExists, "name" to words.language(code))
                } else {
                    Strings.fill(strings.issueInvalidLanguage, "code" to code)
                }
            }
        }
        refused?.let { WarningRow(it, "languageRefused") }
        Footer(strings.languagesFooter)
    }
}
