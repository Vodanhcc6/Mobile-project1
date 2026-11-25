package com.example.hcmusroommap.data

import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.Campus
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/** Generates non-overlapping mock bookings independently for each seed, room ID, and date. */
class BookingGenerator(private val seed: Long = 2024L) {
    private val purposes = listOf("Lý thuyết", "Thực hành", "Seminar", "Họp CLB", "Thi giữa kỳ")

    fun generate(campus: Campus, from: LocalDate, days: Int): List<Booking> {
        require(days >= 0) { "days must not be negative" }
        return buildList {
            campus.buildings.forEach { building ->
                building.rooms.filterNot { it.maintenance }.forEach { room ->
                    repeat(days) { day ->
                        val date = from.plusDays(day.toLong())
                        // Explicit polynomial hash keeps the seed independent of runtime object identity.
                        val roomHash = room.id.fold(0L) { hash, char -> hash * 31 + char.code }
                        val random = Random(seed * 31 + roomHash * 1_000_003 + date.toEpochDay())
                        val probability = building.busyRate * if (date.dayOfWeek == DayOfWeek.SUNDAY) 0.2 else 1.0
                        var period = 1
                        while (period <= 12) {
                            if (random.nextDouble() < probability) {
                                val end = (period + random.nextInt(2, 5) - 1).coerceAtMost(12)
                                add(Booking(room.id, date, period, end, BookingOwner.OTHER, purposes.random(random)))
                                period = end + 1
                            } else {
                                period++
                            }
                        }
                    }
                }
            }
        }
    }
}
