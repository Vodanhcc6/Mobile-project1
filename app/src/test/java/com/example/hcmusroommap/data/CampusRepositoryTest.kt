package com.example.hcmusroommap.data

import com.example.hcmusroommap.campusJson
import com.example.hcmusroommap.domain.StatusResolver
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot
import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

/** Checks the history window and consistent access to in-memory user bookings. */
class CampusRepositoryTest {
    @Test fun repositoryGeneratesTheInclusive21DayWindow() {
        val repository = CampusRepository(campusJson(), BookingGenerator(), testDate)
        assertEquals(BookingGenerator().generate(repository.campus, testDate.minusDays(7), 21), repository.bookings)
        assertEquals((0L..20L).map { testDate.minusDays(7).plusDays(it) }.toSet(), repository.bookings.map { it.date }.toSet())
    }

    @Test fun myBookingsAreVisibleInEveryQueryAndStatus() {
        val repository = CampusRepository(campusJson(), BookingGenerator(), testDate)
        val snapshot = repository.bookings
        val slot = TimeSlot(testDate, 1, 3)
        repository.addMyBookings(listOf("C23A", "I61", "I61"), slot, "Study group")
        assertEquals(snapshot.size + 2, repository.bookings.size)
        val mine = repository.bookings.filter { it.owner == BookingOwner.ME }
        assertEquals(setOf("C23A", "I61"), mine.map { it.roomId }.toSet())
        assertTrue(mine.all { it.date == testDate && it.startPeriod == 1 && it.endPeriod == 3 && it.purpose == "Study group" })
        assertTrue(repository.bookingsOn(testDate).containsAll(mine))
        mine.forEach {
            assertTrue(repository.bookingsFor(it.roomId).contains(it))
            assertEquals(RoomStatus.MINE, StatusResolver.status(repository.campus.roomById(it.roomId)!!, slot, repository.bookings))
        }
        assertTrue(repository.bookingsFor("unknown").isEmpty())
        assertTrue(repository.bookingsOn(testDate.plusYears(1)).isEmpty())
    }

    @Test fun unknownRoomIsRejectedWithoutPartialMutation() {
        val repository = CampusRepository(campusJson(), BookingGenerator(), testDate)
        val before = repository.bookings
        assertThrows(IllegalArgumentException::class.java) {
            repository.addMyBookings(listOf("I61", "unknown"), TimeSlot(testDate, 1, 3), "Study")
        }
        assertEquals(before, repository.bookings)
    }
}
