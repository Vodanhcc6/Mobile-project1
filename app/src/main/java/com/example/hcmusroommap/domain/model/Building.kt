package com.example.hcmusroommap.domain.model

import com.example.hcmusroommap.geometry.Vec2

enum class BuildingOrientation { HORIZONTAL, VERTICAL }
enum class AisleKind { CORRIDOR, STAIRS }
data class BuildingFootprint(val width: Float, val height: Float)
data class Aisle(val kind: AisleKind = AisleKind.CORRIDOR, val width: Float = 16f) {
    init { require(width.isFinite() && width > 0f) { "Aisle width must be positive and finite" } }
}

/** A building with rooms ordered by floor then index and a mock booking probability. */
data class Building(
    val id: String,
    val name: String,
    val floors: Int,
    val roomsPerFloor: Int,
    val origin: Vec2,
    val cellWidthFactor: Int,
    val rooms: List<Room>,
    val busyRate: Double = 0.5,
    val orientation: BuildingOrientation = BuildingOrientation.HORIZONTAL,
    val aisle: Aisle = Aisle(),
    val floorNames: Map<Int, String> = emptyMap(),
    val singleRoom: Boolean = false,
    val footprint: BuildingFootprint? = null,
)
