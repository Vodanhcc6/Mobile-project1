package com.example.hcmusroommap.data

import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.TimeSlot
import java.time.LocalDate

/** Holds campus data, 21 days of generated history/schedules, and in-memory user bookings. */
class CampusRepository(json: String, generator: BookingGenerator, today: LocalDate) {
    val campus = CampusJsonParser().parse(json)
    private val generatedBookings = generator.generate(campus, today.minusDays(7), 21)
    private val myBookings = mutableListOf<Booking>()

    /** A snapshot including both generated and user bookings. */
    val bookings: List<Booking> get() = generatedBookings + myBookings

    fun myBookings(): List<Booking> = myBookings.toList()

    /** Adds one booking per distinct room ID; availability policy belongs to the caller. */
    fun addMyBookings(roomIds: Collection<String>, slot: TimeSlot, purpose: String) {
        val ids = roomIds.toSet()
        ids.forEach { require(campus.roomById(it) != null) { "Unknown room id: $it" } }
        myBookings += ids.map {
            Booking(it, slot.date, slot.startPeriod, slot.endPeriod, BookingOwner.ME, purpose)
        }
    }

    fun bookingsFor(roomId: String): List<Booking> = bookings.filter { it.roomId == roomId }
    fun bookingsOn(date: LocalDate): List<Booking> = bookings.filter { it.date == date }
}
