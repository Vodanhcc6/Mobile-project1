package com.example.hcmusroommap.domain

import com.example.hcmusroommap.building
import com.example.hcmusroommap.campus
import com.example.hcmusroommap.data.BookingGenerator
import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.room
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

/** U5: exact occupancy counts, threshold boundaries, and real campus totals. */
class OccupancyCalculatorTest {
    @Test fun countsBookedAndMineOnceAndIncludesMaintenanceInTotal() {
        val rooms = listOf(room("T11"), room("T12"), room("T13"), room("T14", true), room("T15"))
        val building = building(rooms)
        val other = Booking("T11", testDate, 2, 4, BookingOwner.OTHER, "Class")
        val bookings = listOf(other, other.copy(owner = BookingOwner.ME),
            other.copy(roomId = "T12", owner = BookingOwner.ME), other.copy(roomId = "T14"),
            other.copy(roomId = "T15", date = testDate.plusDays(1)))
        val slot = TimeSlot(testDate, 1, 3)
        val expected = Occupancy(2, 5, OccupancyLevel.MEDIUM)
        assertEquals(expected, OccupancyCalculator.forBuilding(building, slot, bookings))
        assertEquals(expected, OccupancyCalculator.forCampus(campus(building), slot, bookings))
    }

    @Test fun thresholdsAreExact() {
        val building = building((1..100).map { room("T$it") })
        val cases = mapOf(0 to OccupancyLevel.LOW, 39 to OccupancyLevel.LOW,
            40 to OccupancyLevel.MEDIUM, 69 to OccupancyLevel.MEDIUM, 70 to OccupancyLevel.HIGH,
            89 to OccupancyLevel.HIGH, 90 to OccupancyLevel.FULL, 100 to OccupancyLevel.FULL)
        cases.forEach { (used, level) ->
            val statuses = building.rooms.mapIndexed { index, room ->
                room.id to if (index < used) RoomStatus.BOOKED else RoomStatus.FREE
            }.toMap()
            assertEquals(Occupancy(used, 100, level), OccupancyCalculator.forBuilding(building, statuses))
        }
        assertEquals(Occupancy(0, 0, OccupancyLevel.LOW), OccupancyCalculator.forCampus(campus(), emptyMap()))
        assertEquals(Occupancy(0, 0, OccupancyLevel.LOW), OccupancyCalculator.forBuilding(building(emptyList()), emptyMap()))
    }

    @Test fun realCampusHas218RoomsAndValidBuildingTotals() {
        val campus = realCampus()
        val slot = TimeSlot(testDate, 1, 3)
        val bookings = BookingGenerator().generate(campus, testDate, 1)
        val statuses = StatusResolver.statusMap(campus, slot, bookings)
        val total = OccupancyCalculator.forCampus(campus, statuses)
        assertEquals(218, total.total)
        assertTrue(total.used in 0..total.total)
        val buildings = campus.buildings.map { OccupancyCalculator.forBuilding(it, statuses) }
        buildings.forEach { assertTrue(it.used in 0..it.total) }
        assertEquals(total.used, buildings.sumOf { it.used })
        assertEquals(total.total, buildings.sumOf { it.total })
    }
}
