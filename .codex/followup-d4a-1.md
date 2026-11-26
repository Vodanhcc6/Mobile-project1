Follow-up for D4a (same rules: write only inside the repo, never `.codex/` or `docs/`, no commits, no new dependencies, summary in your final message).

## Why
We cross-checked Tòa I against the official HCMUS VR tour (indoor floor plans of floors 1, 5 and 8). Every floor has **3 rooms on the left and 3 on the right of a central core** (atrium, elevator and staircase in the middle, WC at the far end). D4a modelled Tòa I as 2 + 2. Fix the room count and arrangement, and carry the real room names from the tour.

## 1. Tòa I = 10 floors × 6 rooms (3 · cầu thang · 3)
- `campus.json`: `"roomsPerFloor": 6` for I, keep `"aisle": {"kind": "STAIRS", "width": 36}`, floors 10, origin (128, 800).
- Computed rect: w = 64 + 44·6 − 16 + 36 = **348** → I = **128..476 × 800..1184**.
- Move the two TREES rows so they clear I and its label zone: TREES (492,800)-(520,1100) and (560,800)-(588,1100) (the path from the main gate runs between them; GD1 at x=600 is untouched).
- Total rooms: 226 − 40 + 60 = **246** (still within 150–250). Update every test/string that says 226 (e.g. "Toàn trường: x/246").
- Floor types stay: floor 1 HALL, floor 6 COMPUTER_LAB (I61–I66, matching the existing `RoomFilterTest` expectation), floor 7 LAB, floors 9–10 LIBRARY "Thư viện"; maintenance I74.

## 2. Optional display name per room
- Overrides can now carry an optional `"name"` (non-blank string). Add `name: String?` (default null) to `Room`; the parser reads it; codes and IDs are unchanged.
- Show it where the room is described: room detail title "I84 · BM Hệ thống thông tin" (the table below is authoritative), selected-list row subtitle, and the accessibility description. The Canvas cell still shows only the code (no text-fit changes).
- Search: matching on the name is a plus if it is a one-line change in the existing filter; otherwise skip and say so.

## 3. Real Tòa I rooms from the VR tour (overrides; index 1–3 = left side top→bottom, 4–6 = right side)
| room | name | type / capacity |
|---|---|---|
| I11, I12, I13 | "Hội trường I" | HALL 250 (floor default) |
| I14 | "Phòng họp 11" | LECTURE 20 |
| I15 | "Phòng họp 12" | LECTURE 20 |
| I16 | (no name) | LECTURE 20 |
| I51 | "PTN Hóa học ứng dụng" | LAB 30 |
| I52 | "PTN Hóa Nano (BM Hóa lý)" | LAB 30 |
| I53 | "BM Hóa dược" | LECTURE 20 |
| I54 | "Văn phòng khoa CNTT" | LECTURE 20 |
| I55 | "Phòng máy" | COMPUTER_LAB 40 |
| I56 | "Bộ phận Kỹ thuật" | LECTURE 20 |
| I81 | "Phòng Robotics – IoT" | LAB 30 |
| I82 | "Hệ thống Di động & Media" | LAB 30 |
| I83 | "Phòng Vật lý Tính toán" | LAB 30 |
| I84 | "BM Hệ thống thông tin" | LECTURE 20 |
| I85 | "BM Công nghệ phần mềm" | LECTURE 20 |
| I86 | "BM Khoa học máy tính" | LECTURE 20 |
(The real floor 5 has 8 rooms; "Phòng Hội thảo" and "Văn phòng khoa Hóa học" are intentionally left out to keep the 6-cell grid.)

## 4. Tests
- `CampusDataTest`: 246 rooms; Tòa I has 60 rooms, 6 per floor; I54 named "Văn phòng khoa CNTT"; I81–I86 exist with the names above; I geometry 128..476 × 800..1184; no overlaps / label zones clear with the moved TREES.
- Hit-testing in Tòa I: every room centre hits itself; a tap in the middle of the stair aisle of any floor returns `None`.
- Parser: blank `"name"` is rejected; missing name → null.
- Re-report the default camera scales (portrait 1220×2712, landscape 2712×1220) since the world content changed.

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain`. Report results.
