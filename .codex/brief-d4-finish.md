# Brief D4: (A) collapsed-sheet nav-bar fix, (B) Reset View, MainActivity refactor, performance & edge cases

You are the engineer. Repository `C:\Mobile-project1` (a fresh branch is checked out for you). Read `docs/PLAN.md` (§3, §6 C, F, G) and the current code. Everything up to D3b is done and verified on a real phone (Xiaomi 1220×2712, density ≈ 3.4, 3-button nav bar ≈ 150 px). Do not commit; never write into `.codex/` or `docs/`; your FINAL MESSAGE is the result (files changed, deviations, test/lint results, open questions). No new dependencies of any kind (including androidTest) unless explicitly listed here.

## Part A — collapsed bottom sheet overlaps the navigation bar (PORTRAIT) — do this first
Symptom on the phone: with 0 selected the slot line is drawn under the nav bar; with 1+ selected the "Đặt phòng (mẫu)" button is half under it.
Root cause: in `MainActivity` the `sheetHeader` is forced to a fixed height (`headerHeight = peek - navigationInset`, peek = 104dp + nav) while its content (drag handle + summary + book button + slot line + paddings) is ~130dp, so it overflows into the nav padding.
A previous attempt switched the header to wrap_content and measured it, but it REGRESSED: the peek became far too small (the whole summary sat under the nav bar). Likely the measurement happened before the header had its final content/width, or the measured value was taken from a constrained (exactly-sized) pass. Do it robustly:
1. Header uses `wrap_content` height. Compute its natural height with an explicit measure: `header.measure(MeasureSpec.makeMeasureSpec(sheetWidth, EXACTLY), MeasureSpec.makeMeasureSpec(0, UNSPECIFIED))` AFTER the summary/slot/canBook views have been bound for the current state, then `peek = header.measuredHeight + navigationInset`. Re-run whenever the bound summary content changes (0 ↔ 1 ↔ n selected, focus summary, slot text) and on layout size changes; apply only when the value actually changes (no layout loops).
2. Collapsed header content: handle, summary (max 2 lines, ellipsize end), then one row: book button (only when selection exists) + slot line (single line, ellipsize, weight 1).
3. Camera bottom inset and the empty-result card offset use the new peek.
4. Landscape side panel must be unaffected.
5. Add a JVM-testable pure helper for the peek arithmetic (e.g. `SheetMetrics.peek(headerHeight, navInset, maxSheetHeight)`) with a unit test (never smaller than header + nav, clamped to max).

## Part B1 — Reset View (T12, PLAN AC-15, AC-32)
- A `FloatingActionButton` (icon: a simple "center/focus" vector drawable you create; contentDescription "Đặt lại góc nhìn"). Portrait: bottom-end, kept above the collapsed sheet (anchor/offset follows the peek); landscape: bottom-end of the map area, left of the side panel when expanded.
- Tap → `CampusMapView.resetView()` (animated, 350 ms, cancels any running animation), exits Focus mode, and keeps filter + selection + sheet content unchanged. Show a short Snackbar "Đã đặt lại góc nhìn · bộ lọc và phòng đã chọn được giữ nguyên".

## Part B2 — MainActivity refactor (code-quality rubric)
`MainActivity` is ~430 lines. Split by responsibility without changing behaviour:
- `ui/topbar/TopBarController` — slot text, "Hiện tại", date/period pickers, search field (debounce, focus clearing), filter chips/dialogs, empty-result card.
- `ui/sheet/SheetController` — portrait BottomSheet and landscape side panel, peek/inset computation (Part A), summary, selected list adapter, room detail (timeline + history), floor list, book button.
- `ui/legend/LegendController` — legend card build/toggle/sizing.
- `MainActivity` keeps: ViewModel creation, binding inflate, window insets dispatch, collecting state/effects and forwarding to controllers + map, back-press callbacks, CampusMapView.Listener.
Controllers receive the binding (or the views they own) and lambdas/ViewModel calls; they hold no state of their own that should survive rotation.

## Part B3 — Performance (T13, PLAN §3.4, AC-25..27)
- Remove the per-frame `Log.d` in `onDraw()`; keep a debug-only draw counter readable by tests/debug (log a summary at most once per second or on `onDetachedFromWindow`).
- Confirm and keep: no allocations in `onDraw()` (no `Paint()`, `Path()`, `RectF()`, string building, lambdas, iterators over boxed collections); viewport culling per building; invalidate only on camera/state change.
- Cache the static background (world background, decorations, roads, building bodies/borders, floor labels) in an `android.graphics.Picture` rebuilt only when geometry changes; draw it with `canvas.drawPicture` inside the camera transform. Dynamic layers (room cells/status, selection, flash, dim, badges/headers) stay per-frame.
- Fix lint `UseKtx` warnings in code you touch.

## Part B4 — Edge cases (PLAN §6.G) — verify, fix if needed, add JVM tests where logic allows
- AC-29 rapid repeated taps on the same cell: final selection parity correct, no duplicate list rows.
- AC-30 pinch starting with a finger on a cell never selects; lifting one finger mid-pinch continues as pan without a jump.
- AC-31 filter combination with zero results shows the empty card and keeps the selection.
- AC-32 Reset during an animation (e.g. animateToRoom/focus) cancels it cleanly.
- AC-33 past dates disabled in the picker; booking a past slot rejected (already implemented — keep tests green).

## Verification
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`; `./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain` (`~/.gradle` writable). If the Kotlin daemon is blocked, Gradle's fallback compiler is fine. Report results.
