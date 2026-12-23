package com.zsimolabs.iat.core

import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Saved sessions kept as files in one folder: one `<id>.json` for each
 * session, the id in capitals, as the iOS app names them.
 *
 * Nothing leaves the device through the archive, and it writes nowhere but
 * in its folder. Exporting is the app's job (see [SessionRecord.trialsCsv]
 * and [SessionRecord.jsonArray]); so is choosing a folder that stays on the
 * device, inside the app's own storage and out of any backup.
 */
class SessionArchive(val directory: File) {
    private fun file(id: UUID) = File(directory, id.toString().uppercase() + ".json")

    /** Writes the record, replacing an earlier one with the same id. */
    @Throws(IOException::class)
    fun save(record: SessionRecord) = writeWhole(file(record.id), record.toJson().encodeToByteArray())

    /**
     * Every record that can be read, newest first. A file that is not a
     * saved session of a version this core reads is skipped and left where
     * it is.
     */
    fun loadAll(): List<SessionRecord> = readable().map { it.second }

    /** Deletes the session with this id. Nothing happens when there is none. */
    @Throws(IOException::class)
    fun delete(id: UUID) = remove(file(id))

    /**
     * Deletes every session [loadAll] gives, and nothing else: a file that
     * could not be read stays. A session is deleted whatever its file is
     * called, so that none is still listed afterwards.
     */
    @Throws(IOException::class)
    fun deleteAll() = readable().forEach { remove(it.first) }

    private fun readable(): List<Pair<File, SessionRecord>> = jsonFiles(directory)
        .mapNotNull { file ->
            try {
                file to SessionRecord.load(file.readBytes().decodeToString(throwOnInvalidSequence = true))
            } catch (_: SessionRecordException) {
                null
            } catch (_: IOException) {
                null
            } catch (_: CharacterCodingException) {
                null
            }
        }
        .sortedWith(compareByDescending<Pair<File, SessionRecord>> { it.second.startedAt }.thenBy { it.first.name })

    private fun remove(file: File) {
        if (file.isFile && !file.delete()) throw IOException("could not delete ${file.name}")
    }
}
