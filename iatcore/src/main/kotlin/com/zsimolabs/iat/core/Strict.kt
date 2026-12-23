package com.zsimolabs.iat.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

// A test file says of which kind each value is, and every platform has to
// read it the same way. Left to itself the JSON reader takes "20", in
// quotes, for the number 20; the iOS core and the schema refuse it. These
// readers refuse it too, and take 20.0 for the whole number 20, as they do.

private fun Decoder.number(what: String): Double {
    val element = (this as? JsonDecoder)?.decodeJsonElement()
        ?: throw SerializationException("a test file is read from JSON only")
    val number = (element as? JsonPrimitive)?.takeIf { !it.isString && it.booleanOrNull == null }?.doubleOrNull
    if (number == null || !number.isFinite()) throw SerializationException("the value should be $what, and is $element")
    return number
}

internal object StrictInt : KSerializer<Int> {
    override val descriptor = PrimitiveSerialDescriptor("StrictInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val number = decoder.number("a whole number")
        if (number != Math.rint(number) || number < Int.MIN_VALUE || number > Int.MAX_VALUE) {
            throw SerializationException("the value should be a whole number, and is $number")
        }
        return number.toInt()
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

internal object StrictDouble : KSerializer<Double> {
    override val descriptor = PrimitiveSerialDescriptor("StrictDouble", PrimitiveKind.DOUBLE)
    override fun deserialize(decoder: Decoder): Double = decoder.number("a number")
    override fun serialize(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}

internal object StrictBoolean : KSerializer<Boolean> {
    override val descriptor = PrimitiveSerialDescriptor("StrictBoolean", PrimitiveKind.BOOLEAN)

    override fun deserialize(decoder: Decoder): Boolean {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
            ?: throw SerializationException("a test file is read from JSON only")
        return (element as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
            ?: throw SerializationException("the value should be true or false, and is $element")
    }

    override fun serialize(encoder: Encoder, value: Boolean) = encoder.encodeBoolean(value)
}
