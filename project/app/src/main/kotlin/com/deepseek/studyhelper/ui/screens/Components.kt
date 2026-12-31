package com.deepseek.studyhelper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val tabs = listOf(
  Triple("首页", Icons.Outlined.Home, Icons.Rounded.Home),
  Triple("设置", Icons.Outlined.Settings, Icons.Rounded.Settings),
  Triple("历史", Icons.Outlined.Schedule, Icons.Outlined.Schedule),
)

@Composable
internal fun StudyTabs(selected: Int, onSelect: (Int) -> Unit) {
  Surface {
    Column {
      InsetDivider(0)
      Row(Modifier.navigationBarsPadding().fillMaxWidth().selectableGroup()) {
        tabs.forEachIndexed { index, (label, icon, active) ->
          val current = index == selected
          val tint = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
          Column(
            Modifier.weight(1f).selectable(current, role = Role.Tab) { onSelect(index) }
              .padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Icon(if (current) active else icon, null, Modifier.size(25.dp), tint = tint)
            Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}

@Composable
internal fun PageTitle(title: String, action: @Composable () -> Unit = {}) {
  Row(
    Modifier.fillMaxWidth().padding(start = 3.dp, top = 14.dp, bottom = 16.dp).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
    action()
  }
}

@Composable
internal fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
  if (title != null) {
    Text(
      title, Modifier.padding(start = 12.dp, top = 22.dp, bottom = 7.dp).semantics { heading() },
      style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
  Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(content = content)
  }
}

@Composable
internal fun InsetDivider(start: Int = 58) {
  HorizontalDivider(Modifier.padding(start = start.dp), thickness = 0.5.dp)
}

@Composable
internal fun Chevron() {
  Icon(
    Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
    Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline,
  )
}

@Composable
internal fun SettingRow(
  title: String,
  icon: ImageVector,
  color: Color,
  detail: String? = null,
  value: String? = null,
  onClick: (() -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
  Row(
    Modifier.fillMaxWidth().then(action).heightIn(min = 55.dp)
      .padding(start = 15.dp, end = 13.dp, top = 9.dp, bottom = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(30.dp).background(color, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
      Icon(icon, null, Modifier.size(20.dp), tint = Color.White)
    }
    Column(Modifier.weight(1f).padding(start = 13.dp, end = 6.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      if (detail != null) {
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    if (value != null) {
      Text(
        value, Modifier.widthIn(max = 124.dp).padding(end = 3.dp),
        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
        color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (trailing != null) trailing() else if (onClick != null) Chevron()
  }
}

@Composable
internal fun ConfirmDelete(title: String, message: String, dismiss: () -> Unit, confirm: () -> Unit) {
  AlertDialog(
    onDismissRequest = dismiss,
    title = { Text(title) },
    text = { Text(message) },
    dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
    confirmButton = {
      TextButton(onClick = { confirm(); dismiss() }) { Text("删除", color = MaterialTheme.colorScheme.error) }
    },
  )
}
