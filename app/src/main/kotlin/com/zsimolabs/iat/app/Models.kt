package com.zsimolabs.iat.app

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.measurementVersion
import com.zsimolabs.iat.core.Session
import com.zsimolabs.iat.core.SessionArchive
import com.zsimolabs.iat.core.SessionExport
import com.zsimolabs.iat.core.SessionRecord
import com.zsimolabs.iat.core.SessionSelection
import com.zsimolabs.iat.core.SplitHalfReliability
import com.zsimolabs.iat.core.StudySettings
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.trimmed
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/** The tests the app can give, the one selected, and the language it speaks. */
class AppModel(
    private val preferences: SharedPreferences,
    private val preferredLanguages: List<String>,
    imported: List<TestDefinition> = emptyList(),
    private val builtIn: List<TestDefinition> = bundledTests(),
) {
    /**
     * Every test the app can give, in the order of the picker: the ones that
     * come with it, the default one first, then the researcher's own.
     */
    var tests: List<TestDefinition> by mutableStateOf(builtIn + imported)
        private set

    var definition: TestDefinition by mutableStateOf(chosen(preferences.getString(SELECTED_TEST, null)))
        private set

    /** The test with this id, or the default one. */
    private fun chosen(id: String?): TestDefinition =
        tests.firstOrNull { it.id == id } ?: tests.firstOrNull { it.id == DEFAULT_TEST } ?: tests.first()

    /**
     * Replaces the researcher's own tests. The selected test stays selected,
     * with its new contents when it was imported again; when it was removed,
     * the app goes back to the default one.
     */
    fun setImported(imported: List<TestDefinition>) {
        tests = builtIn + imported
        select(chosen(definition.id).id)
    }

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

    /** Takes over the settings of a study file. What the file does not say stays as it is. */
    fun apply(study: StudySettings) {
        isEnabled = true
        study.showScoreToParticipant?.let { showsScoreToParticipant = it }
        study.pairingOrder?.let { chosenPairingOrder = it }
    }

    /**
     * Saves a finished session, with the fingerprint of the file its test
     * came from and the app's measurement version. Does nothing outside
     * research mode. Says whether it was written.
     */
    fun save(
        session: Session,
        participant: String,
        startedAt: Instant,
        finishedAt: Instant,
        environment: SessionRecord.Environment,
        testFileSha256: String? = null,
    ): Boolean {
        if (!isEnabled) return false
        val record = SessionRecord.of(
            session = session, participant = participant.trimmed(),
            startedAt = startedAt, finishedAt = finishedAt,
            // Every session this app saves says which measurement version measured it.
            environment = environment.copy(measurementVersion = measurementVersion),
            testFileSha256 = testFileSha256, timePoint = currentTimePoint,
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
     * The saved sessions [selection] holds as one zip, written into [folder],
     * which is emptied of earlier exports first. Nothing when it holds none.
     */
    @Throws(IOException::class)
    fun export(
        folder: File,
        app: SessionExport.App,
        selection: SessionSelection = SessionSelection(),
        now: ZonedDateTime = ZonedDateTime.now(),
    ): File? {
        val export = SessionExport.of(sessions, selection, app, now) ?: return null
        return writeToShare(folder, export.name, export.zip)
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

/**
 * What a researcher chooses on the export page: which tests, which time
 * points, which days. Untouched, it asks for every saved session.
 *
 * A day is a day of the device's calendar: the choice of days becomes two
 * instants, the start of the first day and the start of the day after the
 * last, so that a session counts by the instant it started.
 */
class ExportChoices(private val saved: List<SessionRecord>, private val zone: ZoneId = ZoneId.systemDefault()) {
    /** One thing that can be switched off, with how many saved sessions have it. */
    class Row(val id: String, val name: String, val sessions: Int)

    /** The tests of the saved sessions, in the order of the newest session of each. */
    val tests: List<Row> = saved.groupBy { it.test.id }.map { (id, records) -> Row(id, records.first().test.name, records.size) }

    /** The time points of the saved sessions, by name; a session with none counts as one, "", which comes first. */
    val timePoints: List<Row> = saved.groupBy { it.timePoint.orEmpty() }
        .map { (label, records) -> Row(label, label, records.size) }.sortedBy { it.id }

    /** The day of the oldest and of the newest saved session. */
    val firstDay: LocalDate? = saved.minOfOrNull { it.startedAt }?.atZone(zone)?.toLocalDate()
    val lastDay: LocalDate? = saved.maxOfOrNull { it.startedAt }?.atZone(zone)?.toLocalDate()

    var testsOff: Set<String> by mutableStateOf(emptySet())
    var timePointsOff: Set<String> by mutableStateOf(emptySet())
    var onlySomeDays: Boolean by mutableStateOf(false)
    var from: LocalDate? by mutableStateOf(firstDay)
    var to: LocalDate? by mutableStateOf(lastDay)

    /** A choice of tests is offered only when there is more than one, and so for time points. */
    val offersTests: Boolean get() = tests.size > 1
    val offersTimePoints: Boolean get() = timePoints.size > 1

    /** The choices as the selection an export records. Nothing switched off leaves that part out. */
    val selection: SessionSelection
        get() {
            val first = listOfNotNull(from, to).minOrNull()
            val last = listOfNotNull(from, to).maxOrNull()
            val days = onlySomeDays && first != null && last != null
            return SessionSelection(
                tests = if (testsOff.isEmpty()) null else tests.map { it.id }.filterNot { it in testsOff }.toSet(),
                timePoints = if (timePointsOff.isEmpty()) null else timePoints.map { it.id }.filterNot { it in timePointsOff }.toSet(),
                from = if (days) first.atStartOfDay(zone).toInstant() else null,
                before = if (days) last.plusDays(1).atStartOfDay(zone).toInstant() else null,
            )
        }

    /** How many saved sessions the choices hold. */
    val held: Int get() = selection.of(saved).size
    val savedCount: Int get() = saved.size
}
