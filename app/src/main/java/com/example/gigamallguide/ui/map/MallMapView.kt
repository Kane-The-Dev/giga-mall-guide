package com.example.gigamallguide.ui.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.example.gigamallguide.R
import com.example.gigamallguide.model.ArchPolyline
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.FacilityMarker
import com.example.gigamallguide.model.FacilityMarkerType
import com.example.gigamallguide.model.FloorMap
import com.example.gigamallguide.model.MallFloor
import com.example.gigamallguide.model.MapAnnotation
import com.example.gigamallguide.model.MapPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Single-Canvas map view stacking all mall floors vertically with elastic pan and zoom.
class MallMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Precomputed layout and Path cache for one floor in the vertical stack.
    private class FloorRenderBlock(
        val floor: MallFloor,
        val headerLabel: String,
        val originX: Float,
        val originY: Float,
        val width: Float,
        val height: Float,
        val extraTop: Float,
        val extraBottom: Float,
        val frameRect: RectF,
        val outlinePath: Path,
        val outerRoadsPath: Path,
        val wallsPath: Path,
        val detailsPath: Path,
        val markers: List<FacilityMarker>,
        val annotations: List<MapAnnotation>,
        val booths: List<Booth>,
        val boothPaths: List<Path>,
        val boothLabelSizes: FloatArray,
        val boothLabelVertical: BooleanArray
    ) {
        val centerY: Float get() = originY + height / 2f
    }

    private val viewport = MapViewport()
    private var floorBlocks: List<FloorRenderBlock> = emptyList()
    private var activeFloor: MallFloor = MallFloor.L1
    private var selectedBoothId: String? = null
    private var filteredBoothIds: Set<String>? = null
    private var favoriteBoothIds: Set<String> = emptySet()
    private var routeOrderLabels: Map<String, String> = emptyMap()

    var onBoothSelected: ((Booth?) -> Unit)? = null
    var onActiveFloorChanged: ((MallFloor) -> Unit)? = null

    private val touchSlopSq = ViewConfiguration.get(context).scaledTouchSlop.let { it * it }
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isTapCandidate = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var lastFocusX = 0f
    private var lastFocusY = 0f
    private var isScaling = false

    private var cameraAnimator: ValueAnimator? = null
    private var isFloorScrollAnimating = false
    private var pendingScrollTargetY: Float? = null
    private var pendingCameraRestore: Triple<Float, Float, Float>? = null
    private val smoothInterpolator = DecelerateInterpolator(2f)

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                cancelCameraAnimation()
                isScaling = true
                lastFocusX = detector.focusX
                lastFocusY = detector.focusY
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val focusX = detector.focusX
                val focusY = detector.focusY

                // Pan with the midpoint while scaling around it.
                viewport.panBy(focusX - lastFocusX, focusY - lastFocusY)
                viewport.zoomBy(detector.scaleFactor, focusX, focusY)

                lastFocusX = focusX
                lastFocusY = focusY
                syncActiveFloorFromViewport()
                invalidate()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    // Pre-allocated paints reused across frames.
    private val backgroundColor = Color.parseColor("#ECEFF4")

    private val floorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val floorBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeJoin = Paint.Join.ROUND
    }

    private val outerRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B8C4D4")
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val archWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val archDetailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val roadLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 24f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val gateLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 20f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val markerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val markerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.8f
    }

    private val exitColor = BoothColors.exitBadgeColor
    private val toiletColor = BoothColors.toiletBadgeColor
    private val elevatorColor = BoothColors.elevatorBadgeColor
    private val escalatorColor = BoothColors.escalatorBadgeColor

    private val elevatorIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_facility_elevator)?.mutate()
    private val escalatorIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_facility_escalator)?.mutate()
    private val toiletIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_facility_toilet)?.mutate()
    private val exitIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_facility_exit)?.mutate()

    private val floorHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 46f
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val floorFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(22f, 16f), 0f)
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EDF2F7")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val boothFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val boothBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        strokeJoin = Paint.Join.ROUND
    }

    private val selectedHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#382563EB")
        style = Paint.Style.STROKE
        strokeWidth = 11f
        strokeJoin = Paint.Join.ROUND
    }

    private val selectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeJoin = Paint.Join.ROUND
    }

    private val boothLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 20f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val favStarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
        style = Paint.Style.FILL
    }

    private val favStarStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 0.22f
        strokeJoin = Paint.Join.ROUND
    }

    private val routePinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#812F8A")
        style = Paint.Style.FILL
    }

    private val routePinStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 0.18f
        strokeJoin = Paint.Join.ROUND
    }

    private val routePinNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val starBadgePath: Path = buildStarBadgePath()
    private val pinBadgePath: Path = buildPinBadgePath()

    // Stack all floors vertically from highest (L8 at top) down to lowest (B2 at bottom).
    fun setFloors(floors: List<FloorMap>, initialFloor: MallFloor = MallFloor.L1) {
        if (floors.isEmpty()) return

        val orderedTopToBottom = floors.sortedByDescending { it.floor.ordinal }
        val maxBuildingWidth = orderedTopToBottom.maxOf { it.width }
        val refHeight = orderedTopToBottom.firstOrNull { it.floor == initialFloor }?.height
            ?: orderedTopToBottom.first().height

        var maxExtraLeft = 0f
        var maxExtraRight = 0f
        val margins = ArrayList<FloatArray>(orderedTopToBottom.size)
        for (i in orderedTopToBottom.indices) {
            val m = computeOuterMargins(orderedTopToBottom[i])
            margins.add(m)
            maxExtraLeft = max(maxExtraLeft, m[0])
            maxExtraRight = max(maxExtraRight, m[2])
        }

        val contentLeft = FLOOR_WORLD_MARGIN + FLOOR_FRAME_PADDING_X
        val worldWidth = FLOOR_WORLD_MARGIN * 2f + FLOOR_FRAME_PADDING_X * 2f +
            maxExtraLeft + maxBuildingWidth + maxExtraRight
        val frameLeft = FLOOR_WORLD_MARGIN
        val frameRight = worldWidth - FLOOR_WORLD_MARGIN
        var cursorY = FLOOR_WORLD_MARGIN
        val blocks = ArrayList<FloorRenderBlock>(orderedTopToBottom.size)
        for (i in orderedTopToBottom.indices) {
            val floorMap = orderedTopToBottom[i]
            val extraTop = margins[i][1]
            val extraBottom = margins[i][3]
            val arch = floorMap.architecture

            val frameTop = cursorY
            val originY = frameTop + FLOOR_HEADER_BAND + extraTop
            val frameBottom = originY + floorMap.height + extraBottom + FLOOR_FRAME_PADDING_BOTTOM
            val originX = contentLeft + maxExtraLeft + (maxBuildingWidth - floorMap.width) / 2f
            val frameRect = RectF(frameLeft, frameTop, frameRight, frameBottom)
            val outlinePath = if (floorMap.outline.size >= 3) {
                buildPolygonPath(floorMap.outline)
            } else {
                Path().apply { addRect(0f, 0f, floorMap.width, floorMap.height, Path.Direction.CW) }
            }
            val paths = floorMap.booths.map { buildPolygonPath(it.polygon) }
            val labelSizes = FloatArray(floorMap.booths.size)
            val labelVertical = BooleanArray(floorMap.booths.size)
            for (b in floorMap.booths.indices) {
                val booth = floorMap.booths[b]
                val horizSize = computeSafeLabelSize(booth, rotated = false)
                val vertSize = computeSafeLabelSize(booth, rotated = true)
                if (vertSize > horizSize * VERTICAL_LABEL_GAIN && horizSize < VERTICAL_LABEL_THRESHOLD) {
                    labelSizes[b] = vertSize
                    labelVertical[b] = true
                } else {
                    labelSizes[b] = horizSize
                    labelVertical[b] = false
                }
            }
            blocks.add(
                FloorRenderBlock(
                    floor = floorMap.floor,
                    headerLabel = "${floorMap.floor.code} • ${floorMap.floor.title}",
                    originX = originX,
                    originY = originY,
                    width = floorMap.width,
                    height = floorMap.height,
                    extraTop = extraTop,
                    extraBottom = extraBottom,
                    frameRect = frameRect,
                    outlinePath = outlinePath,
                    outerRoadsPath = buildPolylinesPath(arch.outerRoads),
                    wallsPath = buildPolylinesPath(arch.walls),
                    detailsPath = buildPolylinesPath(arch.details),
                    markers = arch.markers,
                    annotations = arch.annotations,
                    booths = floorMap.booths,
                    boothPaths = paths,
                    boothLabelSizes = labelSizes,
                    boothLabelVertical = labelVertical
                )
            )
            cursorY = frameBottom + FLOOR_GAP
        }

        floorBlocks = blocks
        activeFloor = initialFloor
        val totalHeight = (cursorY - FLOOR_GAP + FLOOR_WORLD_MARGIN).coerceAtLeast(refHeight)
        val initialBlock = findBlock(initialFloor)
        val initialCenterY = initialBlock?.centerY ?: (totalHeight / 2f)
        val singleFloorHeight = initialBlock?.frameRect?.height() ?: refHeight

        viewport.setWorldBounds(
            width = worldWidth,
            height = totalHeight,
            singleFloorHeight = singleFloorHeight,
            initialFocusY = initialCenterY
        )
        invalidate()
    }

    // Slide vertically by the exact floor offset while keeping current zoom and X intact.
    fun scrollToFloor(targetFloor: MallFloor, animated: Boolean = true) {
        val targetBlock = findBlock(targetFloor) ?: return
        val fromBlock = findBlock(activeFloor) ?: return

        if (!viewport.isInitialized) {
            activeFloor = targetFloor
            return
        }

        val baseOffsetY = pendingScrollTargetY ?: viewport.offsetY
        val deltaWorldY = targetBlock.originY - fromBlock.originY
        val targetOffsetY = viewport.clampOffsetY(baseOffsetY - deltaWorldY * viewport.scale)
        val targetOffsetX = viewport.clampedOffsetX()

        activeFloor = targetFloor

        if (!animated) {
            cancelCameraAnimation()
            viewport.setOffset(targetOffsetX, targetOffsetY)
            invalidate()
            return
        }

        animateCameraTo(
            targetX = targetOffsetX,
            targetY = targetOffsetY,
            durationMs = FLOOR_SCROLL_DURATION_MS,
            isFloorScroll = true
        )
    }

    fun setSelectedBoothId(boothId: String?) {
        if (selectedBoothId == boothId) return
        selectedBoothId = boothId
        invalidate()
    }

    // Limit interactive highlight to matching booth IDs while keeping layout context visible.
    fun setFilteredBoothIds(ids: Set<String>?) {
        if (filteredBoothIds == ids) return
        filteredBoothIds = ids
        invalidate()
    }

    fun setFavoriteBoothIds(ids: Set<String>) {
        val next = ids.toSet()
        if (favoriteBoothIds == next) return
        favoriteBoothIds = next
        invalidate()
    }

    fun setRouteBoothIds(ids: List<String>) {
        val next = HashMap<String, String>(ids.size)
        ids.forEachIndexed { index, boothId ->
            next[boothId] = (index + 1).toString()
        }
        if (routeOrderLabels == next) return
        routeOrderLabels = next
        invalidate()
    }

    // Pan and zoom smoothly to frame and select a specific booth from search results.
    fun focusOnBooth(booth: Booth, animated: Boolean = true) {
        val block = findBlock(booth.floor) ?: return
        selectedBoothId = booth.id
        activeFloor = booth.floor

        if (!viewport.isInitialized || width <= 0 || height <= 0) {
            invalidate()
            return
        }

        val worldX = block.originX + booth.boundingBox.centerX()
        val worldY = block.originY + booth.boundingBox.centerY()
        val fitW = (width * 0.44f) / booth.boundingBox.width().coerceAtLeast(40f)
        val fitH = (height * 0.28f) / booth.boundingBox.height().coerceAtLeast(40f)
        val desiredScale = min(fitW, fitH).coerceIn(
            viewport.fitScale * 1.6f,
            viewport.fitScale * 3.6f
        ).coerceIn(viewport.minScale, viewport.maxScale)

        val screenFocusX = if (width > height) width * 0.68f else width * 0.5f
        val screenFocusY = height * 0.46f
        val rawOffsetX = screenFocusX - worldX * desiredScale
        val rawOffsetY = screenFocusY - worldY * desiredScale
        val (targetX, targetY) = viewport.clampOffsetForScale(rawOffsetX, rawOffsetY, desiredScale)

        if (!animated) {
            cancelCameraAnimation()
            viewport.setTransform(desiredScale, targetX, targetY)
            invalidate()
            return
        }

        animateCameraTo(
            targetX = targetX,
            targetY = targetY,
            durationMs = FOCUS_BOOTH_DURATION_MS,
            isFloorScroll = true,
            targetScale = desiredScale
        )
    }

    // Smoothly reset camera to the default overview framing on targetFloor without clearing filters or selection.
    fun resetView(targetFloor: MallFloor = MallFloor.L1, animated: Boolean = true) {
        val block = findBlock(targetFloor) ?: return
        activeFloor = targetFloor

        if (!viewport.isInitialized || width <= 0 || height <= 0) {
            invalidate()
            return
        }

        val targetScale = viewport.defaultScale
        val rawOffsetX = width * 0.5f - block.frameRect.centerX() * targetScale
        val rawOffsetY = height * 0.52f - block.frameRect.centerY() * targetScale
        val (targetX, targetY) = viewport.clampOffsetForScale(rawOffsetX, rawOffsetY, targetScale)

        if (!animated) {
            cancelCameraAnimation()
            viewport.setTransform(targetScale, targetX, targetY)
            invalidate()
            return
        }

        animateCameraTo(
            targetX = targetX,
            targetY = targetY,
            durationMs = RESET_VIEW_DURATION_MS,
            isFloorScroll = true,
            targetScale = targetScale
        )
    }

    fun captureCameraState(): Triple<Float, Float, Float>? {
        if (!viewport.isInitialized || width <= 0 || height <= 0) return null
        return Triple(
            viewport.currentCenterWorldX(),
            viewport.currentCenterWorldY(),
            viewport.scale
        )
    }

    fun restoreCameraState(worldX: Float, worldY: Float, savedScale: Float) {
        cancelCameraAnimation()
        if (viewport.isInitialized && width > 0 && height > 0) {
            pendingCameraRestore = null
            viewport.restoreCamera(worldX, worldY, savedScale)
            syncActiveFloorFromViewport()
            invalidate()
        } else {
            pendingCameraRestore = Triple(worldX, worldY, savedScale)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val paddingPx = 20f * resources.displayMetrics.density
        viewport.onViewSizeChanged(w.toFloat(), h.toFloat(), paddingPx)
        val pending = pendingCameraRestore
        if (pending != null && w > 0 && h > 0) {
            pendingCameraRestore = null
            viewport.restoreCamera(pending.first, pending.second, pending.third)
            syncActiveFloorFromViewport()
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(backgroundColor)
        if (!viewport.isInitialized || floorBlocks.isEmpty()) return

        canvas.save()
        canvas.translate(viewport.offsetX, viewport.offsetY)
        canvas.scale(viewport.scale, viewport.scale)

        val visibleTopWorldY = viewport.screenToWorldY(0f) - FLOOR_GAP
        val visibleBottomWorldY = viewport.screenToWorldY(height.toFloat()) + FLOOR_GAP

        // Draw only floors intersecting the visible screen range.
        for (i in floorBlocks.indices) {
            val block = floorBlocks[i]
            if (block.frameRect.bottom < visibleTopWorldY ||
                block.frameRect.top > visibleBottomWorldY
            ) {
                continue
            }
            drawFloorBlock(canvas, block)
        }

        canvas.restore()
    }

    private fun drawFloorBlock(canvas: Canvas, block: FloorRenderBlock) {
        // Draw dashed rounded frame enclosing both the floor label and its geometry.
        canvas.drawRoundRect(
            block.frameRect,
            FLOOR_FRAME_CORNER_RADIUS,
            FLOOR_FRAME_CORNER_RADIUS,
            floorFramePaint
        )
        canvas.drawText(
            block.headerLabel,
            block.frameRect.left + FLOOR_LABEL_INSET_X,
            block.frameRect.top + FLOOR_LABEL_BASELINE_Y,
            floorHeaderPaint
        )

        canvas.save()
        canvas.translate(block.originX, block.originY)

        // Draw L1 surrounding streets and entrance annotations outside the building outline.
        if (!block.outerRoadsPath.isEmpty) {
            canvas.drawPath(block.outerRoadsPath, outerRoadPaint)
        }
        if (block.annotations.isNotEmpty()) {
            drawAnnotations(canvas, block.annotations)
        }

        canvas.drawPath(block.outlinePath, floorFillPaint)

        // Clip floor grid and booths inside the white building outline.
        canvas.save()
        canvas.clipPath(block.outlinePath)
        drawGrid(canvas, block.width, block.height)
        val selectedIndex = drawBooths(canvas, block)
        canvas.restore()

        // Draw crisp architectural walls, escalators, and outer building envelope.
        if (!block.wallsPath.isEmpty) {
            canvas.drawPath(block.wallsPath, archWallPaint)
        }
        if (!block.detailsPath.isEmpty) {
            canvas.drawPath(block.detailsPath, archDetailPaint)
        }
        canvas.drawPath(block.outlinePath, floorBorderPaint)

        // Highlight only the selected booth's border so nested booths stay unobstructed.
        if (selectedIndex != -1) {
            val selectedPath = block.boothPaths[selectedIndex]
            canvas.save()
            canvas.clipPath(block.outlinePath)
            canvas.drawPath(selectedPath, selectedHaloPaint)
            canvas.drawPath(selectedPath, selectedBorderPaint)
            canvas.restore()
        }

        if (block.markers.isNotEmpty()) {
            drawMarkers(canvas, block.markers)
        }

        drawBoothBadges(canvas, block)

        canvas.restore()
    }

    private fun drawAnnotations(canvas: Canvas, annotations: List<MapAnnotation>) {
        for (i in annotations.indices) {
            val item = annotations[i]
            val paint = if (item.text.startsWith("Cổng")) gateLabelPaint else roadLabelPaint
            canvas.save()
            canvas.translate(item.x, item.y)
            if (item.angle != 0f) {
                canvas.rotate(item.angle)
            }
            canvas.drawText(item.text, 0f, 0f, paint)
            canvas.restore()
        }
    }

    private fun drawMarkers(canvas: Canvas, markers: List<FacilityMarker>) {
        val r = MARKER_RADIUS
        val iconHalf = MARKER_ICON_HALF
        for (i in markers.indices) {
            val m = markers[i]
            val icon = when (m.type) {
                FacilityMarkerType.EXIT -> {
                    markerBgPaint.color = exitColor
                    exitIcon
                }
                FacilityMarkerType.TOILET -> {
                    markerBgPaint.color = toiletColor
                    toiletIcon
                }
                FacilityMarkerType.ELEVATOR -> {
                    markerBgPaint.color = elevatorColor
                    elevatorIcon
                }
                FacilityMarkerType.ESCALATOR -> {
                    markerBgPaint.color = escalatorColor
                    escalatorIcon
                }
            }
            canvas.drawCircle(m.x, m.y, r, markerBgPaint)
            canvas.drawCircle(m.x, m.y, r, markerRingPaint)
            if (icon != null) {
                val cx = m.x.toInt()
                val cy = m.y.toInt()
                icon.setBounds(cx - iconHalf, cy - iconHalf, cx + iconHalf, cy + iconHalf)
                icon.draw(canvas)
            }
        }
    }

    private fun drawGrid(canvas: Canvas, width: Float, height: Float) {
        var x = GRID_STEP
        while (x < width) {
            canvas.drawLine(x, 0f, x, height, gridPaint)
            x += GRID_STEP
        }
        var y = GRID_STEP
        while (y < height) {
            canvas.drawLine(0f, y, width, y, gridPaint)
            y += GRID_STEP
        }
    }

    private fun drawBooths(canvas: Canvas, block: FloorRenderBlock): Int {
        val booths = block.booths
        val paths = block.boothPaths
        val labelSizes = block.boothLabelSizes
        val labelVertical = block.boothLabelVertical
        var selectedIndex = -1

        for (i in booths.indices) {
            val booth = booths[i]
            if (booth.id == selectedBoothId) {
                selectedIndex = i
            }
            drawSingleBooth(canvas, booth, paths[i], labelSizes[i], labelVertical[i])
        }
        return selectedIndex
    }

    private fun drawSingleBooth(
        canvas: Canvas,
        booth: Booth,
        path: Path,
        labelSize: Float,
        isVertical: Boolean
    ) {
        val palette = BoothColors.paletteOf(booth)
        val filterSet = filteredBoothIds
        val dimmed = filterSet != null && booth.id !in filterSet

        boothFillPaint.color = palette.fill
        boothFillPaint.alpha = if (dimmed) 48 else 255
        boothBorderPaint.color = palette.stroke
        boothBorderPaint.alpha = if (dimmed) 64 else 255
        boothBorderPaint.strokeWidth = when {
            dimmed -> 2.0f
            filterSet != null -> 3.2f
            else -> 2.5f
        }
        canvas.drawPath(path, boothFillPaint)
        canvas.drawPath(path, boothBorderPaint)

        // Draw pre-fitted booth code strictly inside the polygon when readable and not replaced by a badge.
        val hasBadge = booth.id in favoriteBoothIds || booth.id in routeOrderLabels
        if (!hasBadge && labelSize > 0f) {
            val density = resources.displayMetrics.density
            val screenTextPx = labelSize * viewport.scale
            val hidePx = LABEL_HIDE_DP * density
            if (screenTextPx >= hidePx) {
                val fullPx = LABEL_FULL_ALPHA_DP * density
                val lodFactor = ((screenTextPx - hidePx) / (fullPx - hidePx)).coerceIn(0f, 1f)
                val baseAlpha = if (dimmed) 60 else 255
                boothLabelPaint.textSize = labelSize
                boothLabelPaint.alpha = (baseAlpha * lodFactor).toInt()
                val textOffsetY = -(boothLabelPaint.descent() + boothLabelPaint.ascent()) / 2f
                val lx = booth.labelPoint.x
                val ly = booth.labelPoint.y
                if (isVertical) {
                    canvas.save()
                    canvas.rotate(-90f, lx, ly)
                    canvas.drawText(booth.code, lx, ly + textOffsetY, boothLabelPaint)
                    canvas.restore()
                } else {
                    canvas.drawText(booth.code, lx, ly + textOffsetY, boothLabelPaint)
                }
            }
        }
    }

    // Draw dynamic-scaling Favorite stars and numbered Route pins replacing booth ID labels.
    private fun drawBoothBadges(canvas: Canvas, block: FloorRenderBlock) {
        if (favoriteBoothIds.isEmpty() && routeOrderLabels.isEmpty()) return

        val desiredRadiusPx = BADGE_RADIUS_DP * resources.displayMetrics.density
        val baseRadius = (desiredRadiusPx / viewport.scale).coerceIn(BADGE_MIN_WORLD_RADIUS, BADGE_MAX_WORLD_RADIUS)
        val filterSet = filteredBoothIds
        val booths = block.booths

        for (i in booths.indices) {
            val booth = booths[i]
            val isFav = booth.id in favoriteBoothIds
            val orderLabel = routeOrderLabels[booth.id]
            if (!isFav && orderLabel == null) continue

            val dimmed = filterSet != null && booth.id !in filterSet
            val badgeAlpha = if (dimmed) 72 else 255
            val lx = booth.labelPoint.x
            val ly = booth.labelPoint.y

            when {
                isFav && orderLabel != null -> {
                    val shift = baseRadius * 0.96f
                    drawStarBadge(canvas, lx - shift, ly, baseRadius * 0.92f, badgeAlpha)
                    drawRoutePinBadge(canvas, lx + shift, ly, baseRadius, orderLabel, badgeAlpha)
                }
                isFav -> {
                    drawStarBadge(canvas, lx, ly, baseRadius * 0.96f, badgeAlpha)
                }
                orderLabel != null -> {
                    drawRoutePinBadge(canvas, lx, ly, baseRadius, orderLabel, badgeAlpha)
                }
            }
        }
    }

    private fun drawStarBadge(canvas: Canvas, cx: Float, cy: Float, radius: Float, alpha: Int) {
        favStarStrokePaint.alpha = alpha
        favStarFillPaint.alpha = alpha
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(radius, radius)
        canvas.drawPath(starBadgePath, favStarStrokePaint)
        canvas.drawPath(starBadgePath, favStarFillPaint)
        canvas.restore()
    }

    private fun drawRoutePinBadge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        label: String,
        alpha: Int
    ) {
        routePinStrokePaint.alpha = alpha
        routePinFillPaint.alpha = alpha
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(radius, radius)
        canvas.drawPath(pinBadgePath, routePinStrokePaint)
        canvas.drawPath(pinBadgePath, routePinFillPaint)
        canvas.restore()

        routePinNumberPaint.alpha = alpha
        routePinNumberPaint.textSize = radius * (if (label.length >= 2) 0.80f else 0.98f)
        val textOffsetY = -(routePinNumberPaint.descent() + routePinNumberPaint.ascent()) / 2f
        canvas.drawText(label, cx, cy + PIN_HEAD_CENTER_Y * radius + textOffsetY, routePinNumberPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelCameraAnimation()
                activePointerId = event.getPointerId(0)
                downTouchX = event.x
                downTouchY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                isTapCandidate = true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                isTapCandidate = false
            }

            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex != -1) {
                    val x = event.getX(pointerIndex)
                    val y = event.getY(pointerIndex)

                    if (isTapCandidate) {
                        val movedX = x - downTouchX
                        val movedY = y - downTouchY
                        if (movedX * movedX + movedY * movedY > touchSlopSq) {
                            isTapCandidate = false
                            lastTouchX = x
                            lastTouchY = y
                        }
                    }

                    if (!isTapCandidate && !scaleGestureDetector.isInProgress && !isScaling) {
                        viewport.panBy(x - lastTouchX, y - lastTouchY)
                        syncActiveFloorFromViewport()
                        invalidate()
                        lastTouchX = x
                        lastTouchY = y
                    } else if (scaleGestureDetector.isInProgress || isScaling) {
                        lastTouchX = x
                        lastTouchY = y
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // Switch active pointer to the remaining finger to avoid a jump.
                val liftedIndex = event.actionIndex
                val liftedId = event.getPointerId(liftedIndex)
                if (liftedId == activePointerId) {
                    val remainingIndex = if (liftedIndex == 0) 1 else 0
                    activePointerId = event.getPointerId(remainingIndex)
                    lastTouchX = event.getX(remainingIndex)
                    lastTouchY = event.getY(remainingIndex)
                } else {
                    val currentIndex = event.findPointerIndex(activePointerId)
                    if (currentIndex != -1) {
                        lastTouchX = event.getX(currentIndex)
                        lastTouchY = event.getY(currentIndex)
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                if (isTapCandidate) {
                    handleTap(event.x, event.y)
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
                isTapCandidate = false
                snapBackToBounds()
                performClick()
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
                isTapCandidate = false
                snapBackToBounds()
            }
        }
        return true
    }

    // Convert screen tap to world coordinates, locate the tapped floor, then hit-test its booths.
    private fun handleTap(screenX: Float, screenY: Float) {
        if (!viewport.isInitialized) return
        val worldX = viewport.screenToWorldX(screenX)
        val worldY = viewport.screenToWorldY(screenY)

        val tappedBooth = findBoothAt(worldX, worldY)
        val nextSelection = if (tappedBooth != null && tappedBooth.id == selectedBoothId) null else tappedBooth

        selectedBoothId = nextSelection?.id
        invalidate()
        onBoothSelected?.invoke(nextSelection)
    }

    private fun findBoothAt(worldX: Float, worldY: Float): Booth? {
        for (b in floorBlocks.indices) {
            val block = floorBlocks[b]
            if (worldY < block.originY - BORDER_HIT_TOLERANCE ||
                worldY > block.originY + block.height + BORDER_HIT_TOLERANCE ||
                worldX < block.originX - BORDER_HIT_TOLERANCE ||
                worldX > block.originX + block.width + BORDER_HIT_TOLERANCE
            ) {
                continue
            }

            val localX = worldX - block.originX
            val localY = worldY - block.originY
            val booths = block.booths
            val filterSet = filteredBoothIds

            for (i in booths.indices.reversed()) {
                val booth = booths[i]
                if (filterSet != null && booth.id !in filterSet) continue
                if (booth.contains(localX, localY, edgeTolerance = 0f)) {
                    return booth
                }
            }
            for (i in booths.indices.reversed()) {
                val booth = booths[i]
                if (filterSet != null && booth.id !in filterSet) continue
                if (booth.contains(localX, localY, edgeTolerance = BORDER_HIT_TOLERANCE)) {
                    return booth
                }
            }
        }
        return null
    }

    // Detect whichever floor is closest to the vertical center of the screen while panning.
    private fun syncActiveFloorFromViewport() {
        if (isFloorScrollAnimating || floorBlocks.isEmpty() || !viewport.isInitialized) return
        val centerWorldY = viewport.screenToWorldY(height / 2f)

        var closestBlock = floorBlocks[0]
        var minDist = abs(centerWorldY - closestBlock.centerY)
        for (i in 1 until floorBlocks.size) {
            val dist = abs(centerWorldY - floorBlocks[i].centerY)
            if (dist < minDist) {
                minDist = dist
                closestBlock = floorBlocks[i]
            }
        }

        if (closestBlock.floor != activeFloor) {
            activeFloor = closestBlock.floor
            onActiveFloorChanged?.invoke(activeFloor)
        }
    }

    // Spring back smoothly to the nearest border if released while overscrolled.
    private fun snapBackToBounds() {
        val targetX = viewport.clampedOffsetX()
        val targetY = viewport.clampedOffsetY()
        if (abs(targetX - viewport.offsetX) < 0.5f && abs(targetY - viewport.offsetY) < 0.5f) return

        animateCameraTo(
            targetX = targetX,
            targetY = targetY,
            durationMs = SNAP_BACK_DURATION_MS,
            isFloorScroll = false
        )
    }

    private fun animateCameraTo(
        targetX: Float,
        targetY: Float,
        durationMs: Long,
        isFloorScroll: Boolean,
        targetScale: Float = viewport.scale
    ) {
        val startX = viewport.offsetX
        val startY = viewport.offsetY
        val startScale = viewport.scale

        cancelCameraAnimation()
        isFloorScrollAnimating = isFloorScroll
        pendingScrollTargetY = if (isFloorScroll) targetY else null

        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = smoothInterpolator
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                val curScale = startScale + (targetScale - startScale) * t
                val curX = startX + (targetX - startX) * t
                val curY = startY + (targetY - startY) * t
                viewport.setTransform(curScale, curX, curY)
                if (!isFloorScrollAnimating) {
                    syncActiveFloorFromViewport()
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    isFloorScrollAnimating = false
                    pendingScrollTargetY = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    isFloorScrollAnimating = false
                    pendingScrollTargetY = null
                }
            })
            start()
        }
    }

    private fun cancelCameraAnimation() {
        cameraAnimator?.cancel()
        cameraAnimator = null
        isFloorScrollAnimating = false
        pendingScrollTargetY = null
    }

    // Binary-search the largest font size whose measured box stays strictly inside the booth polygon.
    private fun computeSafeLabelSize(booth: Booth, rotated: Boolean): Float {
        val cx = booth.labelPoint.x
        val cy = booth.labelPoint.y
        if (!booth.contains(cx, cy, edgeTolerance = 0f)) return 0f

        boothLabelPaint.textSize = MAX_LABEL_TEXT_SIZE
        val baseWidth = boothLabelPaint.measureText(booth.code).coerceAtLeast(1f)
        val baseHeight = (boothLabelPaint.descent() - boothLabelPaint.ascent()).coerceAtLeast(1f)

        var lo = 0f
        var hi = MAX_LABEL_TEXT_SIZE
        for (step in 0 until 12) {
            val mid = (lo + hi) * 0.5f
            val ratio = mid / MAX_LABEL_TEXT_SIZE
            val textHalfW = baseWidth * ratio * 0.5f * LABEL_FIT_MARGIN
            val textHalfH = baseHeight * ratio * 0.5f * LABEL_FIT_MARGIN
            val boxHalfW = if (rotated) textHalfH else textHalfW
            val boxHalfH = if (rotated) textHalfW else textHalfH
            if (isLabelBoxInside(booth, cx, cy, boxHalfW, boxHalfH)) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return if (lo >= MIN_LABEL_TEXT_SIZE) lo else 0f
    }

    private fun isLabelBoxInside(
        booth: Booth,
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float
    ): Boolean {
        val left = cx - halfW
        val right = cx + halfW
        val top = cy - halfH
        val bottom = cy + halfH
        return booth.contains(left, top, 0f) &&
            booth.contains(right, top, 0f) &&
            booth.contains(left, bottom, 0f) &&
            booth.contains(right, bottom, 0f) &&
            booth.contains(cx, top, 0f) &&
            booth.contains(cx, bottom, 0f) &&
            booth.contains(left, cy, 0f) &&
            booth.contains(right, cy, 0f)
    }

    // Compute extra left, top, right, bottom margins needed for outdoor street geometry.
    private fun computeOuterMargins(floorMap: FloorMap): FloatArray {
        val roads = floorMap.architecture.outerRoads
        val annotations = floorMap.architecture.annotations
        if (roads.isEmpty() && annotations.isEmpty()) return floatArrayOf(0f, 0f, 0f, 0f)

        var minX = 0f
        var minY = 0f
        var maxX = floorMap.width
        var maxY = floorMap.height

        for (i in roads.indices) {
            val pts = roads[i].points
            for (j in pts.indices) {
                val p = pts[j]
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
        }
        for (i in annotations.indices) {
            val a = annotations[i]
            minX = min(minX, a.x - 40f)
            minY = min(minY, a.y - 30f)
            maxX = max(maxX, a.x + 60f)
            maxY = max(maxY, a.y + 30f)
        }

        return floatArrayOf(
            max(0f, -minX + 40f),
            max(0f, -minY + 40f),
            max(0f, maxX - floorMap.width + 40f),
            max(0f, maxY - floorMap.height + 40f)
        )
    }

    private fun buildPolygonPath(pts: List<MapPoint>): Path {
        return Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x, pts[i].y)
            }
            close()
        }
    }

    private fun buildPolylinesPath(polylines: List<ArchPolyline>): Path {
        return Path().apply {
            for (i in polylines.indices) {
                val poly = polylines[i]
                val pts = poly.points
                if (pts.size < 2) continue
                moveTo(pts[0].x, pts[0].y)
                for (j in 1 until pts.size) {
                    lineTo(pts[j].x, pts[j].y)
                }
                if (poly.closed) close()
            }
        }
    }

    private fun findBlock(floor: MallFloor): FloorRenderBlock? {
        for (i in floorBlocks.indices) {
            if (floorBlocks[i].floor == floor) return floorBlocks[i]
        }
        return null
    }

    override fun onDetachedFromWindow() {
        cancelCameraAnimation()
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val GRID_STEP = 100f
        private const val FLOOR_HEADER_BAND = 92f
        private const val FLOOR_LABEL_INSET_X = 40f
        private const val FLOOR_LABEL_BASELINE_Y = 62f
        private const val FLOOR_FRAME_PADDING_X = 48f
        private const val FLOOR_FRAME_PADDING_BOTTOM = 44f
        private const val FLOOR_FRAME_CORNER_RADIUS = 44f
        private const val FLOOR_WORLD_MARGIN = 48f
        private const val FLOOR_GAP = 140f
        private const val SNAP_BACK_DURATION_MS = 350L
        private const val FLOOR_SCROLL_DURATION_MS = 380L
        private const val FOCUS_BOOTH_DURATION_MS = 420L
        private const val RESET_VIEW_DURATION_MS = 420L
        private const val BORDER_HIT_TOLERANCE = 3f
        private const val MARKER_RADIUS = 15.6f
        private const val MARKER_ICON_HALF = 10
        private const val MAX_LABEL_TEXT_SIZE = 24f
        private const val MIN_LABEL_TEXT_SIZE = 3.5f
        private const val LABEL_FIT_MARGIN = 1.18f
        private const val VERTICAL_LABEL_GAIN = 1.35f
        private const val VERTICAL_LABEL_THRESHOLD = 12f
        private const val LABEL_HIDE_DP = 4.0f
        private const val LABEL_FULL_ALPHA_DP = 5.5f
        private const val BADGE_RADIUS_DP = 13f
        private const val BADGE_MIN_WORLD_RADIUS = 12f
        private const val BADGE_MAX_WORLD_RADIUS = 42f
        private const val PIN_HEAD_CENTER_Y = -0.22f

        private fun buildStarBadgePath(): Path {
            val path = Path()
            val outer = 1.0f
            val inner = 0.45f
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else inner
                val angle = -PI / 2.0 + i * (PI / 5.0)
                val x = (r * cos(angle)).toFloat()
                val y = (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }

        private fun buildPinBadgePath(): Path {
            return Path().apply {
                val oval = RectF(-0.78f, -1.0f, 0.78f, 0.56f)
                arcTo(oval, 145f, 250f, false)
                cubicTo(0.45f, 0.50f, 0.16f, 0.80f, 0f, 1.08f)
                cubicTo(-0.16f, 0.80f, -0.45f, 0.50f, -0.639f, 0.227f)
                close()
            }
        }
    }
}
