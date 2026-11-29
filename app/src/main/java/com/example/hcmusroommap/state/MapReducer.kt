package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.OccupancyCalculator
import com.example.hcmusroommap.domain.RoomFilter
import com.example.hcmusroommap.domain.FilterCriteria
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

    fun toggleRoom(state: MapState, id: String, bookings: List<Booking>): Reduction {
        val room = campus.roomById(id) ?: return Reduction(state)
        val detailed = setDetailRoom(state, id)
        if (id in state.selectedIds) return Reduction(detailed.copy(selectedIds = state.selectedIds - id))
        val status = if (id in state.roomSlots) StatusResolver.status(room, state.slotOf(id), bookings)
            else state.statusMap.getValue(id)
        if (status != RoomStatus.FREE || state.matchingIds?.contains(id) == false)
            return Reduction(detailed, listOf(Effect.ShowRoomInfo(id, status)))
        return Reduction(detailed.copy(selectedIds = state.selectedIds + id))
    }

    fun removeSelected(state: MapState, id: String): MapState = state.copy(selectedIds = state.selectedIds - id)
    fun setRoomSlot(state: MapState, id: String, slot: TimeSlot): MapState =
        if (campus.roomById(id) == null) state else state.copy(roomSlots =
            if (slot == state.slot) state.roomSlots - id else state.roomSlots + (id to slot))
    fun setDetailRoom(state: MapState, id: String): MapState =
        if (campus.roomById(id) == null) state else state.copy(detailRoomId = id)
    fun setFilter(state: MapState, criteria: FilterCriteria): MapState = state.copy(filter = criteria,
        matchingIds = if (criteria.isActive) RoomFilter.matchingIds(campus, state.statusMap, criteria) else null)

    fun focusBuilding(state: MapState, id: String): MapState =
        if (campus.building(id) == null) state else state.copy(focusedBuildingId = id)
    fun exitFocus(state: MapState): MapState = state.copy(focusedBuildingId = null)

    fun withSlot(state: MapState, slot: TimeSlot, bookings: List<Booking>): Reduction {
        val updated = initial(slot, bookings)
        val pruned = state.selectedIds.filter { it !in state.roomSlots && updated.statusMap[it] != RoomStatus.FREE }
        val next = state.copy(slot = slot, statusMap = updated.statusMap, occupancy = updated.occupancy,
            campusOccupancy = updated.campusOccupancy, selectedIds = state.selectedIds - pruned.toSet(),
            matchingIds = if (state.filter.isActive) RoomFilter.matchingIds(campus, updated.statusMap, state.filter) else null)
        return Reduction(next, if (pruned.isEmpty()) emptyList() else
            listOf(Effect.SelectionPruned(pruned.map { campus.roomById(it)?.code ?: it })))
    }
}
