package com.example.hcmusroommap.geometry

import com.example.hcmusroommap.realCampus
import com.example.hcmusroommap.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class CampusGeometryTest {
    private val campus = realCampus()
    private val geometry = CampusGeometry(campus)

    @Test fun officialBuildingRectsAndLabelZonesAreClear() {
        val expected = mapOf(
            "GD2" to WorldRect(72f, 16f, 268f, 144f), "H" to WorldRect(72f, 184f, 268f, 312f),
            "F" to WorldRect(292f, 152f, 972f, 312f), "C" to WorldRect(128f, 380f, 276f, 732f),
            "B" to WorldRect(392f, 380f, 572f, 732f),
            "A" to WorldRect(704f, 380f, 852f, 732f), "E" to WorldRect(868f, 380f, 1048f, 732f),
            "I" to WorldRect(128f, 800f, 476f, 1184f), "GD1" to WorldRect(600f, 840f, 796f, 968f))
        assertEquals(expected, geometry.grids.associate { it.building.id to it.rect })
        assertEquals(listOf(WorldRect(492f, 800f, 520f, 1100f), WorldRect(560f, 800f, 588f, 1100f)),
            campus.decorations.filter { it.kind == DecorationKind.TREES }.map { it.rect })
        for (grid in geometry.grids) {
            val labelZone = WorldRect(grid.rect.left, grid.rect.top - 36f, grid.rect.right, grid.rect.top - 1f)
            for (other in geometry.grids) if (other != grid) assertFalse(labelZone.intersects(other.rect))
            for (decoration in campus.decorations) assertFalse(labelZone.intersects(decoration.rect))
        }
    }

    @Test fun overviewFitsBuildingGridsWithLabelZonesAndFourUnitsOfPadding() {
        val rects = geometry.grids.map { it.rect }
        assertEquals(WorldRect(rects.minOf { it.left } - 4f, rects.minOf { it.top - 36f } - 4f,
            rects.maxOf { it.right } + 4f, rects.maxOf { it.bottom } + 4f), geometry.overviewBounds)
        val changed = CampusGeometry(campus.copy(decorations = campus.decorations.map {
            if (it.kind == DecorationKind.YARD) it.copy(rect = WorldRect(2000f, 2000f, 2200f, 2100f)) else it
        }))
        assertEquals(geometry.overviewBounds, changed.overviewBounds)
        assertTrue(changed.contentBounds.right > geometry.contentBounds.right)
        val movedRoad = CampusGeometry(campus.copy(decorations = campus.decorations.map {
            if (it.kind == DecorationKind.ROAD) it.copy(rect = WorldRect(2000f, 2000f, 2200f, 2100f)) else it
        }))
        assertEquals(geometry.overviewBounds, movedRoad.overviewBounds)
    }

    @Test fun allRoomsFitBuildingsAndDoNotIntersect() {
        assertEquals(218, campus.allRooms.size)
        for (room in campus.allRooms) {
            val r = geometry.roomRect(room.id); val b = geometry.buildingRect(room.buildingId)
            assertTrue(b.contains(r.left, r.top) && b.contains(r.right, r.bottom))
            assertSame(r, geometry.roomRect(room.id))
            val floor = geometry.floorRowRect(room.buildingId, room.floor)
            assertTrue(floor.contains(r.left, r.top) && floor.contains(r.right, r.bottom))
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
        // Roads intentionally meet at their edges; no decoration interiors overlap.
        val decorations = campus.decorations.map { it.rect }
        for (i in decorations.indices) for (j in i + 1 until decorations.size) {
            val a = decorations[i]; val b = decorations[j]
            assertFalse(a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top)
        }
        assertEquals(WorldRect(-40f, -24f, 1104f, 1272f), geometry.contentBounds)
    }

    @Test fun floorDirectionCellRotationLabelsAndAisleWidthsAreCorrect() {
        for (g in geometry.grids.filterNot { it.building.singleRoom }) {
            val id = g.building.id
            val first = geometry.roomRect(g.building.rooms.first().id)
            assertEquals(if (g.vertical) 28f else 40f, first.width, 0f)
            assertEquals(if (g.vertical) 40f else 28f, first.height, 0f)
            assertEquals(g.building.aisle.width,
                g.roomStarts[g.aisleColumn] - (g.roomStarts[g.aisleColumn - 1] + g.roomSize), 0f)
            val label = geometry.floorLabelRect(id, 1)
            if (g.vertical) {
                assertEquals(g.floorStarts.first(), geometry.floorRowRect(id, 1).left, 0f)
                assertEquals(g.floorStarts.last(), geometry.floorRowRect(id, g.building.floors).left, 0f)
                assertEquals(g.header.bottom, label.top, 0f)
                assertEquals(20f, label.height, 0f)
            } else {
                assertEquals(g.floorStarts.first(), geometry.floorRowRect(id, g.building.floors).top, 0f)
                assertEquals(g.floorStarts.last(), geometry.floorRowRect(id, 1).top, 0f)
                assertEquals(28f, label.width, 0f)
            }
        }
    }

    @Test fun stairsWidthIsAppliedInBothOrientationsAndWideCellsRemainSupported() {
        val building = campus.building("I")!!
        for (orientation in BuildingOrientation.entries) {
            val grid = BuildingGrid(building.copy(orientation = orientation))
            val corridor = BuildingGrid(building.copy(orientation = orientation, aisle = Aisle()))
            assertEquals(20f, if (grid.vertical) grid.rect.height - corridor.rect.height
                else grid.rect.width - corridor.rect.width, 0f)
            assertEquals(building.floors, grid.aisles.size)
            for (aisle in grid.aisles) {
                assertEquals(36f, if (grid.vertical) aisle.height else aisle.width, 0f)
                for (cell in grid.cells) assertFalse(aisle.inflate(-0.01f).intersects(cell))
            }
            val wide = BuildingGrid(building.copy(orientation = orientation, cellWidthFactor = 3))
            assertEquals(128f, if (wide.vertical) wide.cellHeight else wide.cellWidth, 0f)
        }
    }

    @Test fun singleRoomFillsThePaddedBodyWithoutFloorLabelsOrAisles() {
        for (id in listOf("GD1", "GD2")) for (orientation in BuildingOrientation.entries) {
            val grid = BuildingGrid(campus.building(id)!!.copy(orientation = orientation))
            val r = grid.rect
            assertEquals(geometry.buildingRect(id), r)
            assertEquals(WorldRect(r.left + 12f, r.top + 44f + 12f, r.right - 12f, r.bottom - 12f), grid.cells.single())
            assertEquals(172f, grid.cells.single().width, 0f)
            assertEquals(60f, grid.cells.single().height, 0f)
            assertTrue(grid.labels.isEmpty())
            assertTrue(grid.aisles.isEmpty())
            assertNull(grid.aisleRect)
            assertEquals(grid.cells.single(), geometry.floorRowRect(id, 1))
        }
    }

    @Test fun towerIHasThreeRoomsOnEachSideOfTheCoreOnEveryFloor() {
        val grid = geometry.grid("I")
        assertEquals(3, grid.aisleColumn)
        for (floor in 1..10) {
            val aisle = grid.aisles[grid.floorIndex(floor)]
            assertEquals(36f, aisle.width, 0f)
            for (index in 1..6) {
                val room = geometry.roomRect("I$floor$index")
                if (index <= 3) assertTrue(room.right <= aisle.left)
                else assertTrue(room.left >= aisle.right)
            }
        }
    }
}
