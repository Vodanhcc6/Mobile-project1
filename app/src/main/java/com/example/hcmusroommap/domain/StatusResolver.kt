package com.example.hcmusroommap.domain

import com.example.hcmusroommap.domain.model.Booking
import com.example.hcmusroommap.domain.model.BookingOwner
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomStatus
import com.example.hcmusroommap.domain.model.TimeSlot

/** Resolves availability with maintenance, own booking, and other booking priority. */
object StatusResolver {
    fun status(room: Room, slot: TimeSlot, bookings: List<Booking>): RoomStatus {
        if (room.maintenance) return RoomStatus.UNAVAILABLE
        var booked = false
        for (booking in bookings) {
            if (booking.roomId != room.id || !slot.overlaps(booking)) continue
            if (booking.owner == BookingOwner.ME) return RoomStatus.MINE
            booked = true
        }
        return if (booked) RoomStatus.BOOKED else RoomStatus.FREE
    }

    /** Groups bookings once, taking O(rooms + bookings) time across the campus. */
    fun statusMap(campus: Campus, slot: TimeSlot, bookings: List<Booking>): Map<String, RoomStatus> {
        val byRoom = bookings.groupBy { it.roomId }
        return campus.allRooms.associate { it.id to status(it, slot, byRoom[it.id].orEmpty()) }
    }
}
