package com.example.hcmusroommap.state

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.domain.model.Periods
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.geometry.CameraSnapshot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

class MapViewModel(
    val repository: CampusRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val reducer = MapReducer(repository.campus)
    private val mutableState = MutableStateFlow(restoreState())
    val state = mutableState.asStateFlow()
    private val mutableEffects = MutableSharedFlow<Effect>(extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val effects = mutableEffects.asSharedFlow()

    init { persist(state.value) }

    val cameraSnapshot: CameraSnapshot? get() = savedState.get<FloatArray>(CAMERA)?.let {
        if (it.size == 3) CameraSnapshot(it[0], it[1], it[2]) else null
    }

    fun toggleRoom(id: String) = accept(reducer.toggleRoom(state.value, id))
    fun focusBuilding(id: String) = accept(Reduction(reducer.focusBuilding(state.value, id)))
    fun exitFocus() = accept(Reduction(reducer.exitFocus(state.value)))
    fun withSlot(slot: TimeSlot) = accept(reducer.withSlot(state.value, slot, repository.bookings))
    fun saveCamera(snapshot: CameraSnapshot) {
        savedState[CAMERA] = floatArrayOf(snapshot.centerWorldX, snapshot.centerWorldY, snapshot.relScale)
    }

    private fun accept(result: Reduction) {
        mutableState.value = result.state
        persist(result.state)
        result.effects.forEach { mutableEffects.tryEmit(it) }
    }

    private fun restoreState(): MapState {
        val today = LocalDate.now(clock)
        val period = Periods.currentPeriod(LocalTime.now(clock))
        val fallback = TimeSlot(if (period == null) today.plusDays(1) else today, period ?: 1, period ?: 1)
        val slot = runCatching {
            TimeSlot(LocalDate.parse(savedState.get<String>(DATE) ?: return@runCatching fallback),
                savedState.get<Int>(START) ?: 1, savedState.get<Int>(END) ?: 1)
        }.getOrDefault(fallback)
        val initial = reducer.initial(slot, repository.bookings)
        return initial.copy(selectedIds = savedState.get<ArrayList<String>>(SELECTED).orEmpty()
            .distinct().filter { initial.statusMap[it] == RoomStatus.FREE },
            focusedBuildingId = savedState.get<String>(FOCUS)?.takeIf { repository.campus.building(it) != null })
    }

    private fun persist(state: MapState) {
        savedState[SELECTED] = ArrayList(state.selectedIds)
        savedState[FOCUS] = state.focusedBuildingId
        savedState[DATE] = state.slot.date.toString()
        savedState[START] = state.slot.startPeriod
        savedState[END] = state.slot.endPeriod
    }

    class Factory(private val repository: CampusRepository, private val clock: Clock = Clock.systemDefaultZone()) :
        ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            require(modelClass.isAssignableFrom(MapViewModel::class.java))
            return MapViewModel(repository, clock, extras.createSavedStateHandle()) as T
        }
    }

    companion object {
        const val SELECTED = "selectedIds"
        const val FOCUS = "focusedBuildingId"
        const val DATE = "slotDate"
        const val START = "slotStart"
        const val END = "slotEnd"
        const val CAMERA = "cameraSnapshot"
    }
}
