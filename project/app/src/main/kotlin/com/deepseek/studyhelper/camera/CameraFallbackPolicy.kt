package com.deepseek.studyhelper.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CameraAccessException

object CameraFallbackPolicy {

  fun shouldUseTranslucentFallback(error: Throwable): Boolean {
    return error is SecurityException ||
      error is CameraAccessException ||
      error is IllegalStateException
  }

  fun rotateBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
    val normalized = ((rotationDegrees % 360) + 360) % 360
    if (normalized == 0) return bitmap
    val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }
}
