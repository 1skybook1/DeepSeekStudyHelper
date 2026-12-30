package com.deepseek.studyhelper.data

import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutActionMode
import com.deepseek.studyhelper.data.model.ShortcutIconCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsModelsTest {

  @Test
  fun defaultShortcutsAreSeededWithValidIconsAndDistinctIds() {
    val defaults = AppSettings.defaultShortcuts()
    assertEquals(3, defaults.size)
    assertEquals(3, defaults.map { it.id }.toSet().size)
    defaults.forEach { shortcut ->
      assertTrue(shortcut.promptText.isNotBlank())
      assertEquals(shortcut.iconKey, ShortcutIconCatalog.resolve(shortcut.iconKey).key)
    }
  }

  @Test
  fun decodeShortcutsHandlesNullCorruptAndExplicitEmptyArray() {
    val fromNull = SettingsRepository.decodeShortcutsOrDefault(null)
    assertEquals(3, fromNull.size)

    val fromCorrupt = SettingsRepository.decodeShortcutsOrDefault("{bad_json")
    assertEquals(3, fromCorrupt.size)

    val fromExplicitEmpty = SettingsRepository.decodeShortcutsOrDefault("[]")
    assertTrue(fromExplicitEmpty.isEmpty())
  }

  @Test
  fun unknownIconKeyResolvesToFallbackIcon() {
    val resolved = ShortcutIconCatalog.resolve("unknown_icon_key_xyz")
    assertEquals(ShortcutIconCatalog.DEFAULT_ICON_KEY, resolved.key)
  }

  @Test
  fun normalizeSettingsClampsValuesAndStripsTrailingSlashes() {
    val raw = AppSettings(
      baseUrl = "https://api.deepseek.com/// ",
      defaultModel = "   ",
      visionFallbackModel = "deepseek-flash",
      thinkingEnabled = true,
      systemPrompt = "",
      maxTokens = 999999,
      overlayOpacity = 0.1f,
      shortcuts = listOf(
        PanelShortcut(
          id = "1",
          iconKey = "bad_key",
          settingName = "自定义",
          promptText = "请解答",
          actionMode = ShortcutActionMode.SCREENSHOT_AND_SEND,
        )
      ),
    )

    val normalized = raw.normalized()
    assertEquals("https://api.deepseek.com", normalized.baseUrl)
    assertEquals("deepseek-flash", normalized.defaultModel)
    assertEquals(65536, normalized.maxTokens)
    assertEquals(0.45f, normalized.overlayOpacity, 0.0001f)
    assertEquals(ShortcutIconCatalog.DEFAULT_ICON_KEY, normalized.shortcuts.first().iconKey)
  }
}
