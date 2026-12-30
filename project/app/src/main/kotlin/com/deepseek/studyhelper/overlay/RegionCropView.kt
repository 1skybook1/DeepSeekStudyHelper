package com.deepseek.studyhelper.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.deepseek.studyhelper.media.NormalizedCropRect
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class RegionCropView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
) : View(context, attrs) {

  var bitmap: Bitmap? = null
    set(value) {
      field = value
      computeImageBounds()
      invalidate()
    }

  var cropEnabled: Boolean = false
    set(value) {
      field = value
      invalidate()
    }

  var onCropChanged: ((NormalizedCropRect) -> Unit)? = null

  private var normLeft = 0.08f
  private var normTop = 0.12f
  private var normRight = 0.92f
  private var normBottom = 0.88f

  private val imageBounds = RectF()
  private val cropBounds = RectF()

  private val scrimPaint = Paint().apply {
    color = Color.argb(128, 0, 0, 0)
    style = Paint.Style.FILL
  }
  private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#38BDF8")
    style = Paint.Style.STROKE
    strokeWidth = 4f
  }
  private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    style = Paint.Style.FILL
  }

  private enum class DragMode { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE }
  private var dragMode = DragMode.NONE
  private var lastX = 0f
  private var lastY = 0f
  private val touchSlopPx = 28f * resources.displayMetrics.density

  fun setCropRect(rect: NormalizedCropRect?) {
    if (rect == null) {
      normLeft = 0f
      normTop = 0f
      normRight = 1f
      normBottom = 1f
    } else {
      normLeft = min(rect.left, rect.right).coerceIn(0f, 1f)
      normTop = min(rect.top, rect.bottom).coerceIn(0f, 1f)
      normRight = max(rect.left, rect.right).coerceIn(0f, 1f)
      normBottom = max(rect.top, rect.bottom).coerceIn(0f, 1f)
    }
    invalidate()
  }

  fun currentCropRect(): NormalizedCropRect {
    return NormalizedCropRect(normLeft, normTop, normRight, normBottom)
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    computeImageBounds()
  }

  private fun computeImageBounds() {
    val bmp = bitmap ?: run {
      imageBounds.setEmpty()
      return
    }
    if (width <= 0 || height <= 0 || bmp.width <= 0 || bmp.height <= 0) {
      imageBounds.setEmpty()
      return
    }
    val scale = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
    val drawW = bmp.width * scale
    val drawH = bmp.height * scale
    val left = (width - drawW) / 2f
    val top = (height - drawH) / 2f
    imageBounds.set(left, top, left + drawW, top + drawH)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val bmp = bitmap ?: return
    if (imageBounds.isEmpty) computeImageBounds()
    canvas.drawBitmap(bmp, null, imageBounds, null)
    if (!cropEnabled) return

    cropBounds.set(
      imageBounds.left + imageBounds.width() * normLeft,
      imageBounds.top + imageBounds.height() * normTop,
      imageBounds.left + imageBounds.width() * normRight,
      imageBounds.top + imageBounds.height() * normBottom,
    )

    // Scrim outside crop rectangle
    canvas.drawRect(imageBounds.left, imageBounds.top, imageBounds.right, cropBounds.top, scrimPaint)
    canvas.drawRect(imageBounds.left, cropBounds.bottom, imageBounds.right, imageBounds.bottom, scrimPaint)
    canvas.drawRect(imageBounds.left, cropBounds.top, cropBounds.left, cropBounds.bottom, scrimPaint)
    canvas.drawRect(cropBounds.right, cropBounds.top, imageBounds.right, cropBounds.bottom, scrimPaint)

    canvas.drawRect(cropBounds, borderPaint)
    val handleRadius = 8f * resources.displayMetrics.density / 2f
    canvas.drawCircle(cropBounds.left, cropBounds.top, handleRadius, handlePaint)
    canvas.drawCircle(cropBounds.right, cropBounds.top, handleRadius, handlePaint)
    canvas.drawCircle(cropBounds.left, cropBounds.bottom, handleRadius, handlePaint)
    canvas.drawCircle(cropBounds.right, cropBounds.bottom, handleRadius, handlePaint)
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (!cropEnabled || bitmap == null || imageBounds.isEmpty) return false
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        cropBounds.set(
          imageBounds.left + imageBounds.width() * normLeft,
          imageBounds.top + imageBounds.height() * normTop,
          imageBounds.left + imageBounds.width() * normRight,
          imageBounds.top + imageBounds.height() * normBottom,
        )
        dragMode = hitTest(event.x, event.y)
        lastX = event.x
        lastY = event.y
        if (dragMode != DragMode.NONE) {
          parent?.requestDisallowInterceptTouchEvent(true)
          return true
        }
      }
      MotionEvent.ACTION_MOVE -> {
        if (dragMode == DragMode.NONE) return false
        val dx = (event.x - lastX) / imageBounds.width()
        val dy = (event.y - lastY) / imageBounds.height()
        lastX = event.x
        lastY = event.y
        val minSpan = 0.08f
        when (dragMode) {
          DragMode.TOP_LEFT -> {
            normLeft = (normLeft + dx).coerceIn(0f, normRight - minSpan)
            normTop = (normTop + dy).coerceIn(0f, normBottom - minSpan)
          }
          DragMode.TOP_RIGHT -> {
            normRight = (normRight + dx).coerceIn(normLeft + minSpan, 1f)
            normTop = (normTop + dy).coerceIn(0f, normBottom - minSpan)
          }
          DragMode.BOTTOM_LEFT -> {
            normLeft = (normLeft + dx).coerceIn(0f, normRight - minSpan)
            normBottom = (normBottom + dy).coerceIn(normTop + minSpan, 1f)
          }
          DragMode.BOTTOM_RIGHT -> {
            normRight = (normRight + dx).coerceIn(normLeft + minSpan, 1f)
            normBottom = (normBottom + dy).coerceIn(normTop + minSpan, 1f)
          }
          DragMode.MOVE -> {
            val w = normRight - normLeft
            val h = normBottom - normTop
            normLeft = (normLeft + dx).coerceIn(0f, 1f - w)
            normTop = (normTop + dy).coerceIn(0f, 1f - h)
            normRight = normLeft + w
            normBottom = normTop + h
          }
          DragMode.NONE -> Unit
        }
        onCropChanged?.invoke(currentCropRect())
        invalidate()
        return true
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        dragMode = DragMode.NONE
        parent?.requestDisallowInterceptTouchEvent(false)
      }
    }
    return super.onTouchEvent(event)
  }

  private fun hitTest(x: Float, y: Float): DragMode {
    return when {
      hypot(x - cropBounds.left, y - cropBounds.top) <= touchSlopPx -> DragMode.TOP_LEFT
      hypot(x - cropBounds.right, y - cropBounds.top) <= touchSlopPx -> DragMode.TOP_RIGHT
      hypot(x - cropBounds.left, y - cropBounds.bottom) <= touchSlopPx -> DragMode.BOTTOM_LEFT
      hypot(x - cropBounds.right, y - cropBounds.bottom) <= touchSlopPx -> DragMode.BOTTOM_RIGHT
      cropBounds.contains(x, y) -> DragMode.MOVE
      else -> DragMode.NONE
    }
  }
}
