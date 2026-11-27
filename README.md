# GigaMall Guide

**GigaMall Guide** là ứng dụng bản đồ tương tác cho trung tâm thương mại GigaMall (Thủ Đức, TP.HCM), được xây dựng cho bài thi giữa kỳ học phần **Phát triển phần mềm cho thiết bị di động**.

Ứng dụng hướng tới việc hỗ trợ xem mặt bằng, tìm kiếm và định vị các cửa hàng trên từng tầng của trung tâm bằng dữ liệu giả lập (Mock Data) tham khảo từ thông tin công khai. Toàn bộ sơ đồ được tự vẽ trên một bề mặt `Canvas` duy nhất thay vì dùng nhiều `View` riêng lẻ.

## Môi trường và công nghệ

- **Nền tảng**: Android (Kotlin, XML Layout, Custom View `Canvas`)
- **SDK**: `minSdk = 34`, `compileSdk = 37`, `targetSdk = 37`
- **Build tool**: Gradle Kotlin DSL (AGP 9.4.1)

## Hướng dẫn chạy

1. Clone repository về máy và mở bằng **Android Studio**.
2. Chờ Gradle đồng bộ (Sync) hoàn tất.
3. Chạy ứng dụng trên thiết bị Android (API 34 trở lên) hoặc Android Emulator, hoặc build bản debug bằng lệnh:
   ```bash
   ./gradlew assembleDebug
   ```
4. Thao tác trên Emulator: kéo chuột trái để di chuyển sơ đồ (Pan), giữ phím `Ctrl` và kéo chuột để giả lập chụm/mở 2 ngón tay (Pinch-to-Zoom).

## Cấu trúc dự án

```text
app/src/main/java/com/example/gigamallguide/
├── MainActivity.kt               # Màn hình chính
├── model/
│   └── Booth.kt                  # Dữ liệu gian hàng
├── data/
│   └── MockMallRepository.kt     # Dữ liệu giả lập mặt bằng và gian hàng
└── ui/
    └── map/
        ├── MapViewport.kt        # Xử lý tỷ lệ zoom, offset và giới hạn kéo
        └── MallMapView.kt        # Custom View vẽ sơ đồ trên Canvas và nhận cảm ứng
```

## DISCLAIMER

- Đây là dự án học tập phi thương mại được thực hiện cho bài thi giữa kỳ môn **Phát triển phần mềm cho thiết bị di động**, không liên kết, không được tài trợ và không đại diện chính thức cho Trung tâm Thương mại GigaMall Thủ Đức hay bất kỳ thương hiệu nào xuất hiện trong ứng dụng.
- Mọi tên thương hiệu, logo, bảng màu nhận diện, sơ đồ mặt bằng tham khảo và tên gian hàng đều thuộc quyền sở hữu trí tuệ của chủ sở hữu tương ứng, chỉ được sử dụng cho mục đích học thuật và minh họa kỹ thuật.
- Thông tin gian hàng (giờ mở cửa, mô tả, trạng thái hoạt động) là dữ liệu giả lập (Mock Data) tham khảo từ nguồn công khai và có thể không phản ánh chính xác tình trạng thực tế.
- Nếu chủ sở hữu bản quyền có yêu cầu gỡ bỏ bất kỳ nội dung hoặc tài sản nào, tác giả sẽ lập tức tiếp nhận và xóa bỏ.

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
  - Rà soát và tinh chỉnh cấu trúc dữ liệu: chuyển `floor` và `zone` sang `enum class`, tách bảng màu hiển thị sang `BoothColors.kt`, thêm `isInteractiveStore` để phân biệt tiện ích và `keywords` phục vụ tìm kiếm.
  - Biên dịch thành công bằng `./gradlew assembleDebug` và kiểm tra hiển thị đa giác bằng `Path` dựng sẵn trên `Canvas`.

### 3. Xếp chồng toàn bộ các tầng theo chiều dọc trên cùng một Canvas

- **Công cụ**: Google Antigravity
- **Nội dung prompt**:
  > Đề yêu cầu phải có 150+ nút ở 1 thời điểm, nên không chia hiện từng tầng được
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
  - Đối chiếu và bổ sung đủ 10 tầng (`B2` đến `L8`), trích xuất thành công 361 đối tượng (230 gian hàng và 131 tiện ích/văn phòng), xử lý 6 gian hàng thiếu màu nền trong SVG gốc và gom các ký hiệu tiện ích về hình chữ nhật gọn.
  - Xóa toàn bộ script trích xuất tạm sau khi xuất JSON và biên dịch thành công bằng `./gradlew assembleDebug`.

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
  - Chọn phương án mái vòm chuyển sắc tím hồng của GigaMall, giữ nguyên hoàn toàn phần vẽ `Canvas` của bản đồ, căn chỉnh lại lề edge-to-edge cho thanh trạng thái, thanh tìm kiếm, bảng chú thích, thanh chọn tầng dạng viên thuốc ở đáy và Bottom Sheet 3 ô thông tin.
  - Biên dịch thành công bằng `./gradlew assembleDebug` không lỗi và không cảnh báo.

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
  - Hiển thị thanh lộ trình thu gọn phía trên thanh chọn tầng ngay khi thêm điểm đến đầu tiên, nối mã gian hàng theo thứ tự bằng mũi tên và hỗ trợ bấm chọn để dịch chuyển bản đồ đến gian hàng.
  - Hỗ trợ mở rộng danh sách nhiều dòng, kéo thả nút lên xuống bằng `ItemTouchHelper` để đổi thứ tự, xóa điểm đến bằng nút thùng rác và đổi tên module thống nhất sang `RoutePlanner`.
  - Biên dịch thành công bằng `./gradlew assembleDebug` không lỗi và không cảnh báo.
