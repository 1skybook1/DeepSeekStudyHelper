package com.deepseek.studyhelper.overlay

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Choreographer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.deepseek.studyhelper.R
import com.deepseek.studyhelper.StudyHelperApp
import com.deepseek.studyhelper.accessibility.ScreenshotCoordinator
import com.deepseek.studyhelper.camera.CameraFallbackPolicy
import com.deepseek.studyhelper.camera.CameraFallbackResult
import com.deepseek.studyhelper.camera.CameraResultBus
import com.deepseek.studyhelper.camera.OverlayCameraController
import com.deepseek.studyhelper.camera.ServiceLifecycleOwner
import com.deepseek.studyhelper.camera.TranslucentCameraActivity
import com.deepseek.studyhelper.data.history.HistoryEntity
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutIconCatalog
import com.deepseek.studyhelper.databinding.OverlayFloatingBallBinding
import com.deepseek.studyhelper.databinding.OverlayQueryPanelBinding
import com.deepseek.studyhelper.media.ImageProcessor
import com.deepseek.studyhelper.ui.MainActivity
import io.noties.markwon.Markwon
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class FloatingOverlayService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var windowManager: WindowManager
  private lateinit var imm: InputMethodManager
  private lateinit var themedInflater: LayoutInflater
  private lateinit var markwon: Markwon

  private val focusController = OverlayFocusController()
  private val cameraLifecycleOwner = ServiceLifecycleOwner()
  private lateinit var cameraController: OverlayCameraController
  private lateinit var sessionController: OverlaySessionController

  private lateinit var ballBinding: OverlayFloatingBallBinding
  private lateinit var panelBinding: OverlayQueryPanelBinding
  private lateinit var ballParams: WindowManager.LayoutParams
  private lateinit var panelParams: WindowManager.LayoutParams

  private var ballAttached = false
  private var panelAttached = false
  private var lastBallX = 0
  private var lastBallY = 260
  private var isUpdatingDraftFromState = false
  private var lastCameraBound = false
  private var awaitingFallbackCamera = false
  private var isForegroundPromoted = false
  private var lastMarkdownRenderMs = 0L
  private var lastRenderedAnswer = ""
  private var lastRenderedThinking = ""
  private var receiverRegistered = false

  private val stopReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      if (intent?.action == ACTION_STOP) {
        stopSelf()
      }
    }
  }

  private val basePanelFlags =
    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
      WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
    val themedContext = ContextThemeWrapper(this, R.style.Theme_StudyHelper)
    themedInflater = LayoutInflater.from(themedContext)
    markwon = Markwon.create(themedContext)

    val container = (application as StudyHelperApp).container
    cameraLifecycleOwner.start()
    cameraController = OverlayCameraController(themedContext, cameraLifecycleOwner)

    sessionController = OverlaySessionController(
      scope = serviceScope,
      settingsProvider = { container.settingsRepository.settingsFlow.value },
      apiKeyProvider = { container.settingsRepository.getApiKey() },
      captureScreenshot = {
        ScreenshotCoordinator.captureScreen(
          hideOverlay = { hideAllOverlayViewsForCapture() },
          showOverlay = { restoreOverlayViewsAfterCapture() },
        )
      },
      encodeImage = { bitmap, cropRect ->
        withContext(Dispatchers.Default) {
          ImageProcessor.cropResizeAndEncodeBase64(bitmap, cropRect)
        }
      },
      streamChat = { settings, apiKey, turns ->
        container.deepSeekApiClient.streamChat(settings, apiKey, turns)
      },
      onSaveHistory = { prompt, model, bitmap, cropRect, reasoning, answer ->
        val thumbPath = bitmap?.let {
          withContext(Dispatchers.IO) {
            runCatching {
              ImageProcessor.saveThumbnail(
                bitmap = it,
                cropRect = cropRect,
                dir = container.thumbnailDir,
                fileName = "thumb_${System.currentTimeMillis()}.jpg",
              )
            }.getOrNull()
          }
        }
        container.historyRepository.insertAndPrune(
          HistoryEntity(
            timestamp = System.currentTimeMillis(),
            prompt = prompt,
            model = model,
            imageThumbnailPath = thumbPath,
            reasoningText = reasoning,
            answerText = answer,
          )
        )
      },
    )

    initViews()
    registerStopReceiver()
    observeState()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      if (!isForegroundPromoted) promoteToForeground()
      stopSelf()
      return START_NOT_STICKY
    }
    if (!Settings.canDrawOverlays(this)) {
      if (!isForegroundPromoted) promoteToForeground()
      stopSelf()
      return START_NOT_STICKY
    }

    if (!promoteToForeground()) {
      stopSelf()
      return START_NOT_STICKY
    }
    _isRunning.value = true
    showBallOrPanel(sessionController.uiState.value.mode)
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    _isRunning.value = false
    unregisterStopReceiver()
    cameraController.unbind()
    cameraLifecycleOwner.destroy()
    removeBallIfAttached()
    removePanelIfAttached()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun registerStopReceiver() {
    if (receiverRegistered) return
    val filter = IntentFilter(ACTION_STOP)
    ContextCompat.registerReceiver(this, stopReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    receiverRegistered = true
  }

  private fun unregisterStopReceiver() {
    if (!receiverRegistered) return
    runCatching { unregisterReceiver(stopReceiver) }
    receiverRegistered = false
  }

  private fun promoteToForeground(): Boolean {
    createNotificationChannel()
    val openAppIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val stopIntent = PendingIntent.getBroadcast(
      this,
      1,
      Intent(ACTION_STOP).setPackage(packageName),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_shortcut_spark)
      .setContentTitle("手机搜题助手运行中")
      .setContentText("悬浮窗已就绪，点击可返回主界面设置")
      .setContentIntent(openAppIntent)
      .addAction(0, "关闭悬浮窗", stopIntent)
      .setOngoing(true)
      .setSilent(true)
      .build()

    val hasCameraPerm = ContextCompat.checkSelfPermission(
      this,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      if (hasCameraPerm) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
      } else {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      }
    } else {
      0
    }

    return try {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
      isForegroundPromoted = true
      true
    } catch (_: SecurityException) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching {
          ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
          )
          isForegroundPromoted = true
          true
        }.getOrDefault(false)
      } else {
        false
      }
    } catch (_: IllegalStateException) {
      false
    }
  }

  private fun createNotificationChannel() {
    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    val channel = NotificationChannel(
      CHANNEL_ID,
      "悬浮窗常驻服务",
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = "保持全局悬浮窗及后置摄像头能力可用"
      setShowBadge(false)
    }
    nm.createNotificationChannel(channel)
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun initViews() {
    val dm = resources.displayMetrics
    val ballSizePx = (48f * dm.density).toInt()
    lastBallX = dm.widthPixels - ballSizePx
    lastBallY = (dm.heightPixels * 0.35f).toInt()

    ballBinding = OverlayFloatingBallBinding.inflate(themedInflater)
    ballParams = WindowManager.LayoutParams(
      ballSizePx,
      ballSizePx,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = lastBallX
      y = lastBallY
    }

    var ballDownRawX = 0f
    var ballDownRawY = 0f
    var ballStartX = 0
    var ballStartY = 0
    var ballMoved = false

    ballBinding.floatingBallRoot.setOnClickListener { sessionController.expandPanel() }
    ballBinding.floatingBallRoot.setOnTouchListener { view, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          ballDownRawX = event.rawX
          ballDownRawY = event.rawY
          ballStartX = ballParams.x
          ballStartY = ballParams.y
          ballMoved = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - ballDownRawX).toInt()
          val dy = (event.rawY - ballDownRawY).toInt()
          if (abs(dx) > 10 || abs(dy) > 10) {
            ballMoved = true
          }
          ballParams.x = (ballStartX + dx).coerceIn(0, dm.widthPixels - ballSizePx)
          ballParams.y = (ballStartY + dy).coerceIn(60, dm.heightPixels - ballSizePx - 80)
          if (ballAttached) windowManager.updateViewLayout(ballBinding.root, ballParams)
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!ballMoved) {
            view.performClick()
          } else {
            val mid = dm.widthPixels / 2
            ballParams.x = if (ballParams.x + ballSizePx / 2 < mid) 0 else dm.widthPixels - ballSizePx
            lastBallX = ballParams.x
            lastBallY = ballParams.y
            if (ballAttached) windowManager.updateViewLayout(ballBinding.root, ballParams)
          }
          true
        }
        else -> false
      }
    }

    val panelWidth = minOf(dm.widthPixels - (24 * dm.density).toInt(), (430 * dm.density).toInt())
    panelBinding = OverlayQueryPanelBinding.inflate(themedInflater)
    panelBinding.imagePreviewContainer.clipToOutline = true
    (panelBinding.overlayCameraPreview.parent as View).clipToOutline = true
    panelParams = WindowManager.LayoutParams(
      panelWidth,
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      focusController.currentFlags(basePanelFlags),
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
      y = (dm.heightPixels * 0.14f).toInt()
      softInputMode = focusController.currentSoftInputMode()
    }

    panelBinding.root.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
      if (panelAttached && bottom != oldBottom) {
        val maxY = (dm.heightPixels - panelBinding.root.height - (24 * dm.density).toInt()).coerceAtLeast(0)
        if (panelParams.y > maxY) {
          panelParams.y = maxY
          runCatching { windowManager.updateViewLayout(panelBinding.root, panelParams) }
        }
      }
    }

    // Panel drag via handle/top bar
    var pDownRawX = 0f
    var pDownRawY = 0f
    var pStartX = 0
    var pStartY = 0
    panelBinding.panelDragHandle.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          pDownRawX = event.rawX
          pDownRawY = event.rawY
          pStartX = panelParams.x
          pStartY = panelParams.y
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - pDownRawX).toInt()
          val dy = (event.rawY - pDownRawY).toInt()
          val halfMargin = ((dm.widthPixels - panelParams.width) / 2).coerceAtLeast(0)
          panelParams.x = (pStartX + dx).coerceIn(-halfMargin, halfMargin)
          val remaining = (dm.heightPixels - panelBinding.root.height).coerceAtLeast(0)
          panelParams.y = (pStartY + dy).coerceIn(0, remaining)
          if (panelAttached) windowManager.updateViewLayout(panelBinding.root, panelParams)
          true
        }
        else -> false
      }
    }

    // Top bar icon-only actions
    panelBinding.btnScreenshot.setOnClickListener {
      releaseImeFocus()
      sessionController.onScreenshotClicked(enableCrop = true)
    }
    panelBinding.btnCamera.setOnClickListener {
      releaseImeFocus()
      sessionController.enterCameraMode()
    }
    panelBinding.btnClear.setOnClickListener {
      releaseImeFocus()
      sessionController.clearConversation()
    }
    panelBinding.btnMinimize.setOnClickListener {
      releaseImeFocus(minimize = true)
      sessionController.minimizeToBall()
    }
    panelBinding.btnClose.setOnClickListener {
      releaseImeFocus(minimize = true)
      stopSelf()
    }

    // Crop & image preview controls
    panelBinding.regionCropView.onCropChanged = { rect ->
      sessionController.updateCropRect(rect)
    }
    panelBinding.btnToggleCrop.setOnClickListener {
      val current = sessionController.uiState.value.cropEnabled
      sessionController.setCropEnabled(!current)
    }
    panelBinding.btnRemoveImage.setOnClickListener {
      sessionController.removePendingImage()
    }

    // Inline rear camera controls
    panelBinding.overlayCameraPreview.setOnTouchListener { _, event ->
      if (event.action == MotionEvent.ACTION_UP) {
        cameraController.focusAt(event.x, event.y, panelBinding.overlayCameraPreview)
      }
      false
    }
    panelBinding.btnCamFlash.setOnClickListener {
      val on = cameraController.toggleFlash()
      panelBinding.btnCamFlash.setImageResource(
        if (on) R.drawable.ic_action_flash_on else R.drawable.ic_action_flash_off
      )
    }
    panelBinding.btnCamShutter.setOnClickListener {
      cameraController.capturePhoto(
        onCaptured = { bitmap -> sessionController.onCameraCaptured(bitmap) },
        onError = { err ->
          if (CameraFallbackPolicy.shouldUseTranslucentFallback(err)) {
            launchTranslucentCameraFallback()
          } else {
            Toast.makeText(this, "拍照失败：${err.message ?: "请重试"}", Toast.LENGTH_SHORT).show()
          }
        },
      )
    }
    panelBinding.btnCamCancel.setOnClickListener {
      sessionController.onCameraCancelled()
    }
    panelBinding.btnCamRetake.setOnClickListener {
      sessionController.retakeCamera()
    }
    panelBinding.btnCamConfirm.setOnClickListener {
      sessionController.confirmCameraPhoto()
    }

    // Response & thinking controls
    panelBinding.thinkingHeader.setOnClickListener {
      sessionController.toggleThinkingExpanded()
    }
    panelBinding.btnStop.setOnClickListener {
      sessionController.cancelStreaming()
    }
    panelBinding.btnCopy.setOnClickListener {
      val text = sessionController.uiState.value.answerText
      if (text.isNotEmpty()) {
        val cb = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("DeepSeek回答", text))
        Toast.makeText(this, "已复制回答", Toast.LENGTH_SHORT).show()
      }
    }
    panelBinding.btnOpenAccessibility.setOnClickListener {
      releaseImeFocus(minimize = true)
      val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      runCatching { startActivity(intent) }
    }

    // Dynamic focus IME input handling without leaving underlying app
    panelBinding.overlayPanelRoot.onBackPressed = {
      if (focusController.isFocusable()) {
        releaseImeFocus()
        true
      } else {
        false
      }
    }
    panelBinding.overlayPanelRoot.onOutsideTouch = {
      if (focusController.isFocusable()) {
        releaseImeFocus()
      }
    }
    panelBinding.etPrompt.setOnTouchListener { _, event ->
      if (event.action == MotionEvent.ACTION_UP) {
        acquireImeFocus()
      }
      false
    }
    panelBinding.etPrompt.addTextChangedListener(object : TextWatcher {
      override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
      override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
      override fun afterTextChanged(s: Editable?) {
        if (!isUpdatingDraftFromState) {
          sessionController.updateDraftText(s?.toString().orEmpty())
        }
      }
    })
    panelBinding.etPrompt.setOnEditorActionListener { _, actionId, _ ->
      if (actionId == EditorInfo.IME_ACTION_SEND) {
        releaseImeFocus()
        sessionController.sendCurrentInput()
        true
      } else {
        false
      }
    }
    panelBinding.btnSend.setOnClickListener {
      releaseImeFocus()
      sessionController.sendCurrentInput()
    }
  }

  private fun observeState() {
    val container = (application as StudyHelperApp).container

    serviceScope.launch {
      container.settingsRepository.settingsFlow.collect { settings ->
        ballBinding.root.alpha = settings.overlayOpacity
        panelBinding.root.alpha = settings.overlayOpacity
        renderShortcutIcons(settings.shortcuts)
      }
    }

    serviceScope.launch {
      CameraResultBus.results.collect { result ->
        awaitingFallbackCamera = false
        restoreOverlayViewsAfterCapture()
        when (result) {
          is CameraFallbackResult.Photo -> sessionController.attachExternalPhoto(result.bitmap)
          CameraFallbackResult.Cancelled -> sessionController.onCameraCancelled()
        }
      }
    }

    serviceScope.launch {
      sessionController.uiState.collect { state ->
        showBallOrPanel(state.mode)
        renderPanelState(state)
      }
    }
  }

  private fun renderShortcutIcons(shortcuts: List<PanelShortcut>) {
    val holder = panelBinding.shortcutIconContainer
    holder.removeAllViews()
    if (shortcuts.isEmpty()) {
      panelBinding.shortcutScroll.visibility = View.GONE
      return
    }
    panelBinding.shortcutScroll.visibility = if (sessionController.uiState.value.isStreaming) View.INVISIBLE else View.VISIBLE
    val dm = resources.displayMetrics
    val sizePx = (44f * dm.density).toInt()
    val padPx = (11f * dm.density).toInt()
    val marginPx = (6f * dm.density).toInt()

    shortcuts.forEach { shortcut ->
      val meta = ShortcutIconCatalog.resolve(shortcut.iconKey)
      val btn = ImageButton(ContextThemeWrapper(this, R.style.Theme_StudyHelper)).apply {
        layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
          marginEnd = marginPx
        }
        setBackgroundResource(R.drawable.bg_icon_chip)
        setPadding(padPx, padPx, padPx, padPx)
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        setImageResource(meta.drawableRes)
        setColorFilter(context.getColor(R.color.panel_accent))
        contentDescription = shortcut.settingName
        tooltipText = shortcut.settingName
        setOnClickListener {
          releaseImeFocus()
          sessionController.executeShortcut(shortcut)
        }
      }
      holder.addView(btn)
    }
  }

  private fun renderPanelState(state: OverlayUiState) {
    val cameraMode = state.mode == OverlayDisplayMode.CAMERA_PREVIEW || state.mode == OverlayDisplayMode.CAMERA_REVIEW
    val ready = !state.isStreaming && !cameraMode
    panelBinding.promptRow.visibility = if (cameraMode) View.GONE else View.VISIBLE
    panelBinding.toolsRow.visibility = if (cameraMode) View.GONE else View.VISIBLE
    panelBinding.btnSend.isEnabled = ready && (state.draftText.isNotBlank() || state.pendingImage != null)
    panelBinding.btnSend.alpha = if (panelBinding.btnSend.isEnabled) 1f else 0.38f
    for (button in listOf(panelBinding.btnCamera, panelBinding.btnScreenshot)) {
      button.isEnabled = ready
      button.alpha = if (ready) 1f else 0.38f
    }
    panelBinding.shortcutScroll.visibility = when {
      panelBinding.shortcutIconContainer.childCount == 0 -> View.GONE
      ready -> View.VISIBLE
      else -> View.INVISIBLE
    }
    if (cameraMode || (state.isStreaming && panelBinding.btnStop.visibility != View.VISIBLE)) {
      panelBinding.responseScroll.scrollTo(0, 0)
    }

    // Draft text sync
    if (panelBinding.etPrompt.text.toString() != state.draftText) {
      isUpdatingDraftFromState = true
      panelBinding.etPrompt.setText(state.draftText)
      panelBinding.etPrompt.setSelection(state.draftText.length)
      isUpdatingDraftFromState = false
    }

    // Camera modes vs preview modes
    when (state.mode) {
      OverlayDisplayMode.CAMERA_PREVIEW -> {
        panelBinding.imagePreviewContainer.visibility = View.GONE
        panelBinding.cameraContainer.visibility = View.VISIBLE
        panelBinding.overlayCameraPreview.visibility = View.VISIBLE
        panelBinding.overlayCameraReviewImg.visibility = View.GONE
        panelBinding.cameraLiveBar.visibility = View.VISIBLE
        panelBinding.cameraReviewBar.visibility = View.GONE
        bindInlineCameraIfNeeded()
      }
      OverlayDisplayMode.CAMERA_REVIEW -> {
        panelBinding.imagePreviewContainer.visibility = View.GONE
        panelBinding.cameraContainer.visibility = View.VISIBLE
        panelBinding.overlayCameraPreview.visibility = View.GONE
        panelBinding.overlayCameraReviewImg.visibility = View.VISIBLE
        panelBinding.overlayCameraReviewImg.setImageBitmap(state.cameraReviewBitmap)
        panelBinding.cameraLiveBar.visibility = View.GONE
        panelBinding.cameraReviewBar.visibility = View.VISIBLE
        unbindInlineCameraIfNeeded()
      }
      OverlayDisplayMode.PANEL, OverlayDisplayMode.BALL -> {
        panelBinding.cameraContainer.visibility = View.GONE
        panelBinding.overlayCameraReviewImg.setImageDrawable(null)
        unbindInlineCameraIfNeeded()

        val img = state.pendingImage
        if (img != null && state.mode == OverlayDisplayMode.PANEL && !state.isStreaming) {
          panelBinding.imagePreviewContainer.visibility = View.VISIBLE
          if (panelBinding.regionCropView.bitmap !== img) {
            panelBinding.responseScroll.scrollTo(0, 0)
            panelBinding.regionCropView.bitmap = img
          }
          panelBinding.regionCropView.cropEnabled = state.cropEnabled
          panelBinding.regionCropView.setCropRect(state.cropRect)
          panelBinding.btnToggleCrop.alpha = if (state.cropEnabled) 1f else 0.55f
        } else {
          panelBinding.imagePreviewContainer.visibility = View.GONE
          panelBinding.regionCropView.bitmap = null
        }
      }
    }

    if (cameraMode) {
      panelBinding.noticeContainer.visibility = View.GONE
      panelBinding.tvRoutedBadge.visibility = View.GONE
      panelBinding.thinkingHeader.visibility = View.GONE
      panelBinding.tvAnswer.visibility = View.GONE
      return
    }

    // Notices
    if (!state.statusNotice.isNullOrBlank()) {
      panelBinding.noticeContainer.visibility = View.VISIBLE
      panelBinding.tvNotice.text = state.statusNotice
      panelBinding.btnOpenAccessibility.visibility =
        if (state.showAccessibilityGuideButton) View.VISIBLE else View.GONE
    } else {
      panelBinding.noticeContainer.visibility = View.GONE
    }

    if (!state.routedModelBadge.isNullOrBlank()) {
      panelBinding.tvRoutedBadge.visibility = View.VISIBLE
      panelBinding.tvRoutedBadge.text = getString(R.string.routed_model, state.routedModelBadge)
    } else {
      panelBinding.tvRoutedBadge.visibility = View.GONE
    }

    // Thinking (throttled while streaming)
    val nowMs = System.currentTimeMillis()
    val shouldFlushText = !state.isStreaming || nowMs - lastMarkdownRenderMs >= 100L
    if (state.thinkingText.isNotEmpty()) {
      panelBinding.thinkingHeader.visibility = View.VISIBLE
      panelBinding.tvThinkingToggle.text =
        getString(if (state.thinkingExpanded) R.string.thinking_open else R.string.thinking_closed)
      panelBinding.tvThinkingContent.visibility =
        if (state.thinkingExpanded) View.VISIBLE else View.GONE
      if (state.thinkingExpanded && (shouldFlushText || lastRenderedThinking != state.thinkingText)) {
        if (shouldFlushText) {
          panelBinding.tvThinkingContent.text = state.thinkingText
          lastRenderedThinking = state.thinkingText
        }
      }
    } else {
      panelBinding.thinkingHeader.visibility = View.GONE
      lastRenderedThinking = ""
    }

    // Answer (throttled Markwon re-parse during streaming; immediate flush on finish)
    if (state.answerText.isNotEmpty()) {
      panelBinding.tvAnswer.visibility = View.VISIBLE
      if (shouldFlushText && lastRenderedAnswer != state.answerText) {
        markwon.setMarkdown(panelBinding.tvAnswer, state.answerText)
        lastRenderedAnswer = state.answerText
        lastMarkdownRenderMs = nowMs
      }
    } else if (state.isStreaming) {
      panelBinding.tvAnswer.visibility = View.VISIBLE
      panelBinding.tvAnswer.setText(R.string.generating)
      lastRenderedAnswer = ""
    } else {
      panelBinding.tvAnswer.visibility = View.GONE
      lastRenderedAnswer = ""
    }

    // Stop / Copy icon bar
    val showActions = state.isStreaming || state.answerText.isNotEmpty()
    panelBinding.responseActionsBar.visibility = if (showActions) View.VISIBLE else View.GONE
    panelBinding.btnStop.visibility = if (state.isStreaming) View.VISIBLE else View.GONE
    panelBinding.btnCopy.visibility =
      if (!state.isStreaming && state.answerText.isNotEmpty()) View.VISIBLE else View.GONE
  }

  private fun bindInlineCameraIfNeeded() {
    if (lastCameraBound) return
    val hasCameraPerm = ContextCompat.checkSelfPermission(
      this,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasCameraPerm) {
      launchTranslucentCameraFallback()
      return
    }
    lastCameraBound = true
    cameraLifecycleOwner.resume()
    panelBinding.btnCamFlash.setImageResource(R.drawable.ic_action_flash_off)
    cameraController.bindRearCamera(
      previewView = panelBinding.overlayCameraPreview,
      onError = { err ->
        lastCameraBound = false
        cameraController.unbind()
        cameraLifecycleOwner.pause()
        if (CameraFallbackPolicy.shouldUseTranslucentFallback(err)) {
          launchTranslucentCameraFallback()
        } else {
          sessionController.onCameraCancelled()
          Toast.makeText(this, "无法打开后置相机：${err.message ?: "请检查权限"}", Toast.LENGTH_SHORT).show()
        }
      },
    )
  }

  private fun unbindInlineCameraIfNeeded() {
    if (!lastCameraBound) return
    lastCameraBound = false
    cameraController.unbind()
    cameraLifecycleOwner.pause()
  }

  private fun launchTranslucentCameraFallback() {
    unbindInlineCameraIfNeeded()
    awaitingFallbackCamera = true
    if (ballAttached) ballBinding.root.visibility = View.GONE
    if (panelAttached) panelBinding.root.visibility = View.GONE
    sessionController.onCameraCancelled()
    runCatching {
      startActivity(TranslucentCameraActivity.createIntent(this))
    }.onFailure {
      awaitingFallbackCamera = false
      restoreOverlayViewsAfterCapture()
      Toast.makeText(this, "系统拦截了后台打开相机，请在权限管理中开启「后台弹出界面」。", Toast.LENGTH_LONG).show()
    }
  }

  private fun acquireImeFocus() {
    if (focusController.onInputTapped()) {
      panelParams.flags = focusController.currentFlags(basePanelFlags)
      panelParams.softInputMode = focusController.currentSoftInputMode()
      if (panelAttached) {
        runCatching { windowManager.updateViewLayout(panelBinding.root, panelParams) }
      }
    }
    panelBinding.etPrompt.requestFocus()
    panelBinding.etPrompt.post {
      imm.showSoftInput(panelBinding.etPrompt, InputMethodManager.SHOW_IMPLICIT)
    }
  }

  private fun releaseImeFocus(minimize: Boolean = false) {
    imm.hideSoftInputFromWindow(panelBinding.etPrompt.windowToken, 0)
    panelBinding.etPrompt.clearFocus()
    val changed = if (minimize) {
      focusController.onMinimizeOrCollapse()
    } else {
      focusController.onSendOrCloseKeyboard()
    }
    if (changed) {
      panelParams.flags = focusController.currentFlags(basePanelFlags)
      panelParams.softInputMode = focusController.currentSoftInputMode()
      if (panelAttached) {
        runCatching { windowManager.updateViewLayout(panelBinding.root, panelParams) }
      }
    }
  }

  private fun showBallOrPanel(mode: OverlayDisplayMode) {
    if (awaitingFallbackCamera || !isForegroundPromoted) return
    if (mode == OverlayDisplayMode.BALL) {
      removePanelIfAttached()
      if (!ballAttached) {
        runCatching {
          windowManager.addView(ballBinding.root, ballParams)
          ballAttached = true
        }.onFailure { onWindowFailure() }
      }
    } else {
      removeBallIfAttached()
      if (!panelAttached) {
        runCatching {
          windowManager.addView(panelBinding.root, panelParams)
          panelAttached = true
        }.onFailure { onWindowFailure() }
      }
    }
  }

  private fun onWindowFailure() {
    _isRunning.value = false
    Toast.makeText(this, "无法显示悬浮窗，请检查悬浮窗权限。", Toast.LENGTH_LONG).show()
    stopSelf()
  }

  private fun removeBallIfAttached() {
    if (ballAttached) {
      runCatching { windowManager.removeView(ballBinding.root) }
      ballAttached = false
    }
  }

  private fun removePanelIfAttached() {
    if (panelAttached) {
      runCatching { windowManager.removeView(panelBinding.root) }
      panelAttached = false
    }
  }

  private suspend fun hideAllOverlayViewsForCapture() {
    if (ballAttached) ballBinding.root.visibility = View.INVISIBLE
    if (panelAttached) panelBinding.root.visibility = View.INVISIBLE
    awaitNextFrame()
    delay(40L)
  }

  private fun restoreOverlayViewsAfterCapture() {
    if (ballAttached) ballBinding.root.visibility = View.VISIBLE
    if (panelAttached) panelBinding.root.visibility = View.VISIBLE
  }

  private suspend fun awaitNextFrame() = suspendCancellableCoroutine<Unit> { cont ->
    Choreographer.getInstance().postFrameCallback {
      if (cont.isActive) cont.resume(Unit)
    }
  }

  companion object {
    private const val CHANNEL_ID = "floating_overlay_channel"
    private const val NOTIFICATION_ID = 1001
    private const val ACTION_STOP = "com.deepseek.studyhelper.action.STOP_OVERLAY"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      val intent = Intent(context, FloatingOverlayService::class.java)
      ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, FloatingOverlayService::class.java))
    }
  }
}
