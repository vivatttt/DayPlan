package ru.dayplan

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PlanRepositoryTest {
    private val date = LocalDate.of(2028, 2, 29)
    private val visit = Event(
        id = "a",
        date = date,
        title = "Эрмитаж",
        start = LocalTime.of(10, 30),
        end = LocalTime.of(12, 0),
        notes = "Вход со стороны площади\nБилет в телефоне",
        place = Place(59.9398, 30.3146, "Дворцовая площадь"),
        links = listOf(EventLink("https://www.hermitagemuseum.org/", "Сайт Эрмитажа")),
        photos = listOf("content://picker/images/1", "content://picker/images/2"),
    )

    @Test fun allFieldsRoundTripWithoutShiftingLocalDateOrTime() = runTest {
        val file = PlanFile(true, listOf(visit.copy(completed = true), Event("b", date, "Прогулка", LocalTime.MIDNIGHT)))
        val output = ByteArrayOutputStream()
        PlanSerializer.writeTo(file, output)
        assertEquals(file, PlanSerializer.readFrom(output.toByteArray().inputStream()))
    }

    @Test fun legacyStringsAndNamedLinksSurviveBothStorageAndDraftRestoration() = runTest {
        val draft = """
            {"id":"old","date":"2028-02-29","title":"Выставка","start":"09:00",
             "links":["https://example.org/ticket?seat=7",{"url":"https://example.org/info","title":"Схема входа"}]}
        """.trimIndent()
        val expected = listOf(
            EventLink("https://example.org/ticket?seat=7"),
            EventLink("https://example.org/info", "Схема входа"),
        )
        val restored = Json.decodeFromString<Event>(draft)
        assertEquals(expected, restored.links)
        assertFalse(restored.completed)
        val stored = """{"initialized":true,"events":[$draft]}"""
        val file = PlanSerializer.readFrom(stored.byteInputStream())
        assertEquals(restored, file.events.single())
        val output = ByteArrayOutputStream()
        PlanSerializer.writeTo(file, output)
        assertEquals(expected, PlanSerializer.readFrom(output.toByteArray().inputStream()).events.single().links)
    }

    @Test fun damagedFileIsReportedRatherThanOverwritten() = runTest {
        try {
            PlanSerializer.readFrom("{invalid".byteInputStream())
            fail("Expected a corruption error")
        } catch (_: CorruptionException) {
            // The caller can show a read error and keep the original file.
        }
    }

    @Test fun removingTheLastEventNeverRestoresFirstRunExamples() = runTest {
        val store = MemoryStore()
        val firstInstall = PlanRepository(store) { listOf(visit) }
        assertEquals(listOf(visit), firstInstall.events.first())
        firstInstall.delete(visit.id)
        val nextLaunch = PlanRepository(store) { error("Ran initialization twice") }
        assertTrue(nextLaunch.events.first().isEmpty())
    }

    @Test fun editReplacesTheOriginalPreservingOtherEvents() = runTest {
        val repository = PlanRepository(MemoryStore()) { emptyList() }
        assertTrue(repository.events.first().isEmpty())
        val other = visit.copy(id = "b")
        repository.save(visit)
        repository.save(other)
        val edited = visit.copy(title = "Музей", start = LocalTime.of(10, 0), notes = "")
        repository.save(edited)
        assertEquals(listOf(edited, other), repository.events.first())
        repository.delete(visit.id)
        assertEquals(listOf(other), repository.events.first())
    }

    @Test fun completionTargetsOnlyTheRequestedIdAndSurvivesEditsAndRestarts() = runTest {
        val store = MemoryStore()
        val other = visit.copy(id = "b")
        val repository = PlanRepository(store) { listOf(visit, other) }
        val now = date.atTime(10, 35)
        assertTrue(repository.complete(other.id))
        assertFalse(repository.complete(other.id))
        assertFalse(repository.complete("missing"))
        assertEquals(listOf(visit, other.copy(completed = true)), store.data.value.events)
        repository.save(other.copy(title = "Новое название"))
        val restored = PlanRepository(store) { error("Unexpected initialization") }.events.first()
        assertEquals(listOf(visit, other.copy(title = "Новое название", completed = true)), restored)
        assertEquals(visit.id, DaySchedule(date, restored).activeEventId(now))
    }

    @Test fun firstWriteCannotBeOverwrittenByALateSubscriber() = runTest {
        val repository = PlanRepository(MemoryStore()) { listOf(visit) }
        val edited = visit.copy(title = "Вход в музей")
        repository.save(edited)
        assertEquals(listOf(edited), repository.events.first())
    }

    @Test fun onlySelectedDayIsListedAndAllEventDaysAreMarked() {
        val tomorrow = date.plusDays(1)
        val early = visit.copy(id = "early", start = LocalTime.MIDNIGHT)
        val late = visit.copy(id = "late", start = LocalTime.of(23, 59), end = null)
        val state = PlanState.Ready(date, listOf(late, visit.copy(date = tomorrow), early), date.atStartOfDay())
        assertEquals(listOf(early, late), state.dayEvents)
        assertEquals(setOf(date, tomorrow), state.markedDays)
        assertTrue(PlanState.Ready(tomorrow, listOf(early), date.atStartOfDay()).dayEvents.isEmpty())
    }
}

internal class MemoryStore : DataStore<PlanFile> {
    var failWrites = false
    override val data = MutableStateFlow(PlanFile())
    override suspend fun updateData(transform: suspend (PlanFile) -> PlanFile): PlanFile {
        if (failWrites) throw IOException("Storage unavailable")
        return transform(data.value).also { data.value = it }
    }
}
