Follow-up 2 for D4a (same rules: write only inside the repo, never `.codex/` or `docs/`, no commits, no new dependencies, summary in your final message).

User feedback after checking the build on the phone:

## 1. Giảng đường 1 and Giảng đường 2 are each ONE very large room
- Add an optional per-building `"singleRoom": true`. Such a building has exactly one room (floors 1, roomsPerFloor 1) whose cell fills the whole building body under the header (inside the 12-unit padding). There is no floor label column/row and no aisle.
- Keep the footprints exactly where they are now: GD2 72..268 × 16..144, GD1 600..796 × 840..968 (give the footprint size explicitly in JSON or derive it, whichever is cleaner; report what you chose).
- Rooms: code **`GD1`** name "Giảng đường 1" and code **`GD2`** name "Giảng đường 2", type HALL, capacity 300, busyRate 0.5. Check that a room ID equal to its building ID causes no conflation anywhere (selection, search, filters, focus, saved state); if it does, fix it at the source, do not rename.
- Drawing: the big cell uses the normal status colour/selection/dim/flash logic; draw the code centred and, when there is room on screen, the name below it. LOD rules use the cell's smaller on-screen side as today. No allocations in `onDraw()`.
- Hit-testing: any point in the body is that room; the header still hits the building. Tests for both.
- Sheet floor list for these buildings: a single row is fine.

## 2. Remove "Trung tâm tin học" (TTTH)
- Delete the building from `campus.json` and every test/string that refers to it. Leave its area empty (the parking lot stays where it is).

## 3. "Khu tự học" becomes a labelled area, not a building
- Remove the KTH building (and its `TH{f}.{n}` rooms). Add a decoration of a new kind `STUDY_AREA` with label "Khu tự học" covering its old footprint **292..376 × 380..732**.
- Drawing: a light glass-like fill (cached paint, e.g. pale blue/teal with a thin border) with the label centred, rotated 90° if it does not fit horizontally. It is never hit-tested, never selectable, not in filters/search/occupancy, and not counted as a building. Include it in the cached static background if one exists.

## 4. Counts and tests
- Total rooms: 246 − 12 (old GD1/GD2 grids) + 2 − 6 (TTTH) − 12 (KTH) = **218**. Update every test/string ("Toàn trường: x/218"), building counts and filter lists.
- Keep: all real codes (B44, C35, C36, C23A, E302, E401, E404, F303, I61, I62), Tòa I 10 × 6 with stairs and room names, no overlaps, label zones clear.
- Re-report the default camera scales.

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (use the isolated-Gradle workaround again if the user-home lock is denied). Report results.
