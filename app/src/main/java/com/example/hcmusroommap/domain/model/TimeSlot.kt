package com.example.hcmusroommap.domain.model

import java.time.LocalDate

/** A validated inclusive period range on a single date. */
data class TimeSlot(val date: LocalDate, val startPeriod: Int, val endPeriod: Int) {
    init {
        require(startPeriod in 1..12 && endPeriod in startPeriod..12) {
            "Time slot periods must satisfy 1 <= start <= end <= 12"
        }
    }

    fun overlaps(b: Booking): Boolean =
        date == b.date && startPeriod <= b.endPeriod && b.startPeriod <= endPeriod
}
