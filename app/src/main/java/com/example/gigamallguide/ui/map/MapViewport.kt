package com.example.gigamallguide.ui.map

// Handles world <-> screen transforms, pan clamping, and focal-point zoom.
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

    // Fit the whole map on screen on first layout.
    fun onViewSizeChanged(width: Float, height: Float, paddingPx: Float) {
        if (width <= 0f || height <= 0f) return
        viewWidth = width
        viewHeight = height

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
            clampOffsets()
        }
    }

    fun panBy(dx: Float, dy: Float) {
        offsetX += dx
        offsetY += dy
        clampOffsets()
    }

    // Zoom around (focusX, focusY) while keeping the world point beneath it fixed.
    fun zoomBy(scaleFactor: Float, focusX: Float, focusY: Float) {
        if (scale <= 0f || scaleFactor <= 0f) return

        val worldFocusX = screenToWorldX(focusX)
        val worldFocusY = screenToWorldY(focusY)

        scale = (scale * scaleFactor).coerceIn(minScale, maxScale)

        offsetX = focusX - worldFocusX * scale
        offsetY = focusY - worldFocusY * scale
        clampOffsets()
    }

    // Prevent dragging the map off-screen (max 20% empty edge margin).
    private fun clampOffsets() {
        val scaledW = worldWidth * scale
        val scaledH = worldHeight * scale
        val marginX = viewWidth * 0.2f
        val marginY = viewHeight * 0.2f

        val limitAX = marginX
        val limitBX = viewWidth - marginX - scaledW
        offsetX = offsetX.coerceIn(minOf(limitAX, limitBX), maxOf(limitAX, limitBX))

        val limitAY = marginY
        val limitBY = viewHeight - marginY - scaledH
        offsetY = offsetY.coerceIn(minOf(limitAY, limitBY), maxOf(limitAY, limitBY))
    }

    fun screenToWorldX(screenX: Float): Float = (screenX - offsetX) / scale
    fun screenToWorldY(screenY: Float): Float = (screenY - offsetY) / scale

    fun worldToScreenX(worldX: Float): Float = worldX * scale + offsetX
    fun worldToScreenY(worldY: Float): Float = worldY * scale + offsetY
}
