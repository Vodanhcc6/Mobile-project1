package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import org.junit.Assert.*
import org.junit.Test

class CampusGeometryTest {
    private val campus = realCampus()
    private val geometry = CampusGeometry(campus)

    @Test fun decorationsClearBuildingsIncludingOverviewLabelZones() {
        for (building in campus.buildings) {
            val rect = geometry.buildingRect(building.id)
            val labeled = WorldRect(rect.left, rect.top - 36f, rect.right, rect.bottom)
            for (decoration in campus.decorations)
                assertFalse("${decoration.kind} overlaps ${building.id} or its label", labeled.intersects(decoration.rect))
        }
    }

    @Test fun allRoomsFitBuildingsAndDoNotIntersect() {
        assertEquals(180, campus.allRooms.size)
        for (room in campus.allRooms) {
            val r = geometry.roomRect(room.id); val b = geometry.buildingRect(room.buildingId)
            assertTrue(b.contains(r.left, r.top) && b.contains(r.right, r.bottom))
            assertSame(r, geometry.roomRect(room.id))
        }
        val rects = campus.allRooms.map { geometry.roomRect(it.id) }
        for (i in rects.indices) for (j in i + 1 until rects.size) assertFalse(rects[i].intersects(rects[j]))
    }

    @Test fun buildingsAndDecorationsFitWorldWithoutOverlap() {
        val world = WorldRect(0f, 0f, campus.worldWidth, campus.worldHeight)
        val buildings = campus.buildings.map { geometry.buildingRect(it.id) }
        for (r in buildings + campus.decorations.map { it.rect }) {
            assertTrue(world.contains(r.left, r.top) && world.contains(r.right, r.bottom))
            assertTrue(geometry.contentBounds.contains(r.left, r.top) && geometry.contentBounds.contains(r.right, r.bottom))
        }
        for (i in buildings.indices) {
            for (j in i + 1 until buildings.size) assertFalse(buildings[i].intersects(buildings[j]))
            for (d in campus.decorations) assertFalse(buildings[i].intersects(d.rect))
        }
        assertEquals(-40f, geometry.contentBounds.left, 0f)
        assertEquals(1840f, geometry.contentBounds.right, 0f)
    }

    @Test fun elevationAndAisleAndWideHallAreCorrect() {
        for (building in campus.buildings) {
            val g = geometry.grid(building.id)
            assertEquals(g.rowTops.first(), geometry.floorRowRect(building.id, building.floors).top, 0f)
            assertEquals(g.rowTops.last(), geometry.floorRowRect(building.id, 1).top, 0f)
            val aisle = (building.roomsPerFloor + 1) / 2
            assertEquals(16f, g.columnStarts[aisle] - (g.columnStarts[aisle - 1] + g.cellWidth), 0f)
            assertEquals(28f, geometry.floorLabelRect(building.id, 1).width, 0f)
        }
        assertEquals(128f, geometry.roomRect("HT1").width, 0f)
    }
}
