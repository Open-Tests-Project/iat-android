package com.zsimolabs.iat.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToInt

/**
 * The colours and sizes of the app, read from the project's tokens file
 * (`design/open-tests.tokens.json` of the shared repository, kept here as
 * a shared file). The app holds no colour of its own: when a value changes
 * there, it changes here with the next copy of the file.
 *
 * A name that is missing stops the app at its start, and the unit test
 * [TokensTest] reads every name the app uses, so that cannot reach a device.
 */
class Tokens(text: String) {
    private val root: JsonObject = Json.parseToJsonElement(text) as JsonObject

    private fun value(name: String): JsonElement {
        var node: JsonObject = root
        for (part in name.split('.')) {
            node = node[part] as? JsonObject ?: error("the tokens file has no “$name”")
        }
        return node["\$value"] ?: error("“$name” in the tokens file is a group, not a value")
    }

    /** A colour as Android writes it: alpha, red, green, blue, eight bits each. */
    fun colour(name: String): Int {
        val value = value(name) as? JsonObject ?: error("“$name” is not a colour")
        val hex = (value["hex"] as? JsonPrimitive)?.content ?: error("“$name” has no hex value")
        require(hex.length == 7 && hex[0] == '#') { "“$name” is not written as #rrggbb" }
        val alpha = (value["alpha"] as? JsonPrimitive)?.doubleOrNull ?: 1.0
        return ((alpha * 255).roundToInt() shl 24) or hex.substring(1).toInt(16)
    }

    /** A size in dp, or a plain number. */
    fun number(name: String): Float = when (val value = value(name)) {
        is JsonPrimitive -> value.doubleOrNull
        is JsonObject -> (value["value"] as? JsonPrimitive)?.doubleOrNull
        else -> null
    }?.toFloat() ?: error("“$name” is not a number")

    /** A colour with a value for a light and for a dark screen. */
    class Pair(val light: Int, val dark: Int) {
        fun of(dark: Boolean): Int = if (dark) this.dark else light
    }

    private fun pair(name: String) = Pair(colour("$name.light"), colour("$name.dark"))

    // The instrument: the trial screen, the same on a light and a dark device.
    val instrumentPage = colour("instrument.page")
    val instrumentInk = colour("instrument.ink")
    val instrumentAttribute = colour("instrument.attribute")
    val instrumentError = colour("instrument.error")
    val instrumentOutline = colour("instrument.outline")
    val instrumentAnswer = colour("instrument.answer")
    val instrumentOnAnswer = colour("instrument.on-answer")

    // Everything around it.
    val accent = pair("project.iat.accent")
    val onAccent = pair("interface.on-accent")
    val page = pair("interface.page")
    val grouped = pair("interface.grouped")
    val raised = pair("interface.raised")
    val text = pair("interface.text")
    val textSecondary = pair("interface.text-secondary")
    val border = pair("interface.border")
    val warning = pair("interface.warning")
    val positive = pair("interface.positive")

    // The project's picture, beside the line that says the app is part of the project.
    val markHub = colour("project.hub.mark")
    val markBand = colour("mark.band")
    val markGround = colour("mark.ground")

    // Sizes of the instrument, in dp, before the system's text size.
    val stimulusText = number("size.stimulus-text")
    val picture = number("size.picture")
    val errorMark = number("size.error-mark")
    val answerArea = number("size.answer-area")
    val answerLabelMax = number("size.answer-label-max")
    val tabletScale = number("size.tablet-scale")
}
