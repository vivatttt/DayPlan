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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelTest {
    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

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
