package com.example.hcmusroommap.domain.model

import com.example.hcmusroommap.geometry.WorldRect

/** A non-room feature of the campus map. */
enum class DecorationKind { ROAD, GATE, YARD, PARKING, CANTEEN, TREES, OFFICE, STUDY_AREA }

/** A labeled, non-interactive area in world coordinates. */
data class Decoration(val kind: DecorationKind, val rect: WorldRect, val label: String?)

/** The expanded campus data with indexed room and building lookups. */
data class Campus(
    val worldWidth: Float,
    val worldHeight: Float,
    val buildings: List<Building>,
    val decorations: List<Decoration>,
) {
    val allRooms: List<Room> = buildings.flatMap { it.rooms }
    private val roomsById = allRooms.associateBy { it.id }
    private val buildingsById = buildings.associateBy { it.id }

    fun roomById(id: String): Room? = roomsById[id]
    fun building(id: String): Building? = buildingsById[id]
}
