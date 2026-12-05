package com.example.learnkotlin

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.hypot
import kotlin.math.min

class PatternLockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onPatternComplete: ((List<Int>) -> Unit)? = null
    var onPatternStart: (() -> Unit)? = null

    private val primaryColor = ContextCompat.getColor(context, R.color.emerald_primary)
    private val primarySoft = ContextCompat.getColor(context, R.color.emerald_primary_soft)
    private val errorColor = ContextCompat.getColor(context, R.color.emerald_error)
    private val idleColor = ContextCompat.getColor(context, R.color.emerald_border)
    private val surfaceColor = ContextCompat.getColor(context, R.color.emerald_surface)

    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 10f
    }

    private val centersX = FloatArray(9)
    private val centersY = FloatArray(9)
    private var nodeRadius = 18f
    private var hitRadius = 64f

    private val selectedNodes = mutableListOf<Int>()
    private var currentX = 0f
    private var currentY = 0f
    private var isDrawing = false
    private var isError = false

    private val linePath = Path()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val size = min(
            if (width > 0) width else 600,
            if (height > 0) height else width
        ).coerceAtMost((resources.displayMetrics.density * 300).toInt())
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val cellW = w / 3f
        val cellH = h / 3f
        for (i in 0 until 9) {
            val row = i / 3
            val col = i % 3
            centersX[i] = cellW * col + cellW / 2f
            centersY[i] = cellH * row + cellH / 2f
        }
        nodeRadius = min(cellW, cellH) * 0.11f
        hitRadius = min(cellW, cellH) * 0.36f
        linePaint.strokeWidth = min(cellW, cellH) * 0.055f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val activeColor = if (isError) errorColor else primaryColor

        if (selectedNodes.isNotEmpty()) {
            linePath.reset()
            val first = selectedNodes[0]
            linePath.moveTo(centersX[first], centersY[first])
            for (i in 1 until selectedNodes.size) {
                val idx = selectedNodes[i]
                linePath.lineTo(centersX[idx], centersY[idx])
            }
            if (isDrawing) {
                linePath.lineTo(currentX, currentY)
            }
            linePaint.color = activeColor
            linePaint.alpha = 180
            canvas.drawPath(linePath, linePaint)
        }

        for (i in 0 until 9) {
            val cx = centersX[i]
            val cy = centersY[i]
            val selected = selectedNodes.contains(i)

            if (selected) {
                nodePaint.color = if (isError) 0x33EF4444 else primarySoft
                canvas.drawCircle(cx, cy, nodeRadius * 2.4f, nodePaint)

                ringPaint.color = activeColor
                canvas.drawCircle(cx, cy, nodeRadius * 1.65f, ringPaint)

                nodePaint.color = activeColor
                canvas.drawCircle(cx, cy, nodeRadius * 0.9f, nodePaint)
            } else {
                nodePaint.color = surfaceColor
                canvas.drawCircle(cx, cy, nodeRadius * 1.35f, nodePaint)

                ringPaint.color = idleColor
                canvas.drawCircle(cx, cy, nodeRadius * 1.35f, ringPaint)

                nodePaint.color = idleColor
                canvas.drawCircle(cx, cy, nodeRadius * 0.55f, nodePaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetImmediate()
                isDrawing = true
                currentX = event.x
                currentY = event.y
                checkNodeHit(event.x, event.y)
                onPatternStart?.invoke()
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isDrawing) return false
                currentX = event.x
                currentY = event.y
                checkNodeHit(event.x, event.y)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDrawing) return false
                isDrawing = false
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                if (selectedNodes.isNotEmpty()) {
                    onPatternComplete?.invoke(selectedNodes.toList())
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun showError() {
        isError = true
        invalidate()
        postDelayed({
            resetImmediate()
        }, 650)
    }

    fun clearPattern() {
        resetImmediate()
    }

    private fun resetImmediate() {
        selectedNodes.clear()
        isError = false
        isDrawing = false
        invalidate()
    }

    private fun checkNodeHit(x: Float, y: Float) {
        for (i in 0 until 9) {
            if (selectedNodes.contains(i)) continue
            val dist = hypot(x - centersX[i], y - centersY[i])
            if (dist <= hitRadius) {
                if (selectedNodes.isNotEmpty()) {
                    val prev = selectedNodes.last()
                    val mid = middleNode(prev, i)
                    if (mid != -1 && !selectedNodes.contains(mid)) {
                        selectedNodes.add(mid)
                    }
                }
                selectedNodes.add(i)
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                break
            }
        }
    }

    private fun middleNode(a: Int, b: Int): Int {
        val r1 = a / 3
        val c1 = a % 3
        val r2 = b / 3
        val c2 = b % 3
        val dr = r2 - r1
        val dc = c2 - c1
        if ((dr == 0 || kotlin.math.abs(dr) == 2) &&
            (dc == 0 || kotlin.math.abs(dc) == 2)
        ) {
            return ((r1 + r2) / 2) * 3 + ((c1 + c2) / 2)
        }
        return -1
    }
}
