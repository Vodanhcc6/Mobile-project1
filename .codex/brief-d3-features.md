# Brief D3: time-slot picker, filters/search, bottom sheet (2-way sync), room schedule/history, mock booking

You are the engineer. Repository `C:\Mobile-project1` (branch already created for you). Read `docs/PLAN.md` (§2.4–2.6, §3, §6 C–E, §6.G) and the existing code (`state/`, `ui/`, `geometry/`, `data/CampusRepository`) first. D1+D2 are done and verified on a real phone; keep their behaviour and tests green.
Scope: tasks **T8, T9, T10, T11** + two small fixes (F1, F2). Not in scope: Reset View FAB, landscape-specific layout, performance work (T12–T13) — but do not break rotation.

## F1 — Label overlap fix (seen on device)
At overview zoom the "Căng tin" decoration label overlaps the "Hội trường" building name (narrow buildings stack their name ABOVE the header). Move the CANTEEN decoration in `campus.json` so nothing overlaps (e.g. `[1400, 830, 1600, 920]`, below Hội trường and above Bãi xe — verify against computed building rects). Add a `CampusGeometryTest` case: no decoration intersects any building rect extended upward by a label zone of 36 world units above its header.

## F2 — Visible-area aware camera
The top strip (and now the bottom sheet peek) cover part of the map, but `defaultView()`/`fitTo` center content in the full view. Add `CameraTransform.setInsets(top, bottom)` (px); `fitTo`/`defaultView`/`centerOn` center inside the visible band `[top, height − bottom]` and fit to its height; clamping stays based on the full viewport. The Activity sets insets from the top strip bottom (+ chip row) and the sheet peek height, and updates them on layout changes. Unit-test: default view centers content in the band.

## T8 — Date + period picker (top strip)
- Tapping the slot text opens: `MaterialDatePicker` limited to **today … today+13** (past dates disabled — PLAN AC-33 rule: past cannot be chosen), then a period dialog with a Material `RangeSlider` 1..12 (step 1) showing live "Tiết a–b (hh:mm–hh:mm)" from `Periods`; buttons "Áp dụng", "Hủy". Also a small "Hiện tại" action resetting to the default current slot.
- `MapViewModel.setSlot(slot)` → existing `reducer.withSlot` (status/heat/badges recompute; selections that are no longer FREE are pruned and the `SelectionPruned` Snackbar is shown — wire it).
- Slot text format: "Hôm nay 25/11 · Tiết 1–3 (07:00–09:30)", "Ngày mai …" for tomorrow, "Th 6 28/11 …" otherwise.

## T9 — Filters + search
- Under the top strip: a horizontally scrollable row: search field (code, `TextInputEditText`, debounce 200 ms, clear icon) + chips "Tòa", "Loại phòng", "Trạng thái" (each opens a multi-choice dialog) + a "Xóa lọc" chip visible only when a filter is active. An active chip is checked and shows its summary ("Tòa: E, I", "Loại: Phòng máy", "Trạng thái: Trống") with a close icon that clears only that criterion.
- `MapReducer.setFilter(state, criteria)` → `matchingIds` (null when inactive). Non-matching rooms are drawn faded (already supported). **Selected rooms stay selected when filtered out** (AC-12) and are listed in the sheet with a "ẩn bởi bộ lọc" tag; filtered-out rooms cannot be newly selected (already enforced) but tapping still shows info.
- Empty result: a centered card over the map "Không có phòng phù hợp với bộ lọc" + "Xóa lọc" button (AC-13). Exactly one match → camera `animateToRoom` (AC-14). Building chip with exactly one building selected also animates to that building.
- Filter persisted in `SavedStateHandle` (rotation).

## T10 — Expandable bottom sheet (CoordinatorLayout + BottomSheetBehavior)
- Collapsed (peek ≈ 120dp incl. drag handle), expanded max **60%** of the parent height, not hideable. Content scrolls (`NestedScrollView` or RecyclerView as the scrolling child).
- Collapsed summary (pure, unit-testable `SheetSummary.from(state, campus)`):
  - 0 selected → "Toàn trường: x/180 phòng đang dùng" (or "Tòa E: x/40 phòng đang dùng" in Focus mode) + slot text.
  - 1 selected → "E401 · Tòa E, tầng 4 · Lý thuyết · 80 chỗ · Trống".
  - n selected → "n phòng đã chọn · tổng sức chứa S" + primary button "Đặt phòng (mẫu)".
- Expanded sections, in order:
  1. **Selected rooms** `RecyclerView` + `ListAdapter`/`DiffUtil` keyed by room id (no duplicates ever): row = code, building/floor, type, capacity, status, "ẩn bởi bộ lọc" tag when applicable, ✕ remove button. Tap row → `CampusMapView.animateToRoom(id)` + `flashRoom(id)` (selection outline blinks twice, ~600 ms total, cancellable; implement in the view without allocations in onDraw). ✕ → `viewModel.removeSelected(id)` → canvas updates immediately.
  2. **Room detail** for `detailRoomId` (new MapState field = last room tapped on the canvas or in the list, selected or not; persisted): a 12-cell period timeline for the slot date (FREE/BOOKED/MINE colors from `MapPaints`/colors.xml, the chosen slot range outlined) drawn by a small custom view (`PeriodTimelineView`), then "Lịch sử 7 ngày qua" list (date, periods, purpose, owner "Bạn"/"Khác"), newest first, max 20 rows; empty → "Chưa có lịch sử".
  3. **Focus mode**: floor list of the focused building "T5 · 3/8 trống" (FREE count / rooms); tap → animate camera to that floor row (`CampusGeometry.floorRowRect`).
- Back press priority: expanded sheet → collapse; else Focus mode → exit (existing).
- Sheet state (collapsed/expanded) survives rotation.

## T11 — Mock booking
- "Đặt phòng (mẫu)" → `viewModel.bookSelected()`: rejects if the slot is in the past (date < today, or today and `endPeriod` < current period) with a Snackbar; otherwise `repository.addMyBookings(selected, slot, "Đặt phòng mẫu")`, recompute via `withSlot` (rooms become MINE ★, badges +n), clear selection, keep `detailRoomId`, Snackbar "Đã đặt 2 phòng: E401, C35 · Tiết 1–3".
- ME bookings must survive rotation (ViewModel already survives) **and process death**: persist them in `SavedStateHandle` (compact string list `roomId|date|start|end`) and re-add them to the repository when a ViewModel is restored.
- `MapViewModel.removeSelected(id)`, `setFilter`, `setSlot`, `setDetailRoom`, `bookSelected` are the only entry points the UI uses; the canvas and sheet both render from the single `StateFlow<MapState>`.

## Unit tests (JVM)
- `MapReducerTest` additions: setFilter (each criterion, AND, inactive → null, selected filtered-out rooms kept), removeSelected, detailRoom set on tap of FREE/BOOKED rooms.
- `MapViewModelTest` additions (fixed Clock, `SavedStateHandle()`): bookSelected → MINE statuses, selection cleared, campus used +n; past slot rejected (state unchanged + effect); ME bookings + filter + detailRoom restored by a new ViewModel from the same handle; setSlot prunes and emits effect.
- `SheetSummaryTest`: the three collapsed variants (+ focus variant) exact strings (use a string-provider abstraction or pure Kotlin templates so it stays JVM-testable).
- `CameraTransformTest`: insets band centering (F2). `CampusGeometryTest`: F1 case.

## Rules
- Only write inside `C:\Mobile-project1`; never touch `docs/`, the PDF, `.codex/`.
- Map stays ONE custom View. No per-room views. No allocations in `onDraw()`.
- No new dependencies (Material already provides MaterialDatePicker, RangeSlider, Chip, BottomSheetBehavior).
- Vietnamese UI strings in `strings.xml`; English identifiers.
- Do not `git commit` or switch branches.

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain`. `~/.gradle` is writable for this run. If the sandbox still blocks Gradle, say so — Claude runs it outside.

## Output
Your FINAL MESSAGE is captured as the result (do not write result files): files changed, deviations and why, test/lint results, open questions.
