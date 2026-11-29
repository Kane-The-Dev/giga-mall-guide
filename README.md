# GigaMall Guide

**GigaMall Guide** là ứng dụng bản đồ tương tác cho trung tâm thương mại GigaMall (Thủ Đức, TP.HCM), được xây dựng cho bài thi giữa kỳ học phần **Phát triển phần mềm cho thiết bị di động** (Đề tài 3: Sơ đồ gian hàng trung tâm thương mại).

Ứng dụng hiển thị toàn bộ 10 tầng (`B2` đến `L8`, gồm 238 đối tượng với 226 gian hàng tương tác và 12 khu vực tiện ích/bãi xe) trên một bề mặt `Canvas` duy nhất. Người dùng có thể kéo (Pan), phóng to/thu nhỏ (Pinch-to-Zoom), chọn xem gian hàng, tìm kiếm, bộ lọc theo nhiều tiêu chí, xem bảng chú thích, đặt lại góc nhìn mặc định (Reset View), đánh dấu yêu thích và sắp xếp lộ trình tham quan (Route Planner). Ngoài ra, ứng dụng còn hỗ trợ xem trên cả màn hình dọc và ngang.

## DISCLAIMER

- Đây là dự án học tập phi thương mại được thực hiện cho bài thi giữa kỳ môn **Phát triển phần mềm cho thiết bị di động**, không liên kết, không được tài trợ và không đại diện chính thức cho Trung tâm Thương mại GigaMall Thủ Đức hay bất kỳ thương hiệu nào xuất hiện trong ứng dụng.
- Mọi tên thương hiệu, logo, bảng màu nhận diện, sơ đồ mặt bằng tham khảo và tên gian hàng đều thuộc quyền sở hữu trí tuệ của chủ sở hữu tương ứng, chỉ được sử dụng cho mục đích học thuật và minh họa kỹ thuật.
- Thông tin gian hàng (giờ mở cửa, mô tả, trạng thái hoạt động) là dữ liệu giả lập (Mock Data) tham khảo từ nguồn công khai và có thể không phản ánh chính xác tình trạng thực tế.
- Nếu chủ sở hữu bản quyền có yêu cầu gỡ bỏ bất kỳ nội dung hoặc tài sản nào, tác giả sẽ lập tức tiếp nhận và xóa bỏ.

## Môi trường và công nghệ

- **Nền tảng**: Android (Kotlin, XML Layout, Material 3, Custom View `Canvas`)
- **SDK**: `minSdk = 34`, `compileSdk = 37`, `targetSdk = 37`
- **Build tool**: Gradle Kotlin DSL (AGP 9.4.1)

## Hướng dẫn chạy

1. Clone repository về máy và mở bằng **Android Studio**.
2. Chờ Gradle đồng bộ (Sync) hoàn tất.
3. Chạy ứng dụng trên thiết bị Android (API 34 trở lên) hoặc Android Emulator, hoặc build bản debug bằng lệnh:

  ```bash
  ./gradlew assembleDebug
  ```

4. Nếu thao tác trên Emulator: kéo chuột trái để di chuyển sơ đồ (Pan), giữ phím `Ctrl` và kéo chuột để giả lập thu/phóng bằng 2 ngón tay (Pinch-to-Zoom).

## Video minh họa

- **Link**: [Xem video minh họa tại đây](https://drive.google.com/file/d/1ohPNoBprQRpp0PNbrYUf5WQCHruEdMtb/view?usp=sharing)

## Kiến trúc mã nguồn

```text
app/src/main/
├── assets/
│   ├── mall_floors.json                  # Dữ liệu 10 tầng và 238 gian hàng (tọa độ đa giác, mô tả, trạng thái)
│   └── mall_architecture.json            # Hình học kiến trúc nền (tường, các đường phân khu, tiện ích)
└── java/com/example/gigamallguide/
    ├── MainActivity.kt                   # Điều phối màn hình chính, edge-to-edge, bố cục dọc/ngang và gắn kết module
    ├── model/
    │   ├── Booth.kt                      # Mô hình Booth, FloorMap, khai báo các enum và logic hit-testing
    │   ├── FloorArchitecture.kt          # Mô hình đường kiến trúc tòa nhà và các ký hiệu tiện ích
    │   └── MallFilter.kt                 # Bộ lọc đa tiêu chí và bộ tìm kiếm cùng xếp hạng kết quả
    ├── data/
    │   └── MockMallRepository.kt         # Nạp và cache dữ liệu mặt bằng, kiến trúc từ JSON assets
    └── ui/
        ├── MallMapViewModel.kt           # Đồng bộ trạng thái ứng dụng khi xoay màn hình
        ├── map/
        │   ├── BoothColors.kt            # Bảng màu theo danh mục, trạng thái gian hàng và ký hiệu trạng thái
        │   ├── MapViewport.kt            # Biến đổi tọa độ World <-> Screen, zoom quanh tâm
        │   └── MallMapView.kt            # Custom View vẽ 10 tầng trên 1 Canvas, và xử lý cử chỉ chọn gian hàng
        └── overlay/
            ├── BoothSheetController.kt   # Điều khiển cửa sổ chi tiết gian hàng
            ├── FilterDialogHelper.kt     # Hộp thoại lọc đa tiêu chí với đếm kết quả trực tiếp theo thời gian thực
            ├── FloorDockController.kt    # Thanh chọn tầng ở đáy màn hình và nhãn tầng hiện tại ở trên cùng
            ├── LegendController.kt       # Bảng chú thích có thể thu gọn/mở rộng
            ├── RoutePlannerController.kt # Thanh lộ trình thu gọn và danh sách quản lý các điểm đến
            └── SearchPanelController.kt  # Thanh nhập tìm kiếm, danh sách gợi ý và thanh điều kiện lọc
```

## Cách tổ chức dữ liệu

- **Tách biệt dữ liệu khỏi lớp vẽ**: các lớp trong `model/` và `data/` hoàn toàn độc lập với `Canvas` và UI. Bảng màu hiển thị được tách riêng sang `BoothColors.kt`.
- **Nguồn dữ liệu tĩnh từ JSON**:
  - `mall_floors.json` chứa danh sách 10 tầng (`B2` đến `L8`), kích thước mặt bằng, đường viền tòa nhà (`outline`) và 238 đối tượng `Booth` (`233 OPEN`, `3 COMING_SOON`, `2 MAINTENANCE`), trong đó 226 gian hàng thương mại tương tác và 12 khu vực tiện ích/bãi xe. Các thông tin được lấy trực tiếp từ SVG công khai trên trang web chính thức của GigaMall Thủ Đức. 
  - `mall_architecture.json` lưu độc lập các lớp kiến trúc nền theo từng tầng (`outerRoads`, `voids`, `rooms`, `walls`, `details`, `markers`, `annotations`).
- **Tối ưu đọc một lần**: `MockMallRepository.getAllFloorMaps` nạp và parse JSON một lần duy nhất rồi lưu vào `cachedFloors`, đồng thời `Booth` tự tính sẵn `boundingBox` (`RectF`) và `labelPoint` ngay khi khởi tạo.

## Công thức chuyển đổi tọa độ

Hệ quy chiếu gồm tọa độ màn hình (`Screen`), tọa độ thế giới (`World`), tọa độ cục bộ của từng tầng (`Local`).

- **Xếp chồng các tầng theo chiều dọc**: trong `MallMapView.setFloors`, mỗi tầng thứ `i` (xếp từ `L8` ở trên xuống `B2` ở dưới) có gốc đặt tại `(originX, originY)` nên tọa độ thế giới của một điểm cục bộ `(lx, ly)` trên tầng đó là:
  - `worldX = block.originX + lx`
  - `worldY = block.originY + ly`
- **Biến đổi thuận (`World -> Screen`)** với tỷ lệ thu phóng `scale` và độ dịch `(offsetX, offsetY)`:
  - `screenX = worldX * scale + offsetX`
  - `screenY = worldY * scale + offsetY`
- **Biến đổi nghịch (`Screen -> World`)** dùng cho hit-testing và xác định tầng ở giữa màn hình:
  - `worldX = (screenX - offsetX) / scale`
  - `worldY = (screenY - offsetY) / scale`
- **Thu phóng dựa trên tâm điểm `(focusX, focusY)`** trong `MapViewport.zoomBy`:
  - Khi phát hiện thao tác pinch của người dùng, đầu tiên phải tính tâm điểm của 2 ngón tay: `worldFocusX = (focusX - offsetX) / scale`, `worldFocusY = (focusY - offsetY) / scale`.
  - Cập nhật `newScale = (scale * scaleFactor).coerceIn(minScale, maxScale)` (với `minScale` và `maxScale` không đổi theo hướng xoay màn hình).
  - Tính lại độ offset để tâm điểm đó vẫn nằm đúng tại `(focusX, focusY)` sau khi đổi scale: `offsetX = focusX - worldFocusX * newScale`, `offsetY = focusY - worldFocusY * newScale`.
- **Giới hạn kéo (Pan Bounds)**: khi kéo vượt ra khỏi biên `[minOffset, maxOffset]` thì sẽ áp dụng `applyElasticDelta` để kiềm hãm di chuyển theo hàm bậc hai và dùng `snapBackToBounds` để tự động trượt về vùng hợp lệ.

## Phương pháp Hit-testing

Quá trình nhận diện chạm trong `MallMapView.onTouchEvent` và `Booth.contains` thực hiện theo 4 bước:

1. **Phân biệt chạm (Tap) và kéo (Pan/Zoom)**: chỉ xét là thao tác chọn khi khoảng cách di chuyển giữa `ACTION_DOWN` và `ACTION_UP` nhỏ hơn `scaledTouchSlop` và không có nhiều cử chỉ chạm cùng lúc diễn ra.
2. **Quy đổi tọa độ và lọc theo khối tầng**: đổi điểm chạm trên màn hình `(event.x, event.y)` sang tọa độ thế giới `(worldX, worldY)`, chỉ duyệt tầng nào (`FloorRenderBlock`) có chứa điểm `(worldX, worldY)`, sau đó quy đổi về tọa độ cục bộ `(localX, localY)` trong tầng đó.
3. **Kiểm tra hai lượt theo thứ tự ngược (`reversed()`)**: bỏ qua các gian hàng đang bị làm mờ bởi bộ lọc, ưu tiên các gian hàng nằm bên trên:
   - Lượt 1 kiểm tra chính xác hoàn toàn (`edgeTolerance = 0f`).
   - Lượt 2 kiểm tra lại với sai số vượt biên `BORDER_HIT_TOLERANCE = 3f`.
4. **Kiểm tra đa giác (`Booth.contains`)**: lọc nhanh qua các `boundingBox` là hình chữ nhật (`RectF`) để tăng tốc, sau đó tính khoảng cách ngắn nhất tới từng cạnh (`distanceToSegmentSquared`) và nếu đủ gần một cạnh thì coi như trỏ trúng gian hàng tương ứng. Cuối cùng, dùng thuật toán **Ray Casting** để biết có đang nằm trong hitbox đa giác của một gian hàng bất kỳ.

## Quản lý trạng thái

- **Tập trung trạng thái trong `MallMapViewModel`**: `activeFloor`, `selectedBoothId`, `searchQuery`, `filterCriteria`, `favoriteBoothIds`, `routeBoothIds`, trạng thái mở rộng của các tính năng (`isLegendExpanded`, `isSheetExpanded`, `isRoutePlannerExpanded`) và vị trí camera (`savedCameraWorldX`, `savedCameraWorldY`, `savedCameraScale`) đều nằm trong `ViewModel`, tách biệt hoàn toàn với `MallMapView` và các controller giao diện.
- **Đồng bộ hai chiều**:
  - Thao tác chọn/bỏ chọn trên `Canvas` cập nhật ngay `BoothSheetController`, thẻ nổi bật trong `RoutePlannerController` và đường viền/halo trên `Canvas`.
  - Bấm chọn điểm trong kết quả tìm kiếm hoặc trên thanh `RoutePlanner` tự chuyển tầng, focus tới gian hàng và mở trang chi tiết gian hàng.
  - Bấm Yêu thích, thêm/xóa điểm đến hoặc kéo thả đổi thứ tự lộ trình sẽ cập nhật tức thì ngôi sao vàng hoặc ký hiệu điểm đến đánh số trực tiếp trên `Canvas` (thay thế nhãn ID của gian hàng đó) và giữ nguyên tính nhất quán khi lọc.
- **Giữ nguyên trạng thái và bố cục khi xoay màn hình**: `onSaveInstanceState` lưu tọa độ tâm thế giới và `scale` tuyệt đối vào `ViewModel` để xoay dọc/ngang không bị nhảy zoom hay mất điểm nhìn, đồng thời giao diện tự chuyển sang bố cục giao diện tương ứng (ví dụ khi xoay ngang thì BoothSheet sẽ nằm bên trái màn hình).

## Tối ưu hiệu năng

- **Không cấp phát lại đối tượng đồ họa trong `onDraw()`**: toàn bộ `Paint`, `Path` đa giác tầng, `Path` từng gian hàng, `Path` hình ngôi sao/ghim vị trí, `RectF` khung tầng đều được dựng một lần khi nạp tầng.
- **Cắt vùng hiển thị theo màn hình (Viewport Culling)**: `onDraw()` tính vùng từ `visibleTopWorldY` đến `visibleBottomWorldY` và bỏ qua toàn bộ các tầng nằm ngoài màn hình.
- **Tính sẵn kích thước chữ và ẩn chữ theo mức zoom (Zoom LOD)**: `computeSafeLabelSize` dùng tìm kiếm nhị phân theo cả chiều ngang và xoay dọc `-90°` để tìm cỡ chữ an toàn một lần lúc khởi tạo, trong `onDraw()` các nhãn có kích thước hiển thị thực tế nhỏ hơn `4.0dp` sẽ ẩn hoàn toàn và mờ dần trong khoảng `4.0dp` đến `5.5dp`.
- **Chỉ vẽ lại khi cần (`invalidate()` theo sự kiện)**: `MallMapView` không chạy vòng lặp vẽ liên tục, chỉ vẽ lại khi đang Pan, Zoom, chạy animation camera hoặc đổi lựa chọn/bộ lọc/yêu thích/lộ trình.
- **Ẩn nhãn ID gian hàng nếu quá nhỏ**: Khi zoom out, nếu kích cỡ nhãn ID giảm xuống dưới ngưỡng nhất định sẽ fade dần và sau đó biến mất hoàn toàn, giảm tải cho hệ thống.

---

## Nhật ký sử dụng AI

### 1. Khởi tạo giao diện Canvas hỗ trợ Pan và Pinch-to-Zoom cơ bản

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > Tôi đang muốn làm một ứng dụng khám phá trung tâm thương mại cho đề bài sau
  > Giờ tôi muốn bạn bắt đầu code trước 1 cái giao diện trên điện thoại mà có thể kéo thả zoom thoải mái trên một canva trống
  > Tạm thời thì đặt một vài cái gian hàng trống vào để làm mốc
- **Phạm vi chỉnh sửa**:
  - Tạo mới: `Booth.kt`, `MockMallRepository.kt`, `MapViewport.kt`, `MallMapView.kt`
  - Chỉnh sửa: `MainActivity.kt`, `activity_main.xml`
- **Kiểm tra**:
  - Rà soát và chú thích lại để mã nguồn sạch và dễ nắm logic.
  - Chạy biên dịch thành công và kiểm tra trực tiếp thao tác kéo, zoom trên điện thoại.

### 2. Thiết kế mô hình dữ liệu gian hàng (Booth)

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > Tôi cần bạn thiết kế một class để lưu lại gian hàng, gồm tên, tầng, sơ đồ bound, giới thiệu, và những thứ khác mà bạn nghĩ là cần thiết trong phạm vi đồ án này.
  > Sau đó vào trang chủ của GigaMall Thủ Đức lấy data public và đánh giá đề xuất class như này là hợp lý chưa, có bao nhiêu trường thật sự cần thiết?
- **Phạm vi chỉnh sửa**:
  - Tạo mới: `BoothColors.kt`
  - Chỉnh sửa: `Booth.kt`, `MockMallRepository.kt`, `MallMapView.kt`, `MainActivity.kt`
- **Kiểm tra**:
  - Rà soát và tinh chỉnh cấu trúc dữ liệu: chuyển `floor` và `zone` sang `enum class`, tách bảng màu hiển thị sang `BoothColors.kt`, thêm `isInteractiveStore` để phân biệt tiện ích (thang máy, WC,...) với các gian hàng có thể tương tác.
  - Chạy thử thành công và kiểm tra hiển thị đa giác bằng các `Path` mẫu dựng sẵn trên `Canvas`.

### 3. Xếp chồng toàn bộ các tầng theo chiều dọc trên cùng một Canvas

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > Đề yêu cầu phải có 150+ nút ở 1 thời điểm, nên không chia hiển thị từng tầng được
  > Tôi có 1 ý này, bạn xếp chồng tất cả các floor theo chiều dọc trong 1 canvas đi
  > Mỗi khi chuyển tầng thì nó sẽ thay đổi tung độ đúng 1 khoảng bằng floor offset để cảm giác như lên tầng tiếp theo
  > Bound của canva vẫn như cũ, riêng chiều rộng sẽ chọn của tầng to nhất
- **Phạm vi chỉnh sửa**:
  - Chỉnh sửa: `Booth.kt`, `MockMallRepository.kt`, `MapViewport.kt`, `MallMapView.kt`, `MainActivity.kt`
- **Kiểm tra**:
  - Chốt thứ tự xếp tầng từ `L7` (trên cùng) xuống `B1` (dưới cùng), cho phép kéo dọc tự do và sẽ đồng bộ với tên tầng và nhãn của `Spinner`, thay hiệu ứng fade bằng trượt dọc mượt giữ nguyên mức zoom và vị trí ngang `X`.
  - Bổ sung cắt vùng hiển thị (chỉ vẽ các tầng đang nằm trên màn hình) và xử lý khoảng trống cho tiêu đề tầng trên cùng.
  - Biên dịch thành công bằng `./gradlew assembleDebug` và kiểm tra thao tác kéo dọc, bấm nút chuyển tầng và hit-testing trên từng tầng.

### 4. Trích xuất dữ liệu mặt bằng và gian hàng từ các file SVG của GigaMall

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > Trích hết data từ các svg công khai tôi tải về từ sơ đồ tầng GigaMall ở trong gigamap/. Bạn hãy bóc tách ra hình dạng và tên (nhớ là hình dạng thôi, màu sắc tôi sẽ điều chỉnh sau) cho tất cả các cửa hàng
  > Nhớ kèm thêm thông tin chi tiết theo class Booth mà tôi để kèm (nếu thiếu gì cứ lên trang chủ của họ mà tra cứu)
  > Các ký hiệu đặc biệt như thang máy, thang thoát hiểm không cần lấy cả logo đâu, trích hình chữ nhật của khu vực đó là đủ.
- **Phạm vi chỉnh sửa**:
  - Tạo mới: `app/src/main/assets/mall_floors.json`
  - Chỉnh sửa: `Booth.kt`, `MockMallRepository.kt`, `MallMapView.kt`, `MainActivity.kt`
- **Kiểm tra**:
  - Dọn dẹp script trích xuất do AI sinh tạm sau khi xuất JSON. 
  - Biên dịch và chạy thử thành công.
  - Đối chiếu và kiểm tra đủ 10 tầng (`B2` đến `L8`) và xem qua các gian hàng, tiện ích để xác nhận là y hệt với sơ đồ tầng trên trang chủ của GigaMall.

### 5. Đề xuất và triển khai lại giao diện người dùng

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > $huashu-design đề xuất lại cho tôi UI mới cho ứng dụng đi, bảng màu bạn có thể tham khảo của logo GigaMall. Vẫn giữ nguyên các tính năng chính gồm:
  > - Chuyển tầng
  > - Bảng legend
  > - Tầng mình đang ở
  > - Bảng thông tin chi tiết nơi đang chọn
  > - Thang tìm kiếm ở trên (có nút filter và avatar người dùng, tạm thời chưa làm gì hết)
- **Phạm vi chỉnh sửa**:
  - Tạo mới: `ic_gigamall_mark.xml`, `ic_search.xml`, `ic_sliders_horizontal.xml`, `ic_user.xml`, `ic_info.xml`, `bg_brand_canopy.xml`, `bg_floor_badge_canopy.xml`, `bg_filter_pill.xml`, `bg_avatar_gradient.xml`, `bg_floor_pill_active.xml`, `bg_floor_pill_inactive.xml`, `bg_sheet_handle.xml`
  - Chỉnh sửa: `colors.xml`, `themes.xml`, `values-night/themes.xml`, `strings.xml`, `activity_main.xml`, `item_legend_entry.xml`, `MainActivity.kt`
  - Dọn dẹp: xóa `item_floor_spinner.xml` không còn sử dụng và thư mục bản mẫu thiết kế tạm
- **Kiểm tra**:
  - Người dùng chọn phương án thứ 3 mà `huashu-design` đề xuất, giữ nguyên hoàn toàn phần vẽ `Canvas` của bản đồ, căn chỉnh lại lề cho thanh trạng thái, thanh tìm kiếm, bảng chú thích, thanh chọn tầng ở đáy và Bottom Sheet chứa thông tin gian hàng.
  - Biên dịch và chạy thử thành công.

### 6. Thiết lập lộ trình tham quan (Route Planner)

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > OK tiếp theo là tới tính năng thiết lập lộ trình, nó sẽ xuất hiện sau khi người dùng thêm điểm đến đầu tiên vào lộ trình.
  > Thanh thu gọn của nó sẽ nằm ở trên thanh định hướng các tầng với cơ chế tương tự, chỉ khác là nó sẽ hiện theo ID của các điểm đến trong lộ trình, và sẽ có mũi tên ở giữa từng điểm đến để cho thấy thứ tự. Bấm vào 1 điểm đến sẽ dịch chuyển đến và chọn gian hàng đó
  > Nó sẽ có 1 nút "mở rộng", bấm vào sẽ cho ta thấy nhiều dòng, mỗi dòng là 1 điểm đến, ta có 1 nút "lên xuống" mà người dùng kéo thả để thay đổi thứ tự trong lộ trình. Và sẽ có nút "thùng rác" để xóa điểm đến khỏi lộ trình hiện tại.
- **Phạm vi chỉnh sửa**:
  - Tạo mới: `RoutePlannerController.kt`, `item_route_stop.xml`, `bg_btn_route.xml`, `bg_trash_pill.xml`, `ic_arrow_right.xml`, `ic_arrow_up_down.xml`, `ic_trash.xml`
  - Chỉnh sửa: `MallMapViewModel.kt`, `BoothSheetController.kt`, `FloorDockController.kt`, `MainActivity.kt`, `activity_main.xml`, `dialog_filter.xml`, `strings.xml`
- **Kiểm tra**:
  - Kiểm tra lại thao tác thêm điểm đến, bấm mã gian hàng trên thanh thu gọn để bản đồ nhảy đến đúng vị trí, mở rộng danh sách, kéo thả đổi thứ tự và xóa điểm đến.
