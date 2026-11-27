# Brief E1 — Seat-map style camera: tight pan bounds, fit-width default, rotation scaling

You are the engineer. Repo `C:\Mobile-project1` (branch already checked out). Do not commit; never write into `.codex/` or `docs/`. Your FINAL MESSAGE is the result: files changed, deviations, test result. Keep it short. No new dependencies. Do not explore the repo beyond the files named here.

## Problems (seen on a real phone, 1220×2712 px, density ≈ 3.4)
1. Pan range too wide: user can drag until only 25% of the map is left → large empty areas. Zoom-out goes to 0.8× fit → empty bars.
2. Landscape: map is tiny. World is 1064×1248 (taller than wide); default = "contain" so in landscape (visible ≈ 2520×1030 px) scale ≈ 0.85 → a 40×28 room cell is ~10 dp. Rotation restores `relScale = scale / fitScale`, so it stays tiny.

Target behaviour = cinema/concert seat map: default view fills the visible WIDTH, user scrolls the other axis; content edges stop at the edge of the visible area; an axis whose content is smaller than the visible area is centred and locked.

## File 1: `app/src/main/java/com/example/hcmusroommap/geometry/CameraTransform.kt` (pure Kotlin, keep it Android-free)
Current facts: constructor `(contentBounds, overviewBounds = contentBounds, defaultPaddingPx = 0f)`; insets `leftInset/topInset/rightInset/bottomInset`; private `visibleWidth/visibleHeight/visibleCenterX/visibleCenterY`; `fitScale = min(visibleWidth/overview.width, visibleHeight/overview.height)`; `minScale = fitScale*0.8f`; `maxScale = max(6f, fitScale)`; `margin = min(width,height)*0.25f`; `clampAxis` keeps `margin` px visible; `snapshot()/restore()` use `relScale = scale/fitScale`; `defaultView() = fitTo(overviewBounds, defaultPaddingPx)`.

Changes:
- Add constructor param `overscrollPx: Float = 0f` (last param, ≥ 0).
- Keep `fitScale` (contain of overviewBounds, unchanged formula) — used by callers.
- New `val defaultScale: Float` = `(max(1f, visibleWidth - 2*defaultPaddingPx) / overviewBounds.width)` clamped to `[minScale, maxScale]` (fit-width). When width/height is 0 return 1f.
- `minScale` = contain of **contentBounds**: `min(visibleWidth / contentBounds.width, visibleHeight / contentBounds.height)` (whole campus visible, never smaller). When viewport is 0 return 1f.
- `maxScale` = `max(6f, defaultScale * 4f)` — careful: defaultScale clamps with maxScale; compute the unclamped fit-width value in a private property and use it in both to avoid recursion.
- Remove `margin`. Replace `clampAxis` with (per axis; `a` = visible start = left/top inset, `L` = visible length, `start/end` = content bounds on that axis, `p = overscrollPx`):
  ```
  S = (end - start) * s
  if (S + 2p <= L) offset = a + (L - S)/2 - start*s            // centred & locked
  else offset.coerceIn(a + L - p - end*s, a + p - start*s)
  ```
  Clamping is against the visible rectangle (between insets), not the whole view.
- `defaultView()` = `centerOn(overviewBounds.centerX, overviewBounds.centerY, defaultScale)` (clamp then positions it; landscape shows the middle band, top/bottom reachable by vertical pan).
- `snapshot()` stores `relScale = scale / defaultScale`; `restore()` uses `s = relScale * defaultScale` (keep the centre-world logic). Effect: portrait default (relScale 1) → landscape default after rotation, and any zoom keeps its ratio to the new default. `setViewport`/`setInsets` already call snapshot/restore — keep that.
- `fitTo`, `centerOn`, `zoomBy`, `panBy`, `set`, `apply` keep their signatures and use the new clamp.

## File 2: `app/src/main/java/com/example/hcmusroommap/ui/map/CampusMapView.kt`
- In `setCampus`: `CameraTransform(value.contentBounds, value.overviewBounds, defaultPaddingPx = 4f * density, overscrollPx = 16f * density)`.
- In `animateToRoom`: `val targetScale = maxOf(c.scale, minOf(c.maxScale, c.defaultScale * 2.5f))`.
Nothing else in this file.

## File 3: `app/src/test/java/com/example/hcmusroommap/geometry/CameraTransformTest.kt`
Update tests that use `margin`, the 0.8 min scale, contain-based default or `relScale = scale/fitScale`. Required assertions (use `CampusGeometry(realCampus())` as the existing tests do, and the existing `bounds` fixture where convenient):
- Default scale == fit-width (`(visibleW - 2*pad)/overview.width`, within clamp) for portrait 1220×2712 (insets 0, 526, 0, 504) and landscape 2712×1220 (insets 0, 190, 190, 27). Landscape default scale ≥ 2.0. All building grid rects' left/right lie inside the visible x-range (± 0.01) at the default view.
- Pan clamp: after `panBy(±1e6, ±1e6)` at a zoomed scale, content left edge == `leftInset + overscroll` or content right edge == `width - rightInset - overscroll` (same for y). Locked axis case: landscape 2712×1220, insets (0,190,190,27), camera at `minScale` (≈0.80, height-limited) → scaled content width ≈ 851 px < visible 2522 px, so `panBy(1e6, 0)` and `panBy(-1e6, 0)` leave `offsetX` unchanged and the content is horizontally centred in the visible x-range.
- `zoomBy(0.01f, …)` stops at `minScale` = contain of contentBounds; zoomBy huge stops at `maxScale`.
- Rotation: camera at default view in portrait → `setViewport(2712,1220)` + landscape insets → `scale == defaultScale` (± 0.001); a zoom of 2× default in portrait stays 2× the landscape default after rotation, and centre world point is preserved when not clamped.
- Keep all other existing tests green (adjust only what these semantics change). Do not touch other test files unless they fail because of this change (HitTesterTest may build cameras — only adapt if it breaks).

## Verification (run once at the end)
PowerShell/Git Bash: `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr" ./gradlew.bat --offline testDebugUnitTest --console=plain`. If it fails, fix and re-run; otherwise don't re-run.
