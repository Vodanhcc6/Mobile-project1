package com.example.hcmusroommap

import com.example.hcmusroommap.data.CampusJsonParser
import com.example.hcmusroommap.domain.model.Building
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.geometry.Vec2
import java.io.File
import java.time.LocalDate

internal val testDate: LocalDate = LocalDate.of(2026, 11, 25)
internal fun campusJson(): String = File("src/main/assets/campus.json").readText(Charsets.UTF_8)
internal fun realCampus(): Campus = CampusJsonParser().parse(campusJson())
internal fun room(id: String = "T11", maintenance: Boolean = false): Room =
    Room(id, id, "T", 1, 1, RoomType.LECTURE, 60, maintenance)

internal fun building(rooms: List<Room>): Building = Building("T", "Test", 1, rooms.size, Vec2(0f, 0f), 1, rooms)
internal fun campus(vararg buildings: Building): Campus = Campus(1800f, 1200f, buildings.toList(), emptyList())
