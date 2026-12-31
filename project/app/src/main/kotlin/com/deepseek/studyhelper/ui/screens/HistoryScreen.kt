package com.deepseek.studyhelper.ui.screens

import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.data.history.HistoryEntity
import com.deepseek.studyhelper.data.history.HistoryRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun filterHistory(items: List<HistoryEntity>, query: String): List<HistoryEntity> {
  val term = query.trim()
  if (term.isEmpty()) return items
  return items.filter { it.prompt.contains(term, true) || it.answerText.contains(term, true) }
}

@Composable
fun HistoryScreen(
  items: List<HistoryEntity>,
  onDeleteItem: (Long) -> Unit,
  onClearAll: () -> Unit,
) {
  val context = LocalContext.current
  var query by rememberSaveable { mutableStateOf("") }
  var confirmClear by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<HistoryEntity?>(null) }
  val matches = remember(items, query) { filterHistory(items, query) }
  val scroll = rememberLazyListState()
  var expanded by rememberSaveable { mutableStateOf<Long?>(null) }

  Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
    PageTitle("历史记录") {
      if (items.isNotEmpty()) {
        TextButton(onClick = { confirmClear = true }) { Text("清空") }
      }
    }
    if (items.isNotEmpty()) {
      TextField(
        value = query, onValueChange = {
          query = it
          scroll.requestScrollToItem(0)
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("搜索题目或回答") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({
          IconButton(onClick = { query = ""; scroll.requestScrollToItem(0) }) {
            Icon(Icons.Rounded.Cancel, "清除搜索")
          }
        }),
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedIndicatorColor = Color.Transparent, focusedIndicatorColor = Color.Transparent,
        ),
      )
      Text(
        if (query.isBlank()) "本机保留最近 ${HistoryRepository.DEFAULT_MAX_KEEP} 条记录" else "找到 ${matches.size} 条记录",
        Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (matches.isEmpty()) {
      Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
      ) {
        Icon(if (items.isEmpty()) Icons.Rounded.History else Icons.Rounded.Search, null,
          Modifier.size(52.dp), tint = MaterialTheme.colorScheme.outline)
        Text(if (items.isEmpty()) "还没有记录" else "没有匹配的记录", style = MaterialTheme.typography.titleMedium)
        Text(if (items.isEmpty()) "用悬浮球提问后，回答会保存在这里。" else "试试更短的关键词。",
          style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      LazyColumn(
        state = scroll, contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(matches, key = { it.id }) { entry ->
          HistoryCard(
            entry, expanded = expanded == entry.id,
            toggle = { expanded = if (expanded == entry.id) null else entry.id },
            copy = {
              val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              clipboard.setPrimaryClip(ClipData.newPlainText("DeepSeek 回答", entry.answerText))
              Toast.makeText(context, "已复制回答", Toast.LENGTH_SHORT).show()
            },
            delete = { pendingDelete = entry },
          )
        }
      }
    }
  }
  if (confirmClear) {
    ConfirmDelete("清空所有记录？", "将永久删除本机的全部问答和缩略图，包括未显示的记录。",
      { confirmClear = false }, { query = ""; onClearAll() })
  }
  pendingDelete?.let { entry ->
    ConfirmDelete("删除这条记录？", entry.prompt.take(80), { pendingDelete = null }) { onDeleteItem(entry.id) }
  }
}

@Composable
private fun HistoryCard(
  entry: HistoryEntity,
  expanded: Boolean,
  toggle: () -> Unit,
  copy: () -> Unit,
  delete: () -> Unit,
) {
  val time = remember(entry.timestamp) {
    SimpleDateFormat("MM月dd日 HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
  }
  val path = entry.imageThumbnailPath
  val thumb by produceState<ImageBitmap?>(null, path) {
    value = if (path == null) null else withContext(Dispatchers.IO) {
      runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
    }
  }
  Surface(shape = MaterialTheme.shapes.large) {
    Column(Modifier.fillMaxWidth().clickable(onClick = toggle).padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        thumb?.let {
          Image(it, "题目缩略图", Modifier.size(48.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
          Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
          Text(entry.prompt, style = MaterialTheme.typography.titleMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
          Text("$time · ${entry.model}", Modifier.padding(top = 3.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
          if (expanded) "收起回答" else "展开回答", tint = MaterialTheme.colorScheme.outline)
      }
      Spacer(Modifier.height(12.dp))
      if (expanded) {
        SelectionContainer { Text(entry.answerText.ifBlank { "没有回答内容" }, style = MaterialTheme.typography.bodyMedium) }
        if (entry.reasoningText.isNotBlank()) {
          var showThinking by remember { mutableStateOf(false) }
          TextButton(onClick = { showThinking = !showThinking }) {
            Text(if (showThinking) "收起思考过程" else "查看思考过程")
          }
          if (showThinking) Text(entry.reasoningText, style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
          TextButton(onClick = copy, enabled = entry.answerText.isNotBlank()) { Text("复制回答") }
          TextButton(onClick = delete) { Text("删除", color = MaterialTheme.colorScheme.error) }
        }
      } else {
        Text(entry.answerText.ifBlank { "没有回答内容" }, style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}
