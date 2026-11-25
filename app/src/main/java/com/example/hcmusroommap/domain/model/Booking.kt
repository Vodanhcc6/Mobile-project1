package com.example.hcmusroommap.domain.model

import java.time.LocalDate

/** Whether a booking belongs to the current user or another campus user. */
enum class BookingOwner { OTHER, ME }

/** A reservation whose start and end periods are inclusive. */
data class Booking(
    val roomId: String,
    val date: LocalDate,
    val startPeriod: Int,
    val endPeriod: Int,
    val owner: BookingOwner,
    val purpose: String,
) {
    init {
        require(startPeriod in 1..12 && endPeriod in startPeriod..12) {
            "Booking periods must satisfy 1 <= start <= end <= 12"
        }
    }
}
