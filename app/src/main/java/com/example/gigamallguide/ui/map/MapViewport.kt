package com.example.gigamallguide.ui.map

import kotlin.math.abs

// Handles world <-> screen transforms, elastic pan bounds, and focal-point zoom.
class MapViewport(
    worldWidth: Float = 2000f,
    worldHeight: Float = 1400f
) {
    var worldWidth: Float = worldWidth
        private set
    var worldHeight: Float = worldHeight
        private set
    private var referenceFloorHeight: Float = worldHeight
    private var initialFocusWorldY: Float = worldHeight / 2f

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
    var fitScale: Float = 1f
        private set
    var defaultScale: Float = 1f
        private set

    var isInitialized: Boolean = false
        private set

    private var fitPaddingPx: Float = 0f

    // Configure stacked world bounds using widest floor width and full stacked height.
    fun setWorldBounds(
        width: Float,
        height: Float,
        singleFloorHeight: Float,
        initialFocusY: Float
    ) {
        if (width <= 0f || height <= 0f) return
        worldWidth = width
        worldHeight = height
        referenceFloorHeight = singleFloorHeight.coerceAtLeast(1f)
        initialFocusWorldY = initialFocusY
        isInitialized = false

        if (viewWidth > 0f && viewHeight > 0f) {
            onViewSizeChanged(viewWidth, viewHeight, fitPaddingPx)
        }
    }

    // Fit one floor cleanly on first layout and center vertically on the default floor.
    fun onViewSizeChanged(width: Float, height: Float, paddingPx: Float) {
        if (width <= 0f || height <= 0f) return
        viewWidth = width
        viewHeight = height
        fitPaddingPx = paddingPx

        val usableW = (width - paddingPx * 2f).coerceAtLeast(1f)
        val usableH = (height - paddingPx * 2f).coerceAtLeast(1f)
        fitScale = minOf(usableW / worldWidth, usableH / referenceFloorHeight)

        // Compute rotation-invariant min/max scale bounds so saved zoom stays identical across orientation changes.
        val minSpan = minOf(usableW, usableH)
        val maxSpan = maxOf(usableW, usableH)
        val minFit = minOf(minSpan / worldWidth, maxSpan / referenceFloorHeight)
        val maxFit = minOf(maxSpan / worldWidth, minSpan / referenceFloorHeight)

        minScale = minOf(fitScale, minFit) * MIN_SCALE_MULTIPLIER
        maxScale = maxOf(fitScale, maxFit) * MAX_SCALE_MULTIPLIER
        defaultScale = (fitScale * DEFAULT_SCALE_MULTIPLIER).coerceIn(minScale, maxScale)

        if (!isInitialized) {
            scale = defaultScale
            offsetX = (viewWidth - worldWidth * scale) / 2f
            offsetY = (viewHeight / 2f) - initialFocusWorldY * scale
            offsetX = clampedOffsetX()
            offsetY = clampedOffsetY()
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

    fun setTransform(newScale: Float, newOffsetX: Float, newOffsetY: Float) {
        scale = newScale.coerceIn(minScale, maxScale)
        offsetX = newOffsetX
        offsetY = newOffsetY
    }

    fun currentCenterWorldX(): Float = screenToWorldX(viewWidth / 2f)
    fun currentCenterWorldY(): Float = screenToWorldY(viewHeight / 2f)

    // Restore camera centered at (worldCenterX, worldCenterY) with exact saved pixel scale.
    fun restoreCamera(worldCenterX: Float, worldCenterY: Float, savedScale: Float) {
        if (viewWidth <= 0f || viewHeight <= 0f || savedScale <= 0f) return
        val targetScale = savedScale.coerceIn(minScale, maxScale)
        val rawX = viewWidth / 2f - worldCenterX * targetScale
        val rawY = viewHeight / 2f - worldCenterY * targetScale
        val (clampedX, clampedY) = clampOffsetForScale(rawX, rawY, targetScale)
        scale = targetScale
        offsetX = clampedX
        offsetY = clampedY
        isInitialized = true
    }

    // Clamp offsets for a target zoom scale using the same world padding rules.
    fun clampOffsetForScale(rawX: Float, rawY: Float, targetScale: Float): Pair<Float, Float> {
        val scaledW = worldWidth * targetScale
        val minX = if (scaledW <= viewWidth - fitPaddingPx * 2f) {
            (viewWidth - scaledW) / 2f
        } else {
            viewWidth - fitPaddingPx - scaledW
        }
        val maxX = if (scaledW <= viewWidth - fitPaddingPx * 2f) {
            (viewWidth - scaledW) / 2f
        } else {
            fitPaddingPx
        }

        val scaledH = worldHeight * targetScale
        val minY = if (scaledH <= viewHeight - fitPaddingPx * 2f) {
            (viewHeight - scaledH) / 2f
        } else {
            viewHeight - fitPaddingPx - scaledH
        }
        val maxY = if (scaledH <= viewHeight - fitPaddingPx * 2f) {
            (viewHeight - scaledH) / 2f
        } else {
            fitPaddingPx
        }

        return Pair(rawX.coerceIn(minX, maxX), rawY.coerceIn(minY, maxY))
    }

    fun clampOffsetY(y: Float): Float = y.coerceIn(minOffsetY(), maxOffsetY())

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
        private const val MIN_SCALE_MULTIPLIER = 0.45f
        private const val DEFAULT_SCALE_MULTIPLIER = 1.45f
        private const val MAX_SCALE_MULTIPLIER = 14.0f
        private const val MAX_OVERSCROLL_RATIO = 0.30f
        private const val ELASTIC_DAMPING = 0.6f
    }
}
