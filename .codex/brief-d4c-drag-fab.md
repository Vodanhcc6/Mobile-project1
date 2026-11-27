# Brief D4c — Draggable Reset View button (chat-head style)

You are the engineer. Repo `C:\Mobile-project1` (branch `codex/d4b-finish`, uncommitted D4b work present — keep it). Do not commit; never write into `.codex/` or `docs/`. FINAL MESSAGE: files changed, deviations, test result — short. No new dependencies. Open only the files you edit. Do not touch `geometry/`, `CampusMapView`, `MapPaints`, colours or the sheet header measure logic.

## Goal
The Reset View FAB (`binding.resetView`, a `FloatingActionButton` in both `activity_main.xml` layouts, `layout_gravity="bottom|end"`, margin 12dp) can be dragged anywhere over the map area. On release it snaps horizontally to the nearest side (left or right edge), keeping its vertical position. A tap (no drag) still triggers the existing click listener in `MainActivity` (exit focus + reset + Snackbar). Position survives rotation and process death.

## Current code facts
- `ui/sheet/SheetController.kt`: `sizeOverlays()` computes `margin` (12dp px), `top` (top strip bottom, + margin in portrait), `panelWidth` (landscape side panel, 0 in portrait), `peek` (portrait measured peek incl. nav inset), `navigationInset`. It calls `positionReset(margin + panelWidth, margin + navigationInset)` (landscape) and `positionReset(margin, margin + peek)` (portrait); `positionReset(end, bottom)` sets the FAB's `marginEnd`/`bottomMargin`.
- `MainActivity` sets `binding.resetView.setOnClickListener { exitFocus(); Snackbar…setAnchorView(binding.resetView).show() }`.
- `state/MapViewModel.kt` has `private val savedState: SavedStateHandle` and saves the camera as `savedState[CAMERA] = floatArrayOf(...)`, read back via `savedState.get<FloatArray>(CAMERA)`.

## Design
1. Pure helper `ui/controls/FabPlacement.kt` (Android-free, JVM-testable):
   ```kotlin
   data class FabBounds(val left: Float, val top: Float, val right: Float, val bottom: Float) // allowed range of the FAB's top-left corner
   data class FabPosition(val side: Int /* 0 = left, 1 = right */, val fraction: Float /* 0 = top, 1 = bottom */)
   object FabPlacement {
       val DEFAULT = FabPosition(1, 1f)
       fun clampX(x: Float, b: FabBounds): Float; fun clampY(y: Float, b: FabBounds): Float
       fun resolve(p: FabPosition, b: FabBounds): Pair<Float, Float>      // x = left or right, y = top + fraction*(bottom-top)
       fun snap(x: Float, y: Float, fabWidth: Float, b: FabBounds): FabPosition // side by FAB centre vs bounds centre ((left+right+fabWidth)/2), fraction clamped to [0,1] (0 when bottom<=top)
   }
   ```
   Test `app/src/test/java/com/example/hcmusroommap/ui/FabPlacementTest.kt`: resolve of DEFAULT = (right, bottom); snap left/right by centre; fraction clamping; degenerate bounds (bottom < top) don't crash.
2. `ui/controls/ResetButtonController.kt` — owns the FAB's touch + placement:
   - Constructor: `(fab: View, initial: FabPosition, onMoved: (FabPosition) -> Unit)`.
   - `fun setBounds(b: FabBounds)` — stores bounds and applies the current position (translation, see below). Called from `SheetController.sizeOverlays()` instead of `positionReset`.
   - Placement: keep the FAB's layout fixed (gravity `top|start`, margins 0 in both XML layouts — change them) and move it only with `translationX/Y` = resolved top-left (root coordinates; root has no padding issues because `SheetController` already works in root coords — use the same coordinate space as `top`).
   - Touch (`setOnTouchListener`): on DOWN record raw point + start translation; on MOVE, once distance > `ViewConfiguration.scaledTouchSlop`, enter drag: `parent.requestDisallowInterceptTouchEvent(true)`, haptic `HapticFeedbackConstants.VIRTUAL_KEY`, animate scale to 1.1 (100 ms); follow the finger with clamped translation. On UP: if dragging → `snap`, animate translationX/Y to the resolved point (220 ms, `FastOutSlowInInterpolator`), scale back to 1, call `onMoved(position)`; if not dragging → `fab.performClick()`. On CANCEL: snap back to the last saved position. Return true for all events of the gesture.
   - Must not allocate per MOVE beyond trivial floats (no new animators per MOVE).
   - Rotation/bounds change while idle: re-resolve from the saved `FabPosition` (no animation).
3. `SheetController`: replace `positionReset(...)` calls with `resetButton.setBounds(FabBounds(...))` where, in root coordinates and with `fabW/fabH` = FAB measured size:
   - portrait: `left = margin`, `right = w - margin - fabW`, `top = top` (already includes margin), `bottom = h - margin - peek - fabH`.
   - landscape: `left = margin`, `right = w - margin - panelWidth - fabW` (RTL: `left = margin + panelWidth`, `right = w - margin - fabW`), `top = top + margin`, `bottom = h - margin - navigationInset - fabH`.
   Remove `positionReset`. If the FAB is not measured yet (width 0), skip until next `sizeOverlays()`.
   Pass the controller into `SheetController` the way other collaborators are passed (constructor param or setter) — your choice, keep it simple.
4. `MapViewModel`: `val resetButtonPosition: FabPosition` (from `savedState.get<FloatArray>(RESET_FAB)`, default `FabPlacement.DEFAULT`) and `fun saveResetButtonPosition(p: FabPosition)` storing `floatArrayOf(side.toFloat(), fraction)`. Add one test in `MapViewModelTest.kt` that a saved position is restored by a new ViewModel built on the same `SavedStateHandle` (follow how the existing camera-snapshot test does it, if present; otherwise construct as the other tests do).
5. `MainActivity`: create `ResetButtonController(binding.resetView, viewModel.resetButtonPosition, viewModel::saveResetButtonPosition)` before `SheetController.sizeOverlays()` can run; keep the existing click listener. Snackbar: keep `setAnchorView(binding.resetView)` only when the FAB's resolved fraction ≥ 0.5; otherwise show it without an anchor.
6. Accessibility: keep contentDescription "Đặt lại góc nhìn"; TalkBack activation must still reset (it calls `performClick`, which the click listener handles). No tooltip.

## Verification (once)
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr" ./gradlew.bat --offline testDebugUnitTest assembleDebug --console=plain`.
