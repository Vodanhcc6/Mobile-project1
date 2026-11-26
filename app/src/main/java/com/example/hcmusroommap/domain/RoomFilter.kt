package com.example.hcmusroommap.domain

import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.RoomType

/** Constraints combined with AND; values within a set are alternatives. */
data class FilterCriteria(
    val buildingIds: Set<String> = emptySet(),
    val types: Set<RoomType> = emptySet(),
    val statuses: Set<RoomStatus> = emptySet(),
    val query: String = "",
) {
    val isActive: Boolean get() =
        buildingIds.isNotEmpty() || types.isNotEmpty() || statuses.isNotEmpty() || query.isNotBlank()
}

/** Matches rooms by building, type, status, and a trimmed case-insensitive code or name substring. */
object RoomFilter {
    fun matches(room: Room, status: RoomStatus, criteria: FilterCriteria): Boolean =
        (criteria.buildingIds.isEmpty() || room.buildingId in criteria.buildingIds) &&
            (criteria.types.isEmpty() || room.type in criteria.types) &&
            (criteria.statuses.isEmpty() || status in criteria.statuses) &&
            (room.code.contains(criteria.query.trim(), ignoreCase = true) ||
                room.name?.contains(criteria.query.trim(), ignoreCase = true) == true)

    /** Requires a status for every campus room, normally supplied by StatusResolver. */
    fun matchingIds(campus: Campus, statusMap: Map<String, RoomStatus>, criteria: FilterCriteria): Set<String> =
        campus.allRooms.filter { matches(it, statusMap.getValue(it.id), criteria) }
            .mapTo(linkedSetOf()) { it.id }
}
