package ru.dayplan

import androidx.lifecycle.SavedStateHandle
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class PlanViewModelTest {
    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun minuteBoundaryResumeAndMidnightRecomputeActivityWithoutMovingTheSelectedDay() = runTest {
        val day = LocalDate.of(2026, 12, 31)
        var now = day.atTime(9, 0, 59, 500_000_000)
        val early = Event("early", day, "Кофе", LocalTime.of(9, 0))
        val late = Event("late", day, "Обед", LocalTime.of(12, 0))
        val model = PlanViewModel(PlanRepository(MemoryStore()) { listOf(early, late) }, SavedStateHandle()) { now }
        backgroundScope.launch { model.state.collect() }
        fun ready() = model.state.value as PlanState.Ready
        runCurrent()
        assertEquals(early.id, ready().activeEventId)
        now = day.atTime(9, 1)
        advanceTimeBy(500)
        runCurrent()
        assertEquals(late.id, ready().activeEventId)

        now = day.atTime(23, 59, 59)
        model.refreshTime()
        runCurrent()
        assertEquals(late.id, ready().activeEventId)
        now = day.plusDays(1).atStartOfDay()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(day, ready().date)
        assertEquals(day.plusDays(1), ready().today)
        assertNull(ready().activeEventId)
    }

    @Test fun finishingPastOrFutureVisitsKeepsTheActiveVisitAndSkipsCompletedOnes() = runTest {
        val day = LocalDate.of(2027, 1, 2)
        val early = Event("early", day, "Кофе", LocalTime.of(9, 0), LocalTime.of(9, 30))
        val current = Event("current", day, "Музей", LocalTime.of(10, 0), LocalTime.NOON)
        val future = Event("future", day, "Обед", LocalTime.of(13, 0))
        val last = Event("last", day, "Прогулка", LocalTime.of(15, 0))
        val events = listOf(early, current, future, last)
        val model = PlanViewModel(PlanRepository(MemoryStore()) { events }, SavedStateHandle()) { day.atTime(11, 0) }
        backgroundScope.launch { model.state.collect() }
        fun ready() = model.state.value as PlanState.Ready
        runCurrent()
        assertEquals(current.id, ready().activeEventId)
        for (event in listOf(early, future)) {
            model.complete(event.id)
            runCurrent()
            assertEquals(WriteStatus.Completed, model.writeStatus.value)
            assertEquals(event.copy(completed = true), ready().dayEvents.single { it.id == event.id })
            assertEquals(current.id, ready().activeEventId)
            model.acknowledge(WriteStatus.Completed)
        }
        model.complete(current.id)
        runCurrent()
        assertEquals(WriteStatus.Completed, model.writeStatus.value)
        assertEquals(last.id, ready().activeEventId)
    }

    @Test fun yesterdayAndTomorrowAllowCompletionWithoutAnActiveVisit() = runTest {
        val today = LocalDate.of(2027, 1, 1)
        val yesterday = Event("yesterday", today.minusDays(1), "Выставка", LocalTime.NOON)
        val tomorrow = Event("tomorrow", today.plusDays(1), "Театр", LocalTime.NOON)
        val events = listOf(yesterday, tomorrow)
        val store = MemoryStore()
        val model = PlanViewModel(PlanRepository(store) { events }, SavedStateHandle()) { today.atTime(10, 0) }
        backgroundScope.launch { model.state.collect() }
        for (event in events) {
            model.selectDay(event.date)
            runCurrent()
            assertNull((model.state.value as PlanState.Ready).activeEventId)
            model.complete(event.id)
            runCurrent()
            val ready = model.state.value as PlanState.Ready
            assertEquals(WriteStatus.Completed, model.writeStatus.value)
            assertEquals(event.date, ready.date)
            assertEquals(event.copy(completed = true), ready.dayEvents.single())
            assertNull(ready.activeEventId)
            model.acknowledge(WriteStatus.Completed)
        }
        assertEquals(events.map { it.copy(completed = true) }, store.data.value.events)
    }

    @Test fun failedCompletionCanBeRetriedAndDuplicateTapsNeverReportAnotherSuccess() = runTest {
        val day = LocalDate.of(2027, 1, 2)
        val early = Event("early", day, "Кофе", LocalTime.of(9, 0))
        val late = Event("late", day, "Обед", LocalTime.NOON)
        val store = MemoryStore()
        val model = PlanViewModel(PlanRepository(store) { listOf(early, late) }, SavedStateHandle()) { day.atTime(9, 1) }
        backgroundScope.launch { model.state.collect() }
        runCurrent()
        store.failWrites = true
        model.complete(late.id)
        runCurrent()
        assertEquals(WriteStatus.Failed, model.writeStatus.value)
        assertEquals(listOf(early, late), store.data.value.events)
        model.acknowledge(WriteStatus.Failed)
        store.failWrites = false
        model.complete(late.id)
        model.complete(late.id)
        runCurrent()
        assertEquals(WriteStatus.Completed, model.writeStatus.value)
        assertEquals(listOf(early, late.copy(completed = true)), store.data.value.events)
        assertNull((model.state.value as PlanState.Ready).activeEventId)
        model.acknowledge(WriteStatus.Completed)
        model.complete(late.id)
        runCurrent()
        assertEquals(WriteStatus.Idle, model.writeStatus.value)
        assertEquals(listOf(early, late.copy(completed = true)), store.data.value.events)
    }

    @Test fun failedSaveCanBeRetriedWithoutLosingTheOriginal() = runTest {
        val day = LocalDate.of(2027, 1, 1)
        val original = Event("first", day, "Театр", LocalTime.of(19, 0))
        val store = MemoryStore()
        val model = PlanViewModel(PlanRepository(store) { listOf(original) }, SavedStateHandle())
        backgroundScope.launch { model.state.collect() }
        model.selectDay(day)
        runCurrent()
        store.failWrites = true
        val changed = original.copy(title = "Балет")
        model.save(changed)
        runCurrent()
        assertEquals(WriteStatus.Failed, model.writeStatus.value)
        assertEquals(listOf(original), (model.state.value as PlanState.Ready).dayEvents)
        model.acknowledge(WriteStatus.Failed)
        store.failWrites = false
        model.save(changed)
        runCurrent()
        assertEquals(WriteStatus.Saved, model.writeStatus.value)
        assertEquals(listOf(changed), (model.state.value as PlanState.Ready).dayEvents)
    }

    @Test fun returningFromThePhotoPickerKeepsTheChosenDayAndEvents() = runTest {
        val saved = SavedStateHandle()
        val day = LocalDate.of(2026, 12, 31)
        val visit = Event("visit", day, "Каток", LocalTime.of(18, 0))
        val repository = PlanRepository(MemoryStore()) { emptyList() }
        val model = PlanViewModel(repository, saved)
        val screen = backgroundScope.launch { model.state.collect() }
        runCurrent()
        model.selectDay(day)
        model.save(visit)
        runCurrent()
        assertEquals(WriteStatus.Saved, model.writeStatus.value)
        model.acknowledge(WriteStatus.Saved)
        screen.cancel()
        advanceTimeBy(6_000)
        runCurrent()

        val observed = mutableListOf<PlanState>()
        backgroundScope.launch { model.state.collect { observed.add(it) } }
        runCurrent()
        assertEquals(listOf(visit), (observed.last() as PlanState.Ready).dayEvents)
        assertEquals(0, observed.count { it is PlanState.Loading })
        val restored = PlanViewModel(repository, SavedStateHandle(mapOf("day" to saved.get<Long>("day"))))
        backgroundScope.launch { restored.state.collect() }
        runCurrent()
        assertEquals(day, (restored.state.value as PlanState.Ready).date)
        assertEquals(listOf(visit), (restored.state.value as PlanState.Ready).dayEvents)
        restored.delete(visit.id)
        runCurrent()
        assertEquals(WriteStatus.Deleted, restored.writeStatus.value)
        assertEquals(emptyList<Event>(), (restored.state.value as PlanState.Ready).dayEvents)
    }
}
