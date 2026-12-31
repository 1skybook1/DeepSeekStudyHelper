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
import kotlinx.coroutines.CancellationException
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
    cropRect: NormalizedCropRect?,
    reasoning: String,
    answer: String,
  ) -> Unit,
) {
  private val _uiState = MutableStateFlow(OverlayUiState())
  val uiState: StateFlow<OverlayUiState> = _uiState.asStateFlow()

  private val conversationTurns = mutableListOf<ConversationTurn>()
  private var activeStreamJob: Job? = null
  private var sentDraft: String? = null
  private var conversationEndpoint: String? = null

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
    if (_uiState.value.isStreaming) return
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
    if (_uiState.value.isStreaming) return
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
    restoreInput()
  }

  private fun restoreInput(notice: String? = null) {
    val draft = sentDraft
    sentDraft = null
    _uiState.update {
      it.copy(
        isStreaming = false,
        draftText = if (it.draftText.isEmpty() && draft != null) draft else it.draftText,
        statusNotice = notice,
        turnCount = conversationTurns.size,
      )
    }
  }

  fun executeShortcut(shortcut: PanelShortcut) {
    if (_uiState.value.isStreaming) return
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
        val text = state.draftText.trim()
        if (text.isNotEmpty()) {
          sentDraft = state.draftText
          _uiState.update { it.copy(draftText = "") }
        }
        dispatchQuery(
          prompt = if (text.isEmpty()) shortcut.promptText else "${shortcut.promptText}\n\n$text",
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
    if (state.isStreaming || (prompt.isEmpty() && bitmap == null)) return
    val activeCrop = if (state.cropEnabled) state.cropRect else null
    sentDraft = state.draftText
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
    val settings = settingsProvider()
    val apiKey = apiKeyProvider()
    if (apiKey.isBlank()) {
      restoreInput("请先在首页配置 DeepSeek API 密钥。")
      return
    }
    // Never forward previous questions or images to a newly configured server.
    if (conversationEndpoint != settings.baseUrl) {
      conversationTurns.clear()
      conversationEndpoint = settings.baseUrl
    }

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
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          restoreInput("图片处理失败，请重试。")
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
      val snapshotTurns = conversationTurns + userTurn
      _uiState.update { it.copy(turnCount = snapshotTurns.size) }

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
            if (finalAnswer.isBlank()) {
              restoreInput("没有收到回答，请重试。")
              return@collect
            }
            sentDraft = null
            conversationTurns.add(userTurn)
            conversationTurns.add(ConversationTurn(role = "assistant", text = finalAnswer))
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
            // Saving a completed answer must survive a subsequent send or clear.
            scope.launch {
              try {
                onSaveHistory(prompt, event.usedModel, bitmap, cropRect, thinkingBuf.toString(), finalAnswer)
              } catch (e: CancellationException) {
                throw e
              } catch (_: Exception) {
                _uiState.update {
                  if (!it.isStreaming && it.answerText == finalAnswer) it.copy(statusNotice = "回答未能保存到本机。")
                  else it
                }
              }
            }
          }
          is StreamEvent.Error -> restoreInput(event.message)
        }
      }
    }
  }

  companion object {
    val DEFAULT_CROP_RECT = NormalizedCropRect(0.08f, 0.12f, 0.92f, 0.88f)
  }
}
