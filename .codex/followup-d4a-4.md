# Task: update one stale test

Android Kotlin repo `C:\Mobile-project1`. Edit ONLY `app/src/test/java/com/example/hcmusroommap/geometry/CampusGeometryTest.kt`. No commits, never write to `.codex/` or `docs/`.

`CampusGeometry.overviewBounds` is now (production code, do not change):
```kotlin
overviewBounds = union(grids.map { grid ->
    grid.rect.let { WorldRect(it.left, it.top - 36f, it.right, it.bottom) }
}).inflate(4f)
```
The test `overviewFitsBuildingsAndRoadsWithSixteenUnitsOfPadding` (around line 29) still expects the old formula (grids + ROAD/GATE decorations, inflated 16). Rename it to `overviewFitsBuildingGridsWithLabelZonesAndFourUnitsOfPadding` and change the expected rect to: min left of grid rects − 4, min (top − 36) − 4, max right + 4, max bottom + 4 — grids only, no decorations. Keep the rest of the test (moving YARD leaves overviewBounds unchanged, contentBounds grows). Add one assertion that moving a ROAD decoration far away (e.g. to 2000..2200 × 2000..2100) also leaves `overviewBounds` unchanged.

Verify once: `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest --console=plain` (isolated Gradle home workaround if the user-home lock is denied). Final message: one line with the test result.
