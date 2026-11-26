package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.domain.model.BuildingOrientation
import com.example.hcmusroommap.domain.model.Building
import com.example.hcmusroommap.domain.model.Campus
import kotlin.math.max
import kotlin.math.min

object LayoutSpec {
    const val CELL_WIDTH = 40f
    const val CELL_HEIGHT = 28f
    const val GAP = 4f
    const val CORRIDOR = 16f
    const val FLOOR_LABEL = 28f
    const val FLOOR_LABEL_ROW = 20f
    const val HEADER = 44f
    const val PADDING = 12f
    const val CONTENT_PADDING = 40f
    const val ROW_PITCH = CELL_HEIGHT + GAP
}

/** Logical floor/room axes are transposed for vertical buildings; cells are cached once. */
class BuildingGrid(val building: Building) {
    init {
        if (building.singleRoom) {
            val size = requireNotNull(building.footprint)
            require(building.floors == 1 && building.roomsPerFloor == 1 && building.rooms.size == 1)
            require(size.width.isFinite() && size.height.isFinite() && size.width > 2 * LayoutSpec.PADDING &&
                size.height > LayoutSpec.HEADER + 2 * LayoutSpec.PADDING)
        }
    }
    val vertical = !building.singleRoom && building.orientation == BuildingOrientation.VERTICAL
    val aisleColumn = (building.roomsPerFloor + 1) / 2
    val roomSize = if (building.singleRoom) building.footprint!!.width - 2 * LayoutSpec.PADDING
        else LayoutSpec.CELL_WIDTH * building.cellWidthFactor +
        LayoutSpec.GAP * (building.cellWidthFactor - 1)
    val floorSize = if (building.singleRoom) building.footprint!!.height - LayoutSpec.HEADER - 2 * LayoutSpec.PADDING
        else LayoutSpec.CELL_HEIGHT
    val cellWidth = if (vertical) floorSize else roomSize
    val cellHeight = if (vertical) roomSize else floorSize
    val roomPitch = roomSize + LayoutSpec.GAP
    val floorPitch = floorSize + LayoutSpec.GAP
    // Keep a four-unit spacer below the vertical label row and after the horizontal
    // grid so the supplied outer footprints retain the actual 16/36-unit aisle gaps.
    val roomStarts = FloatArray(building.roomsPerFloor) { index ->
        val start = if (building.singleRoom) building.origin.x + LayoutSpec.PADDING
            else if (vertical) building.origin.y + LayoutSpec.HEADER + LayoutSpec.FLOOR_LABEL_ROW + LayoutSpec.GAP
            else building.origin.x + LayoutSpec.PADDING + LayoutSpec.FLOOR_LABEL
        start + index * roomPitch + if (index >= aisleColumn) building.aisle.width - LayoutSpec.GAP else 0f
    }
    val floorStarts = FloatArray(building.floors) {
        (if (vertical) building.origin.x + LayoutSpec.PADDING
            else building.origin.y + LayoutSpec.HEADER + LayoutSpec.PADDING) + it * floorPitch
    }
    val rect = WorldRect(building.origin.x, building.origin.y,
        if (building.singleRoom) building.origin.x + building.footprint!!.width
            else if (vertical) floorStarts.last() + floorSize + LayoutSpec.PADDING
            else roomStarts.last() + roomSize + LayoutSpec.PADDING + LayoutSpec.GAP,
        if (vertical) roomStarts.last() + roomSize + LayoutSpec.PADDING
            else floorStarts.last() + floorSize + LayoutSpec.PADDING)
    val header = WorldRect(rect.left, rect.top, rect.right, rect.top + LayoutSpec.HEADER)
    private fun axisRect(roomStart: Float, floorStart: Float, roomEnd: Float, floorEnd: Float) =
        if (vertical) WorldRect(floorStart, roomStart, floorEnd, roomEnd)
        else WorldRect(roomStart, floorStart, roomEnd, floorEnd)
    fun floorAt(index: Int): Int = if (vertical) index + 1 else building.floors - index
    fun floorIndex(floor: Int): Int {
        require(floor in 1..building.floors)
        return if (vertical) floor - 1 else building.floors - floor
    }
    val rows = Array(building.floors) {
        axisRect(roomStarts.first(), floorStarts[it], roomStarts.last() + roomSize, floorStarts[it] + floorSize)
    }
    val labels = if (building.singleRoom) emptyArray() else Array(building.floors) {
        if (vertical) WorldRect(floorStarts[it], header.bottom, floorStarts[it] + floorSize,
            header.bottom + LayoutSpec.FLOOR_LABEL_ROW)
        else WorldRect(rect.left + LayoutSpec.PADDING, floorStarts[it], roomStarts.first(), floorStarts[it] + floorSize)
    }
    // One aisle segment per floor; a one-room floor has no split and no aisle.
    val aisles = if (aisleColumn == building.roomsPerFloor) emptyArray() else Array(building.floors) {
        axisRect(roomStarts[aisleColumn - 1] + roomSize, floorStarts[it],
            roomStarts[aisleColumn], floorStarts[it] + floorSize)
    }
    val aisleRect: WorldRect? = if (aisles.isEmpty()) null else axisRect(
        roomStarts[aisleColumn - 1] + roomSize, floorStarts.first(),
        roomStarts[aisleColumn], floorStarts.last() + floorSize)
    private val roomIndex = building.rooms.associateBy { floorIndex(it.floor) * building.roomsPerFloor + it.index - 1 }
    val roomIds = Array(building.floors * building.roomsPerFloor) { roomIndex.getValue(it).id }
    val cells = Array(roomIds.size) {
        val floor = it / building.roomsPerFloor
        val room = it % building.roomsPerFloor
        axisRect(roomStarts[room], floorStarts[floor], roomStarts[room] + roomSize, floorStarts[floor] + floorSize)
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
        overviewBounds = union(grids.map { grid ->
            grid.rect.let { WorldRect(it.left, it.top - 36f, it.right, it.bottom) }
        }).inflate(4f)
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
        grid(buildingId).let { it.rows[it.floorIndex(floor)] }
    fun floorLabelRect(buildingId: String, floor: Int): WorldRect =
        grid(buildingId).let { it.labels[it.floorIndex(floor)] }
    fun roomRect(roomId: String): WorldRect = byRoom.getValue(roomId)
}
