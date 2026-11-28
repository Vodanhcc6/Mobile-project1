# HCMUS Room Map

Sơ đồ phòng học cơ sở 1 (Nguyễn Văn Cừ) của Trường ĐH Khoa học Tự nhiên, ĐHQG-HCM. Bài giữa kỳ môn Phát triển phần mềm cho thiết bị di động, đề tài 5: sơ đồ phòng học trong khuôn viên trường đại học.

Sinh viên thực hiện: `<họ tên> – <MSSV>` (cần điền)

## 1. Mô tả đề tài

App vẽ toàn bộ khuôn viên trên một `CampusMapView` duy nhất (một Custom View, vẽ trong `onDraw()`), không dùng View riêng cho từng phòng. Trên sơ đồ có 9 công trình với tổng cộng 218 phòng: các tòa A, B, C, E, F, H, I và hai giảng đường lớn GD1, GD2. Mỗi tòa được vẽ dạng mặt cắt: mỗi hàng là một tầng, mỗi ô là một phòng, hành lang hoặc cầu thang ở giữa làm lối đi giống sơ đồ ghế rạp phim. Đường nội bộ, cây xanh, khu tự học và cổng trường được vẽ làm phông nền.

Người dùng có thể:

- Chọn ngày và khoảng tiết (mặc định là "Hiện tại"). Màu từng phòng, màu header tòa (mức độ bận) và badge `đang dùng/tổng` đổi theo khung giờ đó.
- Kéo (pan) và chụm hai ngón (pinch-zoom) quanh tâm hai ngón tay, có giới hạn biên và giới hạn zoom.
- Chạm một phòng trống để chọn, chạm lại để bỏ chọn. Chạm phòng đã đặt, bảo trì hoặc đang bị lọc ẩn thì chỉ xem thông tin, không chọn được.
- Chạm header tòa để vào Focus mode: camera zoom vào tòa đó, các tòa khác mờ đi, Bottom Sheet hiện danh sách tầng.
- Lọc theo tòa, loại phòng, trạng thái và tìm theo mã phòng. Khi không có phòng nào khớp, app hiện thẻ "không có kết quả" nhưng vẫn giữ các phòng đã chọn.
- Xem danh sách phòng đã chọn trong Bottom Sheet: định vị từng phòng (camera bay tới và viền nhấp nháy hai lần), xóa từng mục, xem timeline 12 tiết trong ngày và lịch sử 7 ngày, bấm "Đặt phòng (mẫu)".
- Bấm nút Reset View để về góc nhìn mặc định mà vẫn giữ bộ lọc và phòng đã chọn. Nút này kéo thả được và tự dính vào mép trái hoặc phải.
- Xoay ngang/dọc mà không mất trạng thái. Ở màn ngang, Bottom Sheet chuyển thành panel bên phải.

Trạng thái phòng (mỗi trạng thái phân biệt bằng cả màu lẫn ký hiệu, không chỉ dựa vào màu):

| Trạng thái | Ý nghĩa |
|---|---|
| Trống | Không có lịch đặt trùng khung giờ |
| Đã đặt | Có người khác đặt trùng khung giờ |
| Của tôi | Chính người dùng đã đặt (qua nút "Đặt phòng (mẫu)") |
| Không khả dụng | Phòng đang bảo trì |
| Đang chọn | Lớp phủ riêng, không phải một trạng thái. Bỏ chọn thì phòng tự hiện lại trạng thái cũ |

## 2. Hướng dẫn chạy

Yêu cầu: Android Studio bản mới (dùng JDK đi kèm trong thư mục `jbr`), Android SDK 37, máy thật hoặc emulator Android 8.0 (API 26) trở lên.

1. Mở thư mục gốc của repo bằng Android Studio, chờ Gradle sync xong.
2. Chọn cấu hình `app` rồi bấm Run.

Chạy bằng dòng lệnh trên Windows (PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

```powershell
.\gradlew.bat assembleDebug
```

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Chạy unit test và lint:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

Kết quả lần chạy gần nhất (28/11/2026): 109 test JVM đều pass, lint 0 lỗi. App đã được kiểm tra thủ công trên Xiaomi 1220×2712 px (mật độ khoảng 3,4) ở cả hai hướng màn hình.

## 3. Kiến trúc

Một module `app`, Kotlin, View system (XML + ViewBinding), Material 3. Không dùng Compose. Code chia theo lớp, phụ thuộc chỉ đi một chiều từ trên xuống:

```
com.example.hcmusroommap
├── data/       CampusJsonParser, CampusRepository, BookingGenerator
├── domain/     model/ (Room, Building, Booking, TimeSlot, Periods, Campus)
│               StatusResolver, OccupancyCalculator, RoomFilter
├── geometry/   WorldRect, Vec2, CampusGeometry, CameraTransform, HitTester
├── state/      MapState, MapReducer, MapViewModel, SheetSummary
└── ui/         MainActivity
                map/      CampusMapView, MapPaints
                topbar/   TopBarController   (chọn ngày/tiết, tìm kiếm, bộ lọc, thẻ không có kết quả)
                sheet/    SheetController, SheetMetrics, SelectedRoomAdapter, PeriodTimelineView
                legend/   LegendController, LegendSwatchView
                controls/ ResetButtonController, FabPlacement
```

- `domain/` và `geometry/` là Kotlin thuần, không import `android.*`. Nhờ vậy toàn bộ phần toán (camera, hit-test, trạng thái phòng, bộ lọc) được test bằng JUnit trên JVM, không cần emulator hay Robolectric. `RectF` chỉ xuất hiện ở lớp vẽ.
- `CampusMapView` chỉ đọc state và hình học đã tính sẵn để vẽ. Nó không đọc repository và không tự sửa state. Mọi thao tác chạm được báo lên qua `CampusMapView.Listener`.
- `MainActivity` chỉ tạo ViewModel, inflate binding, xử lý window insets, collect state/effect rồi chuyển cho các controller và cho map, cùng với nút Back. Mỗi controller lo một vùng giao diện và không giữ state nào cần sống qua xoay màn hình.

Luồng dữ liệu một chiều:

```
chạm Canvas / bấm UI → MapViewModel → MapReducer (hàm thuần) → MapState mới (StateFlow)
                                                             ↘ Effect (Snackbar, thông báo)
MapState → MainActivity → CampusMapView / TopBarController / SheetController / LegendController
```

## 4. Tổ chức dữ liệu

Dữ liệu là mock, nằm trong `app/src/main/assets/campus.json`, đọc bằng `org.json` (có sẵn trong Android nên không cần thêm thư viện).

Mỗi tòa khai báo theo quy tắc thay vì liệt kê từng phòng:

```json
{ "id": "I", "name": "Tòa I", "orientation": "HORIZONTAL",
  "floors": 10, "roomsPerFloor": 6, "codePattern": "{b}{f}{n}",
  "defaultType": "LECTURE", "defaultCapacity": 70, "busyRate": 0.65,
  "origin": [..], "footprint": [..], "overrides": [..] }
```

`CampusJsonParser` sinh ra danh sách phòng từ `floors × roomsPerFloor` và `codePattern` (với `{b}{f}{n}`, tòa I có mã từ I11 ở tầng 1 tới I106 ở tầng 10). `overrides` ghi đè loại phòng, sức chứa, tên riêng hoặc cờ bảo trì cho từng phòng cụ thể. Tòa có `singleRoom: true` (GD1, GD2) chỉ có một phòng phủ kín thân tòa. Tòa I có 10 tầng, mỗi tầng 3 phòng · cầu thang · 3 phòng, được đối chiếu với sơ đồ tầng trong tour VR của trường.

| Tòa | Hướng | Tầng × phòng/tầng | Số phòng |
|---|---|---|---|
| GD2, GD1 | ngang | 1 × 1 | 2 |
| H | ngang | 2 × 3 | 6 |
| F | ngang | 3 × 14 | 42 |
| A, C | dọc | 4 × 6 | 48 |
| B, E | dọc | 5 × 6 | 60 |
| I | ngang | 10 × 6 | 60 |
| Tổng | | | 218 |

Mô hình:

```text
Room     { id, code, buildingId, floor, index, type, capacity, maintenance, name }
Booking  { roomId, date, startPeriod, endPeriod, owner: OTHER | ME, purpose }
TimeSlot { date, startPeriod, endPeriod }        // tiết 1..12
```

Lịch đặt phòng do `BookingGenerator` sinh với seed cố định `2024`. Mỗi phòng mỗi ngày dùng một `Random(seed·31 + hash(roomId)·1 000 003 + epochDay)` riêng, nên dữ liệu không đổi giữa các lần chạy, test và video lặp lại được. Tỷ lệ bận khác nhau theo tòa (`busyRate` từ 0,4 ở tòa H tới 0,65 ở tòa I) để màu mức độ bận của các tòa nhìn ra sự khác biệt.

Trạng thái phòng được tính bằng `StatusResolver` theo thứ tự ưu tiên: bảo trì → của tôi → đã đặt → trống. Hai khoảng tiết được coi là trùng khi chúng giao nhau, kể cả trùng đúng tiết biên (tiết 3–5 và 5–6 là trùng, 3–4 và 5–6 thì không). `OccupancyCalculator` đếm số phòng đang dùng trên tổng số phòng của mỗi tòa để ra badge `x/y` và mức màu cho header.

`CampusGeometry` tính sẵn hình chữ nhật world của mọi phòng, header, nhãn tầng và lối đi một lần duy nhất khi nạp dữ liệu. Lúc vẽ và lúc hit-test chỉ đọc lại các giá trị này.

## 5. Công thức chuyển đổi tọa độ

Cài đặt trong `geometry/CameraTransform.kt`. Gọi `s` là tỉ lệ zoom, `o = (ox, oy)` là offset tính bằng pixel màn hình.

### 5.1 World ↔ screen

```
screen = world · s + o
world  = (screen − o) / s
```

Khi vẽ chỉ cần `canvas.translate(ox, oy); canvas.scale(s, s)` một lần, sau đó mọi hình đều vẽ bằng tọa độ world.

### 5.2 Zoom quanh tâm hai ngón tay

Yêu cầu: điểm world đang nằm dưới tâm hai ngón `f` vẫn nằm dưới `f` sau khi zoom.

```
s' = clamp(s · k, sMin, sMax)        k = ScaleGestureDetector.scaleFactor của frame này
o' = f − (f − o) · (s' / s)
```

Chứng minh ngắn: điểm world dưới `f` là `w = (f − o)/s`. Sau khi zoom, vị trí màn hình của nó là `w·s' + o' = (f − o)·s'/s + f − (f − o)·s'/s = f`.

Trong cùng một frame, nếu tâm hai ngón dịch đi thì offset được cộng thêm độ dịch đó (`o += Δf`). Nhờ vậy vừa chụm vừa kéo vẫn mượt.

### 5.3 Giới hạn pan (kiểu sơ đồ ghế rạp)

Trên mỗi trục, vùng nhìn thấy là `[a, a + L]`, đã trừ thanh trên cùng, Bottom Sheet ở trạng thái thu gọn (màn dọc) hoặc panel bên (màn ngang). Nội dung chiếm `[start, end]` theo world, nên kích thước trên màn hình là `S = (end − start)·s`. Phần được phép kéo vượt mép là `p = 16dp`.

```
nếu S + 2p ≤ L:  o = a + (L − S)/2 − start·s                   nội dung nhỏ hơn vùng nhìn: căn giữa và khóa trục
ngược lại:       o ∈ [a + L − p − end·s ,  a + p − start·s]    mép nội dung không trôi vào trong quá p
```

### 5.4 Giới hạn zoom và góc nhìn mặc định

```
sDefault = (Lw − 2·pad) / overviewW                   vừa chiều ngang, kéo dọc để xem tiếp (giống app đặt vé)
sMin     = min(Lw / contentW, Lh / contentH)          nhìn thấy toàn bộ khuôn viên, không nhỏ hơn mức này
sMax     = max(6, 4 · sDefault)
```

Khi xoay màn hình hoặc khi Bottom Sheet đổi kích thước, camera lưu lại tâm world của vùng nhìn và tỉ lệ `s / sDefault`, rồi khôi phục theo `sDefault` mới. Vì vậy ở màn ngang sơ đồ tự to ra cho vừa bề ngang mà vẫn nhìn đúng chỗ cũ.

## 6. Hit-testing

Cài đặt trong `geometry/HitTester.kt`. Mỗi lần chạm chỉ xét tối đa 4 ô của mỗi tòa, không phụ thuộc số phòng.

1. Đổi điểm chạm sang world: `p = (tap − o) / s`.
2. Dung sai được tính theo pixel màn hình: `tol = 6dp / s`. Nhờ vậy khi zoom nhỏ vẫn chạm được ô nhỏ, khi zoom to thì không chạm nhầm sang ô bên cạnh.
3. Duyệt header của 9 tòa trước. Nếu `p` nằm trong một header thì trả về tòa đó để vào Focus mode.
4. Bỏ qua các tòa mà khung bao (đã nới thêm `tol`) không chứa `p`. Với giảng đường một phòng, chạm bất kỳ đâu trong thân tòa là chọn phòng đó.
5. Đổi `p` về hai trục: trục phòng và trục tầng. Tòa dọc thì hoán đổi x/y, nên một đoạn code dùng chung cho cả hai hướng tòa.
   - `row = ⌊(trục tầng − đầu hàng đầu tiên) / bước tầng⌋`
   - `col` tính tương tự nhưng có trừ độ rộng lối đi: điểm nằm trong lối đi được gán cho cột ngay trước lối đi, điểm nằm sau lối đi thì tính từ cột đầu tiên sau lối đi.
6. Chỉ xét các ô `(row..row+1) × (col..col+1)`. Ô nào chứa `p` thì trả về ngay. Nếu `p` rơi vào khe giữa các ô thì chọn ô có khoảng cách tới cạnh nhỏ nhất, miễn là khoảng cách đó ≤ `tol`. Nếu hai ô cách đều nhau thì chọn ô có tâm gần `p` hơn. Không có ô nào trong dung sai thì trả về `None`.

Phân biệt chạm với kéo trong `CampusMapView.onTouchEvent`: một lần chạm chỉ được tính khi tổng quãng dịch chuyển nhỏ hơn touch slop của hệ thống, chưa từng có ngón thứ hai, và đã qua ít nhất 180 ms kể từ khi kết thúc pinch. Do đó đặt ngón lên một ô rồi chụm hai ngón sẽ không chọn ô đó, và nhấc một ngón giữa chừng thì cử chỉ tiếp tục thành pan mà không bị giật. Double tap bị tắt để mỗi lần chạm nhanh liên tiếp đều đảo trạng thái chọn đúng một lần.

Quy tắc với phòng bị lọc ẩn (vẽ mờ 20%): vẫn chạm được để xem thông tin, nhưng không chọn mới được. Phòng đã chọn từ trước vẫn bỏ chọn được.

## 7. Quản lý trạng thái

`MapState` là một data class bất biến, giữ toàn bộ những gì giao diện cần:

```kotlin
data class MapState(
    val slot: TimeSlot,                         // ngày + tiết đang xem
    val selectedIds: List<String>,              // thứ tự chọn, không trùng
    val focusedBuildingId: String?,             // Focus mode
    val statusMap: Map<String, RoomStatus>,     // tính lại khi đổi slot hoặc đặt phòng
    val occupancy: Map<String, Occupancy>,
    val filter: FilterCriteria,
    val matchingIds: Set<String>?,              // null = không lọc
    val detailRoomId: String?, val sheetExpanded: Boolean, ...
)
```

- `MapReducer` là các hàm thuần `(MapState, thao tác) → MapState + Effect`. Ví dụ `toggleRoom` chỉ thêm phòng vào `selectedIds` khi phòng đang trống và khớp bộ lọc. Các trường hợp còn lại trả về Effect `ShowRoomInfo`. Khi đổi khung giờ làm một phòng đã chọn hết trống, reducer bỏ phòng đó khỏi danh sách và phát Effect `SelectionPruned` để báo cho người dùng biết.
- `MapViewModel` giữ `StateFlow<MapState>` cho state và một `SharedFlow<Effect>` cho các sự kiện chỉ xử lý một lần (Snackbar, thông báo). `MainActivity` collect cả hai bằng `repeatOnLifecycle(STARTED)`.
- Canvas, bộ lọc và Bottom Sheet cùng đọc một `MapState`, nên không thể lệch nhau. Ví dụ bấm ✕ trên sheet thì ô trên sơ đồ bỏ chọn ngay trong frame tiếp theo.
- Sống qua xoay màn hình: ViewModel tự giữ state. Sống qua process death: `SavedStateHandle` lưu phòng đã chọn, khung giờ, bộ lọc, tòa đang focus, phòng đang xem chi tiết, trạng thái sheet, các lịch "Của tôi", camera (tâm world và tỉ lệ zoom tương đối) và vị trí nút Reset.
- Ngày đã qua bị khóa trong date picker. Nếu vẫn cố đặt một khung giờ đã qua, reducer từ chối và phát `PastSlotRejected`.

## 8. Tối ưu hiệu năng

- Không cấp phát trong `onDraw()`: mọi `Paint`, `Path`, `RectF` và mảng tạm đều là field tạo một lần (gom trong `MapPaints`). Chuỗi mã phòng, độ rộng chữ và cỡ chữ vừa ô đều tính sẵn khi nạp dữ liệu. Đã kiểm tra bytecode của hàm vẽ, không có lệnh cấp phát hay tạo lambda nào. Lint không báo `DrawAllocation`.
- Lớp nền tĩnh được cache bằng `android.graphics.Picture`. Phông khuôn viên, đường, vạch kẻ đường, cây, bóng và thân tòa, nhãn tầng, ký hiệu cầu thang được ghi một lần theo tọa độ world và chỉ ghi lại khi hình học đổi. Mỗi frame chỉ gọi một lần `canvas.drawPicture()` bên trong phép biến đổi camera.
- Viewport culling: đổi hai góc màn hình sang world, tòa nào nằm ngoài vùng đó thì bỏ qua toàn bộ phần vẽ động của tòa (header, badge, ô phòng).
- Level of detail: mã phòng chỉ hiện khi cạnh ngắn của ô ≥ 18,2dp trên màn hình. Biểu tượng loại phòng, sức chứa và tên giảng đường chỉ hiện khi ô ≥ 42dp. Chữ trên header và badge giữ cỡ cố định theo dp bằng cách chia cho `s`.
- Chỉ `invalidate()` khi state hoặc camera thực sự đổi: `CameraTransform.set()` trả về `false` nếu offset và scale sau khi clamp không đổi, ví dụ khi đang kéo sát mép.
- Hit-test chạy trong thời gian hằng số cho mỗi tòa (xem mục 6). `StatusResolver.statusMap` gom lịch đặt theo phòng một lần, độ phức tạp O(số phòng + số lịch).
- Animation camera dùng một `ValueAnimator` duy nhất (350 ms, `FastOutSlowInInterpolator`). Animation mới, nút Reset hoặc một lần chạm vào sơ đồ đều hủy animation đang chạy, và animation đã bị hủy không phát callback cũ.
- Bản debug có bộ đếm số frame đã vẽ để kiểm tra từ test. Không có `Log` nào trong `onDraw()`.

## 9. Video demo

Link video (3–4 phút): `<dán link video>` (cần điền)

Thứ tự trong video: tổng quan và chú thích màu → pan tới biên → pinch quanh một phòng → chạm chọn/bỏ chọn sau khi zoom, chạm sát mép ô → đổi ngày/tiết, màu và badge `x/y` đổi theo → chạm header tòa I vào Focus mode, chọn phòng theo tầng → lọc, trạng thái không có kết quả, xóa lọc → Bottom Sheet: mở rộng, định vị, ✕ xóa mục → đặt phòng mẫu → Reset View (bộ lọc và phòng đã chọn vẫn còn) → xoay ngang/dọc, state vẫn còn.

## 10. Nhật ký sử dụng AI Agent

### Agent đã dùng và cách chia việc

| Agent | Vai trò |
|---|---|
| Claude Code (Anthropic) | Lập kế hoạch (`docs/PLAN.md`: quyết định thiết kế, công thức, task list, acceptance criteria), viết brief cho từng đợt việc, review diff, chạy build/test/lint, cài APK lên điện thoại, viết README |
| OpenAI Codex CLI (`codex exec`) | Viết toàn bộ code Kotlin, XML và unit test theo từng brief |
| Bản thân sinh viên | Đưa ra ý tưởng sản phẩm, thiết kế bố cục sơ đồ khuôn viên và đưa hình ảnh cho AI dựng, duyệt kế hoạch, kiểm tra trên điện thoại sau mỗi đợt, báo lỗi và yêu cầu chỉnh sửa, commit (chi tiết ở mục dưới) |

Mỗi đợt việc có một brief trong `.codex/brief-*.md`. Brief nói rõ phạm vi được sửa, những gì không được làm hỏng, và lệnh kiểm tra cần chạy. Khi review hoặc thử trên máy thật thấy lỗi, Claude viết thêm `.codex/followup-*.md` cho Codex sửa. Codex không được commit. Sinh viên commit sau khi đã kiểm tra trên điện thoại.

### Phần sinh viên tự quyết định và điều chỉnh

Ý tưởng sản phẩm. Trước khi lập kế hoạch, tôi đưa ra các yêu cầu sau: màn hình chính hiện cả khuôn viên, mỗi tòa vẽ theo từng tầng; bấm vào một tòa thì thấy phòng chia theo tầng giống app đặt vé; chọn ngày và tiết ngay trên màn hình chính để sơ đồ đổi màu theo. Claude đưa các yêu cầu này vào các quyết định D2–D4 của `docs/PLAN.md`. Tôi đồng ý dùng Focus mode ngay trên Canvas chính thay cho một màn hình chi tiết tòa riêng, vì như vậy hit-test, bộ lọc và Bottom Sheet chỉ phải làm đúng ở một chỗ.

Thiết kế sơ đồ. Bản đầu tiên do agent tự ước lượng (180 phòng, vị trí các tòa không đúng thực tế). Sau đó tôi tự thiết kế bố cục sơ đồ dựa trên sơ đồ chính thức của cơ sở 1 (227 Nguyễn Văn Cừ), rồi đưa hình ảnh thiết kế cho AI dựng lại thành dữ liệu `campus.json` và hình vẽ trên Canvas (đợt D4a). AI chỉ chuyển hình ảnh thành tọa độ và code, không tự quyết định vị trí, tên hay hình dạng các tòa. Tôi yêu cầu tòa I có cầu thang ở giữa hai dãy phòng. Sau khi xem bản dựng trên điện thoại, tôi báo GD1 và GD2 ngoài thực tế mỗi giảng đường chỉ là một phòng lớn, không chia tầng (follow-up D4a-2).

Lỗi tôi phát hiện khi thử trên điện thoại Xiaomi (1220×2712 px, thanh điều hướng 3 nút), sau đó được viết thành brief hoặc follow-up để sửa:

| Hiện tượng trên máy | Đợt sửa |
|---|---|
| Mở app lên thì phòng quá nhỏ ở cả màn dọc và ngang, sơ đồ có nhiều khoảng trống | D3b, D4a-3 |
| Điện thoại để chế độ tối nên thanh trên và sheet bị tối, trong khi sơ đồ vẫn sáng | D3-1 |
| Vào Focus mode vẫn không thấy mã phòng | D3-1 |
| Ô tìm kiếm vẫn còn con trỏ nhấp nháy sau khi đã ẩn bàn phím | D3-1 |
| Thanh điều hướng che nửa nút "Đặt phòng (mẫu)" và dòng khung giờ trong sheet thu gọn | D3-1, D3b-1, E2 |
| Kéo được tới khi chỉ còn khoảng một phần tư sơ đồ trên màn hình, thu nhỏ thì hai bên có dải trống. Tôi muốn camera giống sơ đồ chọn ghế: mặc định vừa chiều ngang, mép sơ đồ dừng ở mép màn hình | E1 |

Sau mỗi đợt, tôi chỉ commit khi build đã pass và app đã chạy đúng trên máy. Lịch sử Git trải từ 25/11 đến 28/11, mỗi commit ứng với một phần việc.

### Các đợt việc

| Đợt | Nhiệm vụ giao | Kết quả và lỗi phát hiện | Cách sửa |
|---|---|---|---|
| D1 | Tạo project, model, `campus.json`, `BookingGenerator`, `StatusResolver`, `OccupancyCalculator` (T1–T3) | Build và test pass | |
| D2 | Vẽ Canvas, legend, `CameraTransform`, `HitTester`, chọn phòng, Focus mode (T4–T7) | 50 test pass. Khi review phát hiện hit-test bỏ sót các điểm chạm nằm trong dung sai bên trái cột đầu tiên và phía trên hàng đầu tiên (AC-07) | Follow-up D2-1: mọi điểm cách cạnh ô ≤ `tol` đều chọn ô gần nhất. Bổ sung test |
| D3 | Chọn ngày/tiết, bộ lọc, tìm kiếm, Bottom Sheet, timeline, lịch sử, đặt phòng mẫu (T8–T11) | Thử trên máy: nhãn hiện "Tiết 1–1", nội dung sheet bị thanh điều hướng che, chữ quá nhỏ ở mức zoom thấp | Follow-up D3-1: gom định dạng nhãn tiết vào một hàm có test, sheet tự cộng thêm khoảng của thanh điều hướng, ẩn/hiện chữ theo kích thước ô |
| D3b | Layout gọn hơn, panel bên cho màn ngang | Màn dọc: nút "Đặt phòng (mẫu)" vẫn bị thanh điều hướng 3 nút che một nửa vì chiều cao header sheet bị đặt cứng | Follow-up D3b-1, sau đó E2: đo header theo nội dung thật (`SheetMetrics.peek`) |
| D4a | Dựng lại khuôn viên từ hình ảnh bản thiết kế sơ đồ do sinh viên cung cấp | Tòa I ban đầu chỉ có 2 + 2 phòng mỗi tầng. Đối chiếu tour VR của trường thì đúng là 3 · cầu thang · 3. GD1 và GD2 thực tế là một phòng lớn | Follow-up D4a-1 đến D4a-4: tòa I thành 10 × 6, thêm `singleRoom`, phóng to góc nhìn mặc định, bộ lọc chuyển sang dạng sheet, cập nhật test cũ |
| E1 | Camera kiểu sơ đồ ghế rạp: mặc định vừa chiều ngang, pan dừng sát mép, tự scale khi xoay màn hình | 98 test pass | |
| E2 | Giao diện mới: ô phòng bo góc có khe, thẻ tòa nhà, bảng màu Material 3 | Khi định vị một phòng đang được chọn, viền không nhấp nháy, vì điều kiện `selected || flash` lúc nào cũng đúng | Follow-up E2-1: `selected = if (đang flash) flashVisible else room.selected` |
| D4b | Nút Reset View, tách `MainActivity` (khoảng 430 dòng) thành các controller, cache nền bằng `Picture`, bỏ log trong `onDraw`, test edge case AC-29..33 | 104 test pass, lint 0 lỗi | |
| D4c | Nút Reset kéo thả được, tự dính mép, giữ vị trí qua xoay màn hình và process death | Sandbox của Codex không mở được khóa của Gradle wrapper nên chưa chạy được build | Claude chạy build ngoài sandbox: 109 test pass. Sinh viên kiểm tra trên máy thật thấy chạy đúng |

### Hạn chế gặp phải khi dùng agent

- Codex chạy trong sandbox, không ghi được vào `~/.gradle` và hay bị chặn Kotlin daemon. Thường phải dùng thư mục cache Gradle riêng và trình biên dịch Kotlin dự phòng, có lần không chạy được build. Lệnh kiểm tra cuối cùng luôn được chạy lại bên ngoài sandbox.
- Agent không nhìn thấy màn hình điện thoại. Các lỗi về bố cục (thanh điều hướng che nút, chữ quá nhỏ, viền không nhấp nháy) đều do sinh viên phát hiện khi thử trên máy thật, sau đó mới viết follow-up.
- Ở đợt D4a, agent tự ước lượng số phòng của tòa I và ước lượng sai. Số liệu được sửa lại sau khi đối chiếu tour VR của trường.
- Có lúc agent sửa code nhưng không cập nhật test cũ (D4a-3 còn một test sai). Sau đó brief nêu rõ danh sách file được sửa và test nào cần cập nhật.

### Cách kiểm tra code do AI sinh

1. Sau mỗi đợt chạy `testDebugUnitTest assembleDebug lintDebug`. Số test tăng dần từ 50 (D2) lên 109 (D4c).
2. Toán và logic (camera, hit-test, trạng thái phòng, bộ lọc, reducer, vị trí nút Reset) đều có unit test JVM. Các test này kiểm cả trường hợp biên: chạm sát mép, tiết trùng biên, khung giờ đã qua, bộ lọc ra 0 kết quả.
3. Đọc diff trước khi commit và kiểm tra các điểm brief yêu cầu giữ nguyên (ví dụ không cấp phát trong `onDraw`, logic đo header sheet).
4. Cài APK lên điện thoại thật và chạy acceptance criteria trong `docs/PLAN.md` mục 6 ở cả hai hướng màn hình.
