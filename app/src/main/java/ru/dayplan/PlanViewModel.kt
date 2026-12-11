package ru.dayplan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal sealed interface PlanState {
    data object Loading : PlanState
    data object ReadFailed : PlanState

    class Ready(val date: LocalDate, events: List<Event>, now: LocalDateTime) : PlanState {
        private val schedule = DaySchedule(date, events)
        val today = now.toLocalDate()
        val markedDays: Set<LocalDate> = events.mapTo(mutableSetOf()) { it.date }
        val dayEvents = schedule.visits
        val activeEventId = schedule.activeEventId(now)
    }
}

internal enum class WriteStatus { Idle, Saving, Saved, Deleted, Completed, Failed }

@OptIn(ExperimentalCoroutinesApi::class)
internal class PlanViewModel(
    private val repository: PlanRepository,
    private val savedState: SavedStateHandle,
    private val now: () -> LocalDateTime = { LocalDateTime.now() },
) : ViewModel() {
    private val selectedDay = savedState.getStateFlow("day", now().toLocalDate().toEpochDay())
    private val reload = MutableStateFlow(0)
    private val clockRefresh = MutableStateFlow(0)
    private val writes = MutableStateFlow(WriteStatus.Idle)
    val writeStatus = writes.asStateFlow()

    // Wake at local minute boundaries, including midnight. Re-read the zone on every tick.
    private val minutes = clockRefresh.flatMapLatest {
        flow {
            while (true) {
                val moment = now()
                emit(moment.truncatedTo(ChronoUnit.MINUTES))
                delay(60_000L - moment.second * 1_000L - moment.nano / 1_000_000)
            }
        }
    }.distinctUntilChanged()

    val state: StateFlow<PlanState> = reload.flatMapLatest {
        combine<Long, List<Event>, LocalDateTime, PlanState>(selectedDay, repository.events, minutes) { day, events, minute ->
            PlanState.Ready(LocalDate.ofEpochDay(day), events, minute)
        }.catch { error ->
            if (error !is IOException) throw error
            emit(PlanState.ReadFailed)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState.Loading)

    fun retry() = reload.update { it + 1 }

    fun refreshTime() = clockRefresh.update { it + 1 }

    fun selectDay(date: LocalDate) {
        savedState["day"] = date.toEpochDay()
    }

    fun save(event: Event) = write {
        repository.save(event)
        WriteStatus.Saved
    }

    fun delete(id: String) = write {
        repository.delete(id)
        WriteStatus.Deleted
    }

    fun complete(id: String) = write {
        val completed = repository.complete(id, now)
        refreshTime()
        if (completed) WriteStatus.Completed else WriteStatus.Idle
    }

    fun acknowledge(status: WriteStatus) {
        writes.compareAndSet(status, WriteStatus.Idle)
    }

    private fun write(action: suspend () -> WriteStatus) {
        if (!writes.compareAndSet(WriteStatus.Idle, WriteStatus.Saving)) return
        viewModelScope.launch {
            writes.value = try {
                action()
            } catch (_: IOException) {
                WriteStatus.Failed
            }
        }
    }
}
