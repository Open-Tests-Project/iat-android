package com.zsimolabs.iat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tokens = Tokens(assets.open("design/open-tests.tokens.json").use { it.readBytes().decodeToString() })
        val preferences = getSharedPreferences("settings", MODE_PRIVATE)
        val locales = resources.configuration.locales
        val model = AppModel(preferences, List(locales.size()) { locales[it].toLanguageTag() })
        // The saved sessions are in the part of the app's own storage that
        // Android leaves out of every backup.
        val research = ResearchModel(preferences, File(noBackupFilesDir, "Sessions"))
        setContent { IatTheme(tokens) { App(model, research) } }
    }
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
}

/** The screens, one on top of the other; the system's back takes the top one away. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun App(model: AppModel, research: ResearchModel) {
    var stack: List<Screen> by remember { mutableStateOf(listOf(Screen.Start)) }
    fun open(screen: Screen) { stack = stack + screen }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
    val top = stack.last()
    BackHandler(enabled = stack.size > 1 && top !is Screen.Test) { back() }

    // The names the screens give their parts are what a tool that drives the
    // app finds them by.
    Box(Modifier.semantics { testTagsAsResourceId = true }) {
        Screens(top, model, research, ::open, ::back)
    }
}

@Composable
private fun Screens(top: Screen, model: AppModel, research: ResearchModel, open: (Screen) -> Unit, back: () -> Unit) {
    when (top) {
        Screen.Start -> StartScreen(
            model, research,
            onSettings = { open(Screen.Settings) },
            onInfo = { open(Screen.Info) },
            onStart = { participant ->
                open(Screen.Test(TestLaunch(model.definition, model.language, research.pairingOrder, participant)))
            },
        )
        Screen.Info -> InfoScreen(model.strings, model.texts.about, onBack = back)
        Screen.Settings -> SettingsScreen(model, research, onSessions = { open(Screen.Sessions) }, onBack = back)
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
