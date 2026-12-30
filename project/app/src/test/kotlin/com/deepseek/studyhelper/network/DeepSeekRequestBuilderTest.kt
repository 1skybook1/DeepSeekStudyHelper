package com.deepseek.studyhelper.network

import com.deepseek.studyhelper.data.model.AppSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekRequestBuilderTest {

  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun textOnlyModelAutoRoutesToVisionModelWhenImageAttached() {
    val settings = AppSettings(
      defaultModel = "deepseek-v4-pro",
      visionFallbackModel = "deepseek-flash",
    )

    val (modelWithImage, routed) = DeepSeekRequestBuilder.resolveEffectiveModel(settings, hasImage = true)
    assertEquals("deepseek-flash", modelWithImage)
    assertTrue(routed)

    val (modelTextOnly, routedText) = DeepSeekRequestBuilder.resolveEffectiveModel(settings, hasImage = false)
    assertEquals("deepseek-v4-pro", modelTextOnly)
    assertFalse(routedText)
  }

  @Test
  fun buildChatJsonPlacesImageUrlOnlyInUserContentArrayAndSerializesThinking() {
    val settings = AppSettings(
      defaultModel = "deepseek-flash",
      thinkingEnabled = true,
      systemPrompt = "你是一个解题助手",
      maxTokens = 2048,
    )
    val turns = listOf(
      ConversationTurn(
        role = "user",
        text = "请解题",
        imageDataUrl = "data:image/jpeg;base64,ABCD1234",
      ),
      ConversationTurn(role = "assistant", text = "答案是42"),
      ConversationTurn(role = "user", text = "为什么？"),
    )

    val body = json.parseToJsonElement(
      DeepSeekRequestBuilder.buildChatJson(settings, turns, "deepseek-flash")
    ).jsonObject

    assertEquals("deepseek-flash", body["model"]!!.jsonPrimitive.content)
    assertEquals("true", body["stream"]!!.jsonPrimitive.content)
    assertEquals("2048", body["max_tokens"]!!.jsonPrimitive.content)
    assertEquals("enabled", body["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)

    val messages = body["messages"]!!.jsonArray
    assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
    assertEquals("user", messages[1].jsonObject["role"]!!.jsonPrimitive.content)

    val contentBlocks = messages[1].jsonObject["content"]!!.jsonArray
    assertEquals("text", contentBlocks[0].jsonObject["type"]!!.jsonPrimitive.content)
    assertEquals("image_url", contentBlocks[1].jsonObject["type"]!!.jsonPrimitive.content)
    assertEquals(
      "data:image/jpeg;base64,ABCD1234",
      contentBlocks[1].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content,
    )

    // Subsequent text-only turns serialize cleanly as string content
    assertEquals("assistant", messages[2].jsonObject["role"]!!.jsonPrimitive.content)
    assertEquals("答案是42", messages[2].jsonObject["content"]!!.jsonPrimitive.content)
  }

  @Test
  fun disabledThinkingSerializesDisabledType() {
    val settings = AppSettings(thinkingEnabled = false)
    val body = json.parseToJsonElement(
      DeepSeekRequestBuilder.buildChatJson(
        settings,
        listOf(ConversationTurn("user", "你好")),
        "deepseek-flash",
      )
    ).jsonObject
    assertEquals("disabled", body["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
  }
}
