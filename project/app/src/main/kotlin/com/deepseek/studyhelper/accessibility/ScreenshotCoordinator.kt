package com.deepseek.studyhelper.accessibility

import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ScreenshotFailureReason {
  SERVICE_NOT_ENABLED,
  RATE_LIMITED,
  SECURE_WINDOW,
  SYSTEM_ERROR,
}

sealed interface ScreenshotResult {
  data class Success(val bitmap: Bitmap) : ScreenshotResult
  data class Failure(
    val reason: ScreenshotFailureReason,
    val message: String,
  ) : ScreenshotResult
}

object ScreenshotCoordinator {
  private const val MIN_INTERVAL_MS = 1000L

  private val mutex = Mutex()
  private var captureExecutor: (suspend () -> ScreenshotResult)? = null
  private var lastCaptureTimeMs: Long = 0L
  private var clockProvider: () -> Long = { System.currentTimeMillis() }

  private val _isServiceConnected = MutableStateFlow(false)
  val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

  fun registerCaptureExecutor(executor: suspend () -> ScreenshotResult) {
    captureExecutor = executor
    _isServiceConnected.value = true
  }

  fun unregisterCaptureExecutor() {
    captureExecutor = null
    _isServiceConnected.value = false
  }

  internal fun resetClockForTesting(provider: () -> Long) {
    clockProvider = provider
    lastCaptureTimeMs = 0L
  }

  suspend fun captureScreen(
    hideOverlay: suspend () -> Unit,
    showOverlay: () -> Unit,
  ): ScreenshotResult = mutex.withLock {
    val executor = captureExecutor
    if (executor == null) {
      showOverlay()
      return@withLock ScreenshotResult.Failure(
        reason = ScreenshotFailureReason.SERVICE_NOT_ENABLED,
        message = "无障碍截屏服务尚未开启，请在首页开启「截屏搜题」。",
      )
    }

    val now = clockProvider()
    if (lastCaptureTimeMs > 0L && now - lastCaptureTimeMs < MIN_INTERVAL_MS) {
      showOverlay()
      return@withLock ScreenshotResult.Failure(
        reason = ScreenshotFailureReason.RATE_LIMITED,
        message = "截屏过于频繁，请稍候 1 秒再试。",
      )
    }

    return@withLock try {
      hideOverlay()
      val result = executor.invoke()
      if (result is ScreenshotResult.Success) {
        lastCaptureTimeMs = clockProvider()
      }
      result
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      ScreenshotResult.Failure(
        reason = ScreenshotFailureReason.SYSTEM_ERROR,
        message = "截屏失败：${e.message ?: "未知错误"}",
      )
    } finally {
      showOverlay()
    }
  }
}
