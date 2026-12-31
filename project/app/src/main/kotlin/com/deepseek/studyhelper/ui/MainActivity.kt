package com.deepseek.studyhelper.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.deepseek.studyhelper.accessibility.ScreenCaptureAccessibilityService
import com.deepseek.studyhelper.accessibility.ScreenshotCoordinator
import com.deepseek.studyhelper.overlay.FloatingOverlayService
import com.deepseek.studyhelper.StudyHelperApp
import com.deepseek.studyhelper.ui.screens.ApiDialog
import com.deepseek.studyhelper.ui.screens.DashboardScreen
import com.deepseek.studyhelper.ui.screens.HistoryScreen
import com.deepseek.studyhelper.ui.screens.PermissionSnapshot
import com.deepseek.studyhelper.ui.screens.SettingsShortcutsScreen
import com.deepseek.studyhelper.ui.screens.StudyTabs
import com.deepseek.studyhelper.ui.theme.Theme

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels {
    MainViewModel.Factory((application as StudyHelperApp).container)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      Theme {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current

        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
        val history by viewModel.history.collectAsStateWithLifecycle()
        val isServiceRunning by FloatingOverlayService.isRunning.collectAsStateWithLifecycle()
        val isAccessibilityBound by ScreenshotCoordinator.isServiceConnected.collectAsStateWithLifecycle()

        var selectedTab by rememberSaveable { mutableIntStateOf(0) }
        val pages = rememberSaveableStateHolder()
        var showApi by remember { mutableStateOf(false) }
        var permSnapshot by remember {
          mutableStateOf(readPermissions(isAccessibilityBound, apiKey.isNotBlank()))
        }

        val cameraPermLauncher = rememberLauncherForActivityResult(
          ActivityResultContracts.RequestPermission()
        ) {
          permSnapshot = readPermissions(isAccessibilityBound, apiKey.isNotBlank())
        }
        val notifPermLauncher = rememberLauncherForActivityResult(
          ActivityResultContracts.RequestPermission()
        ) {
          permSnapshot = readPermissions(isAccessibilityBound, apiKey.isNotBlank())
        }

        DisposableEffect(lifecycleOwner, isAccessibilityBound, apiKey) {
          permSnapshot = readPermissions(isAccessibilityBound, apiKey.isNotBlank())
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              permSnapshot = readPermissions(isAccessibilityBound, apiKey.isNotBlank())
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        if (showApi) {
          ApiDialog(
            savedKey = apiKey,
            savedBase = settings.baseUrl,
            test = viewModel::testApiConnection,
            dismiss = { showApi = false },
            save = { key, base ->
              viewModel.saveApiKey(key)
              viewModel.updateSettings { it.copy(baseUrl = base) }
              showApi = false
            },
          )
        }

        Scaffold(bottomBar = { StudyTabs(selectedTab) { selectedTab = it } }) { padding ->
          Box(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
          ) {
            Box(Modifier.widthIn(max = 620.dp)) {
              pages.SaveableStateProvider(selectedTab) {
                when (selectedTab) {
                  0 -> DashboardScreen(
                    isServiceRunning = isServiceRunning,
                    permissions = permSnapshot,
                    onToggleService = {
                      if (isServiceRunning) {
                        FloatingOverlayService.stop(context)
                      } else {
                        if (!Settings.canDrawOverlays(context)) {
                          Toast.makeText(context, "请先开启「悬浮窗权限」", Toast.LENGTH_SHORT).show()
                          openOverlayPermission()
                        } else {
                          FloatingOverlayService.start(context)
                        }
                      }
                    },
                    onRequestOverlay = { openOverlayPermission() },
                    onOpenAccessibility = {
                      runCatching {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                      }
                    },
                    onRequestCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                    onRequestNotification = {
                      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                      }
                    },
                    onRequestBatteryWhitelist = { openBatteryWhitelist() },
                    onJumpToSettings = { showApi = true },
                  )
                  1 -> SettingsShortcutsScreen(
                    settings = settings,
                    hasApiKey = apiKey.isNotBlank(),
                    onOpenApi = { showApi = true },
                    onUpdateSettings = viewModel::updateSettings,
                    onUpsertShortcut = viewModel::upsertShortcut,
                    onMoveShortcut = viewModel::moveShortcut,
                    onDeleteShortcut = viewModel::deleteShortcut,
                  )
                  2 -> HistoryScreen(
                    items = history,
                    onDeleteItem = viewModel::deleteHistory,
                    onClearAll = viewModel::clearHistory,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  private fun readPermissions(
    accessibilityBound: Boolean,
    apiKeyConfigured: Boolean,
  ): PermissionSnapshot {
    val overlay = Settings.canDrawOverlays(this)
    val a11yEnabled = ScreenCaptureAccessibilityService.isEnabledInSettings(this)
    val camera = ContextCompat.checkSelfPermission(
      this,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
    val pm = getSystemService(POWER_SERVICE) as PowerManager
    val batteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)

    return PermissionSnapshot(
      overlayGranted = overlay,
      accessibilityEnabled = a11yEnabled,
      accessibilityBound = accessibilityBound,
      cameraGranted = camera,
      notificationGranted = notif,
      ignoringBatteryOpt = batteryIgnored,
      apiKeyConfigured = apiKeyConfigured,
    )
  }

  private fun openOverlayPermission() {
    runCatching {
      startActivity(
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.fromParts("package", packageName, null),
        )
      )
    }
  }

  private fun openBatteryWhitelist() {
    runCatching {
      startActivity(
        Intent(
          Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
          Uri.fromParts("package", packageName, null),
        )
      )
    }.onFailure {
      runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
  }
}
