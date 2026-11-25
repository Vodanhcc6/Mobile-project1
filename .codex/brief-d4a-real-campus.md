# Brief D4a: real HCMUS campus 1 layout (from the official campus map)

You are the engineer. Repository `C:\Mobile-project1` (fresh branch checked out). Read `docs/PLAN.md`, `campus.json`, `CampusJsonParser`, `CampusGeometry`, `LayoutSpec`, `HitTester`, `CampusMapView`, `MapPaints` and their tests first. Do not commit; never write into `.codex/` or `docs/`; no new dependencies; your FINAL MESSAGE is the result (files changed, deviations, test/lint results, open questions).

## Why
The user supplied the official map of HCMUS campus 1 (227 Nguyễn Văn Cừ). Our mock layout does not match it. Re-model the campus so building positions, names and shapes follow the real map, while keeping one Canvas, the grid-per-building drawing, O(1) hit-testing and all existing behaviour.

## Real map facts (top = back of campus, bottom = Nguyễn Văn Cừ street, left = ĐH Sư Phạm)
- Top-left: **GĐ 2** (Giảng đường 2). Below it, at the level of F: **H**.
- Along the back: **F**, a long horizontal block.
- Under F, left → right: a narrow **canteen** strip, **C**, the glass **Khu tự học** (self-study building), **B**, the **flag courtyard**, **A**, **E**. C, B, A, E are tall narrow (vertical) blocks.
- Lower-left: **I** (big tower). Ground floor = **Hội trường I**; floor 5 has I.53 (Khoa CNTT office); **floors 9–10 = Thư viện**.
- Centre: a path from the main gate lined by two **rows of trees**.
- Lower-right: **GĐ 1**, below it **Văn phòng thông tin**; bottom-right corner: **Trung tâm tin học**; right part of the bottom fence: **Cổng vào bãi giữ xe**; bottom centre: **Cổng chính**.
- A ring road runs down the left side and across the campus between the back blocks and the I / GĐ 1 area.

## 1. Vertical building orientation (new)
Add `"orientation": "HORIZONTAL" | "VERTICAL"` per building (default HORIZONTAL = current drawing: floors are rows, top row = highest floor, floor labels in a left column, corridor = vertical gap after ceil(n/2) rooms).
VERTICAL: **floors are columns** (T1 at the left), **rooms are rows** (room 1 at the top), floor labels in a 20-unit label row directly under the header, corridor = horizontal gap (16) after ceil(n/2) rooms, and the cell is rotated: **28 wide × 40 tall**. Header stays on top (44). Padding 12 as today.
- `CampusGeometry` computes rects for both orientations; `HitTester` keeps O(1) grid lookup for both (swap axes), with the same near-edge tolerance rules (label row/column excluded beyond tolerance, header wins).
- `CampusMapView`/`MapPaints`: floor labels drawn in the label row for vertical buildings; LOD thresholds use the cell's **smaller** on-screen side; code text must fit the narrower cell.
- `floorRowRect` stays valid (for vertical buildings it is the floor column) so the sheet's floor list still animates to the right place.
- Tests: all room centres hit themselves in both orientations at several zooms; near-edge tolerance in both; label row in vertical buildings is not a room beyond tolerance.

### 1b. Central staircase aisle (user requirement for Tòa I)
In the real Tòa I every floor has rooms on **two sides of a corridor — left half and right half — with the staircase in the middle**. Add an optional per-building `"aisle": { "kind": "STAIRS", "width": 36 }` (default `{ "kind": "CORRIDOR", "width": 16 }` = today's gap). Rooms 1..ceil(n/2) are on the left, the rest on the right (already the case).
- Geometry: the aisle width replaces the 16-unit corridor for that building (in both orientations).
- Drawing (STAIRS): in every floor row, inside the aisle, draw a small staircase glyph (3–4 diagonal steps, cached `Path`, stroke in the border colour); once per building draw the label "Cầu thang" rotated 90° along the aisle when the on-screen aisle is wide enough (≥ 18dp), otherwise only the glyphs. Nothing allocated in `onDraw()`.
- Hit-testing: the aisle is never a room; a tap in the middle of the stair aisle (farther than tolerance from both sides) returns `None`; within tolerance it picks the nearest room on that side. Add tests.
- Legend: add a "Cầu thang" row with the same glyph.

## 2. New `campus.json` (exact content)
World **1064 × 1248**. New decoration kinds: `TREES` (green dotted rows), `OFFICE` (muted). Remove the old "Thư viện" and "Hội trường" buildings and the old yard.

| id | name | orientation | floors × rooms | origin | codePattern | types / capacity | notes |
|---|---|---|---|---|---|---|---|
| GD2 | Giảng đường 2 | H | 2 × 3 | (72, 16) | `GD2-{f}{n}` | LECTURE 150 | |
| H | Tòa H | H | 2 × 3 | (72, 184) | `{b}{f}{n}` | LECTURE 50 | |
| F | Tòa F | H | 3 × 14 | (292, 152) | `{b}{f}{nn}` → F303 | LECTURE 50; floor 3 LAB 30 | maintenance F210 |
| C | Tòa C | V | 4 × 6 | (128, 380) | `{b}{f}{n}` → C35, C36 | LECTURE 60; floor 4 LAB 30 | override floor 2 index 3 → `C23A` COMPUTER_LAB 40 |
| KTH | Khu tự học | V | 2 × 6 | (292, 380) | `TH{f}.{n}` | LIBRARY 20 | |
| B | Tòa B | V | 5 × 6 | (392, 380) | `{b}{f}{n}` → B44 | LECTURE 60 | maintenance B52 |
| A | Tòa A | V | 4 × 6 | (704, 380) | `{b}{f}{n}` | LECTURE 60 | |
| E | Tòa E | V | 5 × 6 | (868, 380) | `{b}{f}{nn}` → E302, E401, E404 | LECTURE 80 | maintenance E305 |
| I | Tòa I | H | 10 × 4 | (128, 800) | `{b}{f}{n}` → I61, I62 | LECTURE 70; floor 1 HALL 250 ("Hội trường I"); floor 6 COMPUTER_LAB 40; floor 7 LAB 30; floors 9–10 LIBRARY 20 ("Thư viện") | maintenance I74; `"aisle": {"kind": "STAIRS", "width": 36}` (2 rooms left · cầu thang · 2 rooms right) |
| GD1 | Giảng đường 1 | H | 2 × 3 | (600, 840) | `GD1-{f}{n}` | LECTURE 150 | |
| TTTH | Trung tâm tin học | H | 2 × 3 | (840, 1040) | `TT{f}{n}` | COMPUTER_LAB 40 | |

Total = 6+6+42+24+12+30+24+30+40+6+6 = **226 rooms** (within 150–250). Real codes that must exist: B44, C35, C36, C23A, E302, E401, E404, F303, I61, I62. busyRate: I 0.65, E 0.60, B 0.55, F 0.50, C 0.45, A 0.45, H 0.40, GD1 0.50, GD2 0.50, KTH 0.25, TTTH 0.35.

Decorations: ROAD vertical "Đường nội bộ" (16,16)-(52,1184); ROAD "Đường nội bộ" (52,316)-(1048,340); ROAD (52,738)-(1048,762); CANTEEN "Căng tin" (72,380)-(112,732); YARD "Sân cờ" (588,420)-(688,690); TREES (404,800)-(436,1100); TREES (512,800)-(544,1100); OFFICE "Văn phòng thông tin" (600,992)-(780,1060); PARKING "Bãi giữ xe" (840,900)-(1036,980); GATE "Cổng chính – Đường Nguyễn Văn Cừ" (0,1196)-(1064,1232) with the label centred near x≈470; a small GATE label "Cổng vào bãi giữ xe" near (900,1196) is optional (may be drawn as a second label on the same gate road).
If a computed building rect collides with a decoration or another building's 36-unit label zone, shift **only** the minimal amount and report it; keep the arrangement above.

## 3. Camera expectations (update tests)
The world is now portrait-ish (w/h ≈ 0.86). Replace the old "aspect 1.15–1.35" test with: world inside bounds, no overlaps, label zones clear. Default view: portrait 1220×2712 with the real portrait insets → scale ≥ 1.05; landscape 2712×1220 (collapsed side panel) → scale ≥ 0.80 (report the actual values).

## 4. Everything else
- Update `CampusDataTest`, `RoomFilterTest`, `OccupancyCalculatorTest`, `SheetSummaryTest`, `MapViewModelTest`… for 226 rooms and the new buildings (e.g. "Toàn trường: x/226").
- Legend unchanged except adding the TREES swatch if trivial.
- Room type glyphs work in both orientations.

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (`~/.gradle` writable; Gradle's fallback compiler is fine if the Kotlin daemon is blocked).

## Expected computed sizes (for checking your placement)
HORIZONTAL: w = 64 + 44·n, h = 64 + 32·f. VERTICAL (28×40 cells, label row 20): w = 20 + 32·f, h = 88 + 44·n.
GD2 72..268 × 16..144 · H 72..268 × 184..312 · F 292..972 × 152..312 · C 128..276 × 380..732 · KTH 292..376 × 380..732 · B 392..572 × 380..732 · A 704..852 × 380..732 · E 868..1048 × 380..732 · I 128..388 × 800..1184 (stair aisle 36 instead of 16 → w = 64 + 44·4 − 16 + 36 = 260) · GD1 600..796 × 840..968 · TTTH 840..1036 × 1040..1168. All label zones (36 above each header) are clear of roads/decorations with these numbers.
