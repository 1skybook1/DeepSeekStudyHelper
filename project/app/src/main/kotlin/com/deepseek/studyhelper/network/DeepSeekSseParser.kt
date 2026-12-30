package com.deepseek.studyhelper.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object DeepSeekSseParser {

  private val json = Json { ignoreUnknownKeys = true }

  fun parseDataLine(dataLine: String): ParsedChunk {
    val trimmed = dataLine.trim()
    if (trimmed.isEmpty()) return ParsedChunk.Ignore
    if (trimmed == "[DONE]") return ParsedChunk.Done

    return try {
      val root = json.parseToJsonElement(trimmed) as? JsonObject ?: return ParsedChunk.Ignore
      val errorObj = root["error"] as? JsonObject
      val errorMessage = errorObj?.get("message")?.jsonPrimitive?.contentOrNull
      if (!errorMessage.isNullOrBlank()) {
        return ParsedChunk.ApiError(errorMessage)
      }

      val choices = root["choices"]?.jsonArray ?: return ParsedChunk.Ignore
      if (choices.isEmpty()) return ParsedChunk.Ignore
      val delta = choices[0].jsonObject["delta"] as? JsonObject ?: return ParsedChunk.Ignore

      val reasoning = delta["reasoning_content"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotEmpty() }
      val content = delta["content"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotEmpty() }
      if (reasoning == null && content == null) {
        ParsedChunk.Ignore
      } else {
        ParsedChunk.Delta(reasoning = reasoning, content = content)
      }
    } catch (_: Exception) {
      ParsedChunk.Ignore
    }
  }

  fun parseErrorMessage(httpCode: Int, errorBody: String?): String {
    val serverMsg = extractServerMessage(errorBody)
    return when (httpCode) {
      401, 403 -> "API Key 无效或无权限${suffix(serverMsg)}"
      429 -> "请求过于频繁或账户额度不足${suffix(serverMsg)}"
      400 -> "请求参数错误${suffix(serverMsg)}"
      in 500..599 -> "DeepSeek 服务暂时异常（HTTP $httpCode）${suffix(serverMsg)}"
      else -> "请求失败（HTTP $httpCode）${suffix(serverMsg)}"
    }
  }

  private fun extractServerMessage(errorBody: String?): String? {
    if (errorBody.isNullOrBlank()) return null
    return try {
      val root = json.parseToJsonElement(errorBody) as? JsonObject ?: return null
      (root["error"] as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull
        ?: root["message"]?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) {
      errorBody.take(180).trim().takeIf { it.isNotEmpty() }
    }
  }

  private fun suffix(msg: String?): String = if (msg.isNullOrBlank()) "" else "：$msg"
}
