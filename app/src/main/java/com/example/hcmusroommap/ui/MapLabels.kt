package com.example.hcmusroommap.ui

import android.content.Context
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.state.SheetSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MapLabels(private val context: Context) : SheetSummary.Strings {
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    fun status(status: RoomStatus): String = context.getString(when (status) {
        RoomStatus.FREE -> R.string.status_free
        RoomStatus.BOOKED -> R.string.status_booked
        RoomStatus.MINE -> R.string.status_mine
        RoomStatus.UNAVAILABLE -> R.string.status_unavailable
    })
    fun type(type: RoomType): String = context.getString(when (type) {
        RoomType.LECTURE -> R.string.type_lecture
        RoomType.COMPUTER_LAB -> R.string.type_computer
        RoomType.LAB -> R.string.type_lab
        RoomType.LIBRARY -> R.string.type_library
        RoomType.HALL -> R.string.type_hall
    })
    fun periods(start: Int, end: Int): String = context.getString(R.string.period_times, start, end,
        Periods.table[start - 1].start.format(timeFormat), Periods.table[end - 1].end.format(timeFormat))
    fun slot(slot: TimeSlot, today: LocalDate): String {
        val date = slot.date.format(dateFormat)
        val day = when (slot.date) {
            today -> context.getString(R.string.today_date, date)
            today.plusDays(1) -> context.getString(R.string.tomorrow_date, date)
            else -> if (slot.date.dayOfWeek.value == 7) context.getString(R.string.sunday_date, date)
                else context.getString(R.string.weekday_date, slot.date.dayOfWeek.value + 1, date)
        }
        return context.getString(R.string.slot_label, day,
            context.getString(R.string.period_range, slot.startPeriod, slot.endPeriod),
            Periods.table[slot.startPeriod - 1].start.format(timeFormat),
            Periods.table[slot.endPeriod - 1].end.format(timeFormat))
    }
    override fun occupancy(scope: String?, used: Int, total: Int) = context.getString(
        R.string.occupancy_summary, scope ?: context.getString(R.string.campus_scope), used, total)
    override fun room(room: Room, buildingName: String, status: RoomStatus) = context.getString(
        R.string.room_summary, room.code, buildingName, room.floor, type(room.type), room.capacity, status(status))
    override fun multiple(count: Int, capacity: Int) = context.getString(R.string.multi_summary, count, capacity)
}
