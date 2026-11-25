package com.example.hcmusroommap.domain

import com.example.hcmusroommap.building
import com.example.hcmusroommap.campus
import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.room
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

/** U4: availability priority and inclusive period overlap. */
class StatusResolverTest {
    private val room = room()
    private val slot = TimeSlot(testDate, 5, 6)
    private val other = Booking(room.id, testDate, 3, 5, BookingOwner.OTHER, "Class")
    private val mine = other.copy(owner = BookingOwner.ME)

    @Test fun priorityIsMaintenanceThenMineThenBookedThenFree() {
        assertEquals(RoomStatus.FREE, StatusResolver.status(room, slot, emptyList()))
        assertEquals(RoomStatus.BOOKED, StatusResolver.status(room, slot, listOf(other)))
        assertEquals(RoomStatus.MINE, StatusResolver.status(room, slot, listOf(other, mine)))
        assertEquals(RoomStatus.MINE, StatusResolver.status(room, slot, listOf(mine, other)))
        assertEquals(RoomStatus.UNAVAILABLE, StatusResolver.status(room.copy(maintenance = true), slot, listOf(mine)))
        assertEquals(RoomStatus.UNAVAILABLE, StatusResolver.status(room.copy(maintenance = true), slot, listOf(other, mine)))
    }

    @Test fun overlapIncludesSharedPeriodButNotAdjacentPeriodsOrDifferentDates() {
        assertTrue(slot.overlaps(other))
        assertFalse(slot.overlaps(other.copy(endPeriod = 4)))
        assertFalse(slot.overlaps(other.copy(date = testDate.plusDays(1))))
        assertEquals(RoomStatus.FREE, StatusResolver.status(room, slot, listOf(other.copy(endPeriod = 4))))
        assertEquals(RoomStatus.FREE, StatusResolver.status(room, slot, listOf(mine.copy(date = testDate.minusDays(1)))))
        assertEquals(RoomStatus.FREE, StatusResolver.status(room, slot, listOf(mine.copy(roomId = "another"))))
    }

    @Test fun campusMapIsolatesRoomsAndIncludesAllStatuses() {
        val rooms = listOf(room, room("T12"), room("T13"), room("T14", maintenance = true))
        val bookings = listOf(other, mine.copy(roomId = "T12"), mine.copy(roomId = "T14"))
        assertEquals(
            mapOf("T11" to RoomStatus.BOOKED, "T12" to RoomStatus.MINE,
                "T13" to RoomStatus.FREE, "T14" to RoomStatus.UNAVAILABLE),
            StatusResolver.statusMap(campus(building(rooms)), slot, bookings),
        )
    }
}
