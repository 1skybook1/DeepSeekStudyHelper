package com.deepseek.studyhelper.camera

import android.graphics.Bitmap
import android.hardware.camera2.CameraAccessException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CameraFallbackPolicyTest {

  @Test
  fun triggersFallbackOnSecurityCameraAccessOrBackgroundIllegalState() {
    assertTrue(CameraFallbackPolicy.shouldUseTranslucentFallback(SecurityException("camera denied")))
    assertTrue(
      CameraFallbackPolicy.shouldUseTranslucentFallback(
        CameraAccessException(CameraAccessException.CAMERA_DISABLED, "disabled")
      )
    )
    assertTrue(CameraFallbackPolicy.shouldUseTranslucentFallback(IllegalStateException("no camera in bg")))
    assertFalse(CameraFallbackPolicy.shouldUseTranslucentFallback(IllegalArgumentException("bad param")))
  }

  @Test
  fun rotateBitmapSwapsDimensionsFor90And270Degrees() {
    val src = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
    val rot0 = CameraFallbackPolicy.rotateBitmap(src, 0)
    assertEquals(120, rot0.width)
    assertEquals(80, rot0.height)

    val rot90 = CameraFallbackPolicy.rotateBitmap(src, 90)
    assertEquals(80, rot90.width)
    assertEquals(120, rot90.height)

    val rot180 = CameraFallbackPolicy.rotateBitmap(src, 180)
    assertEquals(120, rot180.width)
    assertEquals(80, rot180.height)

    val rot270 = CameraFallbackPolicy.rotateBitmap(src, 270)
    assertEquals(80, rot270.width)
    assertEquals(120, rot270.height)
  }
}
