package com.deepseek.studyhelper.accessibility

import android.graphics.Bitmap
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScreenshotCoordinatorTest {

  private var fakeNowMs = 5_000L

  @Before
  fun setUp() {
    ScreenshotCoordinator.unregisterCaptureExecutor()
    ScreenshotCoordinator.resetClockForTesting { fakeNowMs }
  }

  @After
  fun tearDown() {
    ScreenshotCoordinator.unregisterCaptureExecutor()
    ScreenshotCoordinator.resetClockForTesting { System.currentTimeMillis() }
  }

  @Test
  fun returnsServiceNotEnabledWhenNoExecutorRegistered() = runTest {
    var shown = false
    val result = ScreenshotCoordinator.captureScreen(
      hideOverlay = {},
      showOverlay = { shown = true },
    )
    assertTrue(result is ScreenshotResult.Failure)
    assertEquals(ScreenshotFailureReason.SERVICE_NOT_ENABLED, (result as ScreenshotResult.Failure).reason)
    assertFalse(ScreenshotCoordinator.isServiceConnected.value)
    assertTrue(shown)
  }

  @Test
  fun hidesOverlayBeforeCaptureAndAlwaysRestoresEvenOnException() = runTest {
    val events = mutableListOf<String>()
    ScreenshotCoordinator.registerCaptureExecutor {
      events.add("capture")
      throw IllegalStateException("boom")
    }

    val result = ScreenshotCoordinator.captureScreen(
      hideOverlay = { events.add("hide") },
      showOverlay = { events.add("show") },
    )

    assertEquals(listOf("hide", "capture", "show"), events)
    assertTrue(result is ScreenshotResult.Failure)
    assertEquals(ScreenshotFailureReason.SYSTEM_ERROR, (result as ScreenshotResult.Failure).reason)
  }

  @Test
  fun enforcesCooldownGuardAgainstBackToBackCaptures() = runTest {
    val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
    var calls = 0
    ScreenshotCoordinator.registerCaptureExecutor {
      calls++
      ScreenshotResult.Success(bitmap)
    }

    val first = ScreenshotCoordinator.captureScreen(hideOverlay = {}, showOverlay = {})
    assertTrue(first is ScreenshotResult.Success)
    assertEquals(1, calls)

    fakeNowMs += 300L
    val second = ScreenshotCoordinator.captureScreen(hideOverlay = {}, showOverlay = {})
    assertTrue(second is ScreenshotResult.Failure)
    assertEquals(ScreenshotFailureReason.RATE_LIMITED, (second as ScreenshotResult.Failure).reason)
    assertEquals(1, calls)

    fakeNowMs += 900L
    val third = ScreenshotCoordinator.captureScreen(hideOverlay = {}, showOverlay = {})
    assertTrue(third is ScreenshotResult.Success)
    assertEquals(2, calls)
  }
}
