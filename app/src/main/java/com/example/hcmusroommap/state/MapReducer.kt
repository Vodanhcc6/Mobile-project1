package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.OccupancyCalculator
import com.example.hcmusroommap.domain.RoomFilter
import com.example.hcmusroommap.domain.StatusResolver
import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot

class MapReducer(private val campus: Campus) {
    fun initial(slot: TimeSlot, bookings: List<Booking>): MapState {
        val statuses = StatusResolver.statusMap(campus, slot, bookings)
        return MapState(slot = slot, statusMap = statuses,
            occupancy = campus.buildings.associate { it.id to OccupancyCalculator.forBuilding(it, statuses) },
            campusOccupancy = OccupancyCalculator.forCampus(campus, statuses))
    }

    fun toggleRoom(state: MapState, id: String): Reduction {
        if (id in state.selectedIds) return Reduction(state.copy(selectedIds = state.selectedIds - id))
        val status = state.statusMap[id] ?: return Reduction(state)
        if (status != RoomStatus.FREE || state.matchingIds?.contains(id) == false)
            return Reduction(state, listOf(Effect.ShowRoomInfo(id, status)))
        return Reduction(state.copy(selectedIds = state.selectedIds + id))
    }

    fun focusBuilding(state: MapState, id: String): MapState =
        if (campus.building(id) == null) state else state.copy(focusedBuildingId = id)
    fun exitFocus(state: MapState): MapState = state.copy(focusedBuildingId = null)

    fun withSlot(state: MapState, slot: TimeSlot, bookings: List<Booking>): Reduction {
        val updated = initial(slot, bookings)
        val pruned = state.selectedIds.filter { updated.statusMap[it] != RoomStatus.FREE }
        val next = state.copy(slot = slot, statusMap = updated.statusMap, occupancy = updated.occupancy,
            campusOccupancy = updated.campusOccupancy, selectedIds = state.selectedIds - pruned.toSet(),
            matchingIds = if (state.filter.isActive) RoomFilter.matchingIds(campus, updated.statusMap, state.filter) else null)
        return Reduction(next, if (pruned.isEmpty()) emptyList() else
            listOf(Effect.SelectionPruned(pruned.map { campus.roomById(it)?.code ?: it })))
    }
}
