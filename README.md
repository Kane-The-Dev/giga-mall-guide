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
