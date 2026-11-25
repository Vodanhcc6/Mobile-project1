# Brief D1: Android project scaffold + mock campus data + domain logic

You are the engineer. Implement exactly this brief in the repository at `C:\Mobile-project1`.
Read `docs/PLAN.md` first (sections 0, 2.1, 2.2, 3.1–3.3, 4, 7) — it is the source of truth for design.
This brief covers tasks T1, T2, T3 of PLAN §5 (day D1) ONLY. Do not implement drawing, gestures, UI widgets, bottom sheet, filters UI, etc.

## Goal
A compiling Android Kotlin app (empty main screen) with: mock campus data for HCMUS Nguyễn Văn Cừ (exactly 180 rooms), a deterministic booking generator, and pure-Kotlin domain logic (room status per time slot, building occupancy, room filter), all covered by JVM unit tests.

## T1 — Project scaffold
- Reuse the known-working Gradle setup from the reference project `C:\Users\nambu\AndroidStudioProjects\Assignment01_TaskApp` (READ ONLY — never modify it):
  - copy `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.6.0) unchanged;
  - mirror its `settings.gradle.kts`, root `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml` structure (AGP 9.4.1, compileSdk 37, targetSdk 37). AGP 9 has built-in Kotlin support: do NOT add the `org.jetbrains.kotlin.android` plugin unless the build fails without it.
- `rootProject.name = "HcmusRoomMap"`, single module `:app`, `namespace`/`applicationId` = `com.example.hcmusroommap`, minSdk 26, Java/Kotlin target 11 (or 17 if 11 fails).
- Enable `buildFeatures { viewBinding = true }`.
- Dependencies (add to the version catalog; prefer these versions, they are in the local Gradle cache): appcompat, material, constraintlayout, activity-ktx (as in reference), `androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0`, `androidx.lifecycle:lifecycle-runtime-ktx:2.10.0`, `androidx.lifecycle:lifecycle-viewmodel-savedstate:2.10.0`, `androidx.recyclerview:recyclerview` (version already cached if possible), junit 4.13.2 for tests. No other libraries. JSON parsing uses built-in `org.json` — but note org.json is an Android stub in JVM unit tests, so see "Testability" below.
- `MainActivity` (Kotlin, AppCompatActivity, ViewBinding) with `activity_main.xml` showing only a centered TextView "HCMUS Room Map" — placeholder for D2. App name string "HCMUS Room Map". Theme: `Theme.Material3.DayNight.NoActionBar` (or the reference's theme approach).
- `local.properties` with `sdk.dir=C\:\\Users\\nambu\\AppData\\Local\\Android\\Sdk` (it is gitignored).
- `.gitignore` (Android standard): `.gradle/`, `build/`, `/app/build/`, `local.properties`, `.idea/`, `*.iml`, `.DS_Store`, `captures/`, `.externalNativeBuild/`, `.cxx/`, `*.apk`, `*.aab`, `.kotlin/`, `/config/`, `.codex/result-*.md`, `De_thi_giua_ky_*.pdf`.
- Create the package skeleton from PLAN §3.3 under `com.example.hcmusroommap`: `data/`, `domain/model/`, `geometry/`, `state/`, `ui/`. Only create files you actually fill in this task (no empty placeholder classes except `MainActivity`).

## T2 — Model + mock data
### Model (`domain/model/`, pure Kotlin, no android.* imports)
- `enum class RoomType { LECTURE, COMPUTER_LAB, LAB, LIBRARY, HALL }`
- `enum class RoomStatus { FREE, BOOKED, MINE, UNAVAILABLE }`
- `enum class BookingOwner { OTHER, ME }`
- `data class Room(id: String /* = code */, code: String, buildingId: String, floor: Int /*1-based*/, index: Int /*1-based within floor*/, type: RoomType, capacity: Int, maintenance: Boolean)`
- `data class Building(id: String, name: String, floors: Int, roomsPerFloor: Int, origin: Vec2, cellWidthFactor: Int /*1 normally, 3 for halls*/, rooms: List<Room>)` — rooms ordered by floor then index.
- `data class Decoration(kind: DecorationKind, rect: WorldRect, label: String?)`, `enum class DecorationKind { ROAD, GATE, YARD, PARKING, CANTEEN }`
- `data class Campus(worldWidth: Float, worldHeight: Float, buildings: List<Building>, decorations: List<Decoration>)` with helpers `allRooms`, `roomById(id)`, `building(id)`.
- `data class Booking(roomId: String, date: LocalDate, startPeriod: Int, endPeriod: Int, owner: BookingOwner, purpose: String)` — periods inclusive, 1..12.
- `data class TimeSlot(date: LocalDate, startPeriod: Int, endPeriod: Int)` with `init` validation (1 ≤ start ≤ end ≤ 12) and `fun overlaps(b: Booking): Boolean` (same date AND ranges intersect inclusively: 3–5 vs 5–6 overlap; 3–4 vs 5–6 do not).
- `object Periods` with the NVC period table (start/end `LocalTime` for periods 1..12): 1 07:00–07:50, 2 07:50–08:40, 3 08:40–09:30, 4 09:40–10:30, 5 10:30–11:20, 6 11:20–12:10, 7 12:50–13:40, 8 13:40–14:30, 9 14:30–15:20, 10 15:30–16:20, 11 16:20–17:10, 12 17:10–18:00; plus `fun currentPeriod(time: LocalTime): Int?` (period containing time, or next upcoming period during a break, null after 18:00).

### Geometry primitives (`geometry/`, pure Kotlin)
- `data class Vec2(x: Float, y: Float)` and `data class WorldRect(left, top, right, bottom: Float)` with `width`, `height`, `centerX`, `centerY`, `contains(x,y)`, `inflate(d)`, `intersects(other)`. Nothing else in geometry for now (camera/hit-test are D3).

### `app/src/main/assets/campus.json` — building definitions, rooms are EXPANDED by the parser
Schema (you may refine names, keep it human-editable):
```json
{
  "world": { "width": 1800, "height": 1200 },
  "buildings": [
    { "id": "I", "name": "Tòa I", "floors": 8, "roomsPerFloor": 6, "origin": [100, 100],
      "codePattern": "{b}{f}{n}", "defaultType": "LECTURE", "defaultCapacity": 70,
      "floorTypes": { "6": "COMPUTER_LAB", "7": "LAB" }, "typeCapacity": { "COMPUTER_LAB": 40, "LAB": 30 },
      "overrides": [], "maintenance": ["I74"] }
  ],
  "decorations": [ { "kind": "ROAD", "rect": [0, 520, 1800, 570], "label": "Đường nội bộ" } ]
}
```
`{b}` = building id, `{f}` = floor, `{n}` = room index 1-digit, `{nn}` = 2-digit zero-padded. Exact content required:

| id | name | floors × rooms | origin | codePattern | default type / cap | special |
|---|---|---|---|---|---|---|
| I | Tòa I | 8 × 6 | (100,100) | `{b}{f}{n}` → I61 | LECTURE 70 | floor 6 COMPUTER_LAB cap 40, floor 7 LAB cap 30; maintenance I74 |
| TV | Thư viện | 3 × 4 | (520,260) | `TV{f}.{n}` → TV2.3 | LIBRARY 20 | maintenance TV2.3 |
| E | Tòa E | 5 × 8 | (860,196) | `{b}{f}{nn}` → E401 | LECTURE 80 | maintenance E305 |
| B | Tòa B | 5 × 6 | (100,640) | `{b}{f}{n}` → B44 | LECTURE 60 | maintenance B52 |
| C | Tòa C | 4 × 6 | (520,672) | `{b}{f}{n}` → C35 | LECTURE 60 | override floor 2 index 3 → code `C23A`, COMPUTER_LAB cap 40; floor 4 LAB cap 30 |
| F | Tòa F | 4 × 6 | (940,672) | `{b}{f}{nn}` → F303 | LECTURE 50 | floor 4 LAB cap 30 |
| HT | Hội trường | 1 × 2 | (1400,700) | `HT{n}` → HT1 | HALL 300 | cellWidthFactor 3 |

Total = 48+12+40+30+24+24+2 = **180**. Must include real codes: B44, C35, C36, C23A, E302, E401, E404, F303, I61, I62.
Decorations: ROAD "Đường nội bộ" (0,520)-(1800,570); GATE "Cổng chính – Đường Nguyễn Văn Cừ" (0,1080)-(1800,1140); YARD "Sân trường" (1400,120)-(1760,460); PARKING "Bãi xe" (1400,960)-(1760,1060); CANTEEN "Căng tin" (1360,580)-(1560,660) — keep decorations inside the world bounds and not overlapping buildings' rough areas (building sizes are computed in D2; just keep these coordinates).

### `data/` layer
- `CampusJsonParser` — parses the JSON string into `Campus` (expands rooms, applies floorTypes/typeCapacity/overrides/maintenance, validates: unique room ids, maintenance/override codes exist, floors/rooms > 0; throws `IllegalArgumentException` with a clear message otherwise).
- `BookingGenerator(seed: Long = 2024L)` — `fun generate(campus: Campus, from: LocalDate, days: Int): List<Booking>`. Deterministic per (seed, roomId, date): use a `kotlin.random.Random` seeded from a stable combination such as `seed * 31 + stableHash(roomId) * 1_000_003 + date.toEpochDay()` (do NOT rely on `String.hashCode()` differences across platforms — it is stable on JVM, that's fine). For each non-maintenance room and each date: walk periods 1..12, at each free position with probability p(building) create a block of length 2–4 (clipped to 12) owned by OTHER with a purpose picked from a small Vietnamese list (e.g. "Lý thuyết", "Thực hành", "Seminar", "Họp CLB", "Thi giữa kỳ"), then skip past it; otherwise advance 1 period. p: I 0.65, E 0.60, B 0.50, C 0.45, F 0.40, TV 0.20, HT 0.15 (store p in JSON per building as `"busyRate"`). Sundays: multiply p by 0.2.
- `CampusRepository(json: String, generator: BookingGenerator, today: LocalDate)` — holds `campus`, `bookings` generated for `today − 7 days … today + 13 days`, and an in-memory mutable list of `ME` bookings with `fun addMyBookings(roomIds: Collection<String>, slot: TimeSlot, purpose: String)`; `fun bookingsFor(roomId)`; `fun bookingsOn(date)`. Keep Android-free: the Activity reads the asset into a String and passes it in (wire nothing in UI yet besides proving it loads: MainActivity may log the room count).

## T3 — Domain logic (`domain/`, pure Kotlin)
- `StatusResolver` — `fun status(room: Room, slot: TimeSlot, bookings: List<Booking>): RoomStatus` with priority UNAVAILABLE (maintenance) > MINE (any ME booking overlapping) > BOOKED (any OTHER booking overlapping) > FREE; plus `fun statusMap(campus, slot, bookings): Map<String, RoomStatus>` that indexes bookings by roomId once (O(rooms + bookings)).
- `enum class OccupancyLevel { LOW, MEDIUM, HIGH, FULL }` and `OccupancyCalculator` — `data class Occupancy(used: Int, total: Int, level: OccupancyLevel)`; used = BOOKED + MINE, total = all rooms of the building (including maintenance); ratio < 0.40 LOW, < 0.70 MEDIUM, < 0.90 HIGH, else FULL; total 0 → LOW. Functions for one building and for the whole campus.
- `data class FilterCriteria(buildingIds: Set<String> = empty, types: Set<RoomType> = empty, statuses: Set<RoomStatus> = empty, query: String = "")` with `isActive`; `RoomFilter.matches(room, status, criteria)` (AND across criteria, OR within a set, empty set = no constraint, query = case-insensitive trimmed prefix OR substring match on room code — use `contains`); `RoomFilter.matchingIds(campus, statusMap, criteria): Set<String>`.

## Testability (important)
All of `domain/`, `geometry/`, `data/BookingGenerator`, and the JSON *expansion* logic must be testable with plain JVM JUnit in `app/src/test`. `org.json` is NOT available in JVM unit tests (Android stub). Solve it by either: (a) adding `testImplementation("org.json:json:20240303")` (allowed — only as testImplementation; use a version present in the Gradle cache if any, else this one), or (b) writing a tiny hand-rolled parser. Prefer (a). Unit tests load the real `app/src/main/assets/campus.json` via a relative file path (`File("src/main/assets/campus.json")`, working dir of unit tests is the module dir).

## Unit tests required (`app/src/test/java/com/example/hcmusroommap/...`), JUnit4
- U4 `StatusResolverTest`: priority order; inclusive overlap boundaries (3–5 vs 5–6 overlap, 3–4 vs 5–6 not, different date not); maintenance wins over ME booking.
- U5 `OccupancyCalculatorTest`: hand-built small campus with known bookings → exact used/total and level thresholds (0.39 LOW, 0.40 MEDIUM, 0.69 MEDIUM, 0.70 HIGH, 0.90 FULL); plus with real campus.json and fixed date 2026-11-25 slot periods 1–3: used ≤ total, campus total == 180.
- U6 `CampusDataTest`: exactly 180 rooms; ids unique; the 10 real codes exist with correct building/floor (e.g. E401 → E floor 4, C23A → C floor 2 COMPUTER_LAB, I62 → I floor 6 COMPUTER_LAB); per-building counts; maintenance rooms flagged; parser rejects duplicate code / unknown maintenance code.
- `BookingGeneratorTest`: same seed+range → identical output; generating range A and range B that overlap yields identical bookings for overlapping dates (per-room-date determinism); no booking for maintenance rooms; all periods within 1..12, start ≤ end, no two bookings of the same room/date overlap; Sunday busier-ness lower than weekday on average across campus.
- `TimeSlotTest`/`PeriodsTest`: validation throws for 0, 13, start > end; currentPeriod(07:20)=1, (09:35)=4 (break → next), (18:30)=null.
- U10 `RoomFilterTest`: each criterion, AND combination, case-insensitive query "i6" matches I61..I66, empty criteria matches all 180, impossible combo → empty set.

## Rules
- Write ONLY inside `C:\Mobile-project1`. Never modify `docs/PLAN.md`, the PDF, or anything in the reference project.
- Kotlin idiomatic, clear names, KDoc on public classes (short, English or Vietnamese consistently — use English for code/comments). No Android imports outside `ui/` and `MainActivity`-related code.
- No extra libraries beyond those listed. No Compose. No Hilt/Room/Retrofit.
- Do not run `git commit`/`git checkout`; leave changes in the working tree (Claude reviews and commits).

## Verification you must run
From the repo root, with `JAVA_HOME` pointing to `C:\Program Files\Android\Android Studio\jbr`:
```
./gradlew.bat testDebugUnitTest assembleDebug --console=plain
```
(Use `gradlew.bat` on Windows / `./gradlew` from a POSIX shell.) If the sandbox blocks Gradle (network or `~/.gradle` writes), say so clearly in the result file instead of guessing — Claude will run it outside the sandbox. Do not weaken tests to make them pass.

## Output
Write a short summary to the result file: files created, any deviation from this brief and why, verification result (pass/fail with the failing output), open questions.
