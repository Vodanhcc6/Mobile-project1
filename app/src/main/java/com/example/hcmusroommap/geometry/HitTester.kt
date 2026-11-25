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
            // Include the outer cell edges; rect distance below rejects distant labels/padding.
            if (x < g.firstCellLeft - tol || y < g.rowTops[0] - tol) continue
            val row = floor((y - g.rowTops[0]) / LayoutSpec.ROW_PITCH).toInt().coerceIn(0, g.rowTops.lastIndex)
            val nextRow = (row + 1).coerceAtMost(g.rowTops.lastIndex)
            val aisleLeft = g.columnStarts[g.aisleColumn - 1] + g.cellWidth
            val secondStart = if (g.aisleColumn < g.columnStarts.size) g.columnStarts[g.aisleColumn] else Float.POSITIVE_INFINITY
            val col = when {
                x < aisleLeft -> floor((x - g.firstCellLeft) / g.columnPitch).toInt().coerceIn(0, g.aisleColumn - 1)
                x < secondStart -> g.aisleColumn - 1
                else -> (g.aisleColumn + floor((x - secondStart) / g.columnPitch).toInt()).coerceAtMost(g.columnStarts.lastIndex)
            }
            val nextCol = (col + 1).coerceAtMost(g.columnStarts.lastIndex)
            for (r in row..nextRow) for (c in col..nextCol) {
                val index = r * g.columnStarts.size + c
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
