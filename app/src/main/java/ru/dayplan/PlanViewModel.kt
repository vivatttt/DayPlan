package ru.dayplan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal sealed interface PlanState {
    data object Loading : PlanState
    data object ReadFailed : PlanState

    class Ready(val date: LocalDate, events: List<Event>) : PlanState {
        val markedDays: Set<LocalDate> = events.mapTo(mutableSetOf()) { it.date }
        val dayEvents = events.filter { it.date == date }.sortedBy { it.start }
    }
}

internal enum class WriteStatus { Idle, Saving, Saved, Deleted, Failed }

internal class PlanViewModel(
    private val repository: PlanRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val selectedDay = savedState.getStateFlow("day", LocalDate.now().toEpochDay())
    private val reload = MutableStateFlow(0)
    private val writes = MutableStateFlow(WriteStatus.Idle)
    val writeStatus = writes.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<PlanState> = reload.flatMapLatest {
        combine<Long, List<Event>, PlanState>(selectedDay, repository.events) { day, events ->
            PlanState.Ready(LocalDate.ofEpochDay(day), events)
        }.catch { error ->
            if (error !is IOException) throw error
            emit(PlanState.ReadFailed)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState.Loading)

    fun retry() = reload.update { it + 1 }

    fun selectDay(date: LocalDate) {
        savedState["day"] = date.toEpochDay()
    }

    fun save(event: Event) = write(WriteStatus.Saved) { repository.save(event) }

    fun delete(id: String) = write(WriteStatus.Deleted) { repository.delete(id) }

    fun acknowledge(status: WriteStatus) {
        writes.compareAndSet(status, WriteStatus.Idle)
    }

    private fun write(success: WriteStatus, action: suspend () -> Unit) {
        if (!writes.compareAndSet(WriteStatus.Idle, WriteStatus.Saving)) return
        viewModelScope.launch {
            writes.value = try {
                action()
                success
            } catch (_: IOException) {
                WriteStatus.Failed
            }
        }
    }
}
