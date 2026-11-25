package com.example.hcmusroommap.data

import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.testDate
import java.time.DayOfWeek
import org.junit.Assert.*
import org.junit.Test

/** Verifies stable room/date generation and schedule invariants on the real campus. */
class BookingGeneratorTest {
    private val campus = realCampus()

    @Test fun identicalSeedAndRangeAreReproducible() {
        assertEquals(BookingGenerator(2024).generate(campus, testDate, 21),
            BookingGenerator(2024).generate(campus, testDate, 21))
        assertNotEquals(BookingGenerator(2024).generate(campus, testDate, 7),
            BookingGenerator(2025).generate(campus, testDate, 7))
    }

    @Test fun overlappingRangesHaveIdenticalBookingsOnSharedDates() {
        val first = BookingGenerator().generate(campus, testDate.minusDays(7), 14)
        val second = BookingGenerator().generate(campus, testDate, 14)
        assertEquals(first.filter { it.date >= testDate }, second.filter { it.date < testDate.plusDays(7) })
    }

    @Test fun buildingAndRoomTraversalOrderDoesNotChangeBookings() {
        val original = BookingGenerator().generate(campus, testDate, 3).groupBy { it.roomId }
        val reordered = campus.copy(buildings = campus.buildings.reversed().map { it.copy(rooms = it.rooms.reversed()) })
        assertEquals(original, BookingGenerator().generate(reordered, testDate, 3).groupBy { it.roomId })
    }

    @Test fun bookingsAreValidNonOverlappingAndSkipMaintenance() {
        val bookings = BookingGenerator().generate(campus, testDate.minusDays(7), 21)
        assertTrue(bookings.isNotEmpty())
        bookings.forEach {
            assertFalse(campus.roomById(it.roomId)!!.maintenance)
            assertEquals(BookingOwner.OTHER, it.owner)
            assertTrue(it.startPeriod in 1..12 && it.endPeriod in it.startPeriod..12)
            val length = it.endPeriod - it.startPeriod + 1
            assertTrue(length in 2..4 || (length == 1 && it.endPeriod == 12))
            assertTrue(it.date >= testDate.minusDays(7) && it.date <= testDate.plusDays(13))
            assertTrue(it.purpose.isNotBlank())
        }
        bookings.groupBy { it.roomId to it.date }.values.forEach { roomDay ->
            roomDay.sortedBy { it.startPeriod }.zipWithNext().forEach { (left, right) ->
                assertTrue(left.endPeriod < right.startPeriod)
            }
        }
    }

    @Test fun sundaysHaveLowerMeanOccupiedPeriodsAcrossCampus() {
        val bookings = BookingGenerator().generate(campus, testDate, 56)
        val sunday = bookings.filter { it.date.dayOfWeek == DayOfWeek.SUNDAY }.sumOf { it.endPeriod - it.startPeriod + 1 }
        val weekdays = bookings.filter { it.date.dayOfWeek != DayOfWeek.SUNDAY }.sumOf { it.endPeriod - it.startPeriod + 1 }
        assertTrue("Sunday mean ${sunday / 8.0}, weekday mean ${weekdays / 48.0}", sunday / 8.0 < weekdays / 48.0)
    }

    @Test fun generationUsesJsonBusyRates() {
        val empty = campus.copy(buildings = campus.buildings.map { it.copy(busyRate = 0.0) })
        assertTrue(BookingGenerator().generate(empty, testDate, 7).isEmpty())
        val full = campus.copy(buildings = campus.buildings.map { it.copy(busyRate = 1.0) })
        val periods = BookingGenerator().generate(full, testDate, 1).sumOf { it.endPeriod - it.startPeriod + 1 }
        assertEquals(campus.allRooms.count { !it.maintenance } * 12, periods)
    }

    @Test fun zeroDaysIsEmptyAndNegativeDaysIsRejected() {
        assertTrue(BookingGenerator().generate(campus, testDate, 0).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { BookingGenerator().generate(campus, testDate, -1) }
    }
}
