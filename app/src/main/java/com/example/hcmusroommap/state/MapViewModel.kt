package com.example.hcmusroommap.state

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.hcmusroommap.data.CampusRepository
import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.StatusResolver
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.Periods
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.geometry.CameraSnapshot
import com.example.hcmusroommap.ui.controls.FabPlacement
import com.example.hcmusroommap.ui.controls.FabPosition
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

    val resetButtonPosition: FabPosition get() = savedState.get<FloatArray>(RESET_FAB)?.let {
        if (it.size == 2) FabPosition(it[0].toInt(), it[1]) else null
    } ?: FabPlacement.DEFAULT

    fun saveResetButtonPosition(p: FabPosition) {
        savedState[RESET_FAB] = floatArrayOf(p.side.toFloat(), p.fraction)
    }

    fun toggleRoom(id: String) = accept(reducer.toggleRoom(state.value, id, repository.bookings))
    fun focusBuilding(id: String) = accept(Reduction(reducer.focusBuilding(state.value, id)))
    fun exitFocus() = accept(Reduction(reducer.exitFocus(state.value)))
    fun setSlot(slot: TimeSlot) = accept(reducer.withSlot(state.value, slot, repository.bookings))
    fun withSlot(slot: TimeSlot) = setSlot(slot)
    fun resetSlot() = setSlot(defaultSlot())
    fun setRoomSlot(id: String, slot: TimeSlot) {
        val today = LocalDate.now(clock)
        if (slot.date < today || slot.date > today.plusDays(13) || repository.campus.roomById(id) == null) return
        accept(Reduction(reducer.setRoomSlot(state.value, id, slot)))
    }
    fun openBooking(roomId: String, slot: TimeSlot) {
        val today = LocalDate.now(clock)
        if (slot.date < today || slot.date > today.plusDays(13) || repository.campus.roomById(roomId) == null) return
        val detailed = reducer.setDetailRoom(state.value, roomId)
        accept(Reduction(reducer.setRoomSlot(detailed, roomId, slot).copy(sheetExpanded = true)))
    }
    fun removeSelected(id: String) = accept(Reduction(reducer.removeSelected(state.value, id)))
    fun setFilter(criteria: FilterCriteria) = accept(Reduction(reducer.setFilter(state.value, criteria)))
    fun setDetailRoom(id: String) = accept(Reduction(reducer.setDetailRoom(state.value, id)))
    fun setSheetExpanded(expanded: Boolean) = accept(Reduction(state.value.copy(sheetExpanded = expanded)))

    fun bookSelected() {
        val current = state.value
        val today = LocalDate.now(clock)
        val period = Periods.currentPeriod(LocalTime.now(clock)) ?: 13
        if (current.selectedIds.isEmpty()) return
        if (current.selectedIds.any {
                val slot = current.slotOf(it)
                slot.date < today || (slot.date == today && slot.endPeriod < period)
            }) {
            mutableEffects.tryEmit(Effect.PastSlotRejected)
            return
        }
        val bookings = repository.bookings
        val blocked = current.selectedIds.filter {
            StatusResolver.status(repository.campus.roomById(it)!!, current.slotOf(it), bookings) != RoomStatus.FREE
        }
        if (blocked.isNotEmpty()) {
            mutableEffects.tryEmit(Effect.BookingBlocked(blocked.map { repository.campus.roomById(it)!!.code }))
            return
        }
        current.selectedIds.forEach { repository.addMyBookings(listOf(it), current.slotOf(it), MOCK_PURPOSE) }
        savedState[BOOKINGS] = ArrayList(repository.bookings.filter { it.owner == BookingOwner.ME }.map {
            "${it.roomId}|${it.date}|${it.startPeriod}|${it.endPeriod}"
        }.distinct())
        val next = reducer.withSlot(current.copy(selectedIds = emptyList()), current.slot, repository.bookings).state
        accept(Reduction(next, listOf(Effect.BookingCompleted(current.selectedIds.map {
            repository.campus.roomById(it)!!.code to current.slotOf(it)
        }))))
    }
    fun saveCamera(snapshot: CameraSnapshot) {
        savedState[CAMERA] = floatArrayOf(snapshot.centerWorldX, snapshot.centerWorldY, snapshot.relScale)
    }

    private fun accept(result: Reduction) {
        val next = withDetail(result.state)
        mutableState.value = next
        persist(next)
        result.effects.forEach { mutableEffects.tryEmit(it) }
    }

    private fun defaultSlot(): TimeSlot {
        val today = LocalDate.now(clock)
        val period = Periods.currentPeriod(LocalTime.now(clock))
        return TimeSlot(if (period == null) today.plusDays(1) else today, period ?: 1, period ?: 1)
    }

    private fun withDetail(state: MapState): MapState {
        val today = LocalDate.now(clock)
        val retained = state.copy(roomSlots = state.roomSlots.filterKeys { it in state.selectedIds || it == state.detailRoomId },
            myBookings = repository.myBookings().filter { it.date >= today }
                .distinctBy { listOf(it.roomId, it.date, it.startPeriod, it.endPeriod) }
                .sortedWith(compareBy<com.example.hcmusroommap.domain.model.Booking> { it.date }
                    .thenBy { it.startPeriod }.thenBy { it.roomId }),
            selectedStatuses = state.selectedIds.associateWith {
                StatusResolver.status(repository.campus.roomById(it)!!, state.slotOf(it), repository.bookingsFor(it))
            })
        val room = retained.detailRoomId?.let { repository.campus.roomById(it) }
            ?: return retained.copy(detailStatus = null, detailPeriods = emptyList(), detailHistory = emptyList())
        val bookings = repository.bookingsFor(room.id)
        val slot = retained.slotOf(room.id)
        return retained.copy(detailStatus = StatusResolver.status(room, slot, bookings), detailPeriods = (1..12).map {
            StatusResolver.status(room, TimeSlot(slot.date, it, it), bookings)
        }, detailHistory = bookings.filter { it.date >= today.minusDays(6) && it.date <= today }
            .sortedWith(compareByDescending<com.example.hcmusroommap.domain.model.Booking> { it.date }
                .thenByDescending { it.startPeriod }.thenByDescending { it.endPeriod }).take(20))
    }

    private fun restoreState(): MapState {
        savedState.get<ArrayList<String>>(BOOKINGS).orEmpty().distinct().forEach { encoded ->
            runCatching {
                val parts = encoded.split('|')
                val slot = TimeSlot(LocalDate.parse(parts[1]), parts[2].toInt(), parts[3].toInt())
                if (repository.bookingsFor(parts[0]).none { it.owner == BookingOwner.ME &&
                        it.date == slot.date && it.startPeriod == slot.startPeriod && it.endPeriod == slot.endPeriod })
                    repository.addMyBookings(listOf(parts[0]), slot, MOCK_PURPOSE)
            }
        }
        val fallback = defaultSlot()
        val slot = runCatching {
            TimeSlot(LocalDate.parse(savedState.get<String>(DATE) ?: return@runCatching fallback),
                savedState.get<Int>(START) ?: 1, savedState.get<Int>(END) ?: 1)
        }.getOrDefault(fallback)
        val initial = reducer.initial(slot, repository.bookings)
        val pins = (savedState.get<Any?>(ROOM_SLOTS) as? List<*>).orEmpty().mapNotNull { encoded ->
            runCatching {
                val parts = (encoded as String).split('|')
                require(parts.size == 4 && repository.campus.roomById(parts[0]) != null)
                val pin = TimeSlot(LocalDate.parse(parts[1]), parts[2].toInt(), parts[3].toInt())
                parts[0] to pin
            }.getOrNull()
        }.toMap()
        val restored = initial.copy(selectedIds = savedState.get<ArrayList<String>>(SELECTED).orEmpty()
            .distinct().filter { it in pins || initial.statusMap[it] == RoomStatus.FREE }, roomSlots = pins,
            focusedBuildingId = savedState.get<String>(FOCUS)?.takeIf { repository.campus.building(it) != null },
            detailRoomId = savedState.get<String>(DETAIL)?.takeIf { repository.campus.roomById(it) != null },
            sheetExpanded = savedState[SHEET] ?: false)
        val criteria = FilterCriteria(
            buildingIds = savedState.get<ArrayList<String>>(BUILDINGS).orEmpty().filter { repository.campus.building(it) != null }.toSet(),
            types = savedState.get<ArrayList<String>>(TYPES).orEmpty().mapNotNull { runCatching { RoomType.valueOf(it) }.getOrNull() }.toSet(),
            statuses = savedState.get<ArrayList<String>>(STATUSES).orEmpty().mapNotNull { runCatching { RoomStatus.valueOf(it) }.getOrNull() }.toSet(),
            query = savedState[QUERY] ?: "")
        return withDetail(reducer.setFilter(restored, criteria))
    }

    private fun persist(state: MapState) {
        savedState[SELECTED] = ArrayList(state.selectedIds)
        savedState[ROOM_SLOTS] = ArrayList(state.roomSlots.map { (id, slot) ->
            "$id|${slot.date}|${slot.startPeriod}|${slot.endPeriod}"
        })
        savedState[FOCUS] = state.focusedBuildingId
        savedState[DATE] = state.slot.date.toString()
        savedState[START] = state.slot.startPeriod
        savedState[END] = state.slot.endPeriod
        savedState[DETAIL] = state.detailRoomId
        savedState[SHEET] = state.sheetExpanded
        savedState[BUILDINGS] = ArrayList(state.filter.buildingIds)
        savedState[TYPES] = ArrayList(state.filter.types.map { it.name })
        savedState[STATUSES] = ArrayList(state.filter.statuses.map { it.name })
        savedState[QUERY] = state.filter.query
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
        const val RESET_FAB = "resetFabPosition"
        const val DETAIL = "detailRoomId"
        const val SHEET = "sheetExpanded"
        const val BUILDINGS = "filterBuildings"
        const val TYPES = "filterTypes"
        const val STATUSES = "filterStatuses"
        const val QUERY = "filterQuery"
        const val BOOKINGS = "myBookings"
        const val ROOM_SLOTS = "roomSlots"
        private const val MOCK_PURPOSE = "Đặt phòng mẫu"
    }
}
