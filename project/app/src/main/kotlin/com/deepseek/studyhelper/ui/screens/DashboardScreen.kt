package com.deepseek.studyhelper.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.oem.OemHelper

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
  val context = LocalContext.current
  val oemBrand = OemHelper.detectBrand()
  val checklist = OemHelper.getChecklistFor(oemBrand)
  val oemActions = OemHelper.createSettingsIntents(context, oemBrand)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Master toggle card
    Card(
      colors = CardDefaults.cardColors(
        containerColor = if (isServiceRunning) {
          MaterialTheme.colorScheme.primaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceVariant
        }
      ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = if (isServiceRunning) "悬浮助手运行中" else "悬浮助手未开启",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = if (isServiceRunning) {
            "切换到任意应用即可点击悬浮球使用截屏、后置拍照与快捷指令提问。"
          } else {
            "请先完成下方必要权限授权，再从本界面一键开启悬浮球。"
          },
          style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = onToggleService,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isServiceRunning) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.primary
            }
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = if (isServiceRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isServiceRunning) "关闭悬浮助手" else "开启悬浮助手")
        }
      }
    }

    // Permission checklist card
    Card(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("权限与状态体检", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        PermissionRow(
          title = "悬浮窗权限（显示在其他应用上层）",
          granted = permissions.overlayGranted,
          actionLabel = "去开启",
          onAction = onRequestOverlay,
        )
        PermissionRow(
          title = if (permissions.accessibilityBound) {
            "无障碍静默截屏服务（已连接）"
          } else if (permissions.accessibilityEnabled) {
            "无障碍静默截屏服务（已勾选，等待系统绑定）"
          } else {
            "无障碍静默截屏服务（未开启）"
          },
          granted = permissions.accessibilityBound || permissions.accessibilityEnabled,
          actionLabel = "去设置",
          onAction = onOpenAccessibility,
        )
        PermissionRow(
          title = "后置相机权限",
          granted = permissions.cameraGranted,
          actionLabel = "去授权",
          onAction = onRequestCamera,
        )
        PermissionRow(
          title = "通知权限（Android 13+ 前台常驻）",
          granted = permissions.notificationGranted,
          actionLabel = "去授权",
          onAction = onRequestNotification,
        )
        PermissionRow(
          title = "电池无限制（防后台查杀）",
          granted = permissions.ignoringBatteryOpt,
          actionLabel = "去设置",
          onAction = onRequestBatteryWhitelist,
        )
        PermissionRow(
          title = "DeepSeek API Key",
          granted = permissions.apiKeyConfigured,
          actionLabel = "去填写",
          onAction = onJumpToSettings,
        )
      }
    }

    // OEM-specific guide card (vivo / realme / Xiaomi)
    Card(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "${checklist.title}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        checklist.steps.forEachIndexed { index, step ->
          Text(
            text = "${index + 1}. $step",
            style = MaterialTheme.typography.bodySmall,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        oemActions.forEach { action ->
          OutlinedButton(
            onClick = { OemHelper.launchFirstAvailable(context, action.candidateIntents) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(action.label)
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionRow(
  title: String,
  granted: Boolean,
  actionLabel: String,
  onAction: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
      contentDescription = null,
      tint = if (granted) Color(0xFF16A34A) else Color(0xFFD97706),
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.weight(1f),
    )
    if (!granted) {
      Spacer(modifier = Modifier.width(8.dp))
      OutlinedButton(onClick = onAction) {
        Text(actionLabel, style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}
