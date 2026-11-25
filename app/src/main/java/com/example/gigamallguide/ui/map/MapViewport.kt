package com.example.gigamallguide.ui.map

import kotlin.math.abs

// Handles world <-> screen transforms, elastic pan bounds, and focal-point zoom.
class MapViewport(
    val worldWidth: Float,
    val worldHeight: Float
) {
    var viewWidth: Float = 0f
        private set
    var viewHeight: Float = 0f
        private set

    var scale: Float = 1f
        private set
    var offsetX: Float = 0f
        private set
    var offsetY: Float = 0f
        private set

    var minScale: Float = 0.3f
        private set
    var maxScale: Float = 5f
        private set

    var isInitialized: Boolean = false
        private set

    private var fitPaddingPx: Float = 0f

    // Fit the whole map on screen on first layout.
    fun onViewSizeChanged(width: Float, height: Float, paddingPx: Float) {
        if (width <= 0f || height <= 0f) return
        viewWidth = width
        viewHeight = height
        fitPaddingPx = paddingPx

        val usableW = (width - paddingPx * 2f).coerceAtLeast(1f)
        val usableH = (height - paddingPx * 2f).coerceAtLeast(1f)
        val fitScale = minOf(usableW / worldWidth, usableH / worldHeight)

        minScale = fitScale * 0.7f
        maxScale = fitScale * 6.0f

        if (!isInitialized) {
            scale = fitScale
            offsetX = (viewWidth - worldWidth * scale) / 2f
            offsetY = (viewHeight - worldHeight * scale) / 2f
            isInitialized = true
        } else {
            scale = scale.coerceIn(minScale, maxScale)
            offsetX = clampedOffsetX()
            offsetY = clampedOffsetY()
        }
    }

    fun panBy(dx: Float, dy: Float) {
        offsetX = applyElasticDelta(offsetX, dx, minOffsetX(), maxOffsetX(), viewWidth)
        offsetY = applyElasticDelta(offsetY, dy, minOffsetY(), maxOffsetY(), viewHeight)
    }

    // Zoom around (focusX, focusY) while keeping the world point beneath it fixed.
    fun zoomBy(scaleFactor: Float, focusX: Float, focusY: Float) {
        if (scale <= 0f || scaleFactor <= 0f) return

        val worldFocusX = screenToWorldX(focusX)
        val worldFocusY = screenToWorldY(focusY)

        scale = (scale * scaleFactor).coerceIn(minScale, maxScale)

        val maxOverX = viewWidth * MAX_OVERSCROLL_RATIO
        val maxOverY = viewHeight * MAX_OVERSCROLL_RATIO
        offsetX = (focusX - worldFocusX * scale).coerceIn(minOffsetX() - maxOverX, maxOffsetX() + maxOverX)
        offsetY = (focusY - worldFocusY * scale).coerceIn(minOffsetY() - maxOverY, maxOffsetY() + maxOverY)
    }

    fun setOffset(x: Float, y: Float) {
        offsetX = x
        offsetY = y
    }

    fun clampedOffsetX(): Float = offsetX.coerceIn(minOffsetX(), maxOffsetX())
    fun clampedOffsetY(): Float = offsetY.coerceIn(minOffsetY(), maxOffsetY())

    private fun minOffsetX(): Float {
        val scaledW = worldWidth * scale
        return if (scaledW <= viewWidth - fitPaddingPx * 2f) {
            (viewWidth - scaledW) / 2f
        } else {
            viewWidth - fitPaddingPx - scaledW
        }
    }

    private fun maxOffsetX(): Float {
        val scaledW = worldWidth * scale
        return if (scaledW <= viewWidth - fitPaddingPx * 2f) {
            (viewWidth - scaledW) / 2f
        } else {
            fitPaddingPx
        }
    }

    private fun minOffsetY(): Float {
        val scaledH = worldHeight * scale
        return if (scaledH <= viewHeight - fitPaddingPx * 2f) {
            (viewHeight - scaledH) / 2f
        } else {
            viewHeight - fitPaddingPx - scaledH
        }
    }

    private fun maxOffsetY(): Float {
        val scaledH = worldHeight * scale
        return if (scaledH <= viewHeight - fitPaddingPx * 2f) {
            (viewHeight - scaledH) / 2f
        } else {
            fitPaddingPx
        }
    }

    // Slow down drag speed progressively when pulling beyond the border.
    private fun applyElasticDelta(
        current: Float,
        delta: Float,
        min: Float,
        max: Float,
        viewSize: Float
    ): Float {
        val maxOverscroll = (viewSize * MAX_OVERSCROLL_RATIO).coerceAtLeast(1f)
        val rawNext = current + delta
        if (rawNext in min..max) return rawNext

        val clampedCurrent = current.coerceIn(min, max)
        val overscroll = current - clampedCurrent
        val pullingBack = (overscroll > 0f && delta < 0f) || (overscroll < 0f && delta > 0f)
        if (pullingBack) {
            return rawNext.coerceIn(min - maxOverscroll, max + maxOverscroll)
        }

        val border = if (delta > 0f) max else min
        val insidePart = if (current in min..max) border - current else 0f
        val outsideDelta = delta - insidePart

        val currentOverscroll = if (current in min..max) 0f else abs(overscroll)
        val remaining = (1f - currentOverscroll / maxOverscroll).coerceIn(0f, 1f)
        val dampedDelta = outsideDelta * ELASTIC_DAMPING * remaining * remaining

        return (current + insidePart + dampedDelta).coerceIn(min - maxOverscroll, max + maxOverscroll)
    }

    fun screenToWorldX(screenX: Float): Float = (screenX - offsetX) / scale
    fun screenToWorldY(screenY: Float): Float = (screenY - offsetY) / scale

    fun worldToScreenX(worldX: Float): Float = worldX * scale + offsetX
    fun worldToScreenY(worldY: Float): Float = worldY * scale + offsetY

    companion object {
        private const val MAX_OVERSCROLL_RATIO = 0.30f
        private const val ELASTIC_DAMPING = 0.6f
    }
}
