# Brief D3b: bigger objects at default zoom (compact campus layout + landscape layout)

You are the engineer. Repository `C:\Mobile-project1`. Read `docs/PLAN.md` §2.3 and the current `campus.json`, `CampusGeometry`, `CameraTransform`, `activity_main.xml`, `MainActivity`. Keep every existing behaviour and test green; do not commit; summary in your FINAL MESSAGE only (never write into `.codex/` or `docs/`).

## Problem (user feedback from the real phone, 1220×2712 px, density ≈ 3.4)
"Objects are too small when the screen opens, in both portrait and landscape."
- The world is 1800×1200 with lots of empty space (wide roads, a 360×340 yard, spread-out buildings). In portrait the default fit scale is ≈ 0.65 → a room cell (40 world units) is ≈ 26 px.
- In landscape the two-row top strip + bottom sheet peek eat most of the height, so the map band is very thin.

## Goals (acceptance)
- **Portrait default view on a 1220-px-wide screen: scale ≥ 1.05** (cell ≥ 42 px), whole campus structure still visible (all 7 buildings, roads, gate, labels).
- **Landscape default view on 2712×1220: scale ≥ 1.05** and the map band height ≥ 75% of the screen height.
- Same single world layout in both orientations (rotation keeps spatial consistency and the camera snapshot logic keeps working).

## 1. Compact world layout (`campus.json` only; no code-path changes needed except tests)
Re-arrange into three tight rows, world ≈ **1150 × 900** (aspect w:h between 1.15 and 1.35), outer margin 24, horizontal gap between neighbours 40, use the computed building sizes from `CampusGeometry`/`LayoutSpec` to place origins exactly:
- Row 1: Tòa I (8 floors), Thư viện, Tòa E — top-aligned so headers line up.
- "Đường nội bộ" ROAD, height 36, full width, label centered.
- Row 2: Tòa B, Tòa C, Tòa F.
- Row 3 (short): Hội trường, then small decorations side by side: "Sân trường" YARD (≈ 200×100), "Căng tin" CANTEEN (≈ 120×70), "Bãi xe" PARKING (≈ 140×70).
- "Cổng chính – Đường Nguyễn Văn Cừ" GATE road at the bottom, height 36.
Keep a 36-unit label zone above every header free (narrow buildings stack their name above the header). Update `world.width/height` accordingly. Existing geometry tests (no overlaps, inside world, label zones) must still pass — add a test asserting world aspect is within [1.15, 1.35] and that row 1 width ≤ 1150.

## 2. Default view fits the buildings, not the empty margins
`CameraTransform.defaultView()` (and Reset/exit-focus targets) should fit the union of building rects + roads padded by 16 world units (expose it from `CampusGeometry` as `overviewBounds`), while pan clamping keeps using `contentBounds`. Unit test: default scale for viewport 1220×2712 with the real insets used in portrait (top ≈ 540 px, bottom ≈ 420 px) is ≥ 1.05; for 2712×1220 landscape with the landscape insets (top ≈ 150, bottom ≈ 0 because the sheet is on the side — see 3) is ≥ 1.05.

## 3. Landscape layout (`res/layout-land/activity_main.xml` + small MainActivity adjustments)
- Top strip becomes ONE compact row: slot text (single line, ellipsize end) · "Hiện tại" · search field (fixed ~220dp) · filter chips (horizontally scrollable) · "Chú thích". Height ≈ 56dp.
- The bottom sheet becomes a **side panel on the end side**: same content and same `BottomSheetBehavior`-driven states are not required in landscape — use a `MaterialCardView` panel of width 36% (min 280dp, max 420dp), full height below the top strip, with the same views (`sheetHeader`, summary, book button, selected list, detail, floors) so `MainActivity` binding code stays shared. In landscape the panel can be collapsed to a narrow handle (≈ 56dp) by tapping its header and expanded again; state persisted like the portrait sheet's expanded flag.
- Camera insets in landscape: top = strip bottom, bottom = navigation bar only, and add an **end inset** = panel width when expanded (extend `setInsets(top, bottom)` to `setInsets(left, top, right, bottom)`; centering/fit use the visible rectangle). Unit-test the 4-side variant.
- Keep ViewBinding working for both layouts (same ids; views that exist only in one layout must be nullable in code).

## 4. Portrait tweaks
- Bottom sheet peek: keep the summary + book button visible but reduce padding so peek ≈ 104dp + nav bar.
- Top strip: reduce vertical padding so its total height ≤ 150dp.

## Verification
`./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (~/.gradle writable). Report the computed default scales for both orientations in your final message.
