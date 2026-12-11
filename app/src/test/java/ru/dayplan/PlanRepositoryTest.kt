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
import org.junit.Assert.assertEquals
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
        links = listOf("https://www.hermitagemuseum.org/"),
        photos = listOf("content://picker/images/1", "content://picker/images/2"),
    )

    @Test fun allFieldsRoundTripWithoutShiftingLocalDateOrTime() = runTest {
        val file = PlanFile(true, listOf(visit, Event("b", date, "Прогулка", LocalTime.MIDNIGHT)))
        val output = ByteArrayOutputStream()
        PlanSerializer.writeTo(file, output)
        assertEquals(file, PlanSerializer.readFrom(output.toByteArray().inputStream()))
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
        assertEquals(listOf(other, edited), repository.events.first())
        repository.delete(visit.id)
        assertEquals(listOf(other), repository.events.first())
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
        val state = PlanState.Ready(date, listOf(late, visit.copy(date = tomorrow), early))
        assertEquals(listOf(early, late), state.dayEvents)
        assertEquals(setOf(date, tomorrow), state.markedDays)
        assertTrue(PlanState.Ready(tomorrow, listOf(early)).dayEvents.isEmpty())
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
