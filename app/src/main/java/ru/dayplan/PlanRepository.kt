package ru.dayplan

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal val Context.planStore by dataStore("plans.json", PlanSerializer)

@Serializable
internal data class PlanFile(
    val initialized: Boolean = false,
    val events: List<Event> = emptyList(),
)

internal object PlanSerializer : Serializer<PlanFile> {
    private val json = Json { ignoreUnknownKeys = true }
    override val defaultValue = PlanFile()

    override suspend fun readFrom(input: InputStream): PlanFile = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (error: SerializationException) {
        throw CorruptionException("Invalid event data", error)
    } catch (error: DateTimeParseException) {
        throw CorruptionException("Invalid event date or time", error)
    }

    override suspend fun writeTo(t: PlanFile, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}

internal class PlanRepository(
    private val store: DataStore<PlanFile>,
    private val initialEvents: () -> List<Event> = { sampleEvents(LocalDate.now()) },
) {
    // An update can be the first operation, before any screen has started collecting.
    private fun PlanFile.forFirstUse(): PlanFile =
        if (initialized) this else PlanFile(initialized = true, events = initialEvents())

    val events: Flow<List<Event>> = flow {
        store.updateData { it.forFirstUse() }
        emitAll(store.data.map { it.events })
    }

    suspend fun save(event: Event) {
        store.updateData { current ->
            val file = current.forFirstUse()
            val index = file.events.indexOfFirst { it.id == event.id }
            if (index < 0) return@updateData file.copy(events = file.events + event)
            val events = file.events.toMutableList()
            // A draft opened before completion cannot accidentally undo it or reorder a tie.
            events[index] = event.copy(completed = events[index].completed)
            file.copy(events = events)
        }
    }

    suspend fun complete(id: String, now: () -> LocalDateTime): Boolean {
        var completed = false
        store.updateData { current ->
            val file = current.forFirstUse()
            // Check the clock and the latest persisted order inside the same transaction.
            val moment = now()
            val day = DaySchedule(moment.toLocalDate(), file.events)
            if (day.activeEventId(moment) != id) return@updateData file
            completed = true
            file.copy(events = file.events.map { if (it.id == id) it.copy(completed = true) else it })
        }
        return completed
    }

    suspend fun delete(id: String) {
        store.updateData { current ->
            val file = current.forFirstUse()
            file.copy(events = file.events.filterNot { it.id == id })
        }
    }
}
