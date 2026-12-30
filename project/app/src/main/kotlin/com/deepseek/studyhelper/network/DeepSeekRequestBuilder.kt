package com.deepseek.studyhelper.network

import com.deepseek.studyhelper.data.model.AppSettings
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object DeepSeekRequestBuilder {

  private val textOnlyModels = setOf(
    "deepseek-v4-pro",
    "deepseek-reasoner",
  )

  fun resolveEffectiveModel(settings: AppSettings, hasImage: Boolean): Pair<String, Boolean> {
    val configured = settings.defaultModel.trim().ifBlank { AppSettings.DEFAULT_MODEL }
    if (hasImage && configured.lowercase() in textOnlyModels) {
      val visionModel = settings.visionFallbackModel.trim().ifBlank { AppSettings.DEFAULT_VISION_MODEL }
      return Pair(visionModel, true)
    }
    return Pair(configured, false)
  }

  fun buildChatJson(
    settings: AppSettings,
    turns: List<ConversationTurn>,
    effectiveModel: String,
  ): String {
    val payload = buildJsonObject {
      put("model", effectiveModel)
      put("stream", true)
      put("max_tokens", settings.maxTokens.coerceIn(AppSettings.MIN_MAX_TOKENS, AppSettings.MAX_MAX_TOKENS))
      put(
        "thinking",
        buildJsonObject {
          put("type", if (settings.thinkingEnabled) "enabled" else "disabled")
        },
      )
      put(
        "messages",
        buildJsonArray {
          val sysPrompt = settings.systemPrompt.trim()
          if (sysPrompt.isNotEmpty()) {
            add(
              buildJsonObject {
                put("role", "system")
                put("content", sysPrompt)
              }
            )
          }
          turns.forEach { turn ->
            val role = turn.role.lowercase()
            val hasImage = role == "user" && !turn.imageDataUrl.isNullOrBlank()
            add(
              buildJsonObject {
                put("role", role)
                if (hasImage) {
                  put(
                    "content",
                    buildJsonArray {
                      add(
                        buildJsonObject {
                          put("type", "text")
                          put("text", turn.text.ifBlank { "请解析这张图片。" })
                        }
                      )
                      add(
                        buildJsonObject {
                          put("type", "image_url")
                          put(
                            "image_url",
                            buildJsonObject {
                              put("url", turn.imageDataUrl)
                            },
                          )
                        }
                      )
                    },
                  )
                } else {
                  put("content", turn.text)
                }
              }
            )
          }
        },
      )
    }
    return payload.toString()
  }
}
