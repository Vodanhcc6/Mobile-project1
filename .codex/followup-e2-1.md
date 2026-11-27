# Follow-up E2-1 — flash blink lost for selected rooms

Repo `C:\Mobile-project1`. Do not commit; do not write into `.codex/` or `docs/`. Edit ONLY `app/src/main/java/com/example/hcmusroommap/ui/map/CampusMapView.kt`, nothing else; do not open other files.

In `onDraw()`, room loop, the current line is:
```
val selected = room.selected || (room.id == flashingRoomId && flashVisible)
```
`flashRoom(id)` is called for rooms that are already selected (sheet "locate"), so this is always true and the 2 blinks never show. Replace with:
```
val selected = if (room.id == flashingRoomId) flashVisible else room.selected
```
No other change. Verification: `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr" ./gradlew.bat --offline assembleDebug --console=plain` once. Final message: one line.
