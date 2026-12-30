package com.deepseek.studyhelper.camera

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface CameraFallbackResult {
  data class Photo(val bitmap: Bitmap) : CameraFallbackResult
  data object Cancelled : CameraFallbackResult
}

object CameraResultBus {
  private val _results = MutableSharedFlow<CameraFallbackResult>(extraBufferCapacity = 1)
  val results: SharedFlow<CameraFallbackResult> = _results.asSharedFlow()

  fun deliverPhoto(bitmap: Bitmap) {
    _results.tryEmit(CameraFallbackResult.Photo(bitmap))
  }

  fun deliverCancelled() {
    _results.tryEmit(CameraFallbackResult.Cancelled)
  }
}
