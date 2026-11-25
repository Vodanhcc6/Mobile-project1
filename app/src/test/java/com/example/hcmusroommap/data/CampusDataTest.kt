package com.example.hcmusroommap.data

import com.example.hcmusroommap.campusJson
import com.example.hcmusroommap.domain.model.DecorationKind
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.realCampus
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** U6: real asset expansion, special rooms, and invalid definition rejection. */
class CampusDataTest {
    @Test fun expandsExactly180UniqueRoomsInFloorOrder() {
        val campus = realCampus()
        assertEquals(180, campus.allRooms.size)
        assertEquals(180, campus.allRooms.map { it.id }.toSet().size)
        assertTrue(campus.allRooms.all { it.id == it.code })
        assertEquals(mapOf("I" to 48, "TV" to 12, "E" to 40, "B" to 30, "C" to 24, "F" to 24, "HT" to 2),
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
        mapOf("I" to 7, "C" to 4, "F" to 4).forEach { (id, floor) ->
            campus.building(id)!!.rooms.filter { it.floor == floor }.forEach {
                assertEquals(RoomType.LAB, it.type)
                assertEquals(30, it.capacity)
            }
        }
        assertTrue(campus.building("TV")!!.rooms.all { it.type == RoomType.LIBRARY && it.capacity == 20 })
        assertTrue(campus.building("HT")!!.rooms.all { it.type == RoomType.HALL && it.capacity == 300 })
        assertEquals(3, campus.building("HT")!!.cellWidthFactor)
        assertEquals(setOf("I74", "TV2.3", "E305", "B52"), campus.allRooms.filter { it.maintenance }.map { it.id }.toSet())
        assertNull(campus.building("unknown"))
    }

    @Test fun metadataPreservesRatesOriginsAndDecorations() {
        val campus = realCampus()
        assertEquals(1800f, campus.worldWidth, 0f)
        assertEquals(1200f, campus.worldHeight, 0f)
        assertEquals(mapOf("I" to 0.65, "TV" to 0.20, "E" to 0.60, "B" to 0.50,
            "C" to 0.45, "F" to 0.40, "HT" to 0.15), campus.buildings.associate { it.id to it.busyRate })
        assertEquals(setOf(*DecorationKind.values()), campus.decorations.map { it.kind }.toSet())
        campus.decorations.forEach {
            assertTrue(it.rect.left >= 0 && it.rect.top >= 0 && it.rect.right <= campus.worldWidth && it.rect.bottom <= campus.worldHeight)
            assertFalse(it.label.isNullOrBlank())
        }
        assertEquals("Tòa I", campus.building("I")!!.name)
        assertEquals(100f, campus.building("I")!!.origin.x, 0f)
    }

    @Test fun rejectsDuplicateCodeAcrossBuildings() {
        val json = JSONObject(campusJson())
        json.getJSONArray("buildings").getJSONObject(4).getJSONArray("overrides").getJSONObject(0).put("code", "I11")
        rejects(json, "Duplicate room")
    }

    @Test fun rejectsUnknownMaintenanceAndUnknownOverrideTarget() {
        val json = JSONObject(campusJson())
        json.getJSONArray("buildings").getJSONObject(0).put("maintenance", JSONArray().put("I99"))
        rejects(json, "unknown maintenance")
        val overrideJson = JSONObject(campusJson())
        overrideJson.getJSONArray("buildings").getJSONObject(4).getJSONArray("overrides").getJSONObject(0).put("floor", 9)
        rejects(overrideJson, "override references unknown room")
    }

    @Test fun rejectsInvalidDimensionsDuplicateOverrideAndMalformedJson() {
        listOf("floors", "roomsPerFloor").forEach { field ->
            val json = JSONObject(campusJson())
            json.getJSONArray("buildings").getJSONObject(0).put(field, 0)
            rejects(json, "must be positive")
        }
        val json = JSONObject(campusJson())
        val overrides = json.getJSONArray("buildings").getJSONObject(4).getJSONArray("overrides")
        overrides.put(JSONObject(overrides.getJSONObject(0).toString()))
        rejects(json, "duplicate override")
        assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse("{broken") }
    }

    @Test fun overrideTypeUsesTypeCapacityUnlessCapacityIsExplicit() {
        val json = JSONObject(campusJson())
        val building = json.getJSONArray("buildings").getJSONObject(4)
        building.getJSONArray("overrides").getJSONObject(0).remove("capacity")
        building.put("maintenance", JSONArray().put("C23A"))
        val room = CampusJsonParser().parse(json.toString()).roomById("C23A")!!
        assertEquals(40, room.capacity)
        assertTrue(room.maintenance)
    }

    private fun rejects(json: JSONObject, message: String) {
        val error = assertThrows(IllegalArgumentException::class.java) { CampusJsonParser().parse(json.toString()) }
        assertTrue(error.message, error.message.orEmpty().contains(message))
    }
}
