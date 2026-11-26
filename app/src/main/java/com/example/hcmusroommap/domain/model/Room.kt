package com.example.hcmusroommap.domain.model

/** The room's primary use. */
enum class RoomType { LECTURE, COMPUTER_LAB, LAB, LIBRARY, HALL }

/** Availability in a selected time slot; selection is a separate concern. */
enum class RoomStatus { FREE, BOOKED, MINE, UNAVAILABLE }

/** A room with a stable code as its ID and one-based floor and index. */
data class Room(
    val id: String,
    val code: String,
    val buildingId: String,
    val floor: Int,
    val index: Int,
    val type: RoomType,
    val capacity: Int,
    val maintenance: Boolean,
    val name: String? = null,
)
