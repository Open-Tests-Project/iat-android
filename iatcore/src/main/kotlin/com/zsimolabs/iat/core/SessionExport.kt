package com.zsimolabs.iat.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Which saved sessions an export holds. Each part that is left out limits
 * nothing, so a selection with no part holds every session.
 *
 * The core knows nothing of time zones: an app turns the days a researcher
 * picked into the two instants, in the device's time zone.
 */
data class SessionSelection(
    /** The ids of the tests whose sessions are wanted. */
    val tests: Set<String>? = null,
    /** The time points wanted; the empty text stands for sessions that have none. */
    val timePoints: Set<String>? = null,
    /** Sessions started at this instant or later. */
    val from: Instant? = null,
    /** Sessions started before this instant. */
    val before: Instant? = null,
) {
    fun holds(record: SessionRecord): Boolean =
        (tests == null || record.test.id in tests) &&
            (timePoints == null || record.timePoint.orEmpty() in timePoints) &&
            (from == null || record.startedAt >= from) &&
            (before == null || record.startedAt < before)

    /** The sessions of [records] this selection holds, in the order they came. */
    fun of(records: List<SessionRecord>): List<SessionRecord> = records.filter(::holds)
}

/**
 * What a researcher takes away from the device: the tables and the saved
 * sessions as files in one zip, which is what an app hands to the system's
 * share sheet. Nothing is sent by the core, and nothing is written by it:
 * where the zip goes is the researcher's choice.
 *
 * The first file in the zip says what the export is: which sessions were
 * asked for, how many it holds out of how many were saved, and the size
 * and SHA-256 of every other file, so that a partial export is never taken
 * for a whole one and a file that was cut short shows.
 */
class SessionExport private constructor(
    /** The name of the zip: `iat-export-<stamp>.zip`. */
    val name: String,
    /** The files in the zip, in order. */
    val files: List<File>,
    /** The sessions the export holds, oldest first. */
    val sessions: List<SessionRecord>,
    /** The zip itself. */
    val zip: ByteArray,
) {
    class File(val name: String, val bytes: ByteArray)

    /** The app that makes the export, as it names itself in a saved session. */
    data class App(val name: String, val version: String, val build: String)

    companion object {
        const val FORMAT = "open-tests/iat-export"
        const val FORMAT_VERSION = 1

        /**
         * The export of the sessions of [saved] that [selection] holds, or
         * nothing when it holds none: the trials and the sessions as tables, the sessions as JSON, and the
         * codebook of those tables.
         * [now] gives the files their stamp, in the time of its zone, and
         * the entries of the zip their time.
         */
        fun of(saved: List<SessionRecord>, selection: SessionSelection, app: App, now: ZonedDateTime): SessionExport? {
            val records = selection.of(saved).sortedBy { it.startedAt }
            if (records.isEmpty()) return null
            val stamp = stamp(now)
            val tables = listOf(
                File("iat-trials-$stamp.csv", SessionRecord.trialsCsv(records).encodeToByteArray()),
                File("iat-sessions-$stamp.csv", SessionRecord.sessionsCsv(records).encodeToByteArray()),
                File("iat-sessions-$stamp.json", SessionRecord.jsonArray(records).encodeToByteArray()),
                File("iat-codebook-$stamp.csv", SessionRecord.codebookCsv(records).encodeToByteArray()),
            )
            val about = buildJsonObject {
                put("format", FORMAT)
                put("formatVersion", FORMAT_VERSION)
                put("app", app.name)
                put("appVersion", app.version)
                put("appBuild", app.build)
                put("exportedAt", Timestamp.text(now.toInstant()))
                put("stamp", stamp)
                putJsonObject("selection") {
                    selection.tests?.let { put("tests", JsonArray(it.sorted().map(::JsonPrimitive))) }
                    selection.timePoints?.let { put("timePoints", JsonArray(it.sorted().map(::JsonPrimitive))) }
                    selection.from?.let { put("from", Timestamp.text(it)) }
                    selection.before?.let { put("before", Timestamp.text(it)) }
                }
                put("sessions", records.size)
                put("savedSessions", saved.size)
                putJsonArray("files") {
                    for (table in tables) addJsonObject {
                        put("name", table.name)
                        put("bytes", table.bytes.size)
                        put("sha256", sha256(table.bytes))
                    }
                }
            }
            val files = listOf(File("iat-export-$stamp.json", (pretty.encodeToString(JsonObject.serializer(), about) + "\n").encodeToByteArray())) + tables
            return SessionExport("iat-export-$stamp.zip", files, records, zipped(files, now.toLocalDateTime()))
        }

        private val pretty = Json { prettyPrint = true }

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /** `yyyyMMdd-HHmm`, in the time of the zone of [now]. */
        fun stamp(now: ZonedDateTime): String = String.format(
            Locale.ROOT, "%04d%02d%02d-%02d%02d", now.year, now.monthValue, now.dayOfMonth, now.hour, now.minute,
        )

        /**
         * The files at the top level of one zip, in their order: no folder,
         * no encryption, sizes and checksum before each file's bytes, each
         * file deflated when that makes it smaller and stored as it is
         * otherwise. Written here, byte by byte, so that the zip is the same
         * whatever library a platform has: the shared repository says what
         * such a zip must be, and its check reads this one.
         */
        internal fun zipped(files: List<File>, time: LocalDateTime): ByteArray {
            // The time of each file is the minute of the stamp: no seconds.
            val dosTime = (time.hour shl 11) or (time.minute shl 5)
            val dosDate = ((time.year - 1980) shl 9) or (time.monthValue shl 5) or time.dayOfMonth
            val out = ByteArrayOutputStream()
            val directory = ByteArrayOutputStream()
            fun ByteArrayOutputStream.two(value: Int) { write(value and 0xFF); write((value shr 8) and 0xFF) }
            fun ByteArrayOutputStream.four(value: Long) { two((value and 0xFFFF).toInt()); two(((value shr 16) and 0xFFFF).toInt()) }
            for (file in files) {
                val name = file.name.toByteArray(Charsets.US_ASCII)
                val deflated = deflated(file.bytes)
                val stored = deflated.size >= file.bytes.size
                val data = if (stored) file.bytes else deflated
                val checksum = CRC32().apply { update(file.bytes) }.value
                val offset = out.size().toLong()
                fun ByteArrayOutputStream.common() {
                    two(if (stored) 10 else 20)             // the version a reader needs
                    two(0)                                  // no flags: no encryption, no sizes after the data
                    two(if (stored) 0 else 8)               // stored, or deflated
                    two(dosTime); two(dosDate)
                    four(checksum); four(data.size.toLong()); four(file.bytes.size.toLong())
                    two(name.size); two(0)                  // the name, and no extra field
                }
                out.four(0x04034b50); out.common(); out.write(name); out.write(data)
                directory.four(0x02014b50); directory.two(20); directory.common()
                directory.two(0); directory.two(0); directory.two(0)    // no comment, first disk, no internal attributes
                directory.four(0); directory.four(offset); directory.write(name)
            }
            val start = out.size().toLong()
            out.write(directory.toByteArray())
            out.four(0x06054b50); out.two(0); out.two(0); out.two(files.size); out.two(files.size)
            out.four(directory.size().toLong()); out.four(start); out.two(0)
            return out.toByteArray()
        }

        private fun deflated(bytes: ByteArray): ByteArray {
            val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
            deflater.setInput(bytes)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
            deflater.end()
            return out.toByteArray()
        }
    }
}
