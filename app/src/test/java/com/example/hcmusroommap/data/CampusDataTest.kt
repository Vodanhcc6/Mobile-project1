package com.example.hcmusroommap.data

import com.example.hcmusroommap.campusJson
import com.example.hcmusroommap.domain.model.*
import com.example.hcmusroommap.realCampus
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** U6: real asset expansion, special rooms, and invalid definition rejection. */
class CampusDataTest {
    @Test fun expandsExactly218UniqueRoomsInFloorOrder() {
        val campus = realCampus()
        assertEquals(218, campus.allRooms.size)
        assertEquals(218, campus.allRooms.map { it.id }.toSet().size)
        assertTrue(campus.allRooms.all { it.id == it.code })
        assertEquals(mapOf("GD2" to 1, "H" to 6, "F" to 42, "C" to 24, "B" to 30,
            "A" to 24, "E" to 30, "I" to 60, "GD1" to 1),
            campus.buildings.associate { it.id to it.rooms.size })
        campus.buildings.forEach { building ->
            assertEquals(building.rooms.sortedWith(compareBy({ it.floor }, { it.index })), building.rooms)
            assertEquals((1..building.floors).flatMap { f -> (1..building.roomsPerFloor).map { f to it } },
                building.rooms.map { it.floor to it.index })
        }
    }

    @Test fun realCodesHaveCorrectBuildingFloorTypeAndCapacity() {
        val campus = realCampus()
        val expected = mapOf("B44" to ("B" to 4), "C35" to ("C" to 3), "C36" to ("C" to 3),
            "C23A" to ("C" to 2), "E302" to ("E" to 3), "E401" to ("E" to 4),
            "E404" to ("E" to 4), "F303" to ("F" to 3), "I61" to ("I" to 6), "I62" to ("I" to 6))
        expected.forEach { (code, position) ->
            val room = requireNotNull(campus.roomById(code))
            assertEquals(position, room.buildingId to room.floor)
        }
        listOf("C23A", "I61", "I62").forEach {
            assertEquals(RoomType.COMPUTER_LAB, campus.roomById(it)!!.type)
            assertEquals(40, campus.roomById(it)!!.capacity)
        }
        assertNull(campus.roomById("C23"))
        assertEquals(3, campus.roomById("C23A")!!.index)
        mapOf("I" to 7, "C" to 4, "F" to 3).forEach { (id, floor) ->
            campus.building(id)!!.rooms.filter { it.floor == floor }.forEach {
                assertEquals(RoomType.LAB, it.type)
                assertEquals(30, it.capacity)
            }
        }
        assertTrue(campus.building("I")!!.rooms.filter { it.floor >= 9 }.all { it.type == RoomType.LIBRARY && it.capacity == 20 })
        assertTrue(campus.building("I")!!.rooms.filter { it.floor == 1 && it.index <= 3 }.all { it.type == RoomType.HALL && it.capacity == 250 })
        assertEquals(mapOf(1 to "Hội trường I", 5 to "Khoa CNTT · I54", 9 to "Thư viện", 10 to "Thư viện"), campus.building("I")!!.floorNames)
        assertEquals(Aisle(AisleKind.STAIRS, 36f), campus.building("I")!!.aisle)
        assertEquals(setOf("I74", "F210", "E305", "B52"), campus.allRooms.filter { it.maintenance }.map { it.id }.toSet())
        assertNull(campus.building("unknown"))
    }

    @Test fun metadataPreservesRatesOriginsAndDecorations() {
        val campus = realCampus()
        assertEquals(1064f, campus.worldWidth, 0f)
        assertEquals(1248f, campus.worldHeight, 0f)
        assertEquals(mapOf("I" to 0.65, "E" to 0.60, "B" to 0.55, "F" to 0.50, "C" to 0.45,
            "A" to 0.45, "H" to 0.40, "GD1" to 0.50, "GD2" to 0.50),
            campus.buildings.associate { it.id to it.busyRate })
        assertEquals(setOf("C", "B", "A", "E"), campus.buildings.filter {
            it.orientation == BuildingOrientation.VERTICAL }.map { it.id }.toSet())
        assertEquals(setOf(*DecorationKind.values()), campus.decorations.map { it.kind }.toSet())
        campus.decorations.forEach {
            assertTrue(it.rect.left >= 0 && it.rect.top >= 0 && it.rect.right <= campus.worldWidth && it.rect.bottom <= campus.worldHeight)
        }
        assertEquals("Tòa I", campus.building("I")!!.name)
        assertEquals(128f, campus.building("I")!!.origin.x, 0f)
    }

    @Test fun rejectsDuplicateCodeAcrossBuildings() {
        val json = JSONObject(campusJson())
        json.getJSONArray("buildings").getJSONObject(3).getJSONArray("overrides").getJSONObject(0).put("code", "I11")
        rejects(json, "Duplicate room")
    }

    @Test fun rejectsUnknownMaintenanceAndUnknownOverrideTarget() {
        val json = JSONObject(campusJson())
        json.getJSONArray("buildings").getJSONObject(0).put("maintenance", JSONArray().put("I99"))
        rejects(json, "unknown maintenance")
        val overrideJson = JSONObject(campusJson())
        overrideJson.getJSONArray("buildings").getJSONObject(3).getJSONArray("overrides").getJSONObject(0).put("floor", 9)
        rejects(overrideJson, "override references unknown room")
    }

    @Test fun rejectsInvalidDimensionsDuplicateOverrideAndMalformedJson() {
        listOf("floors", "roomsPerFloor").forEach { field ->
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put(field, 0)
            rejects(json, "must be positive")
        }
        val json = JSONObject(campusJson())
        val overrides = json.getJSONArray("buildings").getJSONObject(3).getJSONArray("overrides")
        overrides.put(JSONObject(overrides.getJSONObject(0).toString()))
        rejects(json, "duplicate override")
        assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse("{broken") }
    }

    @Test fun overrideTypeUsesTypeCapacityUnlessCapacityIsExplicit() {
        val json = JSONObject(campusJson())
        val building = json.getJSONArray("buildings").getJSONObject(3)
        building.getJSONArray("overrides").getJSONObject(0).remove("capacity")
        building.put("maintenance", JSONArray().put("C23A"))
        val room = CampusJsonParser().parse(json.toString()).roomById("C23A")!!
        assertEquals(40, room.capacity)
        assertTrue(room.maintenance)
    }

    @Test fun orientationAndAisleDefaultsAreBackwardsCompatible() {
        val json = JSONObject(campusJson())
        val item = json.getJSONArray("buildings").getJSONObject(0)
        item.remove("orientation")
        item.remove("aisle")
        val building = CampusJsonParser().parse(json.toString()).building("GD2")!!
        assertEquals(BuildingOrientation.HORIZONTAL, building.orientation)
        assertEquals(Aisle(AisleKind.CORRIDOR, 16f), building.aisle)
    }

    @Test fun rejectsInvalidOrientationAndAisleDefinitions() {
        for (orientation in listOf("DIAGONAL", "vertical")) {
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put("orientation", orientation)
            assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse(json.toString()) }
        }
        for (width in listOf(0.0, -1.0, 1e100)) {
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put("aisle", JSONObject().put("kind", "STAIRS").put("width", width))
            rejects(json, "Aisle width must be positive and finite")
        }
        val json = JSONObject(campusJson())
        json.getJSONArray("buildings").getJSONObject(0).put("aisle", JSONObject().put("kind", "LIFT"))
        assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse(json.toString()) }
    }

    @Test fun towerIRoomsMatchTheVrTourAndUnspecifiedNamesStayNull() {
        val campus = realCampus()
        val building = campus.building("I")!!
        assertEquals(10, building.floors)
        assertEquals(6, building.roomsPerFloor)
        assertEquals(60, building.rooms.size)
        assertTrue(building.rooms.groupBy { it.floor }.values.all { it.size == 6 })
        val expected = mapOf(
            "I11" to Triple("Hội trường I", RoomType.HALL, 250),
            "I12" to Triple("Hội trường I", RoomType.HALL, 250),
            "I13" to Triple("Hội trường I", RoomType.HALL, 250),
            "I14" to Triple("Phòng họp 11", RoomType.LECTURE, 20),
            "I15" to Triple("Phòng họp 12", RoomType.LECTURE, 20),
            "I16" to Triple(null, RoomType.LECTURE, 20),
            "I51" to Triple("PTN Hóa học ứng dụng", RoomType.LAB, 30),
            "I52" to Triple("PTN Hóa Nano (BM Hóa lý)", RoomType.LAB, 30),
            "I53" to Triple("BM Hóa dược", RoomType.LECTURE, 20),
            "I54" to Triple("Văn phòng khoa CNTT", RoomType.LECTURE, 20),
            "I55" to Triple("Phòng máy", RoomType.COMPUTER_LAB, 40),
            "I56" to Triple("Bộ phận Kỹ thuật", RoomType.LECTURE, 20),
            "I81" to Triple("Phòng Robotics – IoT", RoomType.LAB, 30),
            "I82" to Triple("Hệ thống Di động & Media", RoomType.LAB, 30),
            "I83" to Triple("Phòng Vật lý Tính toán", RoomType.LAB, 30),
            "I84" to Triple("BM Hệ thống thông tin", RoomType.LECTURE, 20),
            "I85" to Triple("BM Công nghệ phần mềm", RoomType.LECTURE, 20),
            "I86" to Triple("BM Khoa học máy tính", RoomType.LECTURE, 20))
        expected.forEach { (code, details) ->
            val room = campus.roomById(code)!!
            assertEquals(code, room.id)
            assertEquals(code, room.code)
            assertEquals(code, details, Triple(room.name, room.type, room.capacity))
        }
        assertNull(campus.roomById("E401")!!.name)
        assertTrue(building.rooms.filter { it.floor == 6 }.all { it.type == RoomType.COMPUTER_LAB && it.capacity == 40 })
    }

    @Test fun rejectsBlankRoomNames() {
        for (name in listOf("", "  \t\n")) {
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(3).getJSONArray("overrides")
                .getJSONObject(0).put("name", name)
            rejects(json, "name must not be blank")
        }
    }

    @Test fun lectureHallsAreSingleNamedRoomsAndStudyAreaIsOnlyADecoration() {
        val campus = realCampus()
        assertEquals(setOf("GD1", "GD2", "H", "F", "C", "B", "A", "E", "I"), campus.buildings.map { it.id }.toSet())
        for ((id, name) in mapOf("GD1" to "Giảng đường 1", "GD2" to "Giảng đường 2")) {
            val building = campus.building(id)!!
            assertTrue(building.singleRoom)
            assertEquals(BuildingFootprint(196f, 128f), building.footprint)
            assertEquals(1, building.floors)
            assertEquals(1, building.roomsPerFloor)
            val room = building.rooms.single()
            assertSame(room, campus.roomById(id))
            assertEquals(id, room.code)
            assertEquals(name, room.name)
            assertEquals(RoomType.HALL, room.type)
            assertEquals(300, room.capacity)
            assertEquals(0.5, building.busyRate, 0.0)
        }
        assertTrue(campus.buildings.filterNot { it.id.startsWith("GD") }.all { !it.singleRoom && it.footprint == null })
        val study = campus.decorations.single { it.kind == DecorationKind.STUDY_AREA }
        assertEquals("Khu tự học", study.label)
        assertEquals(com.example.hcmusroommap.geometry.WorldRect(292f, 380f, 376f, 732f), study.rect)
    }

    @Test fun singleRoomRequiresOneFloorOneRoomAndAPositivePaddedFootprint() {
        for (field in listOf("floors", "roomsPerFloor")) {
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put(field, 2)
            rejects(json, "singleRoom requires one floor and one room")
        }
        val missing = JSONObject(campusJson())
        missing.getJSONArray("buildings").getJSONObject(0).remove("footprint")
        rejects(missing, "singleRoom requires a footprint")
        for ((width, height) in listOf(24.0 to 128.0, 196.0 to 68.0, -1.0 to 128.0, 1e100 to 128.0)) {
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put("footprint",
                JSONObject().put("width", width).put("height", height))
            rejects(json, "footprint must leave a positive padded body")
        }
    }

    private fun rejects(json: JSONObject, message: String) {
        val error = assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse(json.toString()) }
        assertTrue(error.message, error.message.orEmpty().contains(message))
    }
}
