package com.example.hcmusroommap.state

import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomStatus

/** Pure presentation logic. Android supplies resource-backed strings; JVM tests supply templates. */
data class SheetSummary(val text: String, val showSlot: Boolean, val canBook: Boolean) {
    interface Strings {
        fun occupancy(scope: String?, used: Int, total: Int): String
        fun room(room: Room, buildingName: String, status: RoomStatus): String
        fun multiple(count: Int, capacity: Int): String
    }

    companion object {
        fun from(state: MapState, campus: Campus, strings: Strings): SheetSummary {
            val rooms = state.selectedIds.distinct().mapNotNull(campus::roomById)
            val text = when (rooms.size) {
                0 -> {
                    val building = state.focusedBuildingId?.let(campus::building)
                    val occupancy = building?.let { state.occupancy.getValue(it.id) } ?: state.campusOccupancy
                    strings.occupancy(building?.name, occupancy.used, occupancy.total)
                }
                1 -> rooms.single().let { strings.room(it, campus.building(it.buildingId)!!.name,
                    state.selectedStatuses[it.id] ?: state.statusMap.getValue(it.id)) }
                else -> strings.multiple(rooms.size, rooms.sumOf { it.capacity })
            }
            return SheetSummary(text, rooms.isEmpty(), rooms.isNotEmpty())
        }
    }
}
