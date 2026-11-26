package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class HitTesterTest {
    private val campus = realCampus()
    private val geometry = CampusGeometry(campus)
    private val tester = HitTester()
    private fun camera(g: CampusGeometry = geometry) = CameraTransform(g.contentBounds, g.overviewBounds).apply { setViewport(1080f, 2200f) }
    private fun hit(c: CameraTransform, x: Float, y: Float, tolerance: Float = 6f, g: CampusGeometry = geometry): HitResult {
        val screen = c.worldToScreen(x, y)
        return tester.hit(screen.x, screen.y, c, g, tolerance)
    }

    @Test fun all218CentersAfterPanAndEveryZoom() {
        for (factor in listOf(1f, 0.8f, 3f, 6f)) {
            val c = camera()
            if (factor != 1f) { c.panBy(91f, -73f); c.zoomBy(factor, 400f, 800f) }
            for (room in campus.allRooms) {
                val r = geometry.roomRect(room.id)
                assertEquals("${room.id} at $factor", HitResult.Room(room.id), hit(c, r.centerX, r.centerY))
            }
        }
    }

    @Test fun outerCellEdgesLabelsAndHeadersRespectToleranceInBothOrientations() {
        for (factor in listOf(0.8f, 1f, 3f, 6f)) {
            val c = camera().apply { panBy(91f, -73f); zoomBy(factor, 400f, 800f) }
            for (g in geometry.grids.filterNot { it.building.singleRoom }) {
                for (f in g.floorStarts.indices) {
                    val index = f * g.roomStarts.size
                    val rect = g.cells[index]
                    assertEquals("Room-axis edge of ${g.roomIds[index]} at $factor", HitResult.Room(g.roomIds[index]),
                        if (g.vertical) hit(c, rect.centerX, rect.top - 3f / c.scale)
                        else hit(c, rect.left - 3f / c.scale, rect.centerY))
                    val label = g.labels[f]
                    assertEquals(HitResult.None, hit(c, label.centerX, label.centerY))
                    // Within the label row/column but farther than the six-pixel tolerance.
                    assertEquals(HitResult.None, if (g.vertical) hit(c, rect.centerX, rect.top - 7f / c.scale)
                        else hit(c, rect.left - 7f / c.scale, rect.centerY))
                }
                for (room in g.roomStarts.indices) {
                    val rect = g.cells[room]
                    assertEquals(HitResult.Room(g.roomIds[room]), if (g.vertical)
                        hit(c, rect.left - 3f / c.scale, rect.centerY)
                        else hit(c, rect.centerX, rect.top - 3f / c.scale))
                }
                assertEquals(HitResult.BuildingHeader(g.building.id),
                    hit(c, g.header.centerX, g.header.bottom - 1f / c.scale, 100f))
                val first = g.cells[0]
                assertEquals(HitResult.None, hit(c, first.left - 5f / c.scale, first.top - 5f / c.scale))
            }
        }
    }

    @Test fun everyCorridorAndStairAisleHasEmptyMiddleAndNearestSides() {
        for (scale in listOf(1f, 4f, 6f)) {
            val c = camera().apply { set(scale, 0f, 0f) }
            for (g in geometry.grids.filter { it.aisles.isNotEmpty() }) for (f in g.floorStarts.indices) {
                val leftIndex = f * g.roomStarts.size + g.aisleColumn - 1
                val left = g.cells[leftIndex]; val right = g.cells[leftIndex + 1]
                val middleX = if (g.vertical) left.centerX else (left.right + right.left) / 2
                val middleY = if (g.vertical) (left.bottom + right.top) / 2 else left.centerY
                assertEquals(HitResult.None, hit(c, middleX, middleY))
                assertEquals(HitResult.Room(g.roomIds[leftIndex]), if (g.vertical)
                    hit(c, left.centerX, left.bottom + 3f / c.scale)
                    else hit(c, left.right + 3f / c.scale, left.centerY))
                assertEquals(HitResult.Room(g.roomIds[leftIndex + 1]), if (g.vertical)
                    hit(c, right.centerX, right.top - 3f / c.scale)
                    else hit(c, right.left - 3f / c.scale, right.centerY))
            }
        }
    }

    @Test fun transposedStairsAndOddRoomCountsHitEveryCenterAndBothAisleSides() {
        for (orientation in BuildingOrientation.entries) for (count in listOf(1, 3, 4, 6)) {
            val source = campus.building("I")!!
            val building = source.copy(orientation = orientation, roomsPerFloor = count,
                rooms = source.rooms.filter { it.index <= count })
            val geo = CampusGeometry(campus.copy(buildings = listOf(building), decorations = emptyList()))
            val grid = geo.grids.single()
            for (scale in listOf(1f, 3f, 6f)) {
                val c = camera(geo).apply { set(scale, 0f, 0f); panBy(51f, -30f) }
                for (i in grid.cells.indices) {
                    val r = grid.cells[i]
                    assertEquals(HitResult.Room(grid.roomIds[i]), hit(c, r.centerX, r.centerY, g = geo))
                }
                for ((floor, aisle) in grid.aisles.withIndex()) {
                    assertEquals(HitResult.None, hit(c, aisle.centerX, aisle.centerY, g = geo))
                    val i = floor * count + grid.aisleColumn - 1
                    val a = grid.cells[i]; val b = grid.cells[i + 1]
                    assertEquals(HitResult.Room(grid.roomIds[i]), if (grid.vertical)
                        hit(c, a.centerX, a.bottom + 3f / c.scale, g = geo)
                        else hit(c, a.right + 3f / c.scale, a.centerY, g = geo))
                    assertEquals(HitResult.Room(grid.roomIds[i + 1]), if (grid.vertical)
                        hit(c, b.centerX, b.top - 3f / c.scale, g = geo)
                        else hit(c, b.left - 3f / c.scale, b.centerY, g = geo))
                }
            }
        }
    }

    @Test fun lectureHallBodyAndHeaderRemainDifferentHitTargetsAtEveryZoom() {
        for (scale in listOf(1f, 3f, 6f)) {
            val c = camera().apply { set(scale, 0f, 0f); panBy(31f, -57f) }
            for (id in listOf("GD1", "GD2")) {
                val rect = geometry.buildingRect(id)
                val header = geometry.headerRect(id)
                // Sample the full body including all four padding strips, with no tolerance.
                for (x in listOf(rect.left + 0.5f, rect.left + 8f, rect.centerX, rect.right - 8f, rect.right - 0.5f)) {
                    for (y in listOf(header.bottom + 0.5f, header.bottom + 8f, rect.bottom - 30f, rect.bottom - 0.5f))
                        assertEquals(HitResult.Room(id), hit(c, x, y, 0f))
                    for (y in listOf(header.top + 0.5f, header.centerY, header.bottom - 0.5f))
                        assertEquals(HitResult.BuildingHeader(id), hit(c, x, y, 100f))
                }
            }
        }
    }

    @Test fun studyAreaAndEmptyFrontCornerNeverHitRoomsOrBuildings() {
        val study = campus.decorations.single { it.kind == DecorationKind.STUDY_AREA }.rect
        for (scale in listOf(1f, 3f, 6f)) {
            val c = camera().apply { set(scale, 0f, 0f) }
            for (x in listOf(study.left + 1f, study.centerX, study.right - 1f))
                for (y in listOf(study.top + 1f, study.centerY, study.bottom - 1f))
                    assertEquals(HitResult.None, hit(c, x, y))
            assertEquals(HitResult.None, hit(c, 938f, 1104f))
        }
    }

    @Test fun headersRoadAndDistantLabelsAreNotRooms() {
        val c = camera()
        for (b in campus.buildings) {
            val h = geometry.headerRect(b.id)
            assertEquals(HitResult.BuildingHeader(b.id), hit(c, h.centerX, h.centerY))
            if (!b.singleRoom) {
                val label = geometry.floorLabelRect(b.id, 1)
                assertEquals(HitResult.None, hit(c, label.centerX, label.centerY))
            }
        }
        for (decoration in campus.decorations) {
            val r = decoration.rect
            assertEquals(HitResult.None, hit(c, r.centerX, r.centerY))
        }
    }
}
