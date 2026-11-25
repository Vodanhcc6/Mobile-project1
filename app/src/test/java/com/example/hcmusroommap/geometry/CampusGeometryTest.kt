package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.domain.model.DecorationKind
import org.junit.Assert.*
import org.junit.Test

class CampusGeometryTest {
    private val campus = realCampus()
    private val geometry = CampusGeometry(campus)

    @Test fun compactRowsRespectAspectSpacingAndLabelClearance() {
        assertTrue(campus.worldWidth / campus.worldHeight in 1.15f..1.35f)
        val rows = listOf(listOf("I", "TV", "E"), listOf("B", "C", "F"), listOf("HT"))
        val row1 = rows.first().map(geometry::buildingRect)
        assertTrue(row1.last().right - row1.first().left <= 1150f)
        for (row in rows) {
            val rects = row.map(geometry::buildingRect)
            assertEquals(24f, rects.first().left, 0f)
            assertTrue(rects.all { it.top == rects.first().top })
            for ((left, right) in rects.zipWithNext()) assertEquals(40f, right.left - left.right, 0f)
        }
        for (grid in geometry.grids) {
            val labelZone = WorldRect(grid.rect.left, grid.rect.top - 36f, grid.rect.right, grid.rect.top - 1f)
            assertTrue(labelZone.top >= 24f)
            for (other in geometry.grids) if (other != grid) assertFalse(labelZone.intersects(other.rect))
        }
        for (road in campus.decorations.filter { it.kind == DecorationKind.ROAD || it.kind == DecorationKind.GATE }) {
            assertEquals(36f, road.rect.height, 0f)
            assertEquals(24f, road.rect.left, 0f)
            assertEquals(campus.worldWidth - 24f, road.rect.right, 0f)
        }
        val decorations = campus.decorations.map { it.rect }
        for (i in decorations.indices) for (j in i + 1 until decorations.size)
            assertFalse(decorations[i].intersects(decorations[j]))
    }

    @Test fun overviewFitsBuildingsAndRoadsWithSixteenUnitsOfPadding() {
        val rects = geometry.grids.map { it.rect } + campus.decorations.filter {
            it.kind == DecorationKind.ROAD || it.kind == DecorationKind.GATE
        }.map { it.rect }
        assertEquals(WorldRect(rects.minOf { it.left } - 16f, rects.minOf { it.top } - 16f,
            rects.maxOf { it.right } + 16f, rects.maxOf { it.bottom } + 16f), geometry.overviewBounds)
        // A remote decoration affects pan limits, but must not shrink the initial building view.
        val changed = CampusGeometry(campus.copy(decorations = campus.decorations.map {
            if (it.kind == DecorationKind.YARD) it.copy(rect = WorldRect(2000f, 2000f, 2200f, 2100f)) else it
        }))
        assertEquals(geometry.overviewBounds, changed.overviewBounds)
        assertTrue(changed.contentBounds.right > geometry.contentBounds.right)
    }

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
        assertEquals(-16f, geometry.contentBounds.left, 0f)
        assertEquals(1116f, geometry.contentBounds.right, 0f)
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
