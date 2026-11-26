package com.example.gigamallguide.ui.map

import com.example.gigamallguide.model.BoothCategory

// UI-layer color palette mapped from booth categories (keeps model UI-agnostic).
data class BoothPalette(
    val fill: Int,
    val stroke: Int
)

object BoothColors {
    private val fashion = BoothPalette(0xFFE3F2FD.toInt(), 0xFF1E88E5.toInt())
    private val food = BoothPalette(0xFFFFF3E0.toInt(), 0xFFFB8C00.toInt())
    private val tech = BoothPalette(0xFFE8F5E9.toInt(), 0xFF43A047.toInt())
    private val entertainment = BoothPalette(0xFFF3E5F5.toInt(), 0xFF8E24AA.toInt())
    private val beauty = BoothPalette(0xFFFCE4EC.toInt(), 0xFFD81B60.toInt())
    private val supermarket = BoothPalette(0xFFE0F7FA.toInt(), 0xFF00ACC1.toInt())
    private val utility = BoothPalette(0xFFF1F5F9.toInt(), 0xFF64748B.toInt())

    fun paletteOf(category: BoothCategory): BoothPalette = when (category) {
        BoothCategory.FASHION -> fashion
        BoothCategory.FOOD -> food
        BoothCategory.TECH -> tech
        BoothCategory.ENTERTAINMENT -> entertainment
        BoothCategory.BEAUTY -> beauty
        BoothCategory.SUPERMARKET -> supermarket
        BoothCategory.UTILITY -> utility
    }
}
