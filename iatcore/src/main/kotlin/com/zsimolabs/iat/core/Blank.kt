package com.zsimolabs.iat.core

// What counts as a space and as a line break, the same on every platform.
// Kotlin's own trim() and isBlank() draw the line elsewhere: they leave a
// zero-width space and the next-line character, and take the four
// separators U+001C to U+001F.

/** A tab, a space of any width, or a zero-width space. */
internal fun Char.isSpace(): Boolean =
    this == '\t' || this == '\u200B' || Character.getType(this) == Character.SPACE_SEPARATOR.toInt()

/** U+000A to U+000D, the next-line character, the line and the paragraph separator. */
internal fun Char.isLineBreak(): Boolean =
    this in '\n'..'\r' || this == '\u0085' || this == '\u2028' || this == '\u2029'

/** Without the spaces and line breaks around it. */
internal fun String.trimmed(): String = trim { it.isSpace() || it.isLineBreak() }

/** Nothing, or nothing but spaces and line breaks. */
internal fun String.isBlankText(): Boolean = all { it.isSpace() || it.isLineBreak() }
