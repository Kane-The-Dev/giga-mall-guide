package com.example.gigamallguide.model

import android.graphics.RectF

// Booth bounds are stored in world coordinates.
data class Booth(
    val id: String,
    val label: String,
    val bounds: RectF
)
