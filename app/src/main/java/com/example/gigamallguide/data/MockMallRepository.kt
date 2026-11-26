package com.example.gigamallguide.data

import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothCategory
import com.example.gigamallguide.model.BoothStatus
import com.example.gigamallguide.model.FloorMap
import com.example.gigamallguide.model.FloorZone
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.model.MapPoint

// Shared mock booths reused across all floors for testing map rendering and details UI.
object MockMallRepository {

    const val DEFAULT_FLOOR_WIDTH = 2000f
    const val DEFAULT_FLOOR_HEIGHT = 1400f

    fun getAllFloorMaps(): List<FloorMap> {
        return MallFloor.entries.map { floor ->
            FloorMap(
                floor = floor,
                width = DEFAULT_FLOOR_WIDTH,
                height = DEFAULT_FLOOR_HEIGHT,
                booths = getPlaceholderBooths(floor)
            )
        }
    }

    fun getPlaceholderBooths(floor: MallFloor = MallFloor.L1): List<Booth> {
        return listOf(
            Booth(
                id = "${floor.code}_F01",
                code = "F-01",
                name = "Uniqlo",
                floor = floor,
                zone = FloorZone.ZONE_A,
                category = BoothCategory.FASHION,
                status = BoothStatus.OPEN,
                description = "Cửa hàng thời trang LifeWear với các dòng trang phục cơ bản cho nam, nữ và trẻ em, không gian mua sắm rộng rãi ở góc Tây Bắc.",
                openingHours = "09:30 - 22:00",
                keywords = listOf("thời trang", "quần áo", "áo thun", "áo khoác"),
                polygon = rectPolygon(160f, 140f, 360f, 220f)
            ),
            Booth(
                id = "${floor.code}_C02",
                code = "C-02",
                name = "Highlands Coffee",
                floor = floor,
                zone = FloorZone.ATRIUM,
                category = BoothCategory.FOOD,
                status = BoothStatus.OPEN,
                description = "Quán cà phê và trà nằm ngay sảnh trung tâm, phục vụ cà phê phin, trà sen vàng, freeze và bánh ngọt với khu ngồi mở.",
                openingHours = "08:00 - 22:30",
                keywords = listOf("cà phê", "trà", "đồ uống", "bánh ngọt"),
                // L-shaped polygon to test concave hit-testing and custom label anchor.
                polygon = listOf(
                    MapPoint(800f, 460f),
                    MapPoint(1020f, 460f),
                    MapPoint(1020f, 680f),
                    MapPoint(1240f, 680f),
                    MapPoint(1240f, 880f),
                    MapPoint(800f, 880f)
                ),
                labelAnchor = MapPoint(910f, 770f)
            ),
            Booth(
                id = "${floor.code}_T03",
                code = "T-03",
                name = "CellphoneS",
                floor = floor,
                zone = FloorZone.ZONE_B,
                category = BoothCategory.TECH,
                status = BoothStatus.OPEN,
                description = "Hệ thống bán lẻ điện thoại, máy tính bảng, laptop và phụ kiện công nghệ chính hãng, có quầy trải nghiệm trực tiếp.",
                openingHours = "09:30 - 22:00",
                keywords = listOf("điện thoại", "laptop", "phụ kiện", "công nghệ"),
                // Chamfered corner polygon (5 vertices).
                polygon = listOf(
                    MapPoint(1420f, 160f),
                    MapPoint(1820f, 160f),
                    MapPoint(1820f, 380f),
                    MapPoint(1480f, 380f),
                    MapPoint(1420f, 320f)
                )
            ),
            Booth(
                id = "${floor.code}_E04",
                code = "E-04",
                name = "CGV Cinemas",
                floor = floor,
                zone = FloorZone.ZONE_C,
                category = BoothCategory.ENTERTAINMENT,
                status = BoothStatus.COMING_SOON,
                description = "Cụm rạp chiếu phim chuẩn quốc tế với phòng chiếu màn hình lớn và sảnh chờ rộng, đang hoàn thiện nâng cấp trước khi mở lại.",
                openingHours = "09:00 - 23:30",
                keywords = listOf("rạp phim", "xem phim", "giải trí", "imax"),
                polygon = rectPolygon(180f, 960f, 440f, 280f)
            ),
            Booth(
                id = "${floor.code}_U05",
                code = "U-05",
                name = "Thang máy & WC Đông",
                floor = floor,
                zone = FloorZone.ZONE_D,
                category = BoothCategory.UTILITY,
                status = BoothStatus.MAINTENANCE,
                description = "Cụm thang máy kết nối các tầng cùng khu nhà vệ sinh công cộng phía Đông Nam, tạm bảo trì định kỳ.",
                openingHours = "08:00 - 22:30",
                polygon = rectPolygon(1560f, 980f, 240f, 240f)
            )
        )
    }

    fun rectPolygon(left: Float, top: Float, width: Float, height: Float): List<MapPoint> {
        return listOf(
            MapPoint(left, top),
            MapPoint(left + width, top),
            MapPoint(left + width, top + height),
            MapPoint(left, top + height)
        )
    }
}
