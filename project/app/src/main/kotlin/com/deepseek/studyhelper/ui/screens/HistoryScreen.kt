package com.deepseek.studyhelper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deepseek.studyhelper.data.history.HistoryEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
  items: List<HistoryEntity>,
  onDeleteItem: (Long) -> Unit,
  onClearAll: () -> Unit,
) {
  val context = LocalContext.current
  var confirmClear by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "本地记录（自动保留最近 100 条）",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      if (items.isNotEmpty()) {
        OutlinedButton(onClick = { confirmClear = true }) {
          Text("清空")
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (items.isEmpty()) {
      Text("暂无搜题或问答记录。", style = MaterialTheme.typography.bodyMedium)
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { entry ->
          HistoryCard(
            entry = entry,
            onCopy = {
              val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cb.setPrimaryClip(ClipData.newPlainText("DeepSeek回答", entry.answerText))
              Toast.makeText(context, "已复制回答", Toast.LENGTH_SHORT).show()
            },
            onDelete = { onDeleteItem(entry.id) },
          )
        }
      }
    }
  }

  if (confirmClear) {
    AlertDialog(
      onDismissRequest = { confirmClear = false },
      title = { Text("清空历史记录") },
      text = { Text("确定删除所有本地历史问答与缩略图吗？此操作无法撤销。") },
      confirmButton = {
        TextButton(onClick = {
          onClearAll()
          confirmClear = false
        }) { Text("确定清空") }
      },
      dismissButton = {
        TextButton(onClick = { confirmClear = false }) { Text("取消") }
      },
    )
  }
}

@Composable
private fun HistoryCard(
  entry: HistoryEntity,
  onCopy: () -> Unit,
  onDelete: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val formattedTime = remember(entry.timestamp) {
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(entry.timestamp))
  }
  val thumbBitmap = remember(entry.imageThumbnailPath) {
    val path = entry.imageThumbnailPath ?: return@remember null
    val file = File(path)
    if (file.exists()) runCatching { BitmapFactory.decodeFile(path) }.getOrNull() else null
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { expanded = !expanded },
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (thumbBitmap != null) {
          Image(
            bitmap = thumbBitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(8.dp)),
          )
          Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = entry.prompt,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$formattedTime · ${entry.model}",
            style = MaterialTheme.typography.labelSmall,
          )
        }
        IconButton(onClick = onCopy) {
          Icon(Icons.Default.ContentCopy, contentDescription = "复制回答", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete) {
          Icon(Icons.Default.Delete, contentDescription = "删除记录", modifier = Modifier.size(18.dp))
        }
      }

      if (expanded && entry.reasoningText.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "思考过程：${entry.reasoningText}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = entry.answerText.ifBlank { "（无内容）" },
        style = MaterialTheme.typography.bodySmall,
        maxLines = if (expanded) Int.MAX_VALUE else 4,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
