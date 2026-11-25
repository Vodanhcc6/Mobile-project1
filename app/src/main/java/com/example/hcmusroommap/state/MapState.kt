package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.FilterCriteria
import com.example.hcmusroommap.domain.Occupancy
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot

data class MapState(
    val slot: TimeSlot,
    val selectedIds: List<String> = emptyList(),
    val focusedBuildingId: String? = null,
    val statusMap: Map<String, RoomStatus>,
    val occupancy: Map<String, Occupancy>,
    val campusOccupancy: Occupancy,
    val filter: FilterCriteria = FilterCriteria(),
    val matchingIds: Set<String>? = null,
)

sealed interface Effect {
    data class ShowRoomInfo(val id: String, val status: RoomStatus) : Effect
    data class SelectionPruned(val codes: List<String>) : Effect
}

data class Reduction(val state: MapState, val effects: List<Effect> = emptyList())
