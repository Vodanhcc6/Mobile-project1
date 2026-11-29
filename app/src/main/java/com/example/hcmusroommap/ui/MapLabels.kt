package com.example.hcmusroommap.ui

import android.content.Context
import com.example.hcmusroommap.R
import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.state.SheetSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MapLabels(private val context: Context) : SheetSummary.Strings {
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
    private val periodLabels = PeriodLabels(context.getString(R.string.period_label), context.getString(R.string.period_times))
    private val roomLabels = RoomLabels(context.getString(R.string.named_room_code), context.getString(R.string.room_summary))
    fun roomTitle(room: Room): String = roomLabels.title(room)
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
    fun periodLabel(start: Int, end: Int): String = periodLabels.label(start, end)
    fun periods(start: Int, end: Int): String = periodLabels.withTimes(start, end)
    fun day(dateValue: LocalDate, today: LocalDate): String {
        val date = dateValue.format(dateFormat)
        return when (dateValue) {
            today -> context.getString(R.string.today_date, date)
            today.plusDays(1) -> context.getString(R.string.tomorrow_date, date)
            else -> if (dateValue.dayOfWeek.value == 7) context.getString(R.string.sunday_date, date)
                else context.getString(R.string.weekday_date, dateValue.dayOfWeek.value + 1, date)
        }
    }
    fun slot(slot: TimeSlot, today: LocalDate): String = context.getString(R.string.slot_label,
        day(slot.date, today), periods(slot.startPeriod, slot.endPeriod))
    override fun occupancy(scope: String?, used: Int, total: Int) = context.getString(
        R.string.occupancy_summary, scope ?: context.getString(R.string.campus_scope), used, total)
    override fun room(room: Room, buildingName: String, status: RoomStatus) =
        roomLabels.summary(room, buildingName, type(room.type), status(status))
    override fun multiple(count: Int, capacity: Int) = context.getString(R.string.multi_summary, count, capacity)
}
