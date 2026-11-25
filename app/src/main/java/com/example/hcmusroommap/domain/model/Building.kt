package com.example.hcmusroommap.domain.model

import com.example.hcmusroommap.geometry.Vec2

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
)
