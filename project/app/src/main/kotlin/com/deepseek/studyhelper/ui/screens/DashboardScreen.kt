package com.deepseek.studyhelper.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.oem.OemHelper
import com.deepseek.studyhelper.R

data class PermissionSnapshot(
  val overlayGranted: Boolean,
  val accessibilityEnabled: Boolean,
  val accessibilityBound: Boolean,
  val cameraGranted: Boolean,
  val notificationGranted: Boolean,
  val ignoringBatteryOpt: Boolean,
  val apiKeyConfigured: Boolean,
)

@Composable
fun DashboardScreen(
  isServiceRunning: Boolean,
  permissions: PermissionSnapshot,
  onToggleService: () -> Unit,
  onRequestOverlay: () -> Unit,
  onOpenAccessibility: () -> Unit,
  onRequestCamera: () -> Unit,
  onRequestNotification: () -> Unit,
  onRequestBatteryWhitelist: () -> Unit,
  onJumpToSettings: () -> Unit,
) {
  var help by rememberSaveable { mutableStateOf(false) }
  val p = permissions
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
    PageTitle("搜题助手") {
      IconButton(onClick = { help = true }) {
        Icon(Icons.AutoMirrored.Outlined.HelpOutline, "使用帮助", tint = MaterialTheme.colorScheme.primary)
      }
    }
    Group {
      Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            Modifier.size(54.dp).background(
              Brush.linearGradient(listOf(Color(0xFF52C6FF), Color(0xFF007AFF), Color(0xFF4752E4))),
              CircleShape,
            ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(painterResource(R.drawable.ic_shortcut_spark), null, Modifier.size(30.dp), tint = Color.White)
          }
          Column(Modifier.padding(start = 14.dp)) {
            Text("悬浮助手", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Spacer(Modifier.size(7.dp).background(
                if (isServiceRunning) Color(0xFF30C467) else MaterialTheme.colorScheme.outline, CircleShape,
              ))
              Text(
                when {
                  isServiceRunning -> "运行中 · 轻点悬浮球提问"
                  !p.overlayGranted -> "未开启 · 需要悬浮窗权限"
                  else -> "未开启 · 可在其他应用中提问"
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        val needsOverlay = !isServiceRunning && !p.overlayGranted
        Button(
          onClick = if (needsOverlay) onRequestOverlay else onToggleService,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          shape = MaterialTheme.shapes.medium,
          colors = if (isServiceRunning) ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ) else ButtonDefaults.buttonColors(),
        ) {
          Text(when {
            needsOverlay -> "允许显示悬浮窗"
            isServiceRunning -> "关闭悬浮助手"
            else -> "开启悬浮助手"
          })
        }
      }
    }
    Group("搜题设置") {
      SettingRow(
        "DeepSeek API", Icons.Rounded.Key, Color(0xFF087EED),
        value = if (p.apiKeyConfigured) "已配置" else "去配置", onClick = onJumpToSettings,
      )
      InsetDivider()
      SettingRow(
        "截屏搜题", Icons.Rounded.CropFree, Color(0xFF6158DB),
        value = when {
          p.accessibilityBound -> "已连接"
          p.accessibilityEnabled -> "等待连接"
          else -> "去开启"
        },
        onClick = if (p.accessibilityBound) null else onOpenAccessibility,
      )
      InsetDivider()
      SettingRow(
        "拍照搜题", Icons.Rounded.PhotoCamera, Color(0xFF71717C),
        value = if (p.cameraGranted) "已允许" else "去授权",
        onClick = if (p.cameraGranted) null else onRequestCamera,
      )
    }
    Text(
      "配置密钥后即可打字提问，截屏和拍照按需开启。",
      Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
      style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Group("后台运行") {
      SettingRow(
        "服务通知", Icons.Rounded.Notifications, Color(0xFFEB4947),
        value = if (p.notificationGranted) "已允许" else "去授权",
        onClick = if (p.notificationGranted) null else onRequestNotification,
      )
      InsetDivider()
      SettingRow(
        "电池优化", Icons.Rounded.BatteryFull, Color(0xFF27B766),
        value = if (p.ignoringBatteryOpt) "无限制" else "调整",
        onClick = if (p.ignoringBatteryOpt) null else onRequestBatteryWhitelist,
      )
      InsetDivider()
      DeviceGuide()
    }
    Spacer(Modifier.height(32.dp))
  }

  if (help) {
    AlertDialog(
      onDismissRequest = { help = false },
      title = { Text("如何搜题") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Text("1. 配置 DeepSeek API 密钥，允许显示悬浮窗，然后开启助手。")
          Text("2. 在题目所在页面轻点悬浮球。输入问题，或用截屏按钮框选题目、用相机拍照。")
          Text("3. 点向上箭头发送。提问和图片会发往设置中的接口，回答保存在本机。")
          Text("长按快捷图标查看用途。「截屏直发」会立即发送整屏。换题时点清空图标，避免带上之前的对话。")
        }
      },
      confirmButton = { TextButton(onClick = { help = false }) { Text("知道了") } },
    )
  }
}

@Composable
private fun DeviceGuide() {
  val context = LocalContext.current
  var expanded by rememberSaveable { mutableStateOf(false) }
  SettingRow(
    "系统设置指引", Icons.Rounded.Tune, Color(0xFFF18C26),
    onClick = { expanded = !expanded },
  ) {
    Icon(
      if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
      if (expanded) "收起" else "展开", tint = MaterialTheme.colorScheme.outline,
    )
  }
  AnimatedVisibility(expanded) {
    val brand = remember { OemHelper.detectBrand() }
    val guide = remember(brand) { OemHelper.getChecklistFor(brand) }
    val actions = remember(context, brand) { OemHelper.createSettingsIntents(context, brand) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
      Text(guide.title, style = MaterialTheme.typography.titleMedium)
      guide.steps.forEach {
        Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
      }
      actions.forEach { action ->
        TextButton(onClick = {
          if (!OemHelper.launchFirstAvailable(context, action.candidateIntents)) {
            Toast.makeText(context, "请在系统设置中手动打开", Toast.LENGTH_SHORT).show()
          }
        }) { Text(action.label) }
      }
    }
  }
}
