package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import org.junit.Assert.*
import org.junit.Test

class HitTesterTest {
    private val campus = realCampus()
    private val geometry = CampusGeometry(campus)
    private val tester = HitTester()
    private fun camera() = CameraTransform(geometry.contentBounds, geometry.overviewBounds).apply { setViewport(1080f, 2200f) }
    private fun hit(c: CameraTransform, x: Float, y: Float, tolerance: Float = 6f): HitResult {
        val screen = c.worldToScreen(x, y)
        return tester.hit(screen.x, screen.y, c, geometry, tolerance)
    }

    @Test fun all180CentersAfterPanAndEveryZoom() {
        for (factor in listOf(1f, 0.8f, 3f, 6f)) {
            val c = camera()
            if (factor != 1f) { c.panBy(91f, -73f); c.zoomBy(factor, 400f, 800f) }
            for (room in campus.allRooms) {
                val r = geometry.roomRect(room.id)
                assertEquals("${room.id} at $factor", HitResult.Room(room.id), hit(c, r.centerX, r.centerY))
            }
        }
    }

    @Test fun toleranceUsesScreenPixelsAndNearestCellIncludingWideHall() {
        for (scale in listOf(1f, 4f, 6f)) {
            val c = camera().apply { set(scale, 0f, 0f) }
            for (id in listOf("I83", "E504", "HT1")) {
                val r = geometry.roomRect(id)
                assertEquals(HitResult.Room(id), hit(c, r.right + 3f / c.scale, r.centerY))
            }
            val left = geometry.roomRect("I83"); val right = geometry.roomRect("I84")
            assertEquals(HitResult.None, hit(c, (left.right + right.left) / 2, left.centerY))
            assertEquals(HitResult.Room("I84"), hit(c, right.left - 2f / c.scale, right.centerY))
        }
    }

    @Test fun outerCellEdgesRespectToleranceBeforeAndAfterPanAndZoom() {
        for (factor in listOf(1f, 3f)) {
            val c = camera()
            if (factor != 1f) { c.panBy(91f, -73f); c.zoomBy(factor, 400f, 800f) }
            for (g in geometry.grids) {
                for (row in g.rowTops.indices) {
                    val index = row * g.columnStarts.size
                    val rect = g.cells[index]
                    assertEquals("Left edge of ${g.roomIds[index]} at $factor",
                        HitResult.Room(g.roomIds[index]), hit(c, rect.left - 3f / c.scale, rect.centerY))
                    val label = g.labels[row]
                    assertTrue((rect.left - label.centerX) * c.scale > 6f)
                    assertEquals(HitResult.None, hit(c, label.centerX, label.centerY))
                }
                for (col in g.columnStarts.indices) {
                    val rect = g.cells[col]
                    assertEquals("Top edge of ${g.roomIds[col]} at $factor",
                        HitResult.Room(g.roomIds[col]), hit(c, rect.centerX, rect.top - 3f / c.scale))
                    // Header priority also holds when a generous tolerance reaches the room.
                    assertEquals(HitResult.BuildingHeader(g.building.id),
                        hit(c, rect.centerX, g.header.bottom - 1f / c.scale, 24f))
                }
                val first = g.cells[0]
                // Distance is Euclidean at a corner, not an inflated rectangular hit area.
                assertEquals(HitResult.None, hit(c, first.left - 5f / c.scale, first.top - 5f / c.scale))
            }
        }
    }

    @Test fun headersRoadAndDistantLabelsAreNotRooms() {
        val c = camera()
        for (b in campus.buildings) {
            val h = geometry.headerRect(b.id)
            assertEquals(HitResult.BuildingHeader(b.id), hit(c, h.centerX, h.centerY))
            val label = geometry.floorLabelRect(b.id, 1)
            assertEquals(HitResult.None, hit(c, label.centerX, label.centerY))
        }
        val road = campus.decorations.first { it.kind == com.example.hcmusroommap.domain.model.DecorationKind.ROAD }.rect
        assertEquals(HitResult.None, hit(c, road.centerX, road.centerY))
    }
}
