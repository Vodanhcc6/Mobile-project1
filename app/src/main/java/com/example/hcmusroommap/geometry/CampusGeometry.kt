package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.domain.model.Building
import com.example.hcmusroommap.domain.model.Campus
import com.example.hcmusroommap.domain.model.DecorationKind
import kotlin.math.max
import kotlin.math.min

object LayoutSpec {
    const val CELL_WIDTH = 40f
    const val CELL_HEIGHT = 28f
    const val GAP = 4f
    const val CORRIDOR = 16f
    const val FLOOR_LABEL = 28f
    const val HEADER = 44f
    const val PADDING = 12f
    const val CONTENT_PADDING = 40f
    const val ROW_PITCH = CELL_HEIGHT + GAP
}

/** Immutable geometry constructed once. Rows are indexed from the highest floor down. */
class BuildingGrid(val building: Building) {
    val aisleColumn = (building.roomsPerFloor + 1) / 2
    val cellWidth = LayoutSpec.CELL_WIDTH * building.cellWidthFactor +
        LayoutSpec.GAP * (building.cellWidthFactor - 1)
    val columnPitch = cellWidth + LayoutSpec.GAP
    val firstCellLeft = building.origin.x + LayoutSpec.PADDING + LayoutSpec.FLOOR_LABEL
    val columnStarts = FloatArray(building.roomsPerFloor) { column ->
        firstCellLeft + column * columnPitch +
            if (column >= aisleColumn) LayoutSpec.CORRIDOR - LayoutSpec.GAP else 0f
    }
    val rowTops = FloatArray(building.floors) {
        building.origin.y + LayoutSpec.HEADER + LayoutSpec.PADDING + it * LayoutSpec.ROW_PITCH
    }
    val rect = WorldRect(building.origin.x, building.origin.y,
        columnStarts.last() + cellWidth + LayoutSpec.PADDING,
        rowTops.last() + LayoutSpec.CELL_HEIGHT + LayoutSpec.PADDING)
    val header = WorldRect(rect.left, rect.top, rect.right, rect.top + LayoutSpec.HEADER)
    val rows = Array(building.floors) {
        WorldRect(firstCellLeft, rowTops[it], columnStarts.last() + cellWidth,
            rowTops[it] + LayoutSpec.CELL_HEIGHT)
    }
    val labels = Array(building.floors) {
        WorldRect(rect.left + LayoutSpec.PADDING, rowTops[it], firstCellLeft,
            rowTops[it] + LayoutSpec.CELL_HEIGHT)
    }
    private val roomIndex = building.rooms.associateBy { (building.floors - it.floor) * building.roomsPerFloor + it.index - 1 }
    val roomIds = Array(building.floors * building.roomsPerFloor) { roomIndex.getValue(it).id }
    val cells = Array(roomIds.size) {
        val row = it / building.roomsPerFloor
        val col = it % building.roomsPerFloor
        WorldRect(columnStarts[col], rowTops[row], columnStarts[col] + cellWidth,
            rowTops[row] + LayoutSpec.CELL_HEIGHT)
    }
}

class CampusGeometry(val campus: Campus) {
    val grids = campus.buildings.map(::BuildingGrid).toTypedArray()
    private val byBuilding = grids.associateBy { it.building.id }
    private val byRoom = buildMap {
        for (grid in grids) for (i in grid.roomIds.indices) put(grid.roomIds[i], grid.cells[i])
    }
    val contentBounds: WorldRect
    /** Default framing excludes decorative empty margins; panning still uses contentBounds. */
    val overviewBounds: WorldRect

    init {
        require(grids.isNotEmpty())
        contentBounds = union(grids.map { it.rect } + campus.decorations.map { it.rect })
            .inflate(LayoutSpec.CONTENT_PADDING)
        overviewBounds = union(grids.map { it.rect } + campus.decorations.filter {
            it.kind == DecorationKind.ROAD || it.kind == DecorationKind.GATE
        }.map { it.rect }).inflate(16f)
    }

    private fun union(rects: List<WorldRect>): WorldRect {
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        for (rect in rects) {
            left = min(left, rect.left); top = min(top, rect.top)
            right = max(right, rect.right); bottom = max(bottom, rect.bottom)
        }
        return WorldRect(left, top, right, bottom)
    }

    fun grid(id: String): BuildingGrid = byBuilding.getValue(id)
    fun buildingRect(id: String): WorldRect = grid(id).rect
    fun headerRect(id: String): WorldRect = grid(id).header
    fun floorRowRect(buildingId: String, floor: Int): WorldRect =
        grid(buildingId).let { it.rows[it.building.floors - floor] }
    fun floorLabelRect(buildingId: String, floor: Int): WorldRect =
        grid(buildingId).let { it.labels[it.building.floors - floor] }
    fun roomRect(roomId: String): WorldRect = byRoom.getValue(roomId)
}
