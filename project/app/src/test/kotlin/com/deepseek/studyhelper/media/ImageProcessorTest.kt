package com.deepseek.studyhelper.media

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImageProcessorTest {

  @Test
  fun computeTargetDimensionsPreservesAspectRatioAndNeverUpscales() {
    assertEquals(Pair(1600, 800), ImageProcessor.computeTargetDimensions(3200, 1600, maxDim = 1600))
    assertEquals(Pair(900, 1600), ImageProcessor.computeTargetDimensions(1800, 3200, maxDim = 1600))
    assertEquals(Pair(800, 600), ImageProcessor.computeTargetDimensions(800, 600, maxDim = 1600))
    assertEquals(Pair(1, 1), ImageProcessor.computeTargetDimensions(0, -10, maxDim = 1600))
  }

  @Test
  fun clampCropRectNormalizesInvertedAndOutOfBoundsValues() {
    val rect = ImageProcessor.clampCropRect(
      rect = NormalizedCropRect(left = 0.8f, top = -0.2f, right = 0.2f, bottom = 1.5f),
      w = 1000,
      h = 2000,
    )
    assertEquals(200, rect.left)
    assertEquals(0, rect.top)
    assertEquals(800, rect.right)
    assertEquals(2000, rect.bottom)

    val degenerate = ImageProcessor.clampCropRect(
      rect = NormalizedCropRect(left = 0.5f, top = 0.5f, right = 0.5f, bottom = 0.5f),
      w = 100,
      h = 100,
    )
    assertTrue(degenerate.width() >= 1)
    assertTrue(degenerate.height() >= 1)
  }

  @Test
  fun cropResizeAndEncodeBase64ProducesJpegDataUrl() {
    val bitmap = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(Color.WHITE)

    val dataUrl = ImageProcessor.cropResizeAndEncodeBase64(
      bitmap = bitmap,
      cropRect = NormalizedCropRect(0.1f, 0.1f, 0.9f, 0.9f),
      maxDim = 1600,
      jpegQuality = 85,
    )

    assertTrue(dataUrl.startsWith("data:image/jpeg;base64,"))
    assertTrue(dataUrl.length > 50)
  }
}
