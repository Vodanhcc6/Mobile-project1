package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.Occupancy
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.domain.model.Booking

data class MapState(
    val slot: TimeSlot,
    val selectedIds: List<String> = emptyList(),
    val focusedBuildingId: String? = null,
    val statusMap: Map<String, RoomStatus>,
    val occupancy: Map<String, Occupancy>,
    val campusOccupancy: Occupancy,
    val filter: FilterCriteria = FilterCriteria(),
    val matchingIds: Set<String>? = null,
    val detailRoomId: String? = null,
    val sheetExpanded: Boolean = false,
    val detailPeriods: List<RoomStatus> = emptyList(),
    val detailHistory: List<Booking> = emptyList(),
    val roomSlots: Map<String, TimeSlot> = emptyMap(),
    val detailStatus: RoomStatus? = null,
    val selectedStatuses: Map<String, RoomStatus> = emptyMap(),
    val myBookings: List<Booking> = emptyList(),
) {
    fun slotOf(id: String) = roomSlots[id] ?: slot
}

sealed interface Effect {
    data class ShowRoomInfo(val id: String, val status: RoomStatus) : Effect
    data class SelectionPruned(val codes: List<String>) : Effect
    data object PastSlotRejected : Effect
    data class BookingBlocked(val codes: List<String>) : Effect
    data class BookingCompleted(val bookings: List<Pair<String, TimeSlot>>) : Effect
}

data class Reduction(val state: MapState, val effects: List<Effect> = emptyList())
