# Brief D4b: Reset View, MainActivity refactor, performance & edge cases

You are the engineer. Repository `C:\Mobile-project1` (a fresh branch is checked out for you). Work from this brief; open only the files you edit. Everything up to E2 (seat-map camera, visual redesign, measured collapsed-sheet header via `SheetMetrics`) is done and verified on a real phone (Xiaomi 1220×2712, density ≈ 3.4, 3-button nav bar ≈ 150 px). Do not commit; never write into `.codex/` or `docs/`; your FINAL MESSAGE is the result (files changed, deviations, test/lint results, open questions). No new dependencies of any kind (including androidTest) unless explicitly listed here.

Must NOT regress (all verified on the phone): `CameraTransform` behaviour (do not edit `geometry/`); the E2 look (colours, `MapPaints` drawing, seat insets `drawRect`, badge pills); the flash rule `val selected = if (room.id == flashingRoomId) flashVisible else room.selected`; the portrait header measure (`header.measure(EXACTLY w, UNSPECIFIED)` → `SheetMetrics.peek`) and the `sheetHeaderBound`/`mapInsetTop`/`mapInsetBottom` change guards. Keep all view ids. Existing unit tests must stay green.

## Part B1 — Reset View (AC-15, AC-32)
- A `FloatingActionButton` (icon: a simple "center/focus" vector drawable you create; contentDescription "Đặt lại góc nhìn"). Portrait: bottom-end, kept above the collapsed sheet (anchor/offset follows the peek); landscape: bottom-end of the map area, left of the side panel when expanded.
- Style: `Widget.Material3.FloatingActionButton.Secondary` (size normal), matches the brand theme.
- Tap → `CampusMapView.resetView()` (goes to `CameraTransform.defaultView()`, the fit-width view) (animated, 350 ms, cancels any running animation), exits Focus mode, and keeps filter + selection + sheet content unchanged. Show a short Snackbar "Đã đặt lại góc nhìn · bộ lọc và phòng đã chọn được giữ nguyên".

## Part B2 — MainActivity refactor (code-quality rubric)
`MainActivity` is ~430 lines. Split by responsibility without changing behaviour:
- `ui/topbar/TopBarController` — slot text, "Hiện tại", date/period pickers, search field (debounce, focus clearing), filter chips/dialogs, empty-result card.
- `ui/sheet/SheetController` — portrait BottomSheet and landscape side panel, peek/inset computation (keep the measured-header + `SheetMetrics.peek` logic exactly), summary, selected list adapter, room detail (timeline + history), floor list, book button.
- `ui/legend/LegendController` — legend card build/toggle/sizing.
- `MainActivity` keeps: ViewModel creation, binding inflate, window insets dispatch, collecting state/effects and forwarding to controllers + map, back-press callbacks, CampusMapView.Listener.
Controllers receive the binding (or the views they own) and lambdas/ViewModel calls; they hold no state of their own that should survive rotation.

## Part B3 — Performance (T13, PLAN §3.4, AC-25..27)
- Remove the per-frame `Log.d` in `onDraw()`; keep a debug-only draw counter readable by tests/debug (log a summary at most once per second or on `onDetachedFromWindow`).
- Confirm and keep: no allocations in `onDraw()` (no `Paint()`, `Path()`, `RectF()`, string building, lambdas, iterators over boxed collections); viewport culling per building; invalidate only on camera/state change.
- Cache the static, scale-independent background (world background, decoration shapes, road dashed lines, trees, building shadows + white bodies, floor labels, stairs glyphs) in an `android.graphics.Picture` rebuilt only when geometry changes; draw it with `canvas.drawPicture` inside the camera transform. Everything whose size depends on `c.scale` (decoration labels, building header text and badge pills, stairs label visibility) and dynamic layers (header heat tint, room cells/status, selection, flash, dim) stay per-frame. Keep viewport culling for the per-frame layers.
- Fix lint `UseKtx` warnings in code you touch.

## Part B4 — Edge cases (PLAN §6.G) — verify, fix if needed, add JVM tests where logic allows
- AC-29 rapid repeated taps on the same cell: final selection parity correct, no duplicate list rows.
- AC-30 pinch starting with a finger on a cell never selects; lifting one finger mid-pinch continues as pan without a jump.
- AC-31 filter combination with zero results shows the empty card and keeps the selection.
- AC-32 Reset during an animation (e.g. animateToRoom/focus) cancels it cleanly.
- AC-33 past dates disabled in the picker; booking a past slot rejected (already implemented — keep tests green).

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (`~/.gradle` writable). If the Kotlin daemon is blocked, Gradle's fallback compiler is fine. Report results.
