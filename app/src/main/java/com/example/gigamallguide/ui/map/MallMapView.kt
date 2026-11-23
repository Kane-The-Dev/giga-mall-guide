package com.example.gigamallguide.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.example.gigamallguide.data.MockMallRepository
import com.example.gigamallguide.model.Booth

// Single-Canvas map view with pan and pinch-to-zoom.
class MallMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val viewport = MapViewport(
        worldWidth = MockMallRepository.WORLD_WIDTH,
        worldHeight = MockMallRepository.WORLD_HEIGHT
    )

    private var booths: List<Booth> = emptyList()

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var lastFocusX = 0f
    private var lastFocusY = 0f
    private var isScaling = false

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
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
                invalidate()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    // Pre-allocated paints and rects reused across frames.
    private val mallFloorRect = RectF(
        0f,
        0f,
        MockMallRepository.WORLD_WIDTH,
        MockMallRepository.WORLD_HEIGHT
    )

    private val backgroundColor = Color.parseColor("#ECEFF4")

    private val floorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val floorBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val boothFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DBEAFE")
        style = Paint.Style.FILL
    }

    private val boothBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val boothLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 42f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun setBooths(items: List<Booth>) {
        booths = items
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val paddingPx = 24f * resources.displayMetrics.density
        viewport.onViewSizeChanged(w.toFloat(), h.toFloat(), paddingPx)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(backgroundColor)
        if (!viewport.isInitialized) return

        canvas.save()
        canvas.translate(viewport.offsetX, viewport.offsetY)
        canvas.scale(viewport.scale, viewport.scale)

        canvas.drawRect(mallFloorRect, floorFillPaint)
        drawGrid(canvas)
        canvas.drawRect(mallFloorRect, floorBorderPaint)
        drawBooths(canvas)

        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas) {
        var x = GRID_STEP
        while (x < viewport.worldWidth) {
            canvas.drawLine(x, 0f, x, viewport.worldHeight, gridPaint)
            x += GRID_STEP
        }
        var y = GRID_STEP
        while (y < viewport.worldHeight) {
            canvas.drawLine(0f, y, viewport.worldWidth, y, gridPaint)
            y += GRID_STEP
        }
    }

    private fun drawBooths(canvas: Canvas) {
        val textOffsetY = -(boothLabelPaint.descent() + boothLabelPaint.ascent()) / 2f
        for (i in booths.indices) {
            val booth = booths[i]
            canvas.drawRect(booth.bounds, boothFillPaint)
            canvas.drawRect(booth.bounds, boothBorderPaint)
            canvas.drawText(
                booth.label,
                booth.bounds.centerX(),
                booth.bounds.centerY() + textOffsetY,
                boothLabelPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
            }

            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex != -1) {
                    val x = event.getX(pointerIndex)
                    val y = event.getY(pointerIndex)

                    if (!scaleGestureDetector.isInProgress && !isScaling) {
                        viewport.panBy(x - lastTouchX, y - lastTouchY)
                        invalidate()
                    }

                    lastTouchX = x
                    lastTouchY = y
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
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
                performClick()
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isScaling = false
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        private const val GRID_STEP = 200f
    }
}
