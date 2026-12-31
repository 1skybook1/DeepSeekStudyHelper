package com.deepseek.studyhelper.media

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class NormalizedCropRect(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
)

object ImageProcessor {

  fun computeTargetDimensions(w: Int, h: Int, maxDim: Int = 1600): Pair<Int, Int> {
    if (w <= 0 || h <= 0) return Pair(1, 1)
    val safeMax = maxDim.coerceAtLeast(1)
    val longest = max(w, h)
    if (longest <= safeMax) return Pair(w, h)
    val scale = safeMax.toFloat() / longest.toFloat()
    val targetW = (w * scale).roundToInt().coerceIn(1, safeMax)
    val targetH = (h * scale).roundToInt().coerceIn(1, safeMax)
    return Pair(targetW, targetH)
  }

  fun clampCropRect(rect: NormalizedCropRect, w: Int, h: Int): Rect {
    val safeW = w.coerceAtLeast(1)
    val safeH = h.coerceAtLeast(1)
    val nLeft = min(rect.left, rect.right).coerceIn(0f, 1f)
    val nRight = max(rect.left, rect.right).coerceIn(0f, 1f)
    val nTop = min(rect.top, rect.bottom).coerceIn(0f, 1f)
    val nBottom = max(rect.top, rect.bottom).coerceIn(0f, 1f)

    var left = (nLeft * safeW).roundToInt().coerceIn(0, safeW - 1)
    var top = (nTop * safeH).roundToInt().coerceIn(0, safeH - 1)
    var right = (nRight * safeW).roundToInt().coerceIn(left + 1, safeW)
    var bottom = (nBottom * safeH).roundToInt().coerceIn(top + 1, safeH)

    if (right <= left) {
      left = (safeW - 1).coerceAtLeast(0)
      right = safeW
    }
    if (bottom <= top) {
      top = (safeH - 1).coerceAtLeast(0)
      bottom = safeH
    }
    return Rect(left, top, right, bottom)
  }

  fun cropBitmap(bitmap: Bitmap, cropRect: NormalizedCropRect): Bitmap {
    val rect = clampCropRect(cropRect, bitmap.width, bitmap.height)
    return Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.width(), rect.height())
  }

  fun cropResizeAndEncodeBase64(
    bitmap: Bitmap,
    cropRect: NormalizedCropRect? = null,
    maxDim: Int = 1600,
    jpegQuality: Int = 85,
  ): String {
    var working: Bitmap = bitmap
    var ownsWorking = false
    try {
      if (cropRect != null) {
        val cropped = cropBitmap(working, cropRect)
        if (cropped !== working) {
          working = cropped
          ownsWorking = true
        }
      }

      val (targetW, targetH) = computeTargetDimensions(working.width, working.height, maxDim)
      val resized = if (targetW != working.width || targetH != working.height) {
        Bitmap.createScaledBitmap(working, targetW, targetH, true)
      } else {
        working
      }

      val output = ByteArrayOutputStream()
      try {
        resized.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(30, 100), output)
      } finally {
        if (resized !== working && resized !== bitmap) {
          resized.recycle()
        }
      }

      val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
      return "data:image/jpeg;base64,$encoded"
    } finally {
      if (ownsWorking && working !== bitmap && !working.isRecycled) {
        working.recycle()
      }
    }
  }

  fun saveThumbnail(
    bitmap: Bitmap,
    dir: File,
    fileName: String,
    maxDim: Int = 360,
    cropRect: NormalizedCropRect? = null,
  ): String {
    if (!dir.exists()) dir.mkdirs()
    val src = cropRect?.let { clampCropRect(it, bitmap.width, bitmap.height) }
      ?: Rect(0, 0, bitmap.width, bitmap.height)
    val (targetW, targetH) = computeTargetDimensions(src.width(), src.height(), maxDim)
    val thumb = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val targetFile = File(dir, fileName)
    try {
      Canvas(thumb).drawBitmap(bitmap, src, Rect(0, 0, targetW, targetH), Paint(Paint.FILTER_BITMAP_FLAG))
      FileOutputStream(targetFile).use { fos ->
        check(thumb.compress(Bitmap.CompressFormat.JPEG, 80, fos))
      }
    } finally {
      thumb.recycle()
    }
    return targetFile.absolutePath
  }
}
