package com.zsimolabs.iat.app

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.Session
import com.zsimolabs.iat.core.SessionArchive
import com.zsimolabs.iat.core.SessionExport
import com.zsimolabs.iat.core.SessionRecord
import com.zsimolabs.iat.core.SessionSelection
import com.zsimolabs.iat.core.SplitHalfReliability
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.trimmed
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.util.UUID

/** The tests the app can give, the one selected, and the language it speaks. */
class AppModel(
    private val preferences: SharedPreferences,
    private val preferredLanguages: List<String>,
    builtIn: List<TestDefinition> = bundledTests(),
) {
    /** Every test the app can give, in the order of the picker: the default one first. */
    val tests: List<TestDefinition> = builtIn

    var definition: TestDefinition by mutableStateOf(
        tests.firstOrNull { it.id == preferences.getString(SELECTED_TEST, null) }
            ?: tests.firstOrNull { it.id == DEFAULT_TEST }
            ?: tests.first(),
    )
        private set

    /** A language of the selected test, such as "en" or "it". */
    val language: String get() = definition.language(preferredLanguages)
    val texts: TestDefinition.Texts get() = definition.texts.getValue(language)
    val strings: Strings get() = Strings.of(language)

    /** Chooses the test to give. The choice is remembered; an id the app does not have is ignored. */
    fun select(id: String) {
        val chosen = tests.firstOrNull { it.id == id } ?: return
        definition = chosen
        preferences.edit().putString(SELECTED_TEST, id).apply()
    }

    companion object {
        const val SELECTED_TEST = "selectedTestID"
        const val DEFAULT_TEST = "gender-career"

        /** The tests that come with the app, the default one first. */
        fun bundledTests(): List<TestDefinition> {
            val all = TestDefinition.allBundled()
            return all.filter { it.id == DEFAULT_TEST } + all.filter { it.id != DEFAULT_TEST }
        }
    }
}

/**
 * Research mode: the settings a researcher chooses and the sessions saved on
 * this device. With research mode off the app saves nothing.
 */
class ResearchModel(private val preferences: SharedPreferences, directory: File) {
    private val archive = SessionArchive(directory)

    private var enabledSetting by mutableStateOf(preferences.getBoolean(ENABLED, false))
    private var showsScoreSetting by mutableStateOf(preferences.getBoolean(SHOWS_SCORE, false))
    private var pairingOrderSetting by mutableStateOf(
        PairingOrder.entries.firstOrNull { it.name == preferences.getString(PAIRING_ORDER, null) } ?: PairingOrder.RANDOM,
    )
    private var timePointSetting by mutableStateOf(preferences.getString(TIME_POINT, "").orEmpty())

    /** Saves every finished session on the device. */
    var isEnabled: Boolean
        get() = enabledSetting
        set(value) {
            enabledSetting = value
            preferences.edit().putBoolean(ENABLED, value).apply()
        }

    /** Whether a participant sees the score at the end, in research mode. */
    var showsScoreToParticipant: Boolean
        get() = showsScoreSetting
        set(value) {
            showsScoreSetting = value
            preferences.edit().putBoolean(SHOWS_SCORE, value).apply()
        }

    /** The pairing order the researcher chose for the next sessions. */
    var chosenPairingOrder: PairingOrder
        get() = pairingOrderSetting
        set(value) {
            pairingOrderSetting = value
            preferences.edit().putString(PAIRING_ORDER, value.name).apply()
        }

    /** The researcher's label for when in the study the next sessions take place; empty for none. */
    var timePoint: String
        get() = timePointSetting
        set(value) {
            timePointSetting = value
            preferences.edit().putString(TIME_POINT, value).apply()
        }

    /** Newest first. */
    var sessions: List<SessionRecord> by mutableStateOf(archive.loadAll())
        private set

    /** The pairing order of the next session: the researcher's choice in research mode, random otherwise. */
    val pairingOrder: PairingOrder get() = if (isEnabled) chosenPairingOrder else PairingOrder.RANDOM

    /** Whether the result screen shows the score. Always, outside research mode. */
    val showsScore: Boolean get() = !isEnabled || showsScoreToParticipant

    /** The time point the next session is saved with, when there is one. */
    val currentTimePoint: String? get() = timePoint.trimmed().takeIf { isEnabled && it.isNotEmpty() }

    /** Saves a finished session. Does nothing outside research mode. Says whether it was written. */
    fun save(
        session: Session,
        participant: String,
        startedAt: Instant,
        finishedAt: Instant,
        environment: SessionRecord.Environment,
    ): Boolean {
        if (!isEnabled) return false
        val record = SessionRecord.of(
            session = session, participant = participant.trimmed(),
            startedAt = startedAt, finishedAt = finishedAt, environment = environment,
            timePoint = currentTimePoint,
        )
        return try {
            archive.save(record)
            sessions = archive.loadAll()
            true
        } catch (_: IOException) {
            false
        }
    }

    fun delete(id: UUID) {
        try {
            archive.delete(id)
        } catch (_: IOException) {
            // It stays in the list, which is read again below.
        }
        sessions = archive.loadAll()
    }

    fun deleteAll() {
        try {
            archive.deleteAll()
        } catch (_: IOException) {
            // What could not be deleted stays in the list.
        }
        sessions = archive.loadAll()
    }

    /** The split-half reliability of one test's saved sessions. */
    class TestReliability(val name: String, val reliability: SplitHalfReliability)

    /**
     * One figure for each test and version with enough scored sessions, in
     * the order of the newest session of each.
     */
    val reliabilities: List<TestReliability>
        get() = sessions.groupBy { it.test.id + " " + it.test.version }.values.mapNotNull { records ->
            val reliability = SplitHalfReliability.of(records) ?: return@mapNotNull null
            if (reliability.sessions < SESSIONS_FOR_RELIABILITY) return@mapNotNull null
            TestReliability(records.first().test.name, reliability)
        }

    /**
     * Every saved session as one zip, written into [folder], which is emptied
     * of earlier exports first. Nothing when there is no session.
     */
    @Throws(IOException::class)
    fun export(folder: File, app: SessionExport.App, now: ZonedDateTime = ZonedDateTime.now()): File? {
        val export = SessionExport.of(sessions, SessionSelection(), app, now) ?: return null
        folder.listFiles()?.forEach { it.delete() }
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("no folder for the export")
        return File(folder, export.name).also { it.writeBytes(export.zip) }
    }

    companion object {
        const val ENABLED = "researchMode"
        const val SHOWS_SCORE = "researchShowsScore"
        const val PAIRING_ORDER = "researchPairingOrder"
        const val TIME_POINT = "researchTimePoint"

        /** Below this many scored sessions of a test no reliability is shown: the figure would say next to nothing. */
        const val SESSIONS_FOR_RELIABILITY = 10
    }
}
