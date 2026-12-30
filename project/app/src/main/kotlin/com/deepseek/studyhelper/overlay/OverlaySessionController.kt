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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OverlayDisplayMode {
  BALL,
  PANEL,
  CAMERA_PREVIEW,
  CAMERA_REVIEW,
}

data class OverlayUiState(
  val mode: OverlayDisplayMode = OverlayDisplayMode.BALL,
  val pendingImage: Bitmap? = null,
  val cameraReviewBitmap: Bitmap? = null,
  val cropEnabled: Boolean = false,
  val cropRect: NormalizedCropRect? = null,
  val draftText: String = "",
  val thinkingText: String = "",
  val answerText: String = "",
  val isStreaming: Boolean = false,
  val thinkingExpanded: Boolean = false,
  val statusNotice: String? = null,
  val showAccessibilityGuideButton: Boolean = false,
  val routedModelBadge: String? = null,
  val turnCount: Int = 0,
)

class OverlaySessionController(
  private val scope: CoroutineScope,
  private val settingsProvider: () -> AppSettings,
  private val apiKeyProvider: () -> String,
  private val captureScreenshot: suspend () -> ScreenshotResult,
  private val encodeImage: suspend (Bitmap, NormalizedCropRect?) -> String,
  private val streamChat: (AppSettings, String, List<ConversationTurn>) -> Flow<StreamEvent>,
  private val onSaveHistory: suspend (
    prompt: String,
    model: String,
    bitmap: Bitmap?,
    reasoning: String,
    answer: String,
  ) -> Unit,
) {
  private val _uiState = MutableStateFlow(OverlayUiState())
  val uiState: StateFlow<OverlayUiState> = _uiState.asStateFlow()

  private val conversationTurns = mutableListOf<ConversationTurn>()
  private var activeStreamJob: Job? = null
  private var activeUserTurn: ConversationTurn? = null

  fun expandPanel() {
    _uiState.update { it.copy(mode = OverlayDisplayMode.PANEL) }
  }

  fun minimizeToBall() {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.BALL,
        cameraReviewBitmap = null,
      )
    }
  }

  fun enterCameraMode() {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.CAMERA_PREVIEW,
        cameraReviewBitmap = null,
        statusNotice = null,
        showAccessibilityGuideButton = false,
      )
    }
  }

  fun onCameraCaptured(bitmap: Bitmap) {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.CAMERA_REVIEW,
        cameraReviewBitmap = bitmap,
      )
    }
  }

  fun retakeCamera() {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.CAMERA_PREVIEW,
        cameraReviewBitmap = null,
      )
    }
  }

  fun onCameraCancelled() {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.PANEL,
        cameraReviewBitmap = null,
      )
    }
  }

  fun confirmCameraPhoto() {
    val bmp = _uiState.value.cameraReviewBitmap ?: return
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.PANEL,
        pendingImage = bmp,
        cameraReviewBitmap = null,
        cropEnabled = false,
        cropRect = null,
        statusNotice = null,
        showAccessibilityGuideButton = false,
      )
    }
  }

  fun attachExternalPhoto(bitmap: Bitmap) {
    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.PANEL,
        pendingImage = bitmap,
        cameraReviewBitmap = null,
        cropEnabled = false,
        cropRect = null,
        statusNotice = null,
        showAccessibilityGuideButton = false,
      )
    }
  }

  fun onScreenshotClicked(enableCrop: Boolean = true, prefillPrompt: String? = null) {
    scope.launch {
      when (val result = captureScreenshot()) {
        is ScreenshotResult.Success -> {
          _uiState.update { state ->
            state.copy(
              mode = OverlayDisplayMode.PANEL,
              pendingImage = result.bitmap,
              cropEnabled = enableCrop,
              cropRect = if (enableCrop) DEFAULT_CROP_RECT else null,
              draftText = prefillPrompt ?: state.draftText,
              statusNotice = null,
              showAccessibilityGuideButton = false,
            )
          }
        }
        is ScreenshotResult.Failure -> {
          _uiState.update { state ->
            state.copy(
              mode = OverlayDisplayMode.PANEL,
              statusNotice = result.message,
              showAccessibilityGuideButton =
                result.reason == ScreenshotFailureReason.SERVICE_NOT_ENABLED,
            )
          }
        }
      }
    }
  }

  fun setCropEnabled(enabled: Boolean) {
    _uiState.update {
      it.copy(
        cropEnabled = enabled,
        cropRect = if (enabled) it.cropRect ?: DEFAULT_CROP_RECT else null,
      )
    }
  }

  fun updateCropRect(rect: NormalizedCropRect) {
    _uiState.update { it.copy(cropRect = rect) }
  }

  fun removePendingImage() {
    _uiState.update {
      it.copy(
        pendingImage = null,
        cropEnabled = false,
        cropRect = null,
      )
    }
  }

  fun updateDraftText(text: String) {
    _uiState.update { it.copy(draftText = text) }
  }

  fun toggleThinkingExpanded() {
    _uiState.update { it.copy(thinkingExpanded = !it.thinkingExpanded) }
  }

  fun clearConversation() {
    cancelStreaming()
    conversationTurns.clear()
    _uiState.value = OverlayUiState(mode = _uiState.value.mode.let {
      if (it == OverlayDisplayMode.BALL) OverlayDisplayMode.BALL else OverlayDisplayMode.PANEL
    })
  }

  fun cancelStreaming() {
    activeStreamJob?.cancel()
    activeStreamJob = null
    val pendingTurn = activeUserTurn
    if (pendingTurn != null && conversationTurns.lastOrNull() === pendingTurn) {
      conversationTurns.removeAt(conversationTurns.lastIndex)
    }
    activeUserTurn = null
    _uiState.update {
      it.copy(
        isStreaming = false,
        turnCount = conversationTurns.size,
      )
    }
  }

  fun executeShortcut(shortcut: PanelShortcut) {
    when (shortcut.actionMode) {
      ShortcutActionMode.SCREENSHOT_AND_SEND -> {
        scope.launch {
          when (val result = captureScreenshot()) {
            is ScreenshotResult.Success -> {
              _uiState.update {
                it.copy(
                  mode = OverlayDisplayMode.PANEL,
                  pendingImage = result.bitmap,
                  cropEnabled = false,
                  cropRect = null,
                  statusNotice = null,
                  showAccessibilityGuideButton = false,
                )
              }
              dispatchQuery(
                prompt = shortcut.promptText,
                bitmap = result.bitmap,
                cropRect = null,
              )
            }
            is ScreenshotResult.Failure -> {
              _uiState.update {
                it.copy(
                  mode = OverlayDisplayMode.PANEL,
                  statusNotice = result.message,
                  showAccessibilityGuideButton =
                    result.reason == ScreenshotFailureReason.SERVICE_NOT_ENABLED,
                )
              }
            }
          }
        }
      }
      ShortcutActionMode.SCREENSHOT_AND_CROP -> {
        onScreenshotClicked(enableCrop = true, prefillPrompt = shortcut.promptText)
      }
      ShortcutActionMode.SEND_TEXT_OR_ATTACHED_IMAGE -> {
        val state = _uiState.value
        val activeCrop = if (state.cropEnabled) state.cropRect else null
        dispatchQuery(
          prompt = shortcut.promptText,
          bitmap = state.pendingImage,
          cropRect = activeCrop,
        )
      }
    }
  }

  fun sendCurrentInput() {
    val state = _uiState.value
    val prompt = state.draftText.trim()
    val bitmap = state.pendingImage
    if (prompt.isEmpty() && bitmap == null) return
    val activeCrop = if (state.cropEnabled) state.cropRect else null
    _uiState.update { it.copy(draftText = "") }
    dispatchQuery(
      prompt = prompt.ifBlank { "请解析这张图片。" },
      bitmap = bitmap,
      cropRect = activeCrop,
    )
  }

  private fun dispatchQuery(
    prompt: String,
    bitmap: Bitmap?,
    cropRect: NormalizedCropRect?,
  ) {
    cancelStreaming()

    val settings = settingsProvider()
    val apiKey = apiKeyProvider()

    _uiState.update {
      it.copy(
        mode = OverlayDisplayMode.PANEL,
        isStreaming = true,
        thinkingText = "",
        answerText = "",
        statusNotice = null,
        showAccessibilityGuideButton = false,
        routedModelBadge = null,
      )
    }

    val thinkingBuf = StringBuilder()
    val answerBuf = StringBuilder()

    activeStreamJob = scope.launch {
      val encodedImage = if (bitmap != null) {
        try {
          encodeImage(bitmap, cropRect)
        } catch (e: Exception) {
          _uiState.update {
            it.copy(
              isStreaming = false,
              statusNotice = "图片处理失败：${e.message ?: "请重试"}",
            )
          }
          return@launch
        }
      } else {
        null
      }

      val userTurn = ConversationTurn(
        role = "user",
        text = prompt,
        imageDataUrl = encodedImage,
      )
      conversationTurns.add(userTurn)
      activeUserTurn = userTurn
      val snapshotTurns = conversationTurns.toList()
      _uiState.update { it.copy(turnCount = conversationTurns.size) }

      streamChat(settings, apiKey, snapshotTurns).collect { event ->
        when (event) {
          is StreamEvent.ThinkingDelta -> {
            thinkingBuf.append(event.text)
            _uiState.update { it.copy(thinkingText = thinkingBuf.toString()) }
          }
          is StreamEvent.ContentDelta -> {
            answerBuf.append(event.text)
            _uiState.update { it.copy(answerText = answerBuf.toString()) }
          }
          is StreamEvent.Completed -> {
            val finalAnswer = answerBuf.toString()
            activeUserTurn = null
            if (finalAnswer.isNotEmpty()) {
              conversationTurns.add(ConversationTurn(role = "assistant", text = finalAnswer))
            }
            _uiState.update {
              it.copy(
                isStreaming = false,
                pendingImage = null,
                cropEnabled = false,
                cropRect = null,
                routedModelBadge = if (event.routedToVision) event.usedModel else null,
                turnCount = conversationTurns.size,
              )
            }
            runCatching {
              onSaveHistory(
                prompt,
                event.usedModel,
                bitmap,
                thinkingBuf.toString(),
                finalAnswer,
              )
            }
          }
          is StreamEvent.Error -> {
            if (conversationTurns.lastOrNull() === userTurn) {
              conversationTurns.removeAt(conversationTurns.lastIndex)
            }
            activeUserTurn = null
            _uiState.update {
              it.copy(
                isStreaming = false,
                statusNotice = event.message,
                turnCount = conversationTurns.size,
              )
            }
          }
        }
      }
    }
  }

  companion object {
    val DEFAULT_CROP_RECT = NormalizedCropRect(0.08f, 0.12f, 0.92f, 0.88f)
  }
}
