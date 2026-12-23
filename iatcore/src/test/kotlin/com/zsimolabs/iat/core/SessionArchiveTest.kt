package com.zsimolabs.iat.core

import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionArchiveTest {
    private val outside: File = Files.createTempDirectory("iat-archive").toFile()
    private val folder = File(outside, "sessions")
    private val archive = SessionArchive(folder)

    @AfterTest
    fun clear() {
        outside.deleteRecursively()
    }

    private val environment = SessionRecord.Environment(
        app = "your.zsimolabs.iat", appVersion = "2.0", appBuild = "1",
        deviceModel = "Pixel 9", system = "Android", systemVersion = "16", displayHz = 120.0,
        onsetClock = "frame time", responseClock = "touch time",
    )

    private fun record(number: Int, participant: String = "P-0$number", startedAt: String = "2027-01-1${number}T08:00:00.000Z"): SessionRecord {
        val session = Session(genderCareer, plan(seed = number))
        play(session) { block, _, answered -> (if (block.number in listOf(3, 4)) 0.6 else 0.8) + (answered % 7) * 0.031 }
        val start = Instant.parse(startedAt)
        return SessionRecord.of(
            session, participant, start, start.plusMillis(240_000), environment,
            id = UUID.fromString("5b0c1e2a-000$number-4a6b-9c3d-1f2e3a4b5c0$number"),
        )
    }

    private fun names(directory: File = folder) = directory.list().orEmpty().sorted()

    @Test
    fun aFolderThatIsNotThereHoldsNoSessionsAndIsNotMade() {
        assertEquals(emptyList(), archive.loadAll())
        archive.delete(UUID.randomUUID())
        archive.deleteAll()
        assertFalse(folder.exists())
    }

    @Test
    fun aSavedSessionIsOneFileNamedByItsIdAndReadsBack() {
        val saved = record(1)
        archive.save(saved)
        // The name the iOS app gives the file: the id in capitals.
        assertEquals(listOf("5B0C1E2A-0001-4A6B-9C3D-1F2E3A4B5C01.json"), names())
        assertEquals(listOf(saved), archive.loadAll())
        assertEquals(saved, SessionRecord.load(File(folder, names().single()).readText()))
        // Nothing beside the folder, and no half-written file left in it.
        assertEquals(listOf("sessions"), names(outside))
    }

    @Test
    fun savingASessionAgainReplacesIt() {
        archive.save(record(1))
        archive.save(record(1, participant = "P-01 corrected"))
        assertEquals(1, names().size)
        assertEquals(listOf("P-01 corrected"), archive.loadAll().map { it.participant })
    }

    @Test
    fun sessionsComeNewestFirstWhateverOrderTheyWereSavedIn() {
        listOf(2, 3, 1).forEach { archive.save(record(it)) }
        assertEquals(listOf("P-03", "P-02", "P-01"), archive.loadAll().map { it.participant })
    }

    @Test
    fun whatIsNotASavedSessionIsSkippedAndLeftWhereItIs() {
        archive.save(record(1))
        val good = File(folder, names().single()).readText()
        File(folder, "damaged.json").writeText(good.dropLast(40))
        File(folder, "empty.json").writeText("")
        File(folder, "a-list.json").writeText("[$good]")
        File(folder, "not-text.json").writeBytes(byteArrayOf(0xC3.toByte(), 0x28, 0x7B))
        val later = good.replace(Regex("\"formatVersion\"\\s*:\\s*1"), "\"formatVersion\": 2")
        File(folder, "from-a-later-app.json").writeText(later)
        File(folder, "notes.txt").writeText(good)
        File(folder, "a-folder.json").mkdir()
        check(later != good)
        val before = names()

        assertEquals(listOf("P-01"), archive.loadAll().map { it.participant })
        assertEquals(before, names())
    }

    @Test
    fun oneSessionCanBeDeleted() {
        listOf(1, 2).forEach { archive.save(record(it)) }
        archive.delete(record(1).id)
        archive.delete(UUID.randomUUID())
        assertEquals(listOf("P-02"), archive.loadAll().map { it.participant })
    }

    @Test
    fun deletingAllRemovesEverySessionAndNothingElse() {
        listOf(1, 2).forEach { archive.save(record(it)) }
        // A session under another name is listed, so it has to go too.
        File(folder, "copied-by-hand.json").writeText(record(3).toJson())
        File(folder, "damaged.json").writeText("{")
        File(folder, "notes.txt").writeText("kept")
        assertEquals(3, archive.loadAll().size)

        archive.deleteAll()
        assertEquals(emptyList(), archive.loadAll())
        assertEquals(listOf("damaged.json", "notes.txt"), names())
    }

    @Test
    fun theSharedSavedSessionsAreKeptAndGiveTheSharedTables() {
        val shared = SessionRecord.loadAll(resource("export/sessions.json"))
        shared.shuffled(kotlin.random.Random(7)).forEach(archive::save)
        val kept = archive.loadAll()
        assertEquals(shared.sortedByDescending { it.startedAt }, kept)
        assertEquals(resource("export/trials.csv"), SessionRecord.trialsCsv(kept))
        assertEquals(resource("export/sessions.csv"), SessionRecord.sessionsCsv(kept))
        assertTrue(names().all { it == it.uppercase().replace(".JSON", ".json") })
    }
}
