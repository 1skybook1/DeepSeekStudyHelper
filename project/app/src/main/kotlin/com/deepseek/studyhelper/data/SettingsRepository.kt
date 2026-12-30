package com.deepseek.studyhelper.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SettingsRepository(context: Context) {

  private val prefs: SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val securePrefs: SharedPreferences = createEncryptedPrefs(context)

  private val _settingsFlow = MutableStateFlow(loadSettings())
  val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

  private val _apiKeyFlow = MutableStateFlow(securePrefs.getString(KEY_API_KEY, "").orEmpty())
  val apiKeyFlow: StateFlow<String> = _apiKeyFlow.asStateFlow()

  fun getApiKey(): String = _apiKeyFlow.value

  fun saveApiKey(key: String) {
    val cleaned = key.trim()
    securePrefs.edit().putString(KEY_API_KEY, cleaned).apply()
    _apiKeyFlow.value = cleaned
  }

  fun updateSettings(transform: (AppSettings) -> AppSettings) {
    val updated = transform(_settingsFlow.value).normalized()
    persistSettings(updated)
    _settingsFlow.value = updated
  }

  private fun loadSettings(): AppSettings {
    val rawShortcuts = prefs.getString(KEY_SHORTCUTS_JSON, null)
    val settings = AppSettings(
      baseUrl = prefs.getString(KEY_BASE_URL, AppSettings.DEFAULT_BASE_URL)
        ?: AppSettings.DEFAULT_BASE_URL,
      defaultModel = prefs.getString(KEY_DEFAULT_MODEL, AppSettings.DEFAULT_MODEL)
        ?: AppSettings.DEFAULT_MODEL,
      visionFallbackModel = prefs.getString(KEY_VISION_FALLBACK_MODEL, AppSettings.DEFAULT_VISION_MODEL)
        ?: AppSettings.DEFAULT_VISION_MODEL,
      thinkingEnabled = prefs.getBoolean(KEY_THINKING_ENABLED, true),
      systemPrompt = prefs.getString(KEY_SYSTEM_PROMPT, AppSettings.DEFAULT_SYSTEM_PROMPT)
        ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
      maxTokens = prefs.getInt(KEY_MAX_TOKENS, AppSettings.DEFAULT_MAX_TOKENS),
      overlayOpacity = prefs.getFloat(KEY_OVERLAY_OPACITY, AppSettings.DEFAULT_OVERLAY_OPACITY),
      shortcuts = decodeShortcutsOrDefault(rawShortcuts),
    )
    return settings.normalized()
  }

  private fun persistSettings(settings: AppSettings) {
    val encodedShortcuts = json.encodeToString(settings.shortcuts)
    prefs.edit()
      .putString(KEY_BASE_URL, settings.baseUrl)
      .putString(KEY_DEFAULT_MODEL, settings.defaultModel)
      .putString(KEY_VISION_FALLBACK_MODEL, settings.visionFallbackModel)
      .putBoolean(KEY_THINKING_ENABLED, settings.thinkingEnabled)
      .putString(KEY_SYSTEM_PROMPT, settings.systemPrompt)
      .putInt(KEY_MAX_TOKENS, settings.maxTokens)
      .putFloat(KEY_OVERLAY_OPACITY, settings.overlayOpacity)
      .putString(KEY_SHORTCUTS_JSON, encodedShortcuts)
      .apply()
  }

  @Suppress("DEPRECATION")
  private fun createEncryptedPrefs(context: Context): SharedPreferences {
    fun buildPrefs(): SharedPreferences {
      val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()
      return EncryptedSharedPreferences.create(
        context,
        SECURE_PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
      )
    }

    return try {
      buildPrefs()
    } catch (_: GeneralSecurityException) {
      resetCorruptedSecurePrefs(context)
      buildPrefs()
    } catch (_: IOException) {
      resetCorruptedSecurePrefs(context)
      buildPrefs()
    }
  }

  private fun resetCorruptedSecurePrefs(context: Context) {
    runCatching { context.deleteSharedPreferences(SECURE_PREFS_NAME) }
    runCatching {
      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      if (ks.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
        ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
      }
    }
  }

  companion object {
    private const val PREFS_NAME = "study_helper_settings"
    private const val SECURE_PREFS_NAME = "study_helper_secure_prefs"
    private const val KEY_API_KEY = "deepseek_api_key"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_DEFAULT_MODEL = "default_model"
    private const val KEY_VISION_FALLBACK_MODEL = "vision_fallback_model"
    private const val KEY_THINKING_ENABLED = "thinking_enabled"
    private const val KEY_SYSTEM_PROMPT = "system_prompt"
    private const val KEY_MAX_TOKENS = "max_tokens"
    private const val KEY_OVERLAY_OPACITY = "overlay_opacity"
    private const val KEY_SHORTCUTS_JSON = "shortcuts_json"

    internal val json: Json = Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

    fun decodeShortcutsOrDefault(rawJson: String?): List<PanelShortcut> {
      if (rawJson.isNullOrBlank()) {
        return AppSettings.defaultShortcuts()
      }
      return try {
        val decoded = json.decodeFromString<List<PanelShortcut>>(rawJson)
        val seenIds = mutableSetOf<String>()
        decoded.mapIndexedNotNull { idx, item ->
          if (item.promptText.isBlank()) return@mapIndexedNotNull null
          val uniqueId = if (item.id.isNotBlank() && seenIds.add(item.id)) {
            item.id
          } else {
            val generated = "shortcut_${idx}_${item.hashCode()}"
            seenIds.add(generated)
            generated
          }
          item.copy(id = uniqueId)
        }
      } catch (_: Exception) {
        AppSettings.defaultShortcuts()
      }
    }
  }
}
