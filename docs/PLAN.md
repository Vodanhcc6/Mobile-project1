# PLAN — HCMUS Room Map (Sơ đồ phòng học cơ sở Nguyễn Văn Cừ)

> Đề: Giữa kỳ "Phát triển phần mềm cho thiết bị di động", đề tài **5: Sơ đồ phòng học trong khuôn viên trường đại học**.
> **Hạn hoàn thành: tối thứ 7 28/11/2026.**
> Thời gian: 1 tuần, làm cá nhân, dữ liệu giả lập (mock).

---

## 0. Các quyết định chính (đọc trước)

| # | Quyết định | Lý do |
|---|---|---|
| D1 | **Vẽ khoảng 180 phòng trên Canvas chính**, không chỉ "trên 50". | Đề yêu cầu tối thiểu 50–250, nhưng **thang điểm mục 1 (25%) ghi "Vẽ đủ 150–250 đối tượng"**. Dưới 150 thì mất điểm phần này. |
| D2 | Màn hình chính = **sơ đồ toàn khuôn viên**. Mỗi tòa vẽ dạng **mặt cắt đứng**: mỗi hàng là 1 tầng, mỗi ô là 1 phòng. Nhờ vậy mọi phòng của mọi tầng đều là đối tượng trên **một Canvas duy nhất**. | Đáp ứng ý 3 và 6 của bạn, đồng thời khớp yêu cầu 3.1 (một Canvas, không dùng View riêng cho từng phòng). |
| D3 | Bấm vào **header tòa nhà** thì vào **Focus mode** ngay trên Canvas đó: camera zoom mượt vào tòa, các tòa khác mờ đi, tầng hiện thành hàng ghế kiểu rạp phim (nhãn T1…T8 bên trái, hành lang/cầu thang ở giữa làm "lối đi"). Bottom Sheet hiện danh sách tầng. | Bấm vào tòa sẽ thấy phòng chia theo tầng như đặt vé (ý 4), nhưng **không cần màn hình/Canvas thứ hai**. Hit-test, bộ lọc, Bottom Sheet và trạng thái xoay màn hình chỉ phải làm đúng ở một chỗ. *Phương án thay thế*: mở màn hình BuildingDetail riêng có Canvas riêng. Cách này tốn gấp đôi công sức và dễ lệch đồng bộ, nên không chọn. |
| D4 | **Khung giờ** (ngày + tiết bắt đầu đến tiết kết thúc) là state toàn cục. Mặc định là "Hiện tại" (ngày hôm nay, tiết đang diễn ra). Mọi trạng thái phòng, màu tòa và badge `x/y` đều tính theo khung giờ đang chọn. | Ý 3 và 5: chọn giờ ở ngay màn hình chính, sơ đồ đổi màu ngay. |
| D5 | **"Đang chọn" là một overlay (Set id) tách khỏi trạng thái phòng**, không phải một giá trị status. | Khi bỏ chọn, phòng tự trở về đúng trạng thái trước đó (yêu cầu 2.1, Phản hồi trực quan). |
| D6 | Stack: **Android Kotlin, View system (XML + ViewBinding)**. Sơ đồ là một `CampusMapView : View` vẽ trong `onDraw()`. Không dùng Compose. | Đề nêu đích danh "Custom View/Canvas trên Android" và "onDraw()". `BottomSheetBehavior` và `ViewModel` là cách làm chuẩn, giảng viên dễ chấm. |
| D7 | **Hình học và toán dùng kiểu Kotlin thuần** (`WorldRect`, `Vec2`), không dùng `android.graphics.RectF/PointF` trong domain, hit-test hay camera. `RectF` chỉ xuất hiện ở lớp vẽ. | Unit test JVM (`test/`) gọi method của `RectF` sẽ lỗi "Method not mocked" hoặc trả 0. Dùng kiểu thuần thì test U1–U10 chạy nhanh mà không cần Robolectric hay emulator. |

---

## 1. Map yêu cầu đề → thiết kế

| Yêu cầu đề | Cách đáp ứng | AC |
|---|---|---|
| 50–250 đối tượng (rubric: 150–250), có phân khu, lối đi, nhãn | ~180 phòng / 7 khối. Đường nội bộ giữa các tòa là lối đi. Nhãn tòa + nhãn tầng. | AC-01, 02 |
| ≥ 3 trạng thái trực quan | Trống / Đã đặt / Của tôi / Không khả dụng + overlay Đang chọn | AC-03 |
| Pan có giới hạn | Kiểu sơ đồ ghế rạp: mép sơ đồ dừng ở mép vùng nhìn thấy (+16dp), trục nhỏ hơn màn hình thì khóa ở giữa | AC-04 |
| Pinch-zoom quanh tâm 2 ngón, có min/max | Công thức focal zoom (§4.2), scale ∈ [fitScale·0.8, 6] | AC-05 |
| Hit-test đúng sau Pan/Zoom, gần biên | screen→world + tra cứu theo tòa/tầng/cột + dung sai 6dp | AC-06, 07 |
| Legend | Nút "Chú thích" nổi, thu gọn/mở rộng, ≤ 30% chiều rộng | AC-10 |
| Bộ lọc/tìm kiếm + hiện điều kiện + xóa + "không có kết quả" | Chip bar: Tòa, Loại phòng, Trạng thái, ô tìm mã phòng | AC-11..14 |
| Reset View mượt, không xóa filter/selection | FAB, animate 350ms easeInOut | AC-15 |
| Bottom Sheet thu gọn/mở rộng, cuộn, chọn để định vị, xóa từng mục | §2.6 | AC-16..20 |
| Đồng bộ 2 chiều, nhất quán sau lọc/reset/xoay | Single source of truth `MapState` | AC-18..22 |
| Giữ selection khi xoay, chạy cả dọc và ngang | ViewModel/State giữ qua config change | AC-21, 22 |
| Hiệu năng: không cấp phát trong onDraw/paint, chỉ vẽ lại khi cần | §3.4 | AC-25..27 |
| Đề tài 5: trạng thái phòng + lịch sử sử dụng/đặt phòng mẫu | Room detail hiện lịch theo tiết trong ngày + lịch sử 7 ngày. Nút "Đặt phòng (mẫu)". | AC-23, 24 |

---

## 2. Thiết kế sản phẩm

### 2.1 Dữ liệu khuôn viên (mock, dựa trên thực tế)

Mã phòng **có thật** ở cơ sở 1 (NVC), lấy từ TKB khoa CNTT HK2/2025–2026: `B44, C35, C36, C23A (phòng máy), E302, E401, E404, F303, I61, I62 (phòng máy)`. Suy ra quy ước **`<Tòa><Tầng><Số phòng>`**: E401 là tòa E, tầng 4, phòng 01. C35 là tòa C, tầng 3, phòng 5.

| Khối | Hướng vẽ | Tầng × phòng/tầng | Số đối tượng | Ghi chú |
|---|---|---|---|---|
| Giảng đường 2 (GD2) | một phòng | 1 | 1 | Một giảng đường rất lớn (mã GD2, 300 chỗ) |
| Tòa H | ngang | 2 × 3 | 6 | Lý thuyết |
| Tòa F | ngang | 3 × 14 | 42 | Lý thuyết, tầng 3 Lab (F303) |
| Tòa C | dọc | 4 × 6 | 24 | Lý thuyết + phòng máy C23A, C35, C36 |
| Tòa B | dọc | 5 × 6 | 30 | Lý thuyết (B44) |
| Tòa A | dọc | 4 × 6 | 24 | Lý thuyết |
| Tòa E | dọc | 5 × 6 | 30 | Lý thuyết (E302, E401, E404) |
| Tòa I | ngang | 10 × 6 (3 · cầu thang · 3) | 60 | Tầng 1 Hội trường I + phòng họp 11, 12; tầng 5 VP khoa CNTT (I54); tầng 6 phòng máy (I61, I62); tầng 7 Lab; tầng 8 các bộ môn CNTT; tầng 9–10 Thư viện |
| Giảng đường 1 (GD1) | một phòng | 1 | 1 | Một giảng đường rất lớn (mã GD1, 300 chỗ) |
| **Tổng** | | | **218** | nằm trong 150–250 ✅ |

Tòa I đối chiếu với mặt bằng tầng 1, 5, 8 trên VR tour HCMUS (https://hcmusvrtour.netlify.app/): mỗi tầng có 3 phòng mỗi bên, lõi giữa gồm giếng trời, thang máy và cầu thang. Tên phòng thật của tầng 1, 5, 8 được gắn vào trường `name` của phòng. Các tòa khác VR tour chỉ có mô hình 3D tổng thể; vị trí khớp với sơ đồ chính thức, số phòng/tầng vẫn là ước lượng.

Bố cục theo **sơ đồ chính thức cơ sở 1** (người dùng cung cấp): F chạy dọc phía sau; dưới F từ trái qua phải là căng tin, C, khu tự học, B, sân cờ, A, E; góc trái trên GD2 và H; phía dưới là Tòa I bên trái, hàng cây hai bên lối từ cổng chính, GD1, Văn phòng thông tin bên phải; đường nội bộ vòng bên trái và cắt ngang khuôn viên. Các dãy C, B, A, E vẽ **dọc** (tầng là cột, phòng xếp theo hàng) để giống hình dạng thật.

Đối tượng trang trí (không tính vào số phòng, không hit-test): đường nội bộ, căng tin, khu tự học (chỉ là một vùng có tên, không chia phòng, không đặt), sân cờ, hai hàng cây, Văn phòng thông tin, bãi giữ xe, cổng chính đường Nguyễn Văn Cừ.

> ⚠️ **Vị trí các tòa theo sơ đồ thật; số tầng và số phòng mỗi tầng là ước lượng** (trừ tòa I có tầng 9–10 là thư viện). Nếu biết số tầng thật, chỉ cần sửa `campus.json`.

### 2.2 Trạng thái phòng (≥ 3, phân biệt bằng nhiều kênh, không chỉ màu)

| Trạng thái | Fill | Viền | Ký hiệu |
|---|---|---|---|
| Trống | xanh mint `#DCF5E3` | xanh lá mảnh | — |
| Đã đặt / đang sử dụng | cam san hô `#F7B9A8` | — | chấm tròn đỏ cam |
| Của tôi (tôi đã đặt mẫu) | tím `#8B5CF6`, chữ trắng | — | ★ trắng |
| Không khả dụng (bảo trì) | xám rất nhạt | xám mảnh | gạch chéo (hatch) |
| **Đang chọn** (overlay) | **tô kín xanh thương hiệu `#1D4ED8`**, chữ trắng | xanh đậm 2dp | ✓ trắng góc phải |
| Bị lọc ra (overlay) | toàn ô alpha 20% | — | — |

Loại phòng phân biệt bằng **hình dạng/icon**: Lý thuyết là ô vuông, Lab/Phòng máy là ô bo góc có icon màn hình (hiện khi zoom ≥ 1.5), Thư viện có icon sách, Hội trường là ô rộng.

Phong cách tham khảo sơ đồ chọn ghế rạp/concert: nền xám nhạt, mỗi tòa là thẻ trắng bo góc có bóng mờ, ô phòng bo góc có khe hở như ghế, một màu nhấn duy nhất cho phòng đang chọn.

**Màu tòa (heat)** theo tỷ lệ `đã dùng / tổng`: < 40% xanh, 40–70% vàng, 70–90% cam, ≥ 90% đỏ (header tô nhạt theo màu heat, badge dạng viên thuốc màu đặc). Header tòa luôn hiện badge **`x/y`**: x = số phòng Đã đặt + Của tôi trong khung giờ đang chọn, y = tổng số phòng của tòa.

### 2.3 Bố cục Canvas chính

```
 ┌───────────────────────────── Khuôn viên HCMUS – 227 Nguyễn Văn Cừ ─────────────────────────────┐
 │  [Tòa I  31/48 ■cam]        [Thư viện 4/12]                                                      │
 │  T8 □□□ ║ □□□                T3 □□ ║ □□         [Tòa E  12/40 ■xanh]                            │
 │  ...    ║                    T2 ...             T5 □□□□ ║ □□□□                                   │
 │  T1 □□□ ║ □□□                T1 ...             ...                                              │
 │ ═══════════════════ đường nội bộ (lối đi) ═══════════════════════════════════════════════════  │
 │  [Tòa B 20/30]   [Tòa C 10/24]   [Tòa F 8/24]       [Hội trường 1/2]                             │
 │  ...                                                                                             │
 │ ═══════════════════════════════ CỔNG CHÍNH – ĐƯỜNG NGUYỄN VĂN CỪ ══════════════════════════════  │
 └──────────────────────────────────────────────────────────────────────────────────────────────────┘
```
- World size cố định, ví dụ 2400 × 1600 đơn vị. Ô phòng 40 × 28, khe 4, hành lang giữa 16.
- **LOD theo zoom**: scale < 1.2 chỉ vẽ ô màu + nhãn tòa/badge. 1.2–2.5 thêm mã phòng. > 2.5 thêm icon loại phòng + sức chứa. Ở zoom mặc định vẫn nhìn ra cấu trúc tổng thể.

### 2.4 Thanh trên cùng (overlay, không phải Canvas)
- **Chọn khung giờ**: `[📅 Hôm nay 25/11] [Tiết 1–3 (07:30–10:00)] ▾`. Date picker chọn trong 14 ngày tới, tiết chọn từ 1 đến 12 (giờ tiết cơ sở NVC theo TKB khoa CNTT: 1 07:00–07:50, 2 07:50–08:40, 3 08:40–09:30, 4 09:40–10:30, 5 10:30–11:20, 6 11:20–12:10, 7 12:50–13:40, 8 13:40–14:30, 9 14:30–15:20, 10 15:30–16:20, 11 16:20–17:10, 12 17:10–18:00).
- **Chip bộ lọc**: Tòa ▾ · Loại ▾ · Trạng thái ▾ · 🔍 mã phòng. Chip đang áp dụng được tô đậm + có ✕, kèm nút "Xóa lọc".
- Bên phải: nút Chú thích. FAB góc dưới phải: Reset View.

### 2.5 Luồng chính
1. Mở app: sơ đồ fit toàn khuôn viên, khung giờ = Hiện tại, sheet thu gọn hiện "Toàn trường: 87/180 phòng đang dùng".
2. Đổi ngày/tiết: toàn bộ màu phòng, màu tòa và badge `x/y` cập nhật tức thì. Phòng đang chọn mà **không còn Trống** ở khung giờ mới sẽ tự bỏ chọn, kèm snackbar "Đã bỏ chọn 2 phòng không còn trống: E401, C35".
3. Tap header tòa: Focus mode (zoom animate vào tòa, tòa khác alpha 30%), sheet hiện danh sách tầng "T3 · 4/8 trống". Tap lại header hoặc nút ← thì thoát focus.
4. Tap phòng **Trống**: toggle chọn (multi-select như ghế rạp). Tap phòng Đã đặt/Không khả dụng: **không chọn được**, chỉ mở chi tiết + rung nhẹ/toast "Phòng đã được đặt tiết 1–3".
5. Sheet mở rộng: danh sách phòng đã chọn. Bấm "Đặt phòng (mẫu)" thì các phòng chuyển sang "Của tôi", selection được xóa, thêm vào lịch sử.

### 2.6 Bottom Sheet
| Trạng thái | Nội dung |
|---|---|
| Thu gọn, 0 chọn | Khung giờ + "Toàn trường x/y" (hoặc "Tòa E x/y" khi đang focus) |
| Thu gọn, 1 chọn | Mã phòng · Tòa/Tầng · Loại · Sức chứa · Trạng thái |
| Thu gọn, n chọn | "n phòng đã chọn · tổng sức chứa S" + nút Đặt |
| Mở rộng | (a) danh sách phòng đã chọn: tap thì camera bay tới phòng + nhấp nháy viền 2 lần; nút ✕ xóa từng phòng. (b) Chi tiết phòng: timeline 12 tiết hôm nay + lịch sử 7 ngày. (c) Focus mode: danh sách tầng. Nội dung cuộn được. Sheet cao tối đa 60% màn hình để không che hết sơ đồ. |

---

## 3. Kiến trúc kỹ thuật

### 3.1 Lớp (tách dữ liệu / trạng thái / vẽ)
```
data/        campus.json, BookingGenerator (seed cố định), Repository
domain/      Room, Building, Booking, TimeSlot, RoomStatus, RoomType
             StatusResolver(room, slot, bookings) → RoomStatus
             OccupancyCalculator(building, slot) → (used, total, level)
             RoomFilter(criteria) → Set<roomId> phù hợp
state/       MapState (immutable): slot, selectedIds (LinkedHashSet), filter,
             focusedBuildingId, camera(scale, offset), sheetState
             MapViewModel / Controller: intents → reducer → MapState mới
render/      CampusGeometry (RectF/Rect từng phòng tính SẴN 1 lần ở world coords)
             CameraTransform (screen↔world, clamp, focal zoom)
             HitTester (tap world point → roomId | buildingHeaderId | null)
             CampusPainter / CampusMapView (chỉ đọc MapState + Geometry, không giữ logic)
ui/          TopBar (slot picker, filter chips), Legend, BottomSheet, ResetFab
```
Quy tắc: Painter **không** đọc repository, không sửa state. Mọi thao tác (tap Canvas, ✕ trên sheet, đổi filter) đều đi qua ViewModel. Canvas, filter và sheet dùng chung một nguồn `MapState`.

### 3.2 Mô hình dữ liệu
```text
Building { id, name, worldRect, floors, roomsPerFloor, headerRect }
Room     { id, code, buildingId, floor, index, type, capacity, maintenance:Boolean, worldRect }
Booking  { roomId, date, startPeriod, endPeriod, owner: OTHER|ME, purpose }
TimeSlot { date, startPeriod, endPeriod }
status(room, slot) = maintenance ? UNAVAILABLE
                   : overlaps(myBookings) ? MINE
                   : overlaps(others) ? BOOKED : FREE
```
Booking mock sinh bằng `Random(seed=2024)` cho 14 ngày × 12 tiết. Tỷ lệ bận khác nhau theo tòa (I/E đông, Thư viện vắng) để heat map nhìn rõ sự khác biệt. Seed cố định giúp test và video lặp lại được.

### 3.3 Stack Android Kotlin

| Thành phần | Lựa chọn |
|---|---|
| Ngôn ngữ / build | Kotlin, Gradle Kotlin DSL (`build.gradle.kts`), minSdk 24, targetSdk mới nhất, một module `app` |
| UI | XML layout + ViewBinding. `activity_main.xml` (dọc) và `layout-land/activity_main.xml` (ngang) |
| Canvas | `CampusMapView : View`, override `onDraw()`. Gọi `invalidate()` chỉ khi state hoặc camera đổi |
| Gesture | `ScaleGestureDetector` (pinch, `focusX/focusY` làm focal) + `GestureDetector` (`onScroll` pan, `onSingleTapUp` tap). Cả hai nhận event từ `onTouchEvent` |
| State | `MapViewModel` + `StateFlow<MapState>`. Activity collect bằng `repeatOnLifecycle(STARTED)` rồi đẩy state xuống View và sheet |
| Giữ state | ViewModel sống qua xoay màn hình. `SavedStateHandle` lưu `selectedIds`, `slot`, `filter`, `focusedBuildingId` để sống qua cả process death |
| Camera khi xoay | Lưu camera dạng chuẩn hóa: tâm world + `scale / fitScale`. Trong `onSizeChanged` tính lại `fitScale` và offset, rồi clamp |
| Bottom Sheet | `CoordinatorLayout` + `BottomSheetBehavior` (Material Components), `peekHeight` cho trạng thái thu gọn, `maxHeight` = 60% màn hình. Danh sách dùng `RecyclerView` + `ListAdapter`/`DiffUtil` (không bị trùng mục) |
| Top bar | `MaterialDatePicker` chọn ngày, `ChipGroup` cho bộ lọc, `SearchView` hoặc `TextInputEditText` tìm mã phòng, spinner/dialog chọn tiết |
| Legend | `MaterialCardView` nổi góc trên phải, toggle hiện/ẩn |
| Animate camera | `ValueAnimator` (`FastOutSlowInInterpolator`, 350ms), hủy animator cũ trước khi chạy cái mới (AC-32) |
| Mock data | `assets/campus.json` đọc bằng `org.json` (có sẵn, khỏi thêm thư viện) hoặc `kotlinx.serialization` |
| Test | JUnit4 trong `src/test` cho domain/render-math (D7). Kiểm thủ công các AC UI theo §6 |

Cấu trúc package:
```
com.<tên>.hcmusroommap
├── data/        CampusRepository, CampusJsonParser, BookingGenerator
├── domain/      model/ (Room, Building, Booking, TimeSlot, RoomStatus, RoomType)
│                StatusResolver, OccupancyCalculator, RoomFilter
├── geometry/    WorldRect, Vec2, CampusGeometry, CameraTransform, HitTester   ← Kotlin thuần
├── state/       MapState, MapIntent, MapViewModel
└── ui/          MainActivity, map/CampusMapView, map/MapPaints,
                 sheet/SelectedRoomAdapter, sheet/RoomDetailBinder, legend/, filter/
```

### 3.4 Hiệu năng
- `Paint`/`TextPainter`/`Path` hatch tạo **một lần** (field). Không `new`/khởi tạo trong `paint()`/`onDraw()`.
- Rect phòng tính sẵn ở world coords. Khi vẽ chỉ `canvas.save(); translate(offset); scale(s); …; restore()`.
- Culling: bỏ qua tòa có `worldRect` không giao viewport (đổi viewport sang world).
- Gom `Paint` vào một class `MapPaints` (fill theo từng trạng thái, viền chọn, hatch, text). `RectF` vẽ được tính sẵn một lần từ `WorldRect` trong `CampusGeometry`.
- Text: vẽ bằng `canvas.drawText` với `Paint` dựng sẵn. Đo text một lần, cache độ rộng theo mã phòng. Chỉ vẽ khi LOD cho phép.
- Chỉ `invalidate()` khi `MapState` đổi (so sánh `!=` trước khi gán) hoặc camera đổi trong lúc có gesture/animator.
- Lớp nền tĩnh (đường, sân, viền tòa) có thể ghi vào `Picture` một lần rồi `drawPicture` mỗi frame.
- Mục tiêu: pan/zoom 60fps, kiểm bằng *Developer options → Profile HWUI rendering* và Android Studio Profiler.

---

## 4. Công thức (đưa vào README)

### 4.1 Chuyển đổi tọa độ
```
screen = world · s + o              (s: scale, o: offset (ox, oy) theo pixel)
world  = (screen − o) / s
```

### 4.2 Zoom quanh tâm hai ngón (focal point f)
Mục tiêu: điểm world nằm dưới `f` vẫn nằm dưới `f` sau khi zoom.
```
s' = clamp(s · k, sMin, sMax)          (k: hệ số pinch của frame này)
o' = f − (f − o) · (s' / s)
```
Pan đồng thời: `o' += Δfocal`.

### 4.3 Giới hạn Pan (kiểu sơ đồ ghế rạp)
Gọi vùng nhìn thấy trên một trục là `[a, a + L]` (đã trừ thanh trên, Bottom Sheet hoặc panel bên), nội dung là `[start, end]` theo world, `S = (end − start) · s`, `p = 16dp` là phần vượt mép cho phép:
```
nếu S + 2p ≤ L:  o = a + (L − S)/2 − start·s          (nội dung nhỏ hơn màn hình: căn giữa, khóa trục)
ngược lại:       o ∈ [a + L − p − end·s,  a + p − start·s]   (mép nội dung không đi quá mép vùng nhìn thấy)
```
Zoom: `sDefault = (Lw − 2·pad) / overviewW` (vừa chiều ngang, giống app đặt vé: kéo dọc để xem tiếp), `sMin = min(Lw/contentW, Lh/contentH)` (thấy toàn bộ khuôn viên, không nhỏ hơn), `sMax = max(6, 4·sDefault)`.
Khi xoay màn hình: lưu tâm world + `s / sDefault`, khôi phục theo `sDefault` mới, nên ở màn ngang sơ đồ tự to ra cho vừa bề ngang.

### 4.4 Hit-testing
1. `p = (tap − o) / s`.
2. Duyệt tòa (7 tòa): nếu `headerRect` chứa `p` thì trả về building (vào Focus).
3. Nếu `worldRect` tòa (nới thêm `tol`) chứa `p`: tính `floor = ⌊(p.y − top) / rowH⌋`, `col` tương tự (có trừ hành lang). Ra phòng ứng viên trong O(1).
4. Gần biên: `tol = 6dp / s` (dung sai cố định theo pixel màn hình). Nếu `p` nằm trong khe giữa 2 ô và cách ô gần nhất ≤ tol thì chọn ô có tâm gần nhất. Nếu xa hơn thì `null`.
5. Phân biệt tap với drag: chỉ coi là tap khi tổng dịch chuyển < touch slop và không có ngón thứ 2.
6. Phòng bị lọc ra (mờ): vẫn hit-test được để xem thông tin, nhưng không cho chọn mới. Quy tắc này phải nhất quán và ghi trong README.

---

## 5. Task list — dồn lịch còn 4 ngày, **hạn chót tối thứ 7 28/11/2026** (trước Chủ nhật)

| Ngày | Nội dung | Task | Rủi ro / ghi chú |
|---|---|---|---|
| **Thứ 4 25/11** (tối nay) | Nền tảng | T1, T2, T3 (đang chạy) | Commit 2–3 lần ngay tối nay |
| **Thứ 5 26/11** | Canvas + tương tác (60% điểm kỹ thuật nằm ở đây) | T4, T5, T6, T7 | Ngày nặng nhất. Hit-test sau Pan/Zoom phải xong trong ngày |
| **Thứ 6 27/11** | Tính năng | T8, T9, T10, T11 | Test xoay ngang sớm ngay khi Bottom Sheet chạy |
| **Thứ 7 28/11** | Hoàn thiện + nộp | T12, T13, T14, T15 | Buổi sáng làm code, buổi chiều chạy AC và quay video, buổi tối viết README và nộp |

Mỗi ngày ≥ 2 commit, tổng ≥ 10 commit rải đều 4 ngày (đề cần 5–7). Thứ tự ưu tiên khi trễ: **làm hết phần bắt buộc của đề trước**, cắt các mục *nice-to-have* sau theo thứ tự:
1. Viền nhấp nháy khi định vị phòng (giữ lại camera animate).
2. Cache lớp nền bằng `Picture`.
3. Lịch sử 7 ngày (chỉ giữ timeline hôm nay).
4. Layout ngang riêng `layout-land` (dùng chung layout, chỉ giảm peek của sheet).

Chi tiết từng task (ngày theo lịch mới ở bảng trên):

| Ngày | Task | Commit gợi ý | Done khi |
|---|---|---|---|
| **Th4 25/11** | T1. Tạo project Android Studio (Empty Views Activity, Kotlin, KTS), bật ViewBinding, thêm Material + lifecycle-viewmodel-ktx, `.gitignore` chuẩn Android (bỏ `build/`, `.gradle/`, `local.properties`, `.idea/`), tạo package §3.3 | `chore: init Android Kotlin project with package structure` | `./gradlew assembleDebug` pass, app mở màn trống |
| | T2. Model + `campus.json` (180 phòng) + `BookingGenerator` seed | `feat(data): campus mock data with 180 rooms and seeded bookings` | unit test đếm 180 phòng |
| | T3. `StatusResolver`, `OccupancyCalculator` + unit test | `feat(domain): room status and occupancy per time slot` | test §7 U4–U6 pass |
| **Th5 26/11** | T4. `CampusGeometry` + `CampusPainter`: đường, tòa, tầng, ô phòng, nhãn, màu trạng thái, heat + badge x/y | `feat(canvas): draw campus with buildings, floors and rooms` | AC-01..03 |
| | T5. LOD theo zoom + legend | `feat(canvas): level-of-detail labels and legend` | AC-10 |
| **Th5 26/11** | T6. `CameraTransform`: pan, focal pinch, clamp, min/max + unit test | `feat(interaction): pan and focal pinch-zoom with bounds` | AC-04, 05, U1–U3 |
| | T7. `HitTester` + tap chọn/bỏ chọn + header tòa → Focus mode | `feat(interaction): accurate hit-testing and room selection` | AC-06..09, U7–U9 |
| **Th6 27/11** | T8. Top bar: chọn ngày + tiết, recompute status, prune selection | `feat(ui): date and period picker driving room status` | AC-23 |
| | T9. Bộ lọc (tòa/loại/trạng thái) + tìm mã phòng + chip + empty state | `feat(ui): filters, search and empty-result message` | AC-11..14 |
| **Th6 27/11** | T10. Bottom Sheet 2 trạng thái + list chọn + xóa từng mục + định vị (animate camera) | `feat(ui): expandable bottom sheet synced with canvas` | AC-16..20 |
| | T11. Room detail: timeline tiết + lịch sử, "Đặt phòng (mẫu)" | `feat: room schedule history and mock booking` | AC-24 |
| **Th7 28/11** | T12. Reset View animate, Focus mode thoát, xoay màn hình (layout ngang: sheet thành side panel hoặc sheet thấp) | `feat: animated reset view and orientation handling` | AC-15, 21, 22 |
| | T13. Tối ưu: bỏ allocation trong paint, culling, cache text, profile | `perf: reuse paints, cull offscreen buildings, cache labels` | AC-25..27 |
| **Th7 28/11** | T14. Chạy toàn bộ AC §6, sửa bug, edge case (§6.G) | `fix: edge cases from acceptance run` | tất cả AC pass |
| | T15. README (đủ 10 mục đề yêu cầu) + Nhật ký AI + quay video 3–4 phút | `docs: README with formulas, architecture and AI log` | checklist §8 xong |

> Commit rải đều qua các ngày (đề cấm dồn 1–2 commit cuối). Ghi nhật ký AI **ngay trong lúc làm** (mỗi task: prompt chính, code AI sinh, lỗi gặp, cách sửa) để khỏi phải nhớ lại vào ngày cuối.

---

## 6. Acceptance Criteria (Given / When / Then)

### A. Canvas & bố cục (rubric 1 – 25%)
- **AC-01** Given app vừa mở, Then Canvas vẽ **180 phòng** (150 ≤ n ≤ 250) trên **một** surface. Layout inspector **không** có View/Widget riêng cho từng phòng.
- **AC-02** Given zoom mặc định, Then nhìn thấy đủ 7 khối, nhãn tên tòa, nhãn tầng, đường nội bộ ngăn cách, cổng Nguyễn Văn Cừ. Không có nhãn chồng lên nhau.
- **AC-03** Given khung giờ có đủ các loại booking, Then thấy rõ ≥ 4 trạng thái (Trống, Đã đặt, Của tôi, Không khả dụng) + overlay Đang chọn. Phân biệt được cả khi chụp ảnh grayscale (nhờ ký hiệu/hatch/viền).

### B. Tương tác & tọa độ (rubric 2 – 25%)
- **AC-04** When kéo một ngón liên tục về một hướng, Then mép sơ đồ dừng sát mép vùng nhìn thấy (vượt tối đa 16dp), không để lộ khoảng trắng lớn. Trục nào sơ đồ nhỏ hơn màn hình thì sơ đồ nằm giữa và không kéo được. Đúng ở mọi mức zoom và cả hai hướng màn hình; xoay ngang thì sơ đồ tự phóng cho vừa bề ngang.
- **AC-05** When pinch quanh phòng E401, Then E401 vẫn nằm dưới tâm hai ngón trong suốt thao tác (lệch ≤ 1 ô). Scale dừng ở min/max, không nhảy giật.
- **AC-06** Given đã pan + zoom ×3, When tap tâm ô I62, Then đúng I62 được chọn.
- **AC-07** Given zoom ×1 và ×4, When tap cách mép ô ≤ 6dp (trong khe), Then chọn ô gần nhất. Tap giữa đường nội bộ thì không chọn gì.
- **AC-08** When kéo (pan) rồi nhả tay trên một ô, Then **không** chọn ô đó (tap ≠ drag).
- **AC-09** When tap header Tòa E, Then camera animate vào tòa E (≤ 400ms), các tòa khác mờ, sheet hiện danh sách tầng. When tap ← hoặc header lần nữa, Then thoát focus.

### C. Chức năng & UX (rubric 3 – 20%)
- **AC-10** Legend mở/đóng được, giải thích đủ mọi màu/ký hiệu/heat level đang dùng, chiếm ≤ 30% chiều rộng và không che vùng sơ đồ trung tâm.
- **AC-11** When lọc "Loại = Phòng máy", Then chỉ phòng máy giữ màu đầy đủ, phòng khác mờ alpha ~20%. Chip "Phòng máy ✕" hiển thị.
- **AC-12** Given đã chọn E401 rồi lọc "Tòa = I", Then E401 **vẫn được chọn**, vẫn nằm trong sheet với nhãn "ẩn bởi bộ lọc". Không phòng nào khác đổi trạng thái.
- **AC-13** When tìm "Z99", Then hiện thông báo "Không có phòng phù hợp" + nút Xóa lọc. When bấm nút đó, Then trở lại hiển thị đầy đủ.
- **AC-14** When tìm "I6", Then các phòng I61–I66 nổi bật. Nếu chỉ có 1 kết quả, camera bay tới phòng đó.
- **AC-15** Given đang zoom/pan/focus + có filter + 3 phòng đã chọn, When bấm Reset View, Then camera animate mượt về fit toàn khuôn viên. **Filter và 3 phòng đã chọn giữ nguyên.**

### D. Bottom Sheet & đồng bộ
- **AC-16** Thu gọn: 0 chọn thì hiện "Toàn trường x/y". 1 chọn thì hiện mã/tòa/tầng/loại/sức chứa/trạng thái. n chọn thì hiện "n phòng · tổng sức chứa S".
- **AC-17** Mở rộng với 15 phòng đã chọn, Then danh sách cuộn được. Sheet ≤ 60% chiều cao, vẫn pan được sơ đồ phía trên.
- **AC-18** When tap ô trên Canvas, Then sheet cập nhật **ngay** (cùng frame). When bỏ chọn trên Canvas, Then mục biến mất khỏi sheet.
- **AC-19** When bấm ✕ ở mục C35 trên sheet, Then ô C35 trên Canvas mất viền chọn và trở về đúng trạng thái gốc. Các ô khác không đổi.
- **AC-20** When tap mục F303 trong sheet, Then camera animate tới F303 và viền nhấp nháy 2 lần.
- **AC-21** Given 3 phòng đã chọn + filter + khung giờ tùy chỉnh + focus Tòa I, When xoay ngang rồi xoay dọc lại, Then selection, filter, khung giờ giữ nguyên. Sheet không có mục trùng. Camera vẫn hợp lệ (trong clamp).
- **AC-22** Ở chế độ ngang: top bar, legend, sheet và FAB đều dùng được, không bị cắt, sơ đồ vẫn tương tác được.

### E. Nghiệp vụ đề tài 5
- **AC-23** When đổi khung giờ từ "Tiết 1–3" sang "Tiết 7–9", Then màu phòng, màu heat tòa và mọi badge `x/y` cập nhật đúng với dữ liệu mock (kiểm lại bằng unit test U5). Phòng đã chọn mà bị đặt ở khung mới thì tự bỏ chọn + snackbar liệt kê mã phòng.
- **AC-24** Given 2 phòng Trống đã chọn, When bấm "Đặt phòng (mẫu)", Then 2 phòng chuyển sang "Của tôi" (★), selection rỗng, badge x tăng 2, lịch sử phòng có booking mới. Tap phòng Đã đặt thì không chọn được, chỉ hiện chi tiết + lý do.

### F. Hiệu năng & kiến trúc (rubric 4–5)
- **AC-25** Code review: không có `Paint()`/`Path()`/`RectF()`/`String.format` hay tạo list nào trong `onDraw()`. Android Studio Lint không báo `DrawAllocation`.
- **AC-26** Khi app đứng yên (không chạm, không animation), số lần vẽ lại = 0 (biến đếm trong `onDraw()` in ra Logcat ở bản debug).
- **AC-27** Pan/zoom liên tục 10 giây trên máy thật/emulator: không có frame jank rõ rệt (profile: phần lớn frame < 16ms).
- **AC-28** Painter không import repository/ViewModel mutation. Mọi thay đổi state đi qua ViewModel (kiểm bằng review cấu trúc package).

### G. Edge cases (rubric 5 – 10%)
- **AC-29** Tap rất nhanh nhiều lần cùng 1 ô: trạng thái cuối đúng theo số lần chẵn/lẻ, không trùng mục trong sheet.
- **AC-30** Pinch khi một ngón đặt trên ô: không chọn ô. Nhấc 1 ngón giữa chừng: chuyển sang pan mượt, không nhảy.
- **AC-31** Bộ lọc kết hợp (Tòa I + Trạng thái Trống) ra 0 kết quả: hiện empty state. Selection không bị xóa.
- **AC-32** Reset View khi đang chạy animation tới phòng: animation cũ bị hủy, không giật.
- **AC-33** Chọn ngày quá khứ: không cho chọn (disable trong picker) hoặc chỉ cho xem, không cho đặt (chọn 1 quy tắc, ghi trong README).

---

## 7. Unit test (tự động)

| ID | Đối tượng | Case |
|---|---|---|
| U1 | CameraTransform | `worldToScreen(screenToWorld(p)) == p` với nhiều (s, o) |
| U2 | CameraTransform | focal zoom: world point dưới `f` trước và sau zoom chênh < 1e-6 |
| U3 | CameraTransform | clamp scale min/max, clamp offset theo §4.3 |
| U4 | StatusResolver | maintenance > mine > booked > free. Overlap tiết biên (tiết 3–5 với 5–6 là trùng, 3–4 với 5–6 là không trùng) |
| U5 | OccupancyCalculator | tòa E, slot cố định, seed cố định: x/y đúng giá trị kỳ vọng. Heat level đúng ngưỡng |
| U6 | Data | đúng 180 phòng, mã không trùng, mọi phòng nằm trong worldRect tòa |
| U7 | HitTester | tâm ô, sát mép trong tol, trong khe ngoài tol → null, header tòa |
| U8 | HitTester | lặp U7 sau khi áp dụng pan + zoom ×0.8/×3/×6 |
| U9 | Selection reducer | toggle, remove từ sheet, prune khi đổi slot, không trùng, giữ thứ tự chọn |
| U10 | RoomFilter | từng tiêu chí, kết hợp AND, tìm theo prefix không phân biệt hoa thường, rỗng |

---

## 8. Checklist nộp bài + kịch bản video (3–4 phút)

Video theo thứ tự: (1) tổng quan + đếm ~180 phòng, legend → (2) pan tới biên → (3) pinch quanh một phòng → (4) tap chọn/bỏ chọn sau zoom, tap sát mép → (5) đổi ngày/tiết, heat + x/y đổi → (6) tap tòa I vào Focus, chọn phòng theo tầng → (7) filter + empty state + xóa lọc → (8) sheet: mở rộng, định vị, ✕ xóa mục → (9) Đặt phòng mẫu → (10) Reset View (filter/selection còn) → (11) xoay ngang/dọc, state còn.

README đủ 10 mục: mô tả đề tài · hướng dẫn chạy · kiến trúc · tổ chức dữ liệu · công thức tọa độ (§4.1–4.3) · hit-testing (§4.4) · quản lý trạng thái · tối ưu hiệu năng · link video · **Nhật ký AI Agent** (agent dùng, nhiệm vụ giao, code sinh/sửa, lỗi/hạn chế, cách kiểm tra).

Đối chiếu với checklist mục 8 của đề trước khi nộp.

---

## 9. Rủi ro & câu hỏi mở
- **Vị trí/số tầng các tòa**: hiện đang ước lượng, cần bạn xác nhận từ thực tế (chỉ sửa JSON).
- Focus mode thay cho màn hình riêng (D3): nếu giảng viên muốn có màn hình chi tiết tòa riêng thì chỉ thêm khi còn dư thời gian sau khi xong AC, dùng lại `CampusPainter` với geometry của 1 tòa.
- Layout ngang: sheet có thể chuyển thành side panel bên phải. Test sớm ở thứ 6, đừng để tới thứ 7.
