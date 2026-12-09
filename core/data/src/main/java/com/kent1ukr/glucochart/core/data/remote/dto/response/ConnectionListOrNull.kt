package com.kent1ukr.glucochart.core.data.remote.dto.response

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder

/** A list of connections, or null when the API sends anything but an array (error responses). */
object ConnectionListOrNull : KSerializer<List<ConnectionDto>?> {
    private val delegate = ListSerializer(ConnectionDto.serializer()).nullable

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<ConnectionDto>? {
        val json = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element = json.decodeJsonElement() as? JsonArray ?: return null
        return json.json.decodeFromJsonElement(ListSerializer(ConnectionDto.serializer()), element)
    }

    override fun serialize(encoder: Encoder, value: List<ConnectionDto>?) = delegate.serialize(encoder, value)
}
