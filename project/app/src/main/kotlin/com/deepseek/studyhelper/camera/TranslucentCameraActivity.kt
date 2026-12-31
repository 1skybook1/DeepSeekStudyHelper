package com.deepseek.studyhelper.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.deepseek.studyhelper.R
import com.deepseek.studyhelper.databinding.ActivityTranslucentCameraBinding

class TranslucentCameraActivity : ComponentActivity() {

  private lateinit var binding: ActivityTranslucentCameraBinding
  private lateinit var cameraController: OverlayCameraController
  private var capturedBitmap: Bitmap? = null
  private var delivered = false

  private val cameraPermLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      bindCamera()
    } else {
      Toast.makeText(this, "未授予相机权限，无法拍照", Toast.LENGTH_SHORT).show()
      finishCancelled()
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = ActivityTranslucentCameraBinding.inflate(layoutInflater)
    setContentView(binding.root)
    (binding.fallbackPreviewView.parent as View).clipToOutline = true

    cameraController = OverlayCameraController(this, this)

    binding.fallbackPreviewView.setOnTouchListener { _, event ->
      if (event.action == MotionEvent.ACTION_UP) {
        cameraController.focusAt(event.x, event.y, binding.fallbackPreviewView)
      }
      false
    }

    binding.btnFallbackFlash.setOnClickListener {
      val on = cameraController.toggleFlash()
      binding.btnFallbackFlash.setImageResource(
        if (on) R.drawable.ic_action_flash_on else R.drawable.ic_action_flash_off
      )
    }

    binding.btnFallbackCancel.setOnClickListener {
      finishCancelled()
    }

    binding.btnFallbackShutter.setOnClickListener {
      cameraController.capturePhoto(
        onCaptured = { bitmap -> showReview(bitmap) },
        onError = { err ->
          Toast.makeText(this, "拍照失败：${err.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
        },
      )
    }

    binding.btnFallbackRetake.setOnClickListener {
      capturedBitmap = null
      binding.fallbackCapturedImage.setImageDrawable(null)
      binding.fallbackCapturedImage.visibility = View.GONE
      binding.fallbackReviewControls.visibility = View.GONE
      binding.fallbackPreviewView.visibility = View.VISIBLE
      binding.fallbackLiveControls.visibility = View.VISIBLE
    }

    binding.btnFallbackConfirm.setOnClickListener {
      val bmp = capturedBitmap ?: return@setOnClickListener
      delivered = true
      CameraResultBus.deliverPhoto(bmp)
      finish()
    }

    binding.translucentRoot.setOnClickListener {
      if (capturedBitmap == null) finishCancelled()
    }

    val hasCameraPerm = ContextCompat.checkSelfPermission(
      this,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    if (hasCameraPerm) {
      bindCamera()
    } else {
      cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  private fun bindCamera() {
    cameraController.bindRearCamera(
      previewView = binding.fallbackPreviewView,
      onError = { err ->
        Toast.makeText(this, "无法打开后置相机：${err.message ?: "请检查相机权限"}", Toast.LENGTH_SHORT).show()
        finishCancelled()
      },
    )
  }

  private fun showReview(bitmap: Bitmap) {
    capturedBitmap = bitmap
    binding.fallbackPreviewView.visibility = View.GONE
    binding.fallbackLiveControls.visibility = View.GONE
    binding.fallbackCapturedImage.setImageBitmap(bitmap)
    binding.fallbackCapturedImage.visibility = View.VISIBLE
    binding.fallbackReviewControls.visibility = View.VISIBLE
  }

  private fun finishCancelled() {
    if (!delivered) {
      delivered = true
      CameraResultBus.deliverCancelled()
    }
    finish()
  }

  override fun onDestroy() {
    cameraController.unbind()
    if (!delivered) {
      delivered = true
      CameraResultBus.deliverCancelled()
    }
    super.onDestroy()
  }

  companion object {
    fun createIntent(context: Context): Intent {
      return Intent(context, TranslucentCameraActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
      }
    }
  }
}
