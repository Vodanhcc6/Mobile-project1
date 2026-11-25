Follow-up for D3b (same rules: write only inside the repo, never .codex/ or docs/, no commits, summary in your final message).
Device test result (Xiaomi 1220x2712, gesture/3-button nav bar ~150px): compact layout and landscape side panel work well, selection survives rotation. One bug remains in PORTRAIT:

The collapsed bottom sheet content overlaps the navigation bar: with 1 selected room the "Đặt phòng (mẫu)" button is half under the nav bar; with 0 selected the slot line is under it. Root cause: `sheetHeader` is forced to a fixed height (104dp → `headerHeight = peek - navigationInset`) but its content (drag handle + summary + book button + slot line + paddings) is taller (~130dp), so with gravity center_vertical it overflows into the nav padding area.

Fix:
1. Let `sheetHeader` size to its content (wrap_content); after layout (and whenever the summary/canBook/slot text changes) measure it and set `peekHeight = header.measuredHeight + navigationInset`, update camera bottom inset and emptyCard offset from that value. Avoid layout loops (only re-apply when the value changes).
2. Keep collapsed header compact: summary (max 2 lines, ellipsize), then a row with the book button and, to its right, the slot line (single line, ellipsize) when a selection exists; when nothing is selected show summary + slot line only.
3. Make sure the expanded scroll content still ends above the nav bar (existing sheetContent bottom padding) and the landscape panel is unaffected.
4. Verify no text in the collapsed sheet is clipped at font scale 1.0 and 1.3.

Run: ./gradlew.bat --offline testDebugUnitTest assembleDebug lintDebug --console=plain (~/.gradle writable). Report results.
