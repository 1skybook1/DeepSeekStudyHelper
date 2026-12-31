package com.deepseek.studyhelper.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.deepseek.studyhelper.data.model.AppSettings
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun validApiBase(base: String): Boolean {
  val url = base.trim().toHttpUrlOrNull() ?: return false
  return url.isHttps && url.username.isEmpty() && url.password.isEmpty() &&
    url.query == null && url.fragment == null
}

@Composable
internal fun ApiDialog(
  savedKey: String,
  savedBase: String,
  test: suspend (String, String) -> Result<Unit>,
  dismiss: () -> Unit,
  save: (String, String) -> Unit,
) {
  // Never put credentials in the activity's saved state.
  var key by remember { mutableStateOf(savedKey) }
  var base by remember { mutableStateOf(savedBase) }
  var visible by remember { mutableStateOf(false) }
  var testing by remember { mutableStateOf(false) }
  var result by remember(key, base) { mutableStateOf<Result<Unit>?>(null) }
  val scope = rememberCoroutineScope()
  val valid = validApiBase(base)
  val address = base.trim().trimEnd('/')
  AlertDialog(
    onDismissRequest = dismiss,
    properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    title = { Text("DeepSeek API") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = key, onValueChange = { key = it }, singleLine = true, enabled = !testing,
          label = { Text("API 密钥") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
              Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                if (visible) "隐藏密钥" else "显示密钥")
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = base, onValueChange = { base = it }, singleLine = true, enabled = !testing,
          label = { Text("接口地址") }, isError = !valid,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          modifier = Modifier.fillMaxWidth(),
        )
        if (!valid) {
          Text("请输入不含账号、参数或片段的 HTTPS 地址。", color = MaterialTheme.colorScheme.error)
        } else if (address != AppSettings.DEFAULT_BASE_URL) {
          Text("自定义接口会收到密钥和提问内容，请确认你信任该地址。", color = MaterialTheme.colorScheme.error)
        }
        Text("密钥在本机加密保存。测试只获取模型列表，不会修改已保存的配置。",
          style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
          onClick = {
            testing = true
            result = null
            scope.launch {
              try {
                result = test(address, key.trim())
              } finally {
                testing = false
              }
            }
          },
          enabled = valid && key.isNotBlank() && !testing, modifier = Modifier.fillMaxWidth(),
        ) {
          if (testing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
          else Text("测试连接")
        }
        result?.let {
          Text(
            it.exceptionOrNull()?.message ?: "连接成功，已获取模型列表。",
            color = if (it.isSuccess) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
    confirmButton = {
      TextButton(onClick = { save(key.trim(), address) }, enabled = valid && !testing) {
        Text(if (key.isBlank() && savedKey.isNotBlank()) "清除密钥" else "保存")
      }
    },
  )
}

@Composable
internal fun ModelDialog(
  settings: AppSettings,
  dismiss: () -> Unit,
  save: (String, String, String) -> Unit,
) {
  var model by rememberSaveable { mutableStateOf(settings.defaultModel) }
  var vision by rememberSaveable { mutableStateOf(settings.visionFallbackModel) }
  var prompt by rememberSaveable { mutableStateOf(settings.systemPrompt) }
  AlertDialog(
    onDismissRequest = dismiss,
    title = { Text("模型与提示词") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(model == AppSettings.DEFAULT_MODEL, { model = AppSettings.DEFAULT_MODEL },
            label = { Text("Flash 图文") }, modifier = Modifier.weight(1f))
          FilterChip(model == AppSettings.TEXT_REASONING_MODEL, { model = AppSettings.TEXT_REASONING_MODEL },
            label = { Text("Pro 文字") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(model, { model = it }, label = { Text("默认模型") }, singleLine = true)
        OutlinedTextField(vision, { vision = it }, label = { Text("图像模型") }, singleLine = true,
          supportingText = { Text("使用 Pro 时，带图对话自动切换到此模型。") })
        OutlinedTextField(prompt, { prompt = it }, label = { Text("系统提示词") }, minLines = 3, maxLines = 6)
      }
    },
    dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
    confirmButton = {
      TextButton(onClick = { save(model, vision, prompt) }, enabled = model.isNotBlank() && vision.isNotBlank()) {
        Text("保存")
      }
    },
  )
}
