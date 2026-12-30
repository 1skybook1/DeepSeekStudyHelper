package com.deepseek.studyhelper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutActionMode
import com.deepseek.studyhelper.data.model.ShortcutIconCatalog
import com.deepseek.studyhelper.ui.ConnectionTestState
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsShortcutsScreen(
  settings: AppSettings,
  savedApiKey: String,
  connectionState: ConnectionTestState,
  onSaveApiKey: (String) -> Unit,
  onTestConnection: (baseUrl: String, apiKey: String) -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onUpsertShortcut: (PanelShortcut) -> Unit,
  onMoveShortcut: (Int, Int) -> Unit,
  onDeleteShortcut: (String) -> Unit,
) {
  var keyDraft by remember(savedApiKey) { mutableStateOf(savedApiKey) }
  var showKey by remember { mutableStateOf(false) }
  var baseUrlDraft by remember(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
  var modelDraft by remember(settings.defaultModel) { mutableStateOf(settings.defaultModel) }
  var visionFallbackDraft by remember(settings.visionFallbackModel) {
    mutableStateOf(settings.visionFallbackModel)
  }
  var systemPromptDraft by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }
  var editingShortcut by remember { mutableStateOf<PanelShortcut?>(null) }
  var showShortcutDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // DeepSeek API card
    Card(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("DeepSeek API 设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        OutlinedTextField(
          value = keyDraft,
          onValueChange = { keyDraft = it },
          label = { Text("API Key（加密存储）") },
          singleLine = true,
          visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
              Icon(
                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (showKey) "隐藏" else "显示",
              )
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = baseUrlDraft,
          onValueChange = { baseUrlDraft = it },
          label = { Text("Base URL") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              onSaveApiKey(keyDraft)
              onUpdateSettings { it.copy(baseUrl = baseUrlDraft) }
            },
            modifier = Modifier.weight(1f),
          ) {
            Text("保存密钥与地址")
          }
          OutlinedButton(
            onClick = {
              onSaveApiKey(keyDraft)
              onUpdateSettings { it.copy(baseUrl = baseUrlDraft) }
              onTestConnection(baseUrlDraft, keyDraft)
            },
            enabled = connectionState !is ConnectionTestState.Testing,
            modifier = Modifier.weight(1f),
          ) {
            if (connectionState is ConnectionTestState.Testing) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
              Text("测试连通性")
            }
          }
        }

        when (connectionState) {
          is ConnectionTestState.Success -> Text(
            text = connectionState.message,
            color = Color(0xFF16A34A),
            style = MaterialTheme.typography.bodySmall,
          )
          is ConnectionTestState.Failure -> Text(
            text = connectionState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
          else -> Unit
        }
      }
    }

    // Model & behavior card
    Card(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("模型与回答策略（悬浮窗仅调用）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(AppSettings.DEFAULT_MODEL, AppSettings.TEXT_REASONING_MODEL).forEach { preset ->
            FilterChip(
              selected = modelDraft == preset,
              onClick = {
                modelDraft = preset
                onUpdateSettings { it.copy(defaultModel = preset) }
              },
              label = {
                Text(
                  if (preset == AppSettings.DEFAULT_MODEL) "deepseek-flash（图文）" else "deepseek-v4-pro（纯文）"
                )
              },
            )
          }
        }

        OutlinedTextField(
          value = modelDraft,
          onValueChange = { modelDraft = it },
          label = { Text("默认模型名称（可自定义）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = visionFallbackDraft,
          onValueChange = { visionFallbackDraft = it },
          label = { Text("带图自动切换视觉模型") },
          supportingText = { Text("当默认模型为纯文本时，截屏/拍照提问会自动切换至此模型。") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("深度思考模式（Thinking）", style = MaterialTheme.typography.bodyMedium)
            Text("开启后可在悬浮窗展开查看 reasoning_content 推理过程", style = MaterialTheme.typography.bodySmall)
          }
          Switch(
            checked = settings.thinkingEnabled,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(thinkingEnabled = enabled) } },
          )
        }

        OutlinedTextField(
          value = systemPromptDraft,
          onValueChange = { systemPromptDraft = it },
          label = { Text("系统提示词（System Prompt）") },
          minLines = 2,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth(),
        )

        Column {
          Text("悬浮窗透明度：${(settings.overlayOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.overlayOpacity,
            onValueChange = { value -> onUpdateSettings { it.copy(overlayOpacity = value) } },
            valueRange = AppSettings.MIN_OVERLAY_OPACITY..AppSettings.MAX_OVERLAY_OPACITY,
          )
        }

        Button(
          onClick = {
            onUpdateSettings {
              it.copy(
                defaultModel = modelDraft,
                visionFallbackModel = visionFallbackDraft,
                systemPrompt = systemPromptDraft,
              )
            }
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("保存模型与提示词设置")
        }
      }
    }

    // Custom Panel Shortcut Icons card
    Card(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("面板快捷指令图标", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("悬浮面板底部仅展示纯图标，点击直接触发对应动作", style = MaterialTheme.typography.bodySmall)
          }
          OutlinedButton(
            onClick = {
              editingShortcut = PanelShortcut(
                id = "sc_${UUID.randomUUID().toString().take(8)}",
                iconKey = ShortcutIconCatalog.DEFAULT_ICON_KEY,
                settingName = "",
                promptText = "",
                actionMode = ShortcutActionMode.SCREENSHOT_AND_SEND,
              )
              showShortcutDialog = true
            },
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("新增")
          }
        }

        if (settings.shortcuts.isEmpty()) {
          Text("暂无快捷指令图标，点击右上角「新增」添加。", style = MaterialTheme.typography.bodySmall)
        } else {
          settings.shortcuts.forEachIndexed { index, shortcut ->
            val iconMeta = ShortcutIconCatalog.resolve(shortcut.iconKey)
            if (index > 0) HorizontalDivider()
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .background(Color(0xFF1E293B), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  painter = painterResource(iconMeta.drawableRes),
                  contentDescription = shortcut.settingName,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(shortcut.settingName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                  text = "${modeLabel(shortcut.actionMode)} · ${shortcut.promptText.take(28)}",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              IconButton(
                onClick = { onMoveShortcut(index, index - 1) },
                enabled = index > 0,
              ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onMoveShortcut(index, index + 1) },
                enabled = index < settings.shortcuts.lastIndex,
              ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = {
                  editingShortcut = shortcut
                  showShortcutDialog = true
                },
              ) {
                Icon(Icons.Default.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { onDeleteShortcut(shortcut.id) }) {
                Icon(Icons.Default.Delete, contentDescription = "删除", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }

  if (showShortcutDialog && editingShortcut != null) {
    ShortcutEditDialog(
      initial = editingShortcut!!,
      onDismiss = { showShortcutDialog = false },
      onSave = { updated ->
        onUpsertShortcut(updated)
        showShortcutDialog = false
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutEditDialog(
  initial: PanelShortcut,
  onDismiss: () -> Unit,
  onSave: (PanelShortcut) -> Unit,
) {
  var name by remember(initial) { mutableStateOf(initial.settingName) }
  var prompt by remember(initial) { mutableStateOf(initial.promptText) }
  var iconKey by remember(initial) { mutableStateOf(initial.iconKey) }
  var actionMode by remember(initial) { mutableStateOf(initial.actionMode) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("配置快捷指令图标") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("选择悬浮面板显示的纯图标：", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ShortcutIconCatalog.all().forEach { meta ->
            val selected = iconKey == meta.key
            Box(
              modifier = Modifier
                .size(40.dp)
                .background(
                  color = if (selected) MaterialTheme.colorScheme.primary else Color(0xFF1E293B),
                  shape = RoundedCornerShape(10.dp),
                )
                .border(
                  width = if (selected) 2.dp else 0.dp,
                  color = if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent,
                  shape = RoundedCornerShape(10.dp),
                )
                .clickable { iconKey = meta.key },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(meta.drawableRes),
                contentDescription = meta.label,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("设置备注名（仅在本页显示）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = { Text("发送给 DeepSeek 的指令") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("触发方式：", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ShortcutActionMode.entries.forEach { mode ->
            FilterChip(
              selected = actionMode == mode,
              onClick = { actionMode = mode },
              label = { Text(modeLabel(mode)) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (prompt.isNotBlank()) {
            onSave(
              initial.copy(
                iconKey = iconKey,
                settingName = name.trim().ifBlank { "快捷指令" },
                promptText = prompt.trim(),
                actionMode = actionMode,
              )
            )
          }
        },
        enabled = prompt.isNotBlank(),
      ) {
        Text("保存")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}

private fun modeLabel(mode: ShortcutActionMode): String = when (mode) {
  ShortcutActionMode.SCREENSHOT_AND_SEND -> "截屏直发"
  ShortcutActionMode.SCREENSHOT_AND_CROP -> "截屏框选"
  ShortcutActionMode.SEND_TEXT_OR_ATTACHED_IMAGE -> "当前图/纯文"
}
