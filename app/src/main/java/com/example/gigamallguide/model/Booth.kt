package com.example.gigamallguide.model

import android.graphics.RectF

// Immutable 2D point in world coordinates.
data class MapPoint(
    val x: Float,
    val y: Float
)

// Fixed floor definitions matching GigaMall levels (B2 to L8).
enum class MallFloor(val code: String, val title: String) {
    B2("B2", "Tầng hầm B2"),
    B1("B1", "Tầng hầm B1"),
    L1("L1", "Tầng 1"),
    L2("L2", "Tầng 2"),
    L3("L3", "Tầng 3"),
    L4("L4", "Tầng 4"),
    L5("L5", "Tầng 5"),
    L6("L6", "Tầng 6"),
    L7("L7", "Tầng 7"),
    L8("L8", "Tầng 8")
}

// Physical zones on each floor map.
enum class FloorZone(val code: String, val title: String) {
    ZONE_A("Khu A", "Khu A"),
    ZONE_B("Khu B", "Khu B"),
    ZONE_C("Khu C", "Khu C"),
    ZONE_D("Khu D", "Khu D"),
    ATRIUM("Sảnh", "Sảnh trung tâm")
}

// Store category used for filtering, grouping, and UI styling.
enum class BoothCategory(val displayName: String) {
    FASHION("Thời trang & Mỹ phẩm"),
    FOOD("Ẩm thực"),
    SUPERMARKET("Siêu thị"),
    TECH("Công nghệ"),
    ENTERTAINMENT("Giải trí"),
    UTILITY("Khu vực khác")
}

// Operational status of a booth (interactive states live in ViewModel).
enum class BoothStatus(val displayName: String) {
    OPEN("Đang mở cửa"),
    COMING_SOON("Sắp khai trương"),
    MAINTENANCE("Đang bảo trì")
}

// Floor container holding its dimensions, outline, architecture layers, and booths in local coordinates.
data class FloorMap(
    val floor: MallFloor,
    val width: Float,
    val height: Float,
    val outline: List<MapPoint> = emptyList(),
    val architecture: FloorArchitecture = FloorArchitecture(),
    val booths: List<Booth>
)

// Data model for a single booth or landmark on the mall map.
data class Booth(
    val id: String,
    val code: String,
    val name: String,
    val floor: MallFloor,
    val zone: FloorZone,
    val category: BoothCategory,
    val status: BoothStatus = BoothStatus.OPEN,
    val isInteractiveStore: Boolean = category != BoothCategory.UTILITY,
    val description: String,
    val openingHours: String = "09:30 - 22:00",
    val keywords: List<String> = emptyList(),
    val polygon: List<MapPoint>,
    val labelAnchor: MapPoint? = null
) {
    init {
        require(polygon.size >= 3) { "Booth polygon must have at least 3 points." }
    }

    // Precomputed once to avoid recalculation in onDraw() and hit-testing.
    val boundingBox: RectF = computeBoundingBox(polygon)
    val labelPoint: MapPoint = labelAnchor ?: MapPoint(boundingBox.centerX(), boundingBox.centerY())

    // Bounding-box quick check followed by edge distance check and ray casting.
    fun contains(x: Float, y: Float, edgeTolerance: Float = 0f): Boolean {
        if (x < boundingBox.left - edgeTolerance || x > boundingBox.right + edgeTolerance ||
            y < boundingBox.top - edgeTolerance || y > boundingBox.bottom + edgeTolerance
        ) {
            return false
        }

        val tol = edgeTolerance.coerceAtLeast(0.01f)
        val tolSq = tol * tol
        var inside = false
        var j = polygon.lastIndex

        for (i in polygon.indices) {
            val pi = polygon[i]
            val pj = polygon[j]
            if (distanceToSegmentSquared(x, y, pi.x, pi.y, pj.x, pj.y) <= tolSq) {
                return true
            }
            val crossesY = (pi.y > y) != (pj.y > y)
            if (crossesY && x < (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    companion object {
        // Squared shortest distance from point (px, py) to segment (ax, ay)-(bx, by).
        private fun distanceToSegmentSquared(
            px: Float,
            py: Float,
            ax: Float,
            ay: Float,
            bx: Float,
            by: Float
        ): Float {
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            if (lenSq == 0f) {
                val ex = px - ax
                val ey = py - ay
                return ex * ex + ey * ey
            }
            val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
            val projX = ax + t * dx
            val projY = ay + t * dy
            val ex = px - projX
            val ey = py - projY
            return ex * ex + ey * ey
        }

        private fun computeBoundingBox(points: List<MapPoint>): RectF {
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY

            for (i in points.indices) {
                val p = points[i]
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }
            return RectF(minX, minY, maxX, maxY)
        }
    }
}
