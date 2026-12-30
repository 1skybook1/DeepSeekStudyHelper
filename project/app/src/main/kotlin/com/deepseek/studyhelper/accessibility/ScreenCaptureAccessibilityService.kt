package com.deepseek.studyhelper.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.deepseek.studyhelper.accessibility.ScreenshotResult as CaptureResult
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class ScreenCaptureAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    ScreenshotCoordinator.registerCaptureExecutor { performTakeScreenshot() }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Minimal least-privilege service: intentionally ignores accessibility events.
  }

  override fun onInterrupt() {
    // No ongoing feedback to interrupt.
  }

  override fun onUnbind(intent: Intent?): Boolean {
    ScreenshotCoordinator.unregisterCaptureExecutor()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    ScreenshotCoordinator.unregisterCaptureExecutor()
    super.onDestroy()
  }

  private suspend fun performTakeScreenshot(): CaptureResult =
    suspendCancellableCoroutine { continuation ->
      takeScreenshot(
        Display.DEFAULT_DISPLAY,
        mainExecutor,
        object : TakeScreenshotCallback {
          override fun onSuccess(screenshot: ScreenshotResult) {
            val hwBuffer = screenshot.hardwareBuffer
            val result: CaptureResult = try {
              val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
              val softwareCopy = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
              if (softwareCopy != null) {
                CaptureResult.Success(softwareCopy)
              } else {
                CaptureResult.Failure(
                  ScreenshotFailureReason.SYSTEM_ERROR,
                  "截屏位图转换失败，请重试。",
                )
              }
            } catch (e: Exception) {
              CaptureResult.Failure(
                ScreenshotFailureReason.SYSTEM_ERROR,
                "截屏处理异常：${e.message ?: "未知错误"}",
              )
            } finally {
              hwBuffer.close()
            }
            if (continuation.isActive) {
              continuation.resume(result)
            }
          }

          override fun onFailure(errorCode: Int) {
            val failure: CaptureResult = when (errorCode) {
              ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT ->
                CaptureResult.Failure(
                  ScreenshotFailureReason.RATE_LIMITED,
                  "截屏间隔过短，请稍候再试。",
                )
              ERROR_TAKE_SCREENSHOT_SECURE_WINDOW ->
                CaptureResult.Failure(
                  ScreenshotFailureReason.SECURE_WINDOW,
                  "当前应用页面禁止截屏（如支付或隐私保护页）。",
                )
              ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS ->
                CaptureResult.Failure(
                  ScreenshotFailureReason.SERVICE_NOT_ENABLED,
                  "无障碍截屏权限未生效，请重新开启无障碍服务。",
                )
              else ->
                CaptureResult.Failure(
                  ScreenshotFailureReason.SYSTEM_ERROR,
                  "系统截屏失败（错误码 $errorCode）。",
                )
            }
            if (continuation.isActive) {
              continuation.resume(failure)
            }
          }
        },
      )
    }

  companion object {
    fun isEnabledInSettings(context: Context): Boolean {
      val expected = ComponentName(context, ScreenCaptureAccessibilityService::class.java)
      val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false
      return enabledServices.split(':')
        .mapNotNull { ComponentName.unflattenFromString(it) }
        .any { it == expected }
    }
  }
}
