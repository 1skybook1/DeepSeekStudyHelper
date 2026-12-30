package com.deepseek.studyhelper.overlay

import android.graphics.Bitmap
import com.deepseek.studyhelper.accessibility.ScreenshotFailureReason
import com.deepseek.studyhelper.accessibility.ScreenshotResult
import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutActionMode
import com.deepseek.studyhelper.media.NormalizedCropRect
import com.deepseek.studyhelper.network.ConversationTurn
import com.deepseek.studyhelper.network.StreamEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OverlaySessionControllerTest {

  private val fakeBitmap: Bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

  private fun TestScope.buildController(
    captureResult: ScreenshotResult = ScreenshotResult.Success(fakeBitmap),
    capturedTurns: MutableList<List<ConversationTurn>> = mutableListOf(),
    savedHistoryCount: IntArray = intArrayOf(0),
    events: List<StreamEvent> = listOf(
      StreamEvent.ThinkingDelta("推理过程"),
      StreamEvent.ContentDelta("最终答案"),
      StreamEvent.Completed(usedModel = "deepseek-flash", routedToVision = true),
    ),
  ): OverlaySessionController {
    return OverlaySessionController(
      scope = this,
      settingsProvider = { AppSettings(defaultModel = "deepseek-v4-pro") },
      apiKeyProvider = { "sk-test" },
      captureScreenshot = { captureResult },
      encodeImage = { _, _ -> "data:image/jpeg;base64,MOCK" },
      streamChat = { _, _, turns ->
        capturedTurns.add(turns)
        flowOf(*events.toTypedArray())
      },
      onSaveHistory = { _, _, _, _, _ -> savedHistoryCount[0]++ },
    )
  }

  @Test
  fun shortcutScreenshotAndSendCapturesAttachesAndStreamsImmediately() = runTest(StandardTestDispatcher()) {
    val sentTurns = mutableListOf<List<ConversationTurn>>()
    val saved = intArrayOf(0)
    val controller = buildController(capturedTurns = sentTurns, savedHistoryCount = saved)

    controller.executeShortcut(
      PanelShortcut(
        id = "s1",
        iconKey = "solve",
        settingName = "解题",
        promptText = "请解题",
        actionMode = ShortcutActionMode.SCREENSHOT_AND_SEND,
      )
    )
    advanceUntilIdle()

    assertEquals(1, sentTurns.size)
    assertEquals("data:image/jpeg;base64,MOCK", sentTurns[0][0].imageDataUrl)
    assertEquals("请解题", sentTurns[0][0].text)
    assertEquals("推理过程", controller.uiState.value.thinkingText)
    assertEquals("最终答案", controller.uiState.value.answerText)
    assertEquals("deepseek-flash", controller.uiState.value.routedModelBadge)
    assertEquals(1, saved[0])
    assertFalse(controller.uiState.value.isStreaming)
  }

  @Test
  fun shortcutScreenshotAndCropOpensCropModeAndPrefillsDraftWithoutSending() = runTest(StandardTestDispatcher()) {
    val sentTurns = mutableListOf<List<ConversationTurn>>()
    val controller = buildController(capturedTurns = sentTurns)

    controller.executeShortcut(
      PanelShortcut(
        id = "s2",
        iconKey = "translate",
        settingName = "翻译",
        promptText = "翻译成中文",
        actionMode = ShortcutActionMode.SCREENSHOT_AND_CROP,
      )
    )
    advanceUntilIdle()

    assertTrue(sentTurns.isEmpty())
    assertEquals(OverlayDisplayMode.PANEL, controller.uiState.value.mode)
    assertNotNull(controller.uiState.value.pendingImage)
    assertTrue(controller.uiState.value.cropEnabled)
    assertEquals("翻译成中文", controller.uiState.value.draftText)
  }

  @Test
  fun disabledAccessibilityShowsGuideNoticeWithoutCrashing() = runTest(StandardTestDispatcher()) {
    val controller = buildController(
      captureResult = ScreenshotResult.Failure(
        ScreenshotFailureReason.SERVICE_NOT_ENABLED,
        "无障碍未开启",
      )
    )
    controller.onScreenshotClicked()
    advanceUntilIdle()

    assertEquals("无障碍未开启", controller.uiState.value.statusNotice)
    assertTrue(controller.uiState.value.showAccessibilityGuideButton)
  }

  @Test
  fun clearConversationResetsPendingImageTurnsAndAnswers() = runTest(StandardTestDispatcher()) {
    val sentTurns = mutableListOf<List<ConversationTurn>>()
    val controller = buildController(capturedTurns = sentTurns)
    controller.updateDraftText("第一题")
    controller.sendCurrentInput()
    advanceUntilIdle()

    assertEquals(2, controller.uiState.value.turnCount)
    controller.clearConversation()
    assertEquals(0, controller.uiState.value.turnCount)
    assertEquals("", controller.uiState.value.answerText)
    assertEquals("", controller.uiState.value.thinkingText)
    assertNull(controller.uiState.value.pendingImage)
    assertNull(controller.uiState.value.cropRect)
  }

  @Test
  fun cameraReviewConfirmMovesPhotoIntoPendingPanelPreview() = runTest(StandardTestDispatcher()) {
    val controller = buildController()
    controller.enterCameraMode()
    assertEquals(OverlayDisplayMode.CAMERA_PREVIEW, controller.uiState.value.mode)
    controller.onCameraCaptured(fakeBitmap)
    assertEquals(OverlayDisplayMode.CAMERA_REVIEW, controller.uiState.value.mode)
    controller.updateCropRect(NormalizedCropRect(0.2f, 0.2f, 0.8f, 0.8f))
    controller.confirmCameraPhoto()
    assertEquals(OverlayDisplayMode.PANEL, controller.uiState.value.mode)
    assertNotNull(controller.uiState.value.pendingImage)
  }

  @Test
  fun cancelStreamingMidFlightRemovesDanglingUserTurn() = runTest(StandardTestDispatcher()) {
    val controller = OverlaySessionController(
      scope = this,
      settingsProvider = { AppSettings() },
      apiKeyProvider = { "sk-test" },
      captureScreenshot = { ScreenshotResult.Success(fakeBitmap) },
      encodeImage = { _, _ -> "data:image/jpeg;base64,MOCK" },
      streamChat = { _, _, _ ->
        kotlinx.coroutines.flow.flow {
          emit(StreamEvent.ContentDelta("partial"))
          kotlinx.coroutines.delay(10_000L)
        }
      },
      onSaveHistory = { _, _, _, _, _ -> },
    )

    controller.updateDraftText("unfinished question")
    controller.sendCurrentInput()
    testScheduler.advanceTimeBy(100L)
    testScheduler.runCurrent()
    assertTrue(controller.uiState.value.isStreaming)
    assertEquals(1, controller.uiState.value.turnCount)

    controller.cancelStreaming()
    assertFalse(controller.uiState.value.isStreaming)
    assertEquals(0, controller.uiState.value.turnCount)
  }
}
