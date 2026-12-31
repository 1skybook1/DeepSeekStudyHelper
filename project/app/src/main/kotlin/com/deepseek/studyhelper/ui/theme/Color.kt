package com.deepseek.studyhelper.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
  primary = Color(0xFF0065D8), onPrimary = Color.White,
  primaryContainer = Color(0xFFE4F0FF), onPrimaryContainer = Color(0xFF0056B6),
  secondary = Color(0xFF53647A), secondaryContainer = Color(0xFFE6E8ED),
  onSecondaryContainer = Color(0xFF202124), tertiary = Color(0xFF147A47),
  background = Color(0xFFF2F2F7), onBackground = Color(0xFF151518),
  surface = Color.White, onSurface = Color(0xFF151518),
  surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
  surfaceContainerHighest = Color(0xFFEFEFF4), surfaceVariant = Color(0xFFEFEFF4),
  onSurfaceVariant = Color(0xFF606067), outline = Color(0xFF83838C),
  outlineVariant = Color(0xFFDCDCE1), error = Color(0xFFC52825),
)

internal val DarkColors = darkColorScheme(
  primary = Color(0xFF65ADFF), onPrimary = Color(0xFF00294F),
  primaryContainer = Color(0xFF15385D), onPrimaryContainer = Color(0xFFBFDFFF),
  secondary = Color(0xFFACBBD2), secondaryContainer = Color(0xFF333339),
  onSecondaryContainer = Color.White, tertiary = Color(0xFF5ADF8F),
  background = Color.Black, onBackground = Color(0xFFF5F5F7),
  surface = Color(0xFF1C1C1E), onSurface = Color(0xFFF5F5F7),
  surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHigh = Color(0xFF252527),
  surfaceContainerHighest = Color(0xFF303033), surfaceVariant = Color(0xFF303033),
  onSurfaceVariant = Color(0xFFB3B3BA), outline = Color(0xFF949499),
  outlineVariant = Color(0xFF39393D), error = Color(0xFFFF7971),
)
