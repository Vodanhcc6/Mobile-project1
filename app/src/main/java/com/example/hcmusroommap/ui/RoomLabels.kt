package com.example.hcmusroommap.ui

import com.example.hcmusroommap.domain.model.Room

/** Resource-backed room descriptions shared by detail, selection, and accessibility. */
class RoomLabels(private val namedCodeTemplate: String, private val summaryTemplate: String) {
    fun title(room: Room): String = room.name?.let { namedCodeTemplate.format(room.code, it) } ?: room.code

    fun summary(room: Room, buildingName: String, type: String, status: String): String =
        summaryTemplate.format(title(room), buildingName, room.floor, type, room.capacity, status)
}
