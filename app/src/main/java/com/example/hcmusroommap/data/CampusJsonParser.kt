package com.example.hcmusroommap.data

import com.example.hcmusroommap.domain.model.Building
import com.example.hcmusroommap.domain.model.BuildingFootprint
import com.example.hcmusroommap.domain.model.BuildingOrientation
import com.example.hcmusroommap.domain.model.Aisle
import com.example.hcmusroommap.domain.model.AisleKind
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.Decoration
import com.example.hcmusroommap.domain.model.DecorationKind
import com.example.hcmusroommap.domain.model.Room
import com.example.hcmusroommap.domain.model.RoomType
import com.example.hcmusroommap.geometry.Vec2
import com.example.hcmusroommap.geometry.LayoutSpec
import com.example.hcmusroommap.geometry.WorldRect
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Expands building definitions; overrides select a floor/index and may replace its code. */
class CampusJsonParser {
    /** Throws [IllegalArgumentException] for malformed JSON or invalid campus definitions. */
    fun parse(json: String): Campus = try {
        val root = JSONObject(json)
        val world = root.getJSONObject("world")
        val width = world.getDouble("width").toFloat()
        val height = world.getDouble("height").toFloat()
        require(width.isFinite() && height.isFinite() && width > 0 && height > 0) {
            "World width and height must be positive and finite"
        }
        val buildings = root.getJSONArray("buildings").objects().map(::parseBuilding)
        require(buildings.map { it.id }.distinct().size == buildings.size) { "Duplicate building id" }
        val roomIds = mutableSetOf<String>()
        buildings.flatMap { it.rooms }.forEach { room ->
            require(roomIds.add(room.id)) { "Duplicate room id/code: ${room.id}" }
        }
        val decorations = (root.optJSONArray("decorations") ?: JSONArray()).objects().map { item ->
            val coordinates = item.getJSONArray("rect")
            require(coordinates.length() == 4) { "Decoration rect must have four coordinates" }
            val rect = WorldRect(
                coordinates.getDouble(0).toFloat(), coordinates.getDouble(1).toFloat(),
                coordinates.getDouble(2).toFloat(), coordinates.getDouble(3).toFloat(),
            )
            require(rect.left >= 0 && rect.top >= 0 && rect.right <= width && rect.bottom <= height &&
                rect.width > 0 && rect.height > 0) { "Decoration rect must be inside world bounds" }
            Decoration(
                DecorationKind.valueOf(item.getString("kind")), rect,
                if (item.isNull("label")) null else item.getString("label"),
            )
        }
        Campus(width, height, buildings, decorations)
    } catch (error: JSONException) {
        throw IllegalArgumentException("Invalid campus JSON: ${error.message}", error)
    }

    private fun parseBuilding(item: JSONObject): Building {
        val id = item.nonBlankString("id")
        val floors = item.getInt("floors")
        val roomsPerFloor = item.getInt("roomsPerFloor")
        require(floors > 0 && roomsPerFloor > 0) { "$id: floors and roomsPerFloor must be positive" }
        val singleRoom = item.optBoolean("singleRoom", false)
        val footprintJson = item.optJSONObject("footprint")
        require(singleRoom || footprintJson == null) { "$id: footprint requires singleRoom" }
        val footprint = if (singleRoom) {
            require(floors == 1 && roomsPerFloor == 1) { "$id: singleRoom requires one floor and one room" }
            requireNotNull(footprintJson) { "$id: singleRoom requires a footprint" }
            val w = footprintJson.getDouble("width").toFloat()
            val h = footprintJson.getDouble("height").toFloat()
            require(w.isFinite() && h.isFinite() && w > 2 * LayoutSpec.PADDING &&
                h > LayoutSpec.HEADER + 2 * LayoutSpec.PADDING) { "$id: footprint must leave a positive padded body" }
            BuildingFootprint(w, h)
        } else null
        val origin = item.getJSONArray("origin")
        require(origin.length() == 2) { "$id: origin must contain x and y" }
        val point = Vec2(origin.getDouble(0).toFloat(), origin.getDouble(1).toFloat())
        require(point.x.isFinite() && point.y.isFinite()) { "$id: origin must be finite" }
        val cellWidthFactor = item.optInt("cellWidthFactor", 1)
        require(cellWidthFactor > 0) { "$id: cellWidthFactor must be positive" }
        val orientation = BuildingOrientation.valueOf(item.optString("orientation", "HORIZONTAL"))
        val aisleJson = item.optJSONObject("aisle")
        val aisle = if (aisleJson == null) Aisle() else Aisle(
            AisleKind.valueOf(aisleJson.optString("kind", "CORRIDOR")),
            aisleJson.optDouble("width", 16.0).toFloat())
        val floorNames = mutableMapOf<Int, String>()
        val namesJson = item.optJSONObject("floorNames") ?: JSONObject()
        namesJson.keys().forEach { key ->
            val floor = key.toIntOrNull()
            require(floor != null && floor in 1..floors) { "$id: unknown floorNames floor $key" }
            floorNames[floor] = namesJson.nonBlankString(key)
        }
        val busyRate = item.getDouble("busyRate")
        require(busyRate in 0.0..1.0) { "$id: busyRate must be between 0 and 1" }
        val pattern = item.nonBlankString("codePattern")
        val defaultType = RoomType.valueOf(item.getString("defaultType"))
        val defaultCapacity = item.getInt("defaultCapacity")
        require(defaultCapacity > 0) { "$id: defaultCapacity must be positive" }

        val floorTypes = mutableMapOf<Int, RoomType>()
        val floorJson = item.optJSONObject("floorTypes") ?: JSONObject()
        floorJson.keys().forEach { key ->
            val floor = key.toIntOrNull()
            require(floor != null && floor in 1..floors) { "$id: unknown floorTypes floor $key" }
            floorTypes[floor] = RoomType.valueOf(floorJson.getString(key))
        }
        val typeCapacities = mutableMapOf<RoomType, Int>()
        val capacityJson = item.optJSONObject("typeCapacity") ?: JSONObject()
        capacityJson.keys().forEach { key ->
            val capacity = capacityJson.getInt(key)
            require(capacity > 0) { "$id: capacity for $key must be positive" }
            typeCapacities[RoomType.valueOf(key)] = capacity
        }
        val overrides = mutableMapOf<Pair<Int, Int>, JSONObject>()
        (item.optJSONArray("overrides") ?: JSONArray()).objects().forEach { override ->
            val floor = override.getInt("floor")
            val index = override.getInt("index")
            require(floor in 1..floors && index in 1..roomsPerFloor) {
                "$id: override references unknown room at floor $floor, index $index"
            }
            require(overrides.put(floor to index, override) == null) {
                "$id: duplicate override at floor $floor, index $index"
            }
        }
        val maintenanceJson = item.optJSONArray("maintenance") ?: JSONArray()
        val maintenance = (0 until maintenanceJson.length()).map { maintenanceJson.getString(it) }.toSet()
        val rooms = (1..floors).flatMap { floor ->
            (1..roomsPerFloor).map { index ->
                val override = overrides[floor to index]
                val generatedCode = pattern.replace("{b}", id).replace("{f}", floor.toString())
                    .replace("{nn}", index.toString().padStart(2, '0')).replace("{n}", index.toString())
                val code = if (override?.has("code") == true) override.nonBlankString("code") else generatedCode
                require(code.isNotBlank() && '{' !in code && '}' !in code) { "$id: invalid room code $code" }
                val type = if (override?.has("type") == true) RoomType.valueOf(override.getString("type"))
                    else floorTypes[floor] ?: defaultType
                val capacity = if (override?.has("capacity") == true) override.getInt("capacity")
                    else typeCapacities[type] ?: defaultCapacity
                require(capacity > 0) { "$code: capacity must be positive" }
                val name = if (override?.has("name") == true) override.nonBlankString("name") else null
                Room(code, code, id, floor, index, type, capacity, code in maintenance, name)
            }
        }
        val unknownMaintenance = maintenance - rooms.map { it.code }.toSet()
        require(unknownMaintenance.isEmpty()) { "$id: unknown maintenance code(s): $unknownMaintenance" }
        return Building(id, item.nonBlankString("name"), floors, roomsPerFloor, point, cellWidthFactor, rooms,
            busyRate, orientation, aisle, floorNames, singleRoom, footprint)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.nonBlankString(key: String): String = getString(key).also {
        require(it.isNotBlank()) { "$key must not be blank" }
    }
}
