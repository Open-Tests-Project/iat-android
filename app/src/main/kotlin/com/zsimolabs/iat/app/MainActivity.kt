package com.zsimolabs.iat.app

import android.icu.text.Transliterator
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.TestDraft
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tokens = Tokens(assets.open("design/open-tests.tokens.json").use { it.readBytes().decodeToString() })
        val preferences = getSharedPreferences("settings", MODE_PRIVATE)
        val locales = resources.configuration.locales
        if (Build.VERSION.SDK_INT >= 29) TestDraft.latinLetters = LatinLetters::of
        // The researcher's tests and the saved sessions are in the part of
        // the app's own storage that Android leaves out of every backup.
        val library = TestLibrary(File(noBackupFilesDir, "Tests"), PictureDecoder::canShow)
        val model = AppModel(preferences, List(locales.size()) { locales[it].toLanguageTag() }, library.definitions)
        val research = ResearchModel(preferences, File(noBackupFilesDir, "Sessions"))
        // The last export does not outlive the app's last run. Not when the
        // screen is only built again, as after turning the device.
        if (savedInstanceState == null) emptyShareFolder(shareFolder(this))
        setContent { IatTheme(tokens) { App(model, research, library) } }
    }
}

/** The system's rules for writing a name in Latin letters, which it has from Android 10. */
@RequiresApi(29)
private object LatinLetters {
    private val rules by lazy { Transliterator.getInstance("Any-Latin") }

    // Only what needs it: a name in Latin letters stays as it is.
    fun of(text: String): String =
        if (text.codePoints().anyMatch { it >= 0x250 && Character.isLetter(it) }) rules.transliterate(text) else text
}

/** Where the app is. */
private sealed interface Screen {
    data object Start : Screen
    data object Info : Screen
    data object Settings : Screen
    data object Sessions : Screen
    data object Export : Screen
    data class OneSession(val id: UUID) : Screen
    class Test(val launch: TestLaunch) : Screen
    data class OwnTest(val id: String) : Screen
    class Editor(val session: EditorSession) : Screen
    class EditorPart(val session: EditorSession, val page: EditorPage) : Screen
}

/** The screens, one on top of the other; the system's back takes the top one away. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun App(model: AppModel, research: ResearchModel, library: TestLibrary) {
    var stack: List<Screen> by remember { mutableStateOf(listOf(Screen.Start)) }
    fun open(screen: Screen) { stack = stack + screen }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
    val top = stack.last()
    BackHandler(enabled = stack.size > 1 && top !is Screen.Test && top !is Screen.Editor) { back() }

    // The names the screens give their parts are what a tool that drives the
    // app finds them by.
    Box(Modifier.semantics { testTagsAsResourceId = true }) {
        Screens(top, model, research, library, ::open, ::back)
    }
}

@Composable
private fun Screens(
    top: Screen,
    model: AppModel,
    research: ResearchModel,
    library: TestLibrary,
    open: (Screen) -> Unit,
    back: () -> Unit,
) {
    when (top) {
        Screen.Start -> StartScreen(
            model, research,
            onSettings = { open(Screen.Settings) },
            onInfo = { open(Screen.Info) },
            onStart = { participant ->
                val definition = model.definition
                open(Screen.Test(TestLaunch(definition, model.language, research.pairingOrder, participant, library.sha256(definition.id))))
            },
        )
        Screen.Info -> InfoScreen(model.strings, model.texts.about, onBack = back)
        Screen.Settings -> SettingsScreen(
            model, research, library,
            onOwnTest = { open(Screen.OwnTest(it)) },
            onWrite = { open(Screen.Editor(EditorSession(it, model.language))) },
            onSessions = { open(Screen.Sessions) }, onBack = back,
        )
        is Screen.OwnTest -> {
            val test = library.imported.firstOrNull { it.id == top.id }
            if (test == null) {
                back()
            } else {
                ImportedTestScreen(
                    test, model, research, library,
                    onEdit = { open(Screen.Editor(EditorSession(TestDraft.editing(test.definition), model.language))) }, onBack = back,
                )
            }
        }
        is Screen.Editor -> EditorScreen(
            top.session, model, library,
            onOpen = { open(Screen.EditorPart(top.session, it)) },
            onTry = { definition, language ->
                open(Screen.Test(TestLaunch(definition, language, PairingOrder.RANDOM, participant = "", isTrialRun = true)))
            },
            onClose = back,
        )
        is Screen.EditorPart -> EditorPageScreen(
            top.page, top.session, model, onOpen = { open(Screen.EditorPart(top.session, it)) }, onBack = back,
        )
        Screen.Sessions -> SessionsScreen(
            model, research,
            onSession = { open(Screen.OneSession(it)) }, onExport = { open(Screen.Export) }, onBack = back,
        )
        Screen.Export -> ExportScreen(model, research, onClose = back)
        is Screen.OneSession -> {
            val record = research.sessions.firstOrNull { it.id == top.id }
            if (record == null) back() else SessionScreen(record, model, research, onBack = back)
        }
        is Screen.Test -> TestScreen(top.launch, model, research, onClose = back)
    }
}
