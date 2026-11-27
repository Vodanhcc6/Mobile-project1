# Brief E2 — Visual redesign (seat-map look) + robust collapsed-sheet header

You are the engineer. Repo `C:\Mobile-project1` (branch checked out). Do not commit; never write into `.codex/` or `docs/`. FINAL MESSAGE = files changed, deviations, test/lint result — short. No new dependencies (Material is 1.10.0: do NOT use `colorSurfaceContainer*` attrs). Do not touch `geometry/`, `state/`, `domain/`, `data/`, `campus.json`, hit-testing or camera logic. Keep every view id that Kotlin code uses. Work only from this brief; open only the files you edit.

Goal: the app looks like a modern cinema/concert seat picker — calm neutral background, white rounded "cards" for buildings, seat-like rounded room cells with visible gaps, one strong brand colour for selection, soft status colours, bold readable labels; consistent Material 3 chrome.

## 1. Palette — `app/src/main/res/values/colors.xml` (replace values, keep names; add new names listed)
```
map_background  #EEF1F5     map_body        #FFFFFF     map_border     #CBD5E1
map_free        #DCF5E3     map_free_stroke #5FBF7F (new)
map_booked      #F7B9A8     map_booked_mark #D9583B (new)
map_mine        #8B5CF6     map_unavailable #F1F3F5     map_hatch      #AEB7C4 (new)
map_selected    #1D4ED8     map_selected_dark #1E3A8A (new)
map_heat_low    #22C55E     map_heat_medium #EAB308     map_heat_high  #F97316   map_heat_full #EF4444
map_road        #DDE3EA     map_road_line   #FFFFFF (new)
map_yard        #D9EED8     map_parking     #E3E7EE     map_canteen    #F5E6CC
map_trees       #3E9B5F     map_trees_light #66BB7F (new)
map_office      #E7E2DA     map_study_area  #DDF1F0     map_study_border #8CC7C3   map_gate #C9D6E3
map_text        #0F172A     map_text_secondary #64748B (new)   map_text_on_dark #FFFFFF (new)
map_shadow      #1A0F172A (new)   map_dim #B3EEF1F5
brand_primary #1D4ED8  brand_on_primary #FFFFFF  brand_primary_container #DBE4FF  brand_on_primary_container #0B1F5C
brand_secondary_container #E0E7FF  brand_on_secondary_container #1E293B  brand_outline #CBD5E1  text_secondary #64748B
```

## 2. Theme — `values/themes.xml` (Theme.HcmusRoomMap, parent stays Theme.Material3.Light.NoActionBar)
Add: `colorPrimary`=brand_primary, `colorOnPrimary`, `colorPrimaryContainer`, `colorOnPrimaryContainer`, `colorSecondaryContainer`, `colorOnSecondaryContainer`, `colorOutline`=brand_outline, `colorSurface` #FFFFFF, `colorOnSurfaceVariant`=text_secondary, `shapeAppearanceCornerMedium`/`shapeAppearanceCornerLarge` rounded 14dp/20dp (via `ShapeAppearance.Material3.*` parents with `cornerSize`). Keep the existing items.

## 3. Canvas painting — `ui/map/MapPaints.kt` (all Paint/Path/Typeface/PathEffect objects created once as fields)
- Typefaces: `headerText` bold (`Typeface.create(Typeface.DEFAULT, Typeface.BOLD)`), `text` medium (`Typeface.create("sans-serif-medium", Typeface.NORMAL)`). New `textOnDark` = copy of `text` coloured map_text_on_dark. New `secondaryText` (centered, map_text_secondary, medium) for floor labels.
- New paints: `freeStroke` (stroke 0.8 world units, map_free_stroke), `bookedMark` (fill map_booked_mark), `selectedFill` (fill map_selected), `selectedRing` (stroke map_selected_dark), `shadow` (fill map_shadow), `roadLine` (stroke 1.5, map_road_line, `DashPathEffect(floatArrayOf(8f, 6f), 0f)`), `treesLight`, `heatTint[4]` = heat colours with alpha 0x2E, `badgeFill[4]` = solid heat colours. `badgeText` becomes white bold, `textAlign = CENTER`. Hatch tile uses map_hatch.
- `drawCell(canvas, rect, status, type)` — `rect` is the already-inset draw rect (see §4). Radius: LECTURE 3.5, LAB/COMPUTER_LAB 6, LIBRARY 4, HALL 8. FREE: fill map_free + `freeStroke`. BOOKED: fill map_booked + dot (radius 1.8) at top-left in `bookedMark`. MINE: fill map_mine + white ★ (use `textOnDark`-coloured symbol paint). UNAVAILABLE: fill map_unavailable + hatch + thin border (map_border). No black border on any status.
- `drawSelection(canvas, rect, scale, radius)` — new signature with the cell radius: solid `selectedFill` round-rect, then `selectedRing` round-rect with strokeWidth `2f * density / scale`, then a white check mark (stroke `textOnDark` colour, width 1.6) at the top-right. Update the 2 callers (CampusMapView, LegendSwatchView) and expose a helper `cornerRadius(type: RoomType): Float` so callers pass the same radius.
- `drawTrees`: each tree = circle radius r in map_trees + circle radius r*0.55 at (−r*0.25, −r*0.25) in map_trees_light.
- New `drawRoadLine(canvas, rect)`: dashed centre line along the long axis (`canvas.drawLine`, no allocation).

## 4. Canvas drawing — `ui/map/CampusMapView.kt` (`onDraw` must stay allocation-free: no new Paint/RectF/String/lambda)
- `RoomDrawing` gets `val drawRect: RectF` precomputed in `setCampus` = `rect` inset by 1.2 world units each side (seat gaps). Use `drawRect` for drawing and the filtered `saveLayerAlpha` bounds; keep `rect` for anything hit-test/flash related. Precompute `radius = paints.cornerRadius(type)` (singleRoom → 8).
- Room order per cell: if `selected || flashing-visible` → `drawSelection(drawRect…)`, else `drawCell(...)`. Then the code/name/capacity text: use `paints.textOnDark` when selected or status MINE, otherwise `paints.text` (set its textSize the same way as now). Type icon (`drawType`) keeps glyph paint; skip it when selected.
- Buildings: draw `shadow` round-rect offset (0, 2) radius 6, then `body` round-rect radius 6 (no border stroke). Header: fill the header rect with `heatTint[b.heat]` as a round-rect of radius 6 (a translucent tint over the white card). Building name: bold, `map_text`. Badge: a pill (`drawRoundRect`, radius = half height) filled with `badgeFill[b.heat]`, height `14f * density / scale`, width `badgeWidthPx/scale + 10f*density/scale`, right-aligned inside the header with the same inset as now, text centred white. Keep the existing one-line/two-line name logic and text sizes.
- Floor labels: `secondaryText`, size 9.
- Decorations: after drawing a ROAD rect, call `paints.drawRoadLine`. Gate label text bold brand colour (map_selected) — reuse `headerText` style paint? no: add `gateText` paint in MapPaints (bold, map_selected, centered).
- Focus dim uses the new map_dim (already a colour change).

## 5. Legend — `ui/legend/LegendSwatchView.kt`
Use the inset rect logic too (rect `RectF(5f, 8f, 35f, 30f)`), pass radius to `drawSelection`, heat swatches drawn as pills with `badgeFill`.

## 6. Chrome — `res/layout/activity_main.xml` and `res/layout-land/activity_main.xml`
- `topStrip` card: `app:cardCornerRadius="20dp"`, `app:cardElevation="3dp"`, `app:strokeWidth="0dp"`.
- `searchLayout`: style `@style/Widget.Material3.TextInputLayout.OutlinedBox.Dense`, `app:boxCornerRadiusTopStart/TopEnd/BottomStart/BottomEnd="14dp"`, `app:startIconDrawable="@drawable/ic_search"` (new 24dp vector, magnifier).
- `slotText`: `android:drawableStart="@drawable/ic_calendar"` (new 20dp vector), `android:drawablePadding="8dp"`, `drawableTint` brand_primary, textSize 14sp, text colour map_text.
- `currentSlot`: style `@style/Widget.Material3.Button.TonalButton`, height 40dp.
- `filterButton`/`legendToggle`: style `@style/Widget.Material3.Button.IconButton` (keep sizes/insets).
- `legendCard`, `emptyCard`: corner 16dp, elevation 6dp, strokeWidth 0. Legend label TextViews built in MainActivity: textSize 12sp, colour map_text (only change those two attributes in `buildLegend`).
- Portrait `bottomSheet` FrameLayout: `android:background="@drawable/bg_sheet"` (new: white rectangle, top-left/top-right corners 24dp) instead of `?attr/colorSurface`; elevation 12dp.
- Drag handle: replace the 32×4 `View` with `View` 36dp×4dp, `layout_marginTop="10dp"`, background `@drawable/bg_handle` (new: brand_outline, corners 2dp).
- Landscape `sidePanel`: corner 20dp, strokeWidth 0.
- `SelectedRoomAdapter` rows: description textSize 15sp colour map_text; hidden label 12sp colour text_secondary; remove button style `Widget.Material3.Button.IconButton` with text "✕" kept. Floor rows in `renderSheet`: use `Widget.Material3.Button.OutlinedButton`-looking buttons → create them with `MaterialButton(ContextThemeWrapper(this, R.style.FloorRowButton))`? Simpler: keep `MaterialButton(this)` but set `strokeWidth = (1*density)`, `strokeColor` brand_outline, `backgroundTintList` transparent, text colour map_text, `cornerRadius = 14dp`, gravity start. Only in that block.

## 7. Collapsed sheet header (portrait) — fix it robustly (known bug)
Symptom: with 0 selected the slot line sits under the nav bar; with ≥1 selected the "Đặt phòng (mẫu)" button is half under it. Cause: `sheetHeader` is forced to `peek - navigationInset` (peek = 104dp + nav) while its content is taller. A previous attempt measured the header too early and made peek far too small.
- Portrait header structure (top→bottom): handle; `sheetSummary` (15sp bold, max 2 lines, ellipsize end, `paddingTop 8dp`); one horizontal row (`gravity center_vertical`, `paddingVertical 6dp`): `sheetSlot` (weight 1, single line, ellipsize end, 13sp, text_secondary) then `bookSelected` (style `Widget.Material3.Button`, wrap_content, height 44dp, corner 14dp, visible only when canBook). Header height `wrap_content`, `paddingBottom 8dp`.
- In `MainActivity.sizeOverlays()` (portrait branch) compute the natural header height AFTER `renderSheet` bound the content: `header.measure(MeasureSpec.makeMeasureSpec(sheetWidth, EXACTLY), MeasureSpec.makeMeasureSpec(0, UNSPECIFIED))`; `peek = SheetMetrics.peek(header.measuredHeight, navigationInset, sheetHeight)`. Call `sizeOverlays()` at the end of `renderSheet` when summary text / slot visibility / canBook changed versus the previous bound values (and on layout changes as now). Apply `sheet.peekHeight`, header height and `campusMap.setInsets(top, peek)` only when values actually change (no layout loop). Remove the forced fixed header height in portrait.
- New pure helper `ui/sheet/SheetMetrics.kt`: `object SheetMetrics { fun peek(headerHeight: Int, navInset: Int, maxSheetHeight: Int): Int = (headerHeight + navInset).coerceAtMost(maxSheetHeight).coerceAtLeast(1) }` + test `app/src/test/java/com/example/hcmusroommap/ui/SheetMetricsTest.kt` (never below header+nav when it fits; clamped to max).
- Landscape side panel behaviour unchanged (only its card styling changes).

## Verification (once, at the end)
`JAVA_HOME="C:\Program Files\Android\Android Studio\jbr" ./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain`. Fix failures caused by you; report lint warnings you introduced (there must be no new `DrawAllocation`).
