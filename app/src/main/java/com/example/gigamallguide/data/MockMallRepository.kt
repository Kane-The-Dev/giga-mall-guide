package com.example.gigamallguide.data

import android.graphics.RectF
import com.example.gigamallguide.model.Booth

// Temporary square booths used as landmarks for testing pan and zoom.
object MockMallRepository {

    const val WORLD_WIDTH = 2000f
    const val WORLD_HEIGHT = 1400f

    val FLOORS = listOf("B1", "L1", "L2", "L3", "L4", "L5", "L6", "L7")
    const val DEFAULT_FLOOR_INDEX = 1

    private const val SQUARE_SIZE = 200f

    fun getPlaceholderBooths(floor: String = FLOORS[DEFAULT_FLOOR_INDEX]): List<Booth> {
        return listOf(
            squareBooth("${floor}_1", "G-01", 150f, 150f),
            squareBooth("${floor}_2", "G-02", 1650f, 150f),
            squareBooth("${floor}_3", "G-03", 700f, 450f),
            squareBooth("${floor}_4", "G-04", 1100f, 450f),
            squareBooth("${floor}_5", "G-05", 700f, 750f),
            squareBooth("${floor}_6", "G-06", 1100f, 750f),
            squareBooth("${floor}_7", "G-07", 150f, 1050f),
            squareBooth("${floor}_8", "G-08", 1650f, 1050f)
        )
    }

    private fun squareBooth(id: String, label: String, left: Float, top: Float): Booth {
        return Booth(
            id = id,
            label = label,
            bounds = RectF(left, top, left + SQUARE_SIZE, top + SQUARE_SIZE)
        )
    }
}
