package io.github.ra1nyy13.cocktailmaster.data.remote.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import java.math.BigDecimal

internal object BigDecimalSerializer : KSerializer<BigDecimal> {
    override val descriptor = PrimitiveSerialDescriptor("ExactDecimal", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): BigDecimal {
        val json = decoder as? JsonDecoder ?: throw SerializationException("Expected JSON")
        val token = json.decodeJsonElement() as? JsonPrimitive ?: throw SerializationException("Expected JSON number")
        if (token.isString || !number.matches(token.content)) throw SerializationException("Expected JSON number")
        return token.content.toBigDecimalOrNull() ?: throw SerializationException("Decimal out of range")
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(
        encoder: Encoder,
        value: BigDecimal,
    ) {
        val json = encoder as? JsonEncoder ?: throw SerializationException("Expected JSON")
        json.encodeJsonElement(JsonUnquotedLiteral(value.toString()))
    }

    private val number = Regex("-?(0|[1-9][0-9]*)([.][0-9]+)?([eE][+-]?[0-9]+)?")
}
