# Task: bigger default map + top strip without horizontal scrolling

Android Kotlin app, repo `C:\Mobile-project1`, package `com.example.hcmusroommap` (sources under `app/src/main/java/com/example/hcmusroommap/`). Everything below is the full spec — do not explore the repo beyond the files named here. Rules: edit only the files listed, no commits, no new dependencies, never write to `.codex/` or `docs/`. Final message: files changed, deviations, test/lint result, the two new default scales, top strip height — short.

## Part 1 — default view fills the screen

Context (current code):
- `geometry/CampusGeometry.kt`, in `CampusGeometry.init`:
  ```kotlin
  overviewBounds = union(grids.map { it.rect } + campus.decorations.filter {
      it.kind == DecorationKind.ROAD || it.kind == DecorationKind.GATE
  }.map { it.rect }).inflate(16f)
  ```
  The ROAD/GATE strips span the whole 1064-wide world, so the fit is width-limited (portrait 1.113) with empty margins.
- `geometry/CameraTransform.kt`: `fitScale = min(visibleWidth / overviewBounds.width, visibleHeight / overviewBounds.height)`, `minScale = fitScale * 0.8f`, `defaultView() = fitTo(overviewBounds)`; `fitTo(rect, paddingPx)` exists; visible area already honours the four insets set by `CampusMapView.setInsets(left, top, right, bottom)`.

Change:
1. `overviewBounds` = union of the building grid rects only, each extended 36 world units upward for its label zone (`top - 36`), inflated by 4 world units. No decorations. `contentBounds` (used for pan clamping) stays as is.
2. `defaultView()` = `fitTo(overviewBounds, paddingPx = 4dp)` — pass the padding in pixels from `CampusMapView` (density is known there) or add a `defaultPaddingPx` property set by the view; keep `CameraTransform` free of Android types.
3. Tests in `app/src/test/java/com/example/hcmusroommap/geometry/CameraTransformTest.kt` (it already builds `CameraTransform(geometry.contentBounds, geometry.overviewBounds)` from the real campus and prints default scales): portrait viewport 1220×2712 with insets top = status 110 + top strip (use the measured value from Part 2, else 408) + 8, bottom = peek 504 → assert default scale ≥ 1.20 and every building grid rect fully inside the visible area. Landscape 2712×1220 with the insets already used in that test → assert every building fully visible, print the scale. Update any assertion that depended on the old overview bounds.

## Part 2 — top strip: no horizontal scrolling, one filter button

Context (current code):
- `res/layout/activity_main.xml` (portrait): card `@id/topStrip` → vertical LinearLayout with row 1 = `slotText` (weight 1, max 2 lines) + `currentSlot` button + `legendToggle` text button; row 2 = a `HorizontalScrollView` holding `searchLayout`/`searchField` (180dp) and chips `buildingFilter`, `typeFilter`, `statusFilter`, `clearFilters` (gone unless active).
- `res/layout-land/activity_main.xml`: one horizontal row `slotText` (weight 0.8) · `currentSlot` · `searchLayout` (220dp) · `HorizontalScrollView` (weight 1.2) with the same four chips · `legendToggle`.
- `ui/MainActivity.kt`: chip click listeners call `multiChoice(titleRes, values, labels, selected) { newSet -> viewModel.setFilter(viewModel.state.value.filter.copy(buildingIds|types|statuses = newSet)) }` (building values = `viewModel.repository.campus.buildings` ids/names; types = `RoomType.entries` with `labels::type`; statuses = `RoomStatus.entries` with `labels::status`); close-icon listeners clear one criterion; `clearFilters()` resets search text and calls `viewModel.setFilter(FilterCriteria())`; in the render function a local `chip(...)` helper sets checked/text per criterion and `binding.clearFilters.isVisible = filter.isActive`. `FilterCriteria(buildingIds, types, statuses, query)` lives in `domain/RoomFilter.kt` with `isActive`.
- `MainActivity.sizeOverlays()` derives the camera top inset from `binding.topStrip.bottom` (keep that mechanism).

Change:
1. **Portrait layout** — two rows, nothing scrolls:
   - Row 1: `searchLayout` (width 0dp, weight 1) + new `filterButton` (MaterialButton, icon-only style, new vector `res/drawable/ic_filter.xml` funnel icon, 48dp touch target, contentDescription "Bộ lọc").
   - Row 2: `slotText` (weight 1, max 2 lines) + `currentSlot` + `legendToggle` turned into an icon-only button (new vector `res/drawable/ic_legend.xml`, contentDescription "Chú thích", keep its id and click/selected behaviour).
   - Remove the `HorizontalScrollView` and the four chips.
2. **Landscape layout** — one row, no scroll view: `slotText` (weight 1, single line) · `currentSlot` · `searchLayout` (200dp) · `filterButton` · `legendToggle` (icon). Remove the chips.
3. **Active-filter count**: when `filter.buildingIds.size + types.size + statuses.size > 0`, show the count on `filterButton` as text next to the icon (e.g. "2"), else icon only; contentDescription becomes "Bộ lọc, 2 đang bật". Put the count logic in a small pure function (e.g. `ui/FilterBadge.kt`: `fun activeFilterCount(f: FilterCriteria): Int`, query not counted) with a JVM test `app/src/test/java/com/example/hcmusroommap/ui/FilterBadgeTest.kt`.
4. **Filter sheet**: `filterButton` opens a `com.google.android.material.bottomsheet.BottomSheetDialog` built in a new `ui/FilterSheet.kt` (code-built views or a new `res/layout/sheet_filters.xml`) with three titled `ChipGroup`s of checkable `Chip`s — "Tòa" (building names), "Loại phòng", "Trạng thái" — pre-checked from the current filter. Each chip toggle immediately calls `viewModel.setFilter(viewModel.state.value.filter.copy(...))` (map and empty-result card update live). A "Xóa bộ lọc" button at the bottom calls the existing `clearFilters()` logic for buildings/types/statuses (keep the search text) and unchecks the chips. Selection is never cleared by filtering.
5. Delete the now-unused chip listeners, close-icon listeners, the `chip(...)` render helper and `multiChoice` if nothing else uses it; keep `emptyClear` → `clearFilters()`.
6. Search behaviour unchanged (debounce, clear icon, focus clearing, name search).
7. Strings go in `res/values/strings.xml` (reuse `filter_building`, `filter_type`, `filter_status`, `clear_filters` where they fit).

## Verification (run once at the end)
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain`. If the `~/.gradle` lock is denied, use an isolated Gradle home with the offline caches as in earlier runs. Do not re-run repeatedly unless something fails.
