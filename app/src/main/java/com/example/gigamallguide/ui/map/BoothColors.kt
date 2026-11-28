package com.example.gigamallguide.ui.map

import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.BoothCategory
import com.example.gigamallguide.model.BoothStatus

// UI-layer color palette mapped from booth categories and status (keeps model UI-agnostic).
data class BoothPalette(
    val fill: Int,
    val stroke: Int
)

object BoothColors {
    private val fashion = BoothPalette(0xFFFCE7F3.toInt(), 0xFFDB2777.toInt())
    private val food = BoothPalette(0xFFFED7AA.toInt(), 0xFFEA580C.toInt())
    private val supermarket = BoothPalette(0xFFDCFCE7.toInt(), 0xFF16A34A.toInt())
    private val tech = BoothPalette(0xFFDBEAFE.toInt(), 0xFF2563EB.toInt())
    private val entertainment = BoothPalette(0xFFF3E8FF.toInt(), 0xFF9333EA.toInt())
    private val utility = BoothPalette(0xFFFEF9C3.toInt(), 0xFFCA8A04.toInt())

    val comingSoon = BoothPalette(0xFFE5E7EB.toInt(), 0xFF9CA3AF.toInt())
    val maintenance = BoothPalette(0xFFFEE2E2.toInt(), 0xFFDC2626.toInt())

    val selectedFillColor = 0xFFEFF6FF.toInt()
    val selectedBorderColor = 0xFF1D4ED8.toInt()
    val favoriteBadgeColor = 0xFFF59E0B.toInt()
    val routeBadgeColor = 0xFF812F8A.toInt()

    val exitBadgeColor = 0xFFDC2626.toInt()
    val toiletBadgeColor = 0xFF2563EB.toInt()
    val elevatorBadgeColor = 0xFF334155.toInt()
    val escalatorBadgeColor = 0xFF059669.toInt()

    fun paletteOf(category: BoothCategory): BoothPalette = when (category) {
        BoothCategory.FASHION -> fashion
        BoothCategory.FOOD -> food
        BoothCategory.SUPERMARKET -> supermarket
        BoothCategory.TECH -> tech
        BoothCategory.ENTERTAINMENT -> entertainment
        BoothCategory.UTILITY -> utility
    }

    // Use distinct neutral/red palettes for coming-soon and maintenance booths regardless of category.
    fun paletteOf(booth: Booth): BoothPalette = when (booth.status) {
        BoothStatus.COMING_SOON -> comingSoon
        BoothStatus.MAINTENANCE -> maintenance
        BoothStatus.OPEN -> paletteOf(booth.category)
    }
}
