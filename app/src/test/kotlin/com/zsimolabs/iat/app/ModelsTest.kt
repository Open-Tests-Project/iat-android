package com.zsimolabs.iat.app

import android.content.SharedPreferences
import com.zsimolabs.iat.core.PairingOrder
import com.zsimolabs.iat.core.Session
import com.zsimolabs.iat.core.SessionExport
import com.zsimolabs.iat.core.SessionPlan
import com.zsimolabs.iat.core.SessionRecord
import com.zsimolabs.iat.core.SessionSelection
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.measurementVersion
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings kept in memory, as Android keeps them in a file. */
class Preferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values
    override fun getString(key: String, default: String?): String? = values[key] as String? ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean = values[key] as Boolean? ?: default
    override fun getInt(key: String, default: Int): Int = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long): Long = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float): Float = values[key] as Float? ?: default
    override fun getStringSet(key: String, default: MutableSet<String>?): MutableSet<String>? = default
    override fun contains(key: String): Boolean = key in values
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = also { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = also { values[key] = value }
        override fun putInt(key: String, value: Int) = also { values[key] = value }
        override fun putLong(key: String, value: Long) = also { values[key] = value }
        override fun putFloat(key: String, value: Float) = also { values[key] = value }
        override fun putStringSet(key: String, value: MutableSet<String>?) = this
        override fun remove(key: String) = also { values.remove(key) }
        override fun clear() = also { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}

class ModelsTest {
    private val folder: File = Files.createTempDirectory("iat-app").toFile()
    private val environment = SessionRecord.Environment(
        app = "your.zsimolabs.iat", appVersion = "2.0.0", appBuild = "7", deviceModel = "Pixel 9",
        system = "Android", systemVersion = "16", displayHz = 120.0,
        onsetClock = "frame", responseClock = "touch", responseInput = SessionRecord.ResponseInput.TOUCH,
        windowWidth = 411.428571, windowHeight = 914.285714, textScale = 1.0,
    )

    /** A finished session, every answer right. */
    private fun finished(test: String = "gender-career"): Session {
        val definition = TestDefinition.bundled(test)
        val session = Session(definition, SessionPlan.create(definition, "en"))
        var clock = 0L
        while (!session.isFinished) {
            session.startBlock()
            while (session.phase is Session.Phase.Trial) {
                val trial = session.currentTrial!!
                session.stimulusShown(clock)
                // Slower in the last three blocks, and never twice the same.
                clock += ((if (session.records.size >= 100) 800 else 600) + session.records.size % 7 * 15) * 1_000_000L
                session.respond(trial.correctSide, clock)
                clock += 250_000_000
            }
        }
        return session
    }

    @Test
    fun `the default test comes first, and a choice is remembered`() {
        val preferences = Preferences()
        val model = AppModel(preferences, listOf("it-IT", "en-GB"))
        assertEquals(listOf("gender-career", "flowers-insects", "gender-science"), model.tests.map { it.id })
        assertEquals("gender-career", model.definition.id)
        assertEquals("it", model.language)
        assertEquals("Fine", model.strings.done)
        model.select("flowers-insects")
        model.select("no-such-test")
        assertEquals("flowers-insects", AppModel(preferences, listOf("fr")).definition.id)
        assertEquals("en", AppModel(preferences, listOf("fr")).language, "a language the test does not have gives its own")
    }

    @Test
    fun `nothing is saved outside research mode`() {
        val research = ResearchModel(Preferences(), File(folder, "Sessions"))
        assertFalse(research.save(finished(), "P01", Instant.parse("2027-01-19T09:00:00Z"), Instant.parse("2027-01-19T09:05:00Z"), environment))
        assertTrue(research.sessions.isEmpty())
        assertFalse(File(folder, "Sessions").exists())
        assertTrue(research.showsScore, "outside research mode the score is always shown")
        research.chosenPairingOrder = PairingOrder.REFERENCE_LAST
        assertEquals(PairingOrder.RANDOM, research.pairingOrder, "the researcher's order holds in research mode only")
        assertNull(research.export(File(folder, "exports"), SessionExport.App("a", "1", "1")))
    }

    @Test
    fun `research mode saves, with the time point, and the settings are remembered`() {
        val preferences = Preferences()
        val research = ResearchModel(preferences, File(folder, "Sessions"))
        research.isEnabled = true
        research.timePoint = "  before "
        research.chosenPairingOrder = PairingOrder.REFERENCE_FIRST
        assertFalse(research.showsScore)
        assertTrue(research.save(finished(), "  P01 ", Instant.parse("2027-01-19T09:00:00Z"), Instant.parse("2027-01-19T09:05:00Z"), environment))
        val record = research.sessions.single()
        assertEquals("P01", record.participant)
        assertEquals("before", record.timePoint)
        assertEquals(180, record.trials.size)
        assertEquals(411.428571, record.environment.windowWidth)
        // The environment the screen gave does not have the number: the session is saved with the app's.
        assertNull(environment.measurementVersion)
        assertEquals(measurementVersion, record.environment.measurementVersion)
        assertTrue(measurementVersion >= 1)

        // Another start of the app finds the settings and the session.
        val again = ResearchModel(preferences, File(folder, "Sessions"))
        assertTrue(again.isEnabled)
        assertEquals(PairingOrder.REFERENCE_FIRST, again.pairingOrder)
        assertEquals("before", again.currentTimePoint)
        assertEquals(record.id, again.sessions.single().id)

        again.delete(record.id)
        assertTrue(again.sessions.isEmpty())
    }

    @Test
    fun `the order from the participant code is a choice like the others, and is remembered`() {
        val preferences = Preferences()
        val research = ResearchModel(preferences, File(folder, "Sessions"))
        research.chosenPairingOrder = PairingOrder.BY_PARTICIPANT
        assertEquals(PairingOrder.RANDOM, research.pairingOrder, "the researcher's order holds in research mode only")
        research.isEnabled = true
        assertEquals(PairingOrder.BY_PARTICIPANT, ResearchModel(preferences, File(folder, "Sessions")).pairingOrder)
    }

    @Test
    fun `the export is one zip of every saved session, and an earlier one is cleared away`() {
        val research = ResearchModel(Preferences(), File(folder, "Sessions"))
        research.isEnabled = true
        research.save(finished(), "P01", Instant.parse("2027-01-19T09:00:00Z"), Instant.parse("2027-01-19T09:05:00Z"), environment)
        research.save(finished("flowers-insects"), "P02", Instant.parse("2027-01-19T10:00:00Z"), Instant.parse("2027-01-19T10:05:00Z"), environment)
        val exports = File(folder, "exports")
        val app = SessionExport.App("your.zsimolabs.iat", "2.0.0", "7")
        val first = assertNotNull(research.export(exports, app, now = ZonedDateTime.of(2027, 1, 19, 11, 30, 0, 0, ZoneOffset.UTC)))
        val second = assertNotNull(research.export(exports, app, now = ZonedDateTime.of(2027, 1, 19, 11, 31, 0, 0, ZoneOffset.UTC)))
        assertEquals("iat-export-20270119-1130.zip", first.name)
        assertEquals(listOf("iat-export-20270119-1131.zip"), exports.list()!!.toList())

        val names = mutableListOf<String>()
        var sessions = ""
        ZipInputStream(second.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                names += entry.name
                if (entry.name.startsWith("iat-sessions") && entry.name.endsWith(".csv")) sessions = zip.readBytes().decodeToString()
            }
        }
        assertEquals(
            listOf("iat-export", "iat-trials", "iat-sessions", "iat-sessions", "iat-codebook"),
            names.map { it.substringBefore("-2027") },
        )
        assertEquals(3, sessions.trim().lines().size, "a heading and two sessions")

        research.deleteAll()
        assertTrue(research.sessions.isEmpty())
    }

    @Test
    fun `fewer than ten scored sessions of a test give no reliability`() {
        val research = ResearchModel(Preferences(), File(folder, "Sessions"))
        research.isEnabled = true
        repeat(9) { research.save(finished(), "P$it", Instant.parse("2027-01-19T09:00:00Z").plusSeconds(it * 600L), Instant.parse("2027-01-19T09:05:00Z").plusSeconds(it * 600L), environment) }
        assertTrue(research.reliabilities.isEmpty())
    }

    /** Three sessions: two of one test on two days in Rome, the second with a time point; one of another test. */
    private fun three(): List<SessionRecord> {
        val research = ResearchModel(Preferences(), File(folder, "Choices"))
        research.deleteAll()
        research.isEnabled = true
        // 23:30 in Rome on 18 January: still the 18th there, already past 22:00 UTC.
        research.save(finished(), "P01", Instant.parse("2027-01-18T22:30:00Z"), Instant.parse("2027-01-18T22:35:00Z"), environment)
        research.timePoint = "after"
        research.save(finished(), "P02", Instant.parse("2027-01-19T09:00:00Z"), Instant.parse("2027-01-19T09:05:00Z"), environment)
        research.save(finished("flowers-insects"), "P03", Instant.parse("2027-01-21T09:00:00Z"), Instant.parse("2027-01-21T09:05:00Z"), environment)
        return research.sessions
    }

    @Test
    fun `an untouched export page asks for every session and writes an empty selection`() {
        val choices = ExportChoices(three(), ZoneId.of("Europe/Rome"))
        assertEquals(SessionSelection(), choices.selection)
        assertEquals(3, choices.held)
        assertEquals(3, choices.savedCount)
        assertTrue(choices.offersTests)
        assertTrue(choices.offersTimePoints)
        assertEquals(mapOf("gender-career" to 2, "flowers-insects" to 1), choices.tests.associate { it.id to it.sessions })
        // No time point comes first, as the empty text.
        assertEquals(listOf("" to 1, "after" to 2), choices.timePoints.map { it.id to it.sessions })
        assertEquals(LocalDate.of(2027, 1, 18), choices.firstDay)
        assertEquals(LocalDate.of(2027, 1, 21), choices.lastDay)
    }

    @Test
    fun `a switch off leaves the list of those still on`() {
        val choices = ExportChoices(three(), ZoneId.of("Europe/Rome"))
        choices.testsOff = setOf("flowers-insects")
        assertEquals(SessionSelection(tests = setOf("gender-career")), choices.selection)
        assertEquals(2, choices.held)
        choices.timePointsOff = setOf("after")
        assertEquals(SessionSelection(tests = setOf("gender-career"), timePoints = setOf("")), choices.selection)
        assertEquals(1, choices.held)
        choices.timePointsOff = setOf("", "after")
        assertEquals(0, choices.held)
    }

    @Test
    fun `days are days of the device's calendar, whichever of the two comes first`() {
        val rome = ZoneId.of("Europe/Rome")
        val choices = ExportChoices(three(), rome)
        choices.onlySomeDays = true
        // As the page opens: from the first to the last day, so everything.
        assertEquals(3, choices.held)
        assertEquals(Instant.parse("2027-01-17T23:00:00Z"), choices.selection.from)
        assertEquals(Instant.parse("2027-01-21T23:00:00Z"), choices.selection.before)
        // The 18th alone holds the session of 23:30 in Rome.
        choices.to = LocalDate.of(2027, 1, 18)
        assertEquals(listOf("P01"), choices.selection.of(three()).map { it.participant })
        // The two days the other way round give the same.
        choices.from = LocalDate.of(2027, 1, 19)
        assertEquals(Instant.parse("2027-01-17T23:00:00Z"), choices.selection.from)
        assertEquals(Instant.parse("2027-01-19T23:00:00Z"), choices.selection.before)
        assertEquals(2, choices.held)
        // In another time zone the same sessions fall on other days.
        val utc = ExportChoices(three(), ZoneId.of("UTC"))
        utc.onlySomeDays = true
        utc.to = LocalDate.of(2027, 1, 18)
        assertEquals(1, utc.held)
        assertEquals(Instant.parse("2027-01-18T00:00:00Z"), utc.selection.from)
        // Switched off again, the days say nothing.
        choices.onlySomeDays = false
        assertEquals(SessionSelection(), choices.selection)
    }

    @Test
    fun `one test and one time point offer no choice, and a selection reaches the zip`() {
        val research = ResearchModel(Preferences(), File(folder, "One"))
        research.deleteAll()
        research.isEnabled = true
        research.save(finished(), "P01", Instant.parse("2027-01-19T09:00:00Z"), Instant.parse("2027-01-19T09:05:00Z"), environment)
        research.save(finished(), "P02", Instant.parse("2027-01-20T09:00:00Z"), Instant.parse("2027-01-20T09:05:00Z"), environment)
        val choices = ExportChoices(research.sessions, ZoneId.of("UTC"))
        assertFalse(choices.offersTests)
        assertFalse(choices.offersTimePoints)
        choices.onlySomeDays = true
        choices.from = LocalDate.of(2027, 1, 20)
        val zip = assertNotNull(
            research.export(
                File(folder, "exports-one"), SessionExport.App("your.zsimolabs.iat", "2.0.0", "7"), choices.selection,
                ZonedDateTime.of(2027, 1, 21, 8, 0, 0, 0, ZoneOffset.UTC),
            ),
        )
        val first = ZipInputStream(zip.inputStream()).use { it.nextEntry; it.readBytes().decodeToString() }
        assertTrue("\"sessions\": 1," in first, first)
        assertTrue("\"savedSessions\": 2," in first, first)
        assertTrue("\"from\": \"2027-01-20T00:00:00.000Z\"" in first, first)
    }
}
