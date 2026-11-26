package com.example.hcmusroommap.geometry

import kotlin.math.floor

sealed interface HitResult {
    data class Room(val id: String) : HitResult
    data class BuildingHeader(val id: String) : HitResult
    data object None : HitResult
}

/** Each grid probes at most four cells, regardless of its room count or tolerance. */
class HitTester {
    private val point = FloatArray(2)

    fun hit(screenX: Float, screenY: Float, camera: CameraTransform,
        geometry: CampusGeometry, tolerancePx: Float): HitResult {
        camera.screenToWorld(screenX, screenY, point)
        val x = point[0]; val y = point[1]
        val tol = tolerancePx.coerceAtLeast(0f) / camera.scale
        for (g in geometry.grids) if (g.header.contains(x, y)) return HitResult.BuildingHeader(g.building.id)
        var nearest: String? = null
        var best = tol * tol
        var bestCenter = Float.POSITIVE_INFINITY
        for (g in geometry.grids) {
            val b = g.rect
            if (x < b.left - tol || x > b.right + tol || y < b.top - tol || y > b.bottom + tol) continue
            // A hall's entire body, including its visual padding, belongs to its sole room.
            // Headers have already won above, even when the building and room share an ID.
            if (g.building.singleRoom && b.contains(x, y)) return HitResult.Room(g.roomIds[0])
            // Normalize to a room axis and a floor axis; probe at most two neighbours on each.
            val roomAxis = if (g.vertical) y else x
            val floorAxis = if (g.vertical) x else y
            if (roomAxis < g.roomStarts[0] - tol || floorAxis < g.floorStarts[0] - tol) continue
            val row = floor((floorAxis - g.floorStarts[0]) / g.floorPitch).toInt().coerceIn(0, g.floorStarts.lastIndex)
            val nextRow = (row + 1).coerceAtMost(g.floorStarts.lastIndex)
            val aisleStart = g.roomStarts[g.aisleColumn - 1] + g.roomSize
            val secondStart = if (g.aisleColumn < g.roomStarts.size) g.roomStarts[g.aisleColumn] else Float.POSITIVE_INFINITY
            val col = when {
                roomAxis < aisleStart -> floor((roomAxis - g.roomStarts[0]) / g.roomPitch).toInt().coerceIn(0, g.aisleColumn - 1)
                roomAxis < secondStart -> g.aisleColumn - 1
                else -> (g.aisleColumn + floor((roomAxis - secondStart) / g.roomPitch).toInt()).coerceAtMost(g.roomStarts.lastIndex)
            }
            val nextCol = (col + 1).coerceAtMost(g.roomStarts.lastIndex)
            for (r in row..nextRow) for (c in col..nextCol) {
                val index = r * g.roomStarts.size + c
                val rect = g.cells[index]
                if (rect.contains(x, y)) return HitResult.Room(g.roomIds[index])
                val dx = x - x.coerceIn(rect.left, rect.right)
                val dy = y - y.coerceIn(rect.top, rect.bottom)
                val distance = dx * dx + dy * dy
                val cx = x - rect.centerX; val cy = y - rect.centerY
                val center = cx * cx + cy * cy
                if (distance < best || (distance == best && center < bestCenter)) {
                    best = distance; bestCenter = center; nearest = g.roomIds[index]
                }
            }
        }
        return nearest?.let { HitResult.Room(it) } ?: HitResult.None
    }
}
