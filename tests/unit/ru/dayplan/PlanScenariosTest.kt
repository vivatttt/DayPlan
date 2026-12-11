package ru.dayplan

import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanScenariosTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val tomorrow = today.plusDays(1)
    private val dinner = Event("dinner", today, "Ужин", LocalTime.of(19, 0))
    private val museum = Event(
        "museum", tomorrow, "Музей", LocalTime.of(11, 0),
        place = Place(48.86061, 2.33584), notes = "Встречаемся у входа",
    )
    private val store = MemoryStore()
    private lateinit var model: PlanViewModel
    private val plan get() = model.state.value as PlanState.Ready

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun tearDown() {
        if (::model.isInitialized) model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun TestScope.openPlan(day: LocalDate = today, storage: DataStore<PlanFile> = store) {
        val repository = PlanRepository(storage) { listOf(dinner) }
        val saved = SavedStateHandle(mapOf("day" to day.toEpochDay()))
        model = PlanViewModel(repository, saved) { today.atTime(10, 0) }
        backgroundScope.launch { model.state.collect() }
        runCurrent()
    }

    private fun TestScope.save(event: Event) {
        model.save(event)
        runCurrent()
        assertEquals(WriteStatus.Saved, model.writeStatus.value)
        model.acknowledge(WriteStatus.Saved)
    }

    @Test fun changingTheStartReordersTheSelectedDayWithoutDuplicatingTheVisit() = runTest {
        openPlan()
        model.selectDay(tomorrow)
        val walk = Event("walk", tomorrow, "Прогулка", LocalTime.of(14, 0))
        save(walk)
        save(museum)
        assertEquals(listOf(museum, walk), plan.dayEvents)
        assertEquals(setOf(today, tomorrow), plan.markedDays)
        assertNull(plan.activeEventId)

        val later = museum.copy(start = LocalTime.of(15, 0))
        save(later)
        assertEquals(listOf(walk, later), plan.dayEvents)
        model.selectDay(today)
        runCurrent()
        assertEquals(listOf(dinner), plan.dayEvents)
        assertEquals(dinner.id, plan.activeEventId)
    }

    @Test fun retryAfterReadFailureRestoresTheSelectedDayAndItsEvents() = runTest {
        store.data.value = PlanFile(initialized = true, events = listOf(dinner, museum))
        var unavailable = true
        val storage = object : DataStore<PlanFile> by store {
            override val data = flow {
                if (unavailable) throw IOException("Cannot read plans")
                emitAll(store.data)
            }
        }
        openPlan(tomorrow, storage)
        assertEquals(PlanState.ReadFailed, model.state.value)

        unavailable = false
        model.retry()
        runCurrent()
        assertEquals(tomorrow, plan.date)
        assertEquals(listOf(museum), plan.dayEvents)
        assertEquals(setOf(today, tomorrow), plan.markedDays)
    }

    @Test fun failedDeletionKeepsTheVisitAndCalendarMarkUntilRetrySucceeds() = runTest {
        openPlan()
        model.selectDay(tomorrow)
        save(museum)
        store.failWrites = true
        model.delete(museum.id)
        runCurrent()
        assertEquals(WriteStatus.Failed, model.writeStatus.value)
        assertEquals(listOf(museum), plan.dayEvents)
        assertEquals(setOf(today, tomorrow), plan.markedDays)

        model.acknowledge(WriteStatus.Failed)
        store.failWrites = false
        model.delete(museum.id)
        runCurrent()
        assertEquals(WriteStatus.Deleted, model.writeStatus.value)
        assertEquals(emptyList<Event>(), plan.dayEvents)
        assertEquals(setOf(today), plan.markedDays)
        assertEquals(listOf(dinner), store.data.value.events)
    }

    @Test fun anotherSaveCannotOverwriteAPendingOrUnacknowledgedWrite() = runTest {
        openPlan()
        val edited = dinner.copy(title = "Ужин с друзьями")
        model.save(edited)
        assertEquals(WriteStatus.Saving, model.writeStatus.value)
        model.save(dinner)
        runCurrent()
        assertEquals(WriteStatus.Saved, model.writeStatus.value)
        model.save(dinner)
        runCurrent()
        assertEquals(listOf(edited), plan.dayEvents)

        model.acknowledge(WriteStatus.Saved)
        save(dinner)
        assertEquals(listOf(dinner), plan.dayEvents)
    }
}
