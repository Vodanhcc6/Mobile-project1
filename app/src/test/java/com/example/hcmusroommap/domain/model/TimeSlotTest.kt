package com.example.hcmusroommap.domain.model

import com.example.hcmusroommap.testDate
import org.junit.Assert.*
import org.junit.Test

/** Validates the one-based inclusive period range contract. */
class TimeSlotTest {
    @Test fun rejectsOutOfBoundsAndReversedRanges() {
        listOf(0 to 1, 1 to 13, 13 to 13, 5 to 3, 1 to 0).forEach { (start, end) ->
            assertThrows(IllegalArgumentException::class.java) { TimeSlot(testDate, start, end) }
        }
        assertEquals(1, TimeSlot(testDate, 1, 12).startPeriod)
        assertEquals(12, TimeSlot(testDate, 12, 12).endPeriod)
    }

    @Test fun overlapsInclusivelyOnlyOnSameDate() {
        val booking = Booking("I61", testDate, 5, 6, BookingOwner.OTHER, "Class")
        assertTrue(TimeSlot(testDate, 3, 5).overlaps(booking))
        assertTrue(TimeSlot(testDate, 6, 8).overlaps(booking))
        assertTrue(TimeSlot(testDate, 5, 5).overlaps(booking))
        assertFalse(TimeSlot(testDate, 3, 4).overlaps(booking))
        assertFalse(TimeSlot(testDate, 7, 9).overlaps(booking))
        assertFalse(TimeSlot(testDate.plusDays(1), 5, 6).overlaps(booking))
    }
}
