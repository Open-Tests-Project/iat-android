package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The export a researcher takes away: which sessions a selection holds, as
 * the shared cases say (`export/selection-cases.json`), and the one zip the
 * app hands over.
 *
 *     IAT_WRITE_EXAMPLES=/some/folder ./gradlew test
 *
 * writes the zip of the test below to that folder. It goes to the shared
 * repository, where `scripts/check_zip.py` reads it with another reader
 * and holds its tables to the reference.
 */
class SessionExportTest {
    private val saved = SessionRecord.loadAll(resource("export/sessions.json"))
    private val app = SessionExport.App("Example app", "1.0", "1")
    private val now = ZonedDateTime.of(2027, 1, 19, 9, 5, 30, 0, ZoneId.of("Europe/Rome"))

    private fun selection(given: JsonObject) = SessionSelection(
        tests = given["tests"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet(),
        timePoints = given["timePoints"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet(),
        from = given["from"]?.let { Timestamp.parse(it.jsonPrimitive.content) },
        before = given["before"]?.let { Timestamp.parse(it.jsonPrimitive.content) },
    )

    /** The files of a zip, read back by the platform's own reader. */
    private fun unzipped(zip: ByteArray): List<Pair<String, ByteArray>> = ZipInputStream(ByteArrayInputStream(zip)).use { stream ->
        generateSequence { stream.nextEntry }.map { it.name to stream.readBytes() }.toList()
    }

    @Test
    fun everySelectionHoldsTheSessionsItsCaseSays() {
        val cases = Json.parseToJsonElement(resource("export/selection-cases.json")).jsonObject.getValue("cases").jsonArray.map { it.jsonObject }
        assertEquals(21, cases.size)
        assertEquals(5, saved.size)
        val wrong = cases.mapNotNull { case ->
            val chosen = selection(case.getValue("selection").jsonObject)
            val expected = case.getValue("sessions").jsonArray.map { it.jsonPrimitive.int }
            val found = saved.indices.filter { chosen.holds(saved[it]) }
            if (found == expected) null else "${case.getValue("name")}: expected $expected, found $found"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun theExportIsOneZipThatSaysWhatItHolds() {
        val chosen = SessionSelection(tests = setOf("example-coffee-tea"), before = Timestamp.parse("2027-01-18T00:00:00.000Z"))
        val export = checkNotNull(SessionExport.of(saved.reversed(), chosen, app, now))
        val held = chosen.of(saved)
        assertEquals(2, held.size)
        assertEquals(held.map { it.id }, export.sessions.map { it.id })
        assertEquals("iat-export-20270119-0905.zip", export.name)
        assertEquals(listOf("iat-export-20270119-0905.json", "iat-trials-20270119-0905.csv", "iat-sessions-20270119-0905.csv", "iat-sessions-20270119-0905.json", "iat-codebook-20270119-0905.csv"), export.files.map { it.name })

        // The zip holds those files, in that order, with those bytes.
        val read = unzipped(export.zip)
        assertEquals(export.files.map { it.name }, read.map { it.first })
        export.files.zip(read).forEach { (file, entry) -> assertContentEquals(file.bytes, entry.second, file.name) }

        // The tables are those of the sessions held, and of no other.
        assertEquals(SessionRecord.trialsCsv(held), export.files[1].bytes.decodeToString())
        assertEquals(SessionRecord.sessionsCsv(held), export.files[2].bytes.decodeToString())
        assertEquals(SessionRecord.codebookCsv(held), export.files[4].bytes.decodeToString())
        assertEquals(held.map { it.id }, SessionRecord.loadAll(export.files.first { it.name.contains("-sessions-") && it.name.endsWith(".json") }.bytes.decodeToString()).map { it.id })

        // The first file says what the export is.
        val about = Json.parseToJsonElement(export.files[0].bytes.decodeToString()).jsonObject
        assertEquals(setOf("format", "formatVersion", "app", "appVersion", "appBuild", "exportedAt", "stamp", "selection", "sessions", "savedSessions", "files"), about.keys)
        assertEquals(SessionExport.FORMAT, about.getValue("format").jsonPrimitive.content)
        assertEquals(1, about.getValue("formatVersion").jsonPrimitive.int)
        assertEquals("Example app", about.getValue("app").jsonPrimitive.content)
        assertEquals("2027-01-19T08:05:30.000Z", about.getValue("exportedAt").jsonPrimitive.content)
        assertEquals("20270119-0905", about.getValue("stamp").jsonPrimitive.content)
        assertEquals(Json.parseToJsonElement("""{"tests": ["example-coffee-tea"], "before": "2027-01-18T00:00:00.000Z"}"""), about.getValue("selection"))
        assertEquals(2, about.getValue("sessions").jsonPrimitive.int)
        assertEquals(5, about.getValue("savedSessions").jsonPrimitive.int)
        val listed = about.getValue("files").jsonArray.map { it.jsonObject }
        assertEquals(export.files.drop(1).map { it.name }, listed.map { it.getValue("name").jsonPrimitive.content })
        export.files.drop(1).zip(listed).forEach { (file, item) ->
            assertEquals(file.bytes.size, item.getValue("bytes").jsonPrimitive.int)
            val hash = MessageDigest.getInstance("SHA-256").digest(file.bytes).joinToString("") { "%02x".format(it) }
            assertEquals(hash, item.getValue("sha256").jsonPrimitive.content)
        }

        // The same sessions, the same moment: the same zip, byte for byte.
        assertContentEquals(export.zip, checkNotNull(SessionExport.of(saved, chosen, app, now)).zip)

        System.getenv("IAT_WRITE_EXAMPLES")?.takeIf { it.isNotEmpty() }?.let { folder ->
            File(folder).mkdirs()
            File(folder, export.name).writeBytes(export.zip)
        }
    }

    @Test
    fun aSelectionWithNoPartExportsEverySession() {
        val export = checkNotNull(SessionExport.of(saved, SessionSelection(), app, now))
        assertEquals(5, export.sessions.size)
        val about = Json.parseToJsonElement(export.files[0].bytes.decodeToString()).jsonObject
        assertEquals(JsonObject(emptyMap()), about.getValue("selection"))
        assertEquals(5, about.getValue("sessions").jsonPrimitive.int)
    }

    @Test
    fun aSelectionThatHoldsNoSessionGivesNoExport() {
        assertNull(SessionExport.of(saved, SessionSelection(tests = emptySet()), app, now))
        assertNull(SessionExport.of(emptyList(), SessionSelection(), app, now))
    }

    @Test
    fun theStampIsTheMinuteInTheZoneOfTheDevice() {
        assertEquals("20270119-0905", SessionExport.stamp(now))
        assertEquals("20261231-2359", SessionExport.stamp(ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, ZoneId.of("America/Los_Angeles"))))
        assertEquals("20270301-0007", SessionExport.stamp(ZonedDateTime.of(2027, 3, 1, 0, 7, 0, 0, ZoneId.of("UTC"))))
    }

    @Test
    fun theTimeOfEachFileIsTheMinuteOfTheStamp() {
        assertEquals(30, now.second)
        val zip = checkNotNull(SessionExport.of(saved, SessionSelection(), app, now)).zip
        val times = ZipInputStream(ByteArrayInputStream(zip)).use { stream ->
            generateSequence { stream.nextEntry }.map { it.timeLocal }.toList()
        }
        assertEquals(List(times.size) { LocalDateTime.of(2027, 1, 19, 9, 5, 0) }, times)
        // The two bytes themselves, in the first file's header: hour, minute, no seconds.
        assertEquals((9 shl 11) or (5 shl 5), (zip[10].toInt() and 0xFF) or ((zip[11].toInt() and 0xFF) shl 8))
    }

    @Test
    fun aFileThatDoesNotGetSmallerIsStoredAsItIs() {
        val noise = ByteArray(4096).also { java.util.Random(7).nextBytes(it) }
        val files = listOf(SessionExport.File("noise.bin", noise), SessionExport.File("empty.txt", ByteArray(0)), SessionExport.File("zeros.bin", ByteArray(4096)))
        val zip = SessionExport.zipped(files, now.toLocalDateTime())
        val read = unzipped(zip)
        assertEquals(files.map { it.name }, read.map { it.first })
        files.zip(read).forEach { (file, entry) -> assertContentEquals(file.bytes, entry.second, file.name) }
        // The noise takes its own size and a little; the zeros take almost nothing.
        assert(zip.size in 4096..4096 + 400) { "the zip has ${zip.size} bytes" }
    }
}
