package com.deepseek.studyhelper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutActionMode
import com.deepseek.studyhelper.data.model.ShortcutIconCatalog
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsShortcutsScreen(
  settings: AppSettings,
  hasApiKey: Boolean,
  onOpenApi: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onUpsertShortcut: (PanelShortcut) -> Unit,
  onMoveShortcut: (Int, Int) -> Unit,
  onDeleteShortcut: (String) -> Unit,
) {
  var modelDialog by rememberSaveable { mutableStateOf(false) }
  var editing by remember { mutableStateOf<PanelShortcut?>(null) }
  var deleting by remember { mutableStateOf<PanelShortcut?>(null) }
  var opacity by remember(settings.overlayOpacity) { mutableFloatStateOf(settings.overlayOpacity) }

  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
    PageTitle("设置")
    Group {
      SettingRow(
        "DeepSeek API", Icons.Rounded.Key, Color(0xFF087EED),
        value = if (hasApiKey) "已配置" else "去配置", onClick = onOpenApi,
      )
      InsetDivider()
      SettingRow(
        "模型与提示词", Icons.Rounded.AutoAwesome, Color(0xFF7559DE),
        detail = settings.defaultModel, onClick = { modelDialog = true },
      )
      InsetDivider()
      SettingRow("深度思考", Icons.Rounded.Lightbulb, Color(0xFFF19A19)) {
        Switch(
          checked = settings.thinkingEnabled,
          onCheckedChange = { enabled -> onUpdateSettings { it.copy(thinkingEnabled = enabled) } },
          colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF26B964), checkedThumbColor = Color.White),
        )
      }
    }
    Group("悬浮窗") {
      Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("不透明度", Modifier.weight(1f))
          Text("${(opacity * 100).roundToInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
          thumb = {
            Spacer(Modifier.size(26.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape)
              .border(1.dp, Color(0x26000000), CircleShape))
          },
          track = {
            val range = AppSettings.MAX_OVERLAY_OPACITY - AppSettings.MIN_OVERLAY_OPACITY
            Box(Modifier.fillMaxWidth().height(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape)) {
              Spacer(Modifier.fillMaxWidth((opacity - AppSettings.MIN_OVERLAY_OPACITY) / range)
                .fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
            }
          },
          value = opacity, onValueChange = { opacity = it },
          onValueChangeFinished = { onUpdateSettings { it.copy(overlayOpacity = opacity) } },
          valueRange = AppSettings.MIN_OVERLAY_OPACITY..AppSettings.MAX_OVERLAY_OPACITY,
        )
      }
    }
    Group("快捷指令") {
      settings.shortcuts.forEachIndexed { index, shortcut ->
        key(shortcut.id) {
          var menu by remember { mutableStateOf(false) }
          Row(
            Modifier.fillMaxWidth().clickable { editing = shortcut }
              .padding(start = 15.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              painterResource(ShortcutIconCatalog.resolve(shortcut.iconKey).drawableRes), null,
              Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                .padding(7.dp),
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
              Text(shortcut.settingName, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(modeLabel(shortcut.actionMode), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
              IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreHoriz, "管理${shortcut.settingName}", tint = MaterialTheme.colorScheme.primary)
              }
              DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("编辑") }, onClick = { menu = false; editing = shortcut })
                DropdownMenuItem(text = { Text("上移") }, enabled = index > 0,
                  onClick = { menu = false; onMoveShortcut(index, index - 1) })
                DropdownMenuItem(text = { Text("下移") }, enabled = index < settings.shortcuts.lastIndex,
                  onClick = { menu = false; onMoveShortcut(index, index + 1) })
                DropdownMenuItem(text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                  onClick = { menu = false; deleting = shortcut })
              }
            }
          }
          InsetDivider(61)
        }
      }
      Row(
        Modifier.fillMaxWidth().clickable {
          editing = PanelShortcut(
            id = "sc_${UUID.randomUUID()}", iconKey = ShortcutIconCatalog.DEFAULT_ICON_KEY,
            settingName = "", promptText = "", actionMode = ShortcutActionMode.SCREENSHOT_AND_CROP,
          )
        }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.AddCircle, null, Modifier.padding(horizontal = 4.dp), tint = MaterialTheme.colorScheme.primary)
        Text("添加快捷指令", Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.primary)
      }
    }
    Text(
      "点指令可编辑，右侧菜单可排序或删除。\n截屏直发会将整个屏幕发送给当前接口。",
      Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(24.dp))
  }

  if (modelDialog) {
    ModelDialog(settings, dismiss = { modelDialog = false }) { model, vision, prompt ->
      onUpdateSettings { it.copy(defaultModel = model, visionFallbackModel = vision, systemPrompt = prompt) }
      modelDialog = false
    }
  }
  editing?.let { shortcut ->
    ShortcutEditDialog(shortcut, onDismiss = { editing = null }) {
      onUpsertShortcut(it)
      editing = null
    }
  }
  deleting?.let { shortcut ->
    ConfirmDelete("删除快捷指令？", "将从悬浮窗移除「${shortcut.settingName}」。", { deleting = null }) {
      onDeleteShortcut(shortcut.id)
    }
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
    title = { Text("快捷指令") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("悬浮窗图标", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ShortcutIconCatalog.all().forEach { meta ->
            val selected = iconKey == meta.key
            Box(
              modifier = Modifier
                .size(48.dp)
                .background(
                  if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                  RoundedCornerShape(12.dp),
                )
                .clickable { iconKey = meta.key },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                painter = painterResource(meta.drawableRes),
                contentDescription = meta.label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("名称") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = { Text("提示词") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )

        Text("触发方式", style = MaterialTheme.typography.labelMedium)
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
  ShortcutActionMode.SEND_TEXT_OR_ATTACHED_IMAGE -> "使用已附图片或文字"
}
