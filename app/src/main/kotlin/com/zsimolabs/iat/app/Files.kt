package com.zsimolabs.iat.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** What the system says of a file someone picked: its name and its size, when it knows them. */
class PickedFile(val name: String?, val size: Long?) {
    companion object {
        fun of(context: Context, address: Uri): PickedFile = try {
            context.contentResolver.query(address, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (!it.moveToFirst()) return@use null
                PickedFile(
                    it.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { at -> at >= 0 }?.let(it::getString),
                    it.getColumnIndex(OpenableColumns.SIZE).takeIf { at -> at >= 0 && !it.isNull(at) }?.let(it::getLong),
                )
            }
        } catch (_: RuntimeException) {
            // The app the file comes from may answer in its own way, or not at all.
            null
        } ?: PickedFile(null, null)
    }
}

/**
 * The contents of a file someone picked, up to [limit] bytes and one more:
 * enough to know that a file is too large without reading all of it.
 */
@Throws(IOException::class)
fun readPicked(context: Context, address: Uri, limit: Int): ByteArray = try {
    val stream = context.contentResolver.openInputStream(address) ?: throw IOException("nothing to read")
    stream.use {
        val bytes = ByteArrayOutputStream()
        val piece = ByteArray(64 * 1024)
        while (bytes.size() <= limit) {
            val read = it.read(piece, 0, minOf(piece.size, limit + 1 - bytes.size()))
            if (read < 0) break
            bytes.write(piece, 0, read)
        }
        bytes.toByteArray()
    }
} catch (problem: RuntimeException) {
    // The app the file comes from may refuse in its own way.
    throw IOException(problem)
}

/** The one folder a file can be shared from, in the app's cache. */
fun shareFolder(context: Context) = File(context.cacheDir, "exports")

/**
 * Removes what was written to share. An export holds saved sessions, so it
 * goes when the app starts and before the next one is written. It is left
 * alone when sessions are deleted in the app: the app it was shared with may
 * still be reading it, and a researcher deletes right after an export.
 */
fun emptyShareFolder(folder: File) {
    folder.listFiles()?.forEach { it.delete() }
}

/** Writes a file to share into the folder for it, which is emptied of earlier ones first. */
@Throws(IOException::class)
fun writeToShare(folder: File, name: String, bytes: ByteArray): File {
    emptyShareFolder(folder)
    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("no folder for the file")
    return File(folder, name).also { it.writeBytes(bytes) }
}

/**
 * Hands a file to the system's share sheet. The app sends nothing itself:
 * the researcher chooses where the file goes.
 */
fun share(context: Context, file: File, type: String) {
    val address = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, address)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, address)
    context.startActivity(Intent.createChooser(send, null))
}
