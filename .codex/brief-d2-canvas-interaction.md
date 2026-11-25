# Brief D2: Canvas drawing + legend + camera (pan/zoom) + hit-testing + focus mode

You are the engineer. Repository: `C:\Mobile-project1`. Read `docs/PLAN.md` (§0, §2.2, §2.3, §2.5, §3, §4, §6 A–B, §7) and the existing code from D1 (`domain/`, `geometry/`, `data/`, `assets/campus.json`) before writing anything.
This brief covers tasks **T4, T5, T6, T7** only. Not in scope: date/period picker UI, filter/search UI, bottom sheet, booking button, reset FAB animation (T8–T12). Leave clean extension points for them.

## Goal
The main screen shows the whole HCMUS NVC campus drawn on ONE custom View (`CampusMapView`) with all 180 rooms grouped by building/floor, status colors, building heat + `x/y` badge, labels and roads; the user can pan (bounded), pinch-zoom around the fingers' focal point (bounded), tap rooms to select/deselect (correct after any pan/zoom and near cell edges), and tap a building header to animate into Focus mode. A legend card can be toggled.

## 1. `geometry/CampusGeometry` (pure Kotlin, no android.*)
Computes world-space rects ONCE from `Campus` using layout constants (put them in one `object LayoutSpec`):
cell 40×28, gap 4, corridor 16 (inserted after the first `ceil(roomsPerFloor/2)` rooms of each floor — the "aisle"), floor-label column 28 on the left, header height 44, padding 12. Hall rooms use `cellWidthFactor` (width = 40·f + 4·(f−1)).
- Highest floor is the TOP row (elevation view), floor 1 at the bottom.
- Expose: `buildingRect(id)`, `headerRect(id)`, `floorRowRect(buildingId, floor)`, `floorLabelRect(buildingId, floor)`, `roomRect(roomId)`, `contentBounds` (union of buildings + decorations, padded 40), and the per-building grid parameters the hit-tester needs (left of first cell, column x-starts, row tops).
- Pre-compute everything into maps/arrays at construction; no allocation per query.
- If buildings from `campus.json` overlap each other or a decoration, or fall outside the world, you MAY adjust the `origin`/decoration rects in `campus.json` so the layout is clean (keep the overall arrangement of PLAN §2.3: I, Thư viện, E on top row; road; B, C, F, Hội trường bottom row; gate road at the bottom). Report any change.

## 2. `geometry/CameraTransform` (pure Kotlin) — PLAN §4.1–4.3
State: `scale`, `offsetX`, `offsetY`, viewport `w,h`, content bounds.
- `screenToWorld(x,y)`, `worldToScreen(x,y)` (write into a reusable out-param `Vec2`/FloatArray to avoid allocation in hot paths; an allocating convenience overload is fine for tests).
- `fitScale = min(w/content.w, h/content.h)`; `minScale = fitScale*0.8`; `maxScale = 6f` (but never below `fitScale`).
- `panBy(dx,dy)` then clamp; `zoomBy(factor, fx, fy)`: `s' = clamp(s·k)`, `o' = f − (f − o)·(s'/s)`, then clamp offset.
- Clamp per §4.3 with margin `m = 0.25·min(w,h)` (scaled content must keep ≥ m px visible on each axis).
- `fitTo(rect: WorldRect, paddingPx)` → returns a target (scale, offsetX, offsetY) without mutating, used by animations (Focus mode now; Reset View in T12 uses `fitTo(contentBounds)`).
- `snapshot()` → `CameraSnapshot(centerWorldX, centerWorldY, relScale = scale/fitScale)`; `restore(snapshot)` after viewport change (rotation); `setViewport(w,h)` keeps the current snapshot.
- `defaultView()` = fit content centered.

## 3. `geometry/HitTester` (pure Kotlin) — PLAN §4.4
`sealed interface HitResult { data class Room(id); data class BuildingHeader(id); data object None }`
`fun hit(screenX, screenY, camera, geometry, tolerancePx): HitResult`:
1. Convert to world. 2. Header rects first (exact). 3. For each building whose rect inflated by `tol = tolerancePx / scale` contains p: compute row & column from the grid in O(1) (account for the corridor and hall widths); if p is inside a cell → that room; if in a gap/corridor/outside within `tol` of the nearest cell edge → nearest cell by distance to rect; else None. Floor-label column and header padding are not rooms. 4. Otherwise None.
The View passes `tolerancePx = 6dp` converted with display density.

## 4. State (`state/`)
- `MapState` (immutable data class): `slot: TimeSlot`, `selectedIds: List<String>` (insertion-ordered, no duplicates), `focusedBuildingId: String?`, `statusMap: Map<String, RoomStatus>`, `occupancy: Map<String, Occupancy>`, `campusOccupancy: Occupancy`, plus a placeholder `filter: FilterCriteria = FilterCriteria()` and `matchingIds: Set<String>?` (null = no filter) for T9.
- `MapReducer` (pure Kotlin, unit-tested): `toggleRoom(state, id)` — only FREE rooms can be selected; tapping a selected room always deselects; tapping non-FREE unselected rooms returns state unchanged plus an `Effect.ShowRoomInfo(id, status)`; `focusBuilding(id)`, `exitFocus()`; `withSlot(slot, bookings)` recomputes statusMap/occupancy and PRUNES selected rooms that are no longer FREE, emitting `Effect.SelectionPruned(codes)` (wired to UI in T8 but implement now).
- `MapViewModel(repository, clock)` + `ViewModelProvider.Factory`; exposes `StateFlow<MapState>` and a `SharedFlow<Effect>`; persists `selectedIds`, `focusedBuildingId`, slot (date ISO string + periods), and the last `CameraSnapshot` in `SavedStateHandle`. Default slot = today + `Periods.currentPeriod(now)` as a 1-period slot (if null → tomorrow period 1). Inject a `java.time.Clock` (default system) so tests are deterministic.
- **Camera is owned by `CampusMapView`** (gesture frames must not go through StateFlow). The view reports `onCameraSettled(snapshot)` at gesture/animation end → ViewModel saves it → on recreate the Activity hands it back to the view, which restores it in `onSizeChanged`.

## 5. `ui/map/CampusMapView : View` + `ui/map/MapPaints`
- Colors in `res/values/colors.xml` (and `values-night` if trivial) — shared by the map and the legend: status FREE light green, BOOKED red-orange, MINE purple, UNAVAILABLE grey 40% alpha + diagonal hatch, selected stroke strong blue 3dp + check mark, filtered-out alpha 20% (support it now via `matchingIds`), heat LOW green / MEDIUM yellow / HIGH orange / FULL red, road/yard/parking/canteen/gate muted tones, text colors.
- `MapPaints` constructed once (per view) from resources; hatch drawn with a cached `Path`/`BitmapShader` created once. **No allocation in `onDraw()`**: no `Paint()`, `Path()`, `RectF()`, string formatting, lists, lambdas capturing; pre-build per-room label strings and `RectF`s (from `WorldRect`) once; pre-format badge strings only when occupancy changes (in `setState`).
- Draw order inside `canvas.save(); translate(offset); scale(scale)`: world background → decorations with labels → for each visible building (cull with viewport-in-world): body, header filled with heat color + name + `x/y` badge, floor labels `T1…Tn`, room cells with status style, type marker (LAB/COMPUTER_LAB rounded corners + small monitor glyph, LIBRARY book glyph, HALL wide), selected overlay, then dim overlay (alpha 30%) for non-focused buildings when in Focus mode.
- LOD by on-screen cell width `cw = 40·scale` px: `cw < 44dp` → no room codes; `44–110dp` → room codes; `> 110dp` → codes + type glyph + capacity. Building names/badges always visible (draw them at a screen-constant text size so they stay legible at default zoom — compute text size / scale).
- Gestures: `ScaleGestureDetector` (use `focusX/focusY`) + `GestureDetector` (`onScroll` → pan, `onSingleTapUp` → tap). Ignore taps while/just after a scale gesture; a drag that moves beyond touch slop must not select (AC-08). When a second finger lifts mid-gesture, continue panning without a jump (AC-30). Call `parent.requestDisallowInterceptTouchEvent(true)` while interacting.
- `invalidate()` only when the camera changes (gesture/animator) or `setState()` receives a different state (`!=`). Add a debug-only draw counter logged with tag `CampusMapView` (AC-26).
- Focus animation: `ValueAnimator` 350 ms `FastOutSlowInInterpolator` from current camera to `camera.fitTo(buildingRect, 24dp)`; cancel any running animator before starting a new one. Expose `animateTo(target)` and `animateToRoom(roomId)` (for the bottom sheet in T10) and `resetView()` animating to `defaultView()` (FAB comes in T12, but implement the method).
- Callback interface `Listener { onRoomTap(id); onBuildingHeaderTap(id); onEmptyTap(); onCameraSettled(snapshot) }`.

## 6. `MainActivity` + layout
- `activity_main.xml`: `CoordinatorLayout` root (bottom sheet comes later) containing the full-screen `CampusMapView`, a top overlay strip (`MaterialCardView`) with a TextView showing the current slot text (e.g. "Hôm nay 25/11 · Tiết 8 (13:40–14:30)") — placeholder for T8 — and a "Chú thích" toggle button; a back chip "← Tòa E" visible only in Focus mode.
- Legend (T5): `MaterialCardView` anchored top-end, width ≤ 30% of screen in landscape / ≤ 70% in portrait but placed so it doesn't cover the map center, scrollable, hidden by default, toggled by the button. Rows: swatch + label for FREE "Trống", BOOKED "Đã đặt", MINE "Của tôi", UNAVAILABLE "Bảo trì / không khả dụng", selected "Đang chọn", filtered "Không khớp bộ lọc", heat levels "<40% / 40–70% / 70–90% / ≥90% phòng đang dùng", and type glyphs (Phòng máy, Lab, Thư viện, Hội trường). Implement swatches with a tiny custom `LegendSwatchView` that reuses `MapPaints` so colors can never drift.
- Room tap → ViewModel; non-FREE → Snackbar "E401 · Đã đặt (tiết 7–9)" style message (from `Effect.ShowRoomInfo`). Building header tap → focus + animate. Back press / back chip in Focus mode → exit focus + animate to default view (use `OnBackPressedCallback` enabled only while focused).
- Collect state with `repeatOnLifecycle(Lifecycle.State.STARTED)`.
- Must work in portrait and landscape (Activity is recreated; state from ViewModel/SavedStateHandle; camera restored from snapshot).

## 7. Unit tests (JVM, `app/src/test`)
- U1–U3 `CameraTransformTest`: round-trip screen↔world at several (scale, offset); focal invariance (world point under focal before == after zoom, |Δ| < 1e-3); scale clamps at min/max; offset clamp keeps ≥ margin visible after extreme pans, at min and max scale; `fitTo` result contains the rect; snapshot/restore across a viewport change (portrait 1080×2200 → landscape 2200×1080) keeps the same world center and relScale (clamped).
- `CampusGeometryTest`: every room rect inside its building rect; no two room rects intersect; no two building rects intersect; buildings don't intersect decorations; everything inside world bounds; top row is the highest floor; corridor gap exists between column ceil(n/2) and the next.
- U7–U8 `HitTesterTest`: centers of all 180 rooms hit themselves at default view AND after pan + zoom ×0.8, ×3, ×6 (loop over all rooms); a point 3 px outside a cell edge (tolerance 6 px) hits that cell; a point in the middle of the corridor further than tolerance from any cell → None; middle of the internal road → None; header center → BuildingHeader; floor label column → None.
- U9 `MapReducerTest`: toggle select/deselect; cannot select BOOKED/MINE/UNAVAILABLE (effect emitted, state unchanged); no duplicates under repeated toggles (even count → not selected, odd → selected); deselect returns the room to its underlying status (status map untouched); `withSlot` prunes now-booked selections and reports their codes; focus/exit focus.
- `MapViewModelTest` (plain JVM, construct with a fixed `Clock` and `SavedStateHandle()`): default slot from clock; selection saved into SavedStateHandle and restored by a new ViewModel built from the same handle (simulates rotation/process death). Use `kotlinx-coroutines-test` ONLY if it is already resolvable; otherwise read `stateFlow.value` directly and avoid coroutine test deps.

## Rules
- Only write inside `C:\Mobile-project1`. Don't touch `docs/`, the PDF, `.codex/brief-*`.
- Keep D1 public APIs unless a change is needed; if you change them, update their tests and report it.
- No new dependencies except: `androidx.coordinatorlayout`/`material` already present; `kotlinx-coroutines-test` (testImplementation) only if needed and cached.
- No per-room `View`s or widgets — the map is ONE `View`.
- English identifiers/comments; Vietnamese user-facing strings in `res/values/strings.xml`.
- Do not `git commit` or switch branches.

## Verification you must run
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` then from repo root: `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (lint: there must be no `DrawAllocation` warnings in `CampusMapView`). All dependencies are already in the Gradle cache (the D1 build passed outside the sandbox), and `C:\Users\nambu\.gradle` has been added as a writable dir for this run. If the sandbox still blocks Gradle, say so clearly and continue — Claude runs the build outside the sandbox.

## Output
`.codex/` is read-only for you — do NOT write files there or a result file at the repo root. Put the summary in your FINAL MESSAGE (it is captured automatically): files created/changed, any `campus.json` layout changes, deviations and why, test/lint results, open questions.
