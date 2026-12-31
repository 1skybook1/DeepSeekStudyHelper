package com.deepseek.studyhelper.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
  TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)

val Typography = Typography(
  headlineLarge = style(32, 40, FontWeight.Bold),
  headlineSmall = style(21, 29, FontWeight.Bold),
  titleLarge = style(20, 28, FontWeight.SemiBold),
  titleMedium = style(16, 23, FontWeight.SemiBold),
  bodyLarge = style(16, 23),
  bodyMedium = style(15, 22),
  bodySmall = style(13, 19),
  labelLarge = style(16, 22, FontWeight.Medium),
  labelMedium = style(13, 18, FontWeight.Medium),
  labelSmall = style(11, 16, FontWeight.Medium),
)
