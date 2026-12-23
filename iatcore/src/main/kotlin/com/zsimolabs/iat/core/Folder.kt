package com.zsimolabs.iat.core

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The files of a folder whose names end in `.json`, by name. None when the folder is not there. */
internal fun jsonFiles(directory: File): List<File> =
    directory.listFiles { file -> file.isFile && file.name.endsWith(".json") }.orEmpty().sortedBy { it.name }

/**
 * Writes a file so that it is either the old one or the new one, never half
 * of one: the bytes go to a file beside it, which then takes its place. The
 * file beside it does not end in `.json`, so it is never read as a record.
 */
internal fun writeWhole(file: File, bytes: ByteArray) {
    val directory = file.parentFile ?: throw IOException("no folder for ${file.name}")
    Files.createDirectories(directory.toPath())
    val beside = File(directory, file.name + ".tmp")
    try {
        beside.writeBytes(bytes)
        try {
            Files.move(beside.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(beside.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        beside.delete()
    }
}
