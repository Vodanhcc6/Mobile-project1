package com.example.hcmusroommap.domain

import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.Building
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot

/** Heat levels at 40%, 70%, and 90% room usage. */
enum class OccupancyLevel { LOW, MEDIUM, HIGH, FULL }

/** Used rooms and all rooms, including maintenance rooms in the total. */
data class Occupancy(val used: Int, val total: Int, val level: OccupancyLevel)

/** Calculates occupancy from shared statuses or directly from a selected time slot. */
object OccupancyCalculator {
    fun forBuilding(building: Building, statusMap: Map<String, RoomStatus>): Occupancy =
        calculate(building.rooms, statusMap)

    fun forCampus(campus: Campus, statusMap: Map<String, RoomStatus>): Occupancy =
        calculate(campus.allRooms, statusMap)

    fun forBuilding(building: Building, slot: TimeSlot, bookings: List<Booking>): Occupancy {
        val byRoom = bookings.groupBy { it.roomId }
        val statuses = building.rooms.associate {
            it.id to StatusResolver.status(it, slot, byRoom[it.id].orEmpty())
        }
        return forBuilding(building, statuses)
    }

    fun forCampus(campus: Campus, slot: TimeSlot, bookings: List<Booking>): Occupancy =
        forCampus(campus, StatusResolver.statusMap(campus, slot, bookings))

    private fun calculate(rooms: List<Room>, statuses: Map<String, RoomStatus>): Occupancy {
        val used = rooms.count { statuses[it.id] == RoomStatus.BOOKED || statuses[it.id] == RoomStatus.MINE }
        val total = rooms.size
        val ratio = if (total == 0) 0.0 else used.toDouble() / total
        val level = when {
            ratio < 0.40 -> OccupancyLevel.LOW
            ratio < 0.70 -> OccupancyLevel.MEDIUM
            ratio < 0.90 -> OccupancyLevel.HIGH
            else -> OccupancyLevel.FULL
        }
        return Occupancy(used, total, level)
    }
}
