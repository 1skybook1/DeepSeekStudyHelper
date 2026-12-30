package com.deepseek.studyhelper.data.model

import androidx.annotation.DrawableRes
import com.deepseek.studyhelper.R
import kotlinx.serialization.Serializable

@Serializable
enum class ShortcutActionMode {
  SCREENSHOT_AND_SEND,
  SCREENSHOT_AND_CROP,
  SEND_TEXT_OR_ATTACHED_IMAGE,
}

@Serializable
data class PanelShortcut(
  val id: String,
  val iconKey: String,
  val settingName: String,
  val promptText: String,
  val actionMode: ShortcutActionMode,
)

data class ShortcutIconMeta(
  val key: String,
  val label: String,
  @param:DrawableRes val drawableRes: Int,
)

object ShortcutIconCatalog {
  const val DEFAULT_ICON_KEY = "spark"

  private val icons: List<ShortcutIconMeta> = listOf(
    ShortcutIconMeta("solve", "解题", R.drawable.ic_shortcut_solve),
    ShortcutIconMeta("translate", "翻译", R.drawable.ic_shortcut_translate),
    ShortcutIconMeta("summarize", "总结", R.drawable.ic_shortcut_summarize),
    ShortcutIconMeta("ocr", "文字提取", R.drawable.ic_shortcut_ocr),
    ShortcutIconMeta("code", "代码", R.drawable.ic_shortcut_code),
    ShortcutIconMeta("math", "公式推理", R.drawable.ic_shortcut_math),
    ShortcutIconMeta("edit", "改写润色", R.drawable.ic_shortcut_edit),
    ShortcutIconMeta("explain", "知识点讲解", R.drawable.ic_shortcut_explain),
    ShortcutIconMeta("quiz", "核对答案", R.drawable.ic_shortcut_quiz),
    ShortcutIconMeta(DEFAULT_ICON_KEY, "通用星标", R.drawable.ic_shortcut_spark),
  )

  private val iconMap: Map<String, ShortcutIconMeta> = icons.associateBy { it.key }

  fun all(): List<ShortcutIconMeta> = icons

  fun resolve(iconKey: String): ShortcutIconMeta {
    return iconMap[iconKey] ?: iconMap.getValue(DEFAULT_ICON_KEY)
  }
}

@Serializable
data class AppSettings(
  val baseUrl: String = DEFAULT_BASE_URL,
  val defaultModel: String = DEFAULT_MODEL,
  val visionFallbackModel: String = DEFAULT_VISION_MODEL,
  val thinkingEnabled: Boolean = true,
  val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
  val maxTokens: Int = DEFAULT_MAX_TOKENS,
  val overlayOpacity: Float = DEFAULT_OVERLAY_OPACITY,
  val shortcuts: List<PanelShortcut> = defaultShortcuts(),
) {
  fun normalized(): AppSettings {
    val cleanBaseUrl = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
    val cleanModel = defaultModel.trim().ifBlank { DEFAULT_MODEL }
    val cleanVisionModel = visionFallbackModel.trim().ifBlank { DEFAULT_VISION_MODEL }
    val cleanShortcuts = shortcuts.map { item ->
      item.copy(
        iconKey = ShortcutIconCatalog.resolve(item.iconKey).key,
        settingName = item.settingName.trim().ifBlank { "未命名快捷指令" },
        promptText = item.promptText.trim(),
      )
    }
    return copy(
      baseUrl = cleanBaseUrl,
      defaultModel = cleanModel,
      visionFallbackModel = cleanVisionModel,
      systemPrompt = systemPrompt.trim(),
      maxTokens = maxTokens.coerceIn(MIN_MAX_TOKENS, MAX_MAX_TOKENS),
      overlayOpacity = overlayOpacity.coerceIn(MIN_OVERLAY_OPACITY, MAX_OVERLAY_OPACITY),
      shortcuts = cleanShortcuts,
    )
  }

  companion object {
    const val DEFAULT_BASE_URL = "https://api.deepseek.com"
    const val DEFAULT_MODEL = "deepseek-flash"
    const val DEFAULT_VISION_MODEL = "deepseek-flash"
    const val TEXT_REASONING_MODEL = "deepseek-v4-pro"
    const val DEFAULT_MAX_TOKENS = 4096
    const val MIN_MAX_TOKENS = 256
    const val MAX_MAX_TOKENS = 65536
    const val DEFAULT_OVERLAY_OPACITY = 0.94f
    const val MIN_OVERLAY_OPACITY = 0.45f
    const val MAX_OVERLAY_OPACITY = 1.0f

    const val DEFAULT_SYSTEM_PROMPT =
      "你是一个高效、准确的手机学习与解题助手。回答尽量结构清晰、步骤简明，优先给出核心结论与解题过程；若图片模糊或题目不全，请如实指出。"

    fun defaultShortcuts(): List<PanelShortcut> = listOf(
      PanelShortcut(
        id = "preset_solve",
        iconKey = "solve",
        settingName = "截屏解题",
        promptText = "请识别图片中的题目，先给出最终答案，再分步骤清晰写出解题过程。",
        actionMode = ShortcutActionMode.SCREENSHOT_AND_SEND,
      ),
      PanelShortcut(
        id = "preset_translate",
        iconKey = "translate",
        settingName = "框选翻译",
        promptText = "请准确翻译图片中的文字为自然流畅的简体中文，必要时保留关键术语原文。",
        actionMode = ShortcutActionMode.SCREENSHOT_AND_CROP,
      ),
      PanelShortcut(
        id = "preset_summarize",
        iconKey = "summarize",
        settingName = "总结要点",
        promptText = "请用简洁的要点列表总结当前内容的核心信息。",
        actionMode = ShortcutActionMode.SEND_TEXT_OR_ATTACHED_IMAGE,
      ),
    )

    fun default(): AppSettings = AppSettings()
  }
}
