package com.deepseek.studyhelper.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class OverlayCameraController(
  private val context: Context,
  private val lifecycleOwner: LifecycleOwner,
) {
  private var cameraProvider: ProcessCameraProvider? = null
  private var imageCapture: ImageCapture? = null
  private var boundCamera: Camera? = null
  private var flashEnabled: Boolean = false
  private val bindGeneration = AtomicInteger(0)
  private val decodeExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "StudyHelper-CameraDecode").apply { isDaemon = true }
  }

  fun bindRearCamera(
    previewView: PreviewView,
    onReady: () -> Unit = {},
    onError: (Throwable) -> Unit,
  ) {
    val generation = bindGeneration.incrementAndGet()
    previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    val mainExecutor = ContextCompat.getMainExecutor(context)
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
      try {
        if (generation != bindGeneration.get() ||
          !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        ) {
          return@addListener
        }
        val provider = providerFuture.get()
        if (generation != bindGeneration.get() ||
          !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        ) {
          return@addListener
        }
        cameraProvider = provider
        provider.unbindAll()

        val preview = Preview.Builder().build().also {
          it.surfaceProvider = previewView.surfaceProvider
        }
        val capture = ImageCapture.Builder()
          .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
          .setFlashMode(if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
          .build()
        imageCapture = capture

        boundCamera = provider.bindToLifecycle(
          lifecycleOwner,
          CameraSelector.DEFAULT_BACK_CAMERA,
          preview,
          capture,
        )
        onReady()
      } catch (e: Throwable) {
        if (generation == bindGeneration.get()) {
          onError(e)
        }
      }
    }, mainExecutor)
  }

  fun toggleFlash(): Boolean {
    flashEnabled = !flashEnabled
    imageCapture?.flashMode =
      if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    boundCamera?.cameraControl?.enableTorch(flashEnabled)
    return flashEnabled
  }

  fun isFlashEnabled(): Boolean = flashEnabled

  fun focusAt(x: Float, y: Float, previewView: PreviewView) {
    val point = previewView.meteringPointFactory.createPoint(x, y)
    val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
      .setAutoCancelDuration(3, TimeUnit.SECONDS)
      .build()
    boundCamera?.cameraControl?.startFocusAndMetering(action)
  }

  fun capturePhoto(
    onCaptured: (Bitmap) -> Unit,
    onError: (Throwable) -> Unit,
  ) {
    val capture = imageCapture
    if (capture == null) {
      onError(IllegalStateException("Camera not bound"))
      return
    }
    val mainExecutor = ContextCompat.getMainExecutor(context)
    capture.takePicture(
      decodeExecutor,
      object : ImageCapture.OnImageCapturedCallback() {
        override fun onCaptureSuccess(image: ImageProxy) {
          val bitmap = try {
            decodeImageProxy(image)
          } catch (e: Throwable) {
            mainExecutor.execute { onError(e) }
            return
          } finally {
            image.close()
          }
          mainExecutor.execute {
            if (bitmap != null) {
              onCaptured(bitmap)
            } else {
              onError(IllegalStateException("无法解码拍摄照片"))
            }
          }
        }

        override fun onError(exception: ImageCaptureException) {
          mainExecutor.execute { onError(exception) }
        }
      },
    )
  }

  fun unbind() {
    bindGeneration.incrementAndGet()
    runCatching {
      boundCamera?.cameraControl?.enableTorch(false)
      cameraProvider?.unbindAll()
    }
    boundCamera = null
    imageCapture = null
    flashEnabled = false
  }

  private fun decodeImageProxy(image: ImageProxy): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotated = CameraFallbackPolicy.rotateBitmap(raw, image.imageInfo.rotationDegrees)
    if (rotated !== raw) {
      raw.recycle()
    }
    return rotated
  }
}
