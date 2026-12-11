package ru.dayplan

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

@Serializable
data class Place(val lat: Double, val lon: Double, val label: String = "")

@Serializable
data class EventLink(val url: String, val title: String = "")

@Serializable
data class Event(
    val id: String,
    @Serializable(with = DateSerializer::class) val date: LocalDate,
    val title: String,
    @Serializable(with = TimeSerializer::class) val start: LocalTime,
    @Serializable(with = TimeSerializer::class) val end: LocalTime? = null,
    val notes: String = "",
    val place: Place? = null,
    @Serializable(with = EventLinksSerializer::class) val links: List<EventLink> = emptyList(),
    val photos: List<String> = emptyList(),
    val completed: Boolean = false,
)

// Both DataStore and restored editor drafts can still contain plain URL strings.
private object EventLinksSerializer : JsonTransformingSerializer<List<EventLink>>(
    ListSerializer(EventLink.serializer()),
) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        if (element !is JsonArray) return element
        return JsonArray(element.map { link ->
            if (link is JsonPrimitive && link.isString) JsonObject(mapOf("url" to link)) else link
        })
    }
}

// ISO local values preserve wall-clock plans when the device crosses time zones.
private object DateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

private object TimeSerializer : KSerializer<LocalTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalTime = LocalTime.parse(decoder.decodeString())
}
