package com.deepseek.studyhelper.network

import com.deepseek.studyhelper.data.model.AppSettings
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class DeepSeekApiClient(
  private val okHttpClient: OkHttpClient = defaultClient(),
) {

  fun streamChat(
    settings: AppSettings,
    apiKey: String,
    turns: List<ConversationTurn>,
  ): Flow<StreamEvent> = flow {
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      emit(StreamEvent.Error("尚未配置 DeepSeek API Key，请先在主应用设置中填写。"))
      return@flow
    }

    val normalized = settings.normalized()
    val hasImage = turns.any { !it.imageDataUrl.isNullOrBlank() }
    val (effectiveModel, routedToVision) = DeepSeekRequestBuilder.resolveEffectiveModel(normalized, hasImage)
    val bodyJson = DeepSeekRequestBuilder.buildChatJson(normalized, turns, effectiveModel)

    val request = try {
      Request.Builder()
        .url("${normalized.baseUrl}/chat/completions")
        .header("Authorization", "Bearer $trimmedKey")
        .header("Accept", "text/event-stream")
        .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
        .build()
    } catch (_: IllegalArgumentException) {
      emit(StreamEvent.Error("Base URL 格式无效，请以 http:// 或 https:// 开头。"))
      return@flow
    }

    val call = okHttpClient.newCall(request)
    val watcher = call.watchCancellation()

    try {
      call.execute().use { response ->
        if (!response.isSuccessful) {
          val errorText = runCatching { response.body?.string() }.getOrNull()
          emit(StreamEvent.Error(DeepSeekSseParser.parseErrorMessage(response.code, errorText)))
          return@flow
        }

        val source = response.body?.source()
        if (source == null) {
          emit(StreamEvent.Error("服务端返回空响应体。"))
          return@flow
        }

        var finished = false
        var hasAnswer = false
        while (currentCoroutineContext().isActive) {
          val line = source.readUtf8Line() ?: break
          if (line.isEmpty() || line.startsWith(":")) continue
          if (!line.startsWith("data:")) continue

          val dataPayload = line.removePrefix("data:").trim()
          when (val parsed = DeepSeekSseParser.parseDataLine(dataPayload)) {
            is ParsedChunk.Delta -> {
              if (!parsed.reasoning.isNullOrEmpty()) {
                emit(StreamEvent.ThinkingDelta(parsed.reasoning))
              }
              if (!parsed.content.isNullOrEmpty()) {
                if (parsed.content.isNotBlank()) hasAnswer = true
                emit(StreamEvent.ContentDelta(parsed.content))
              }
            }
            ParsedChunk.Done -> {
              finished = true
              break
            }
            is ParsedChunk.ApiError -> {
              emit(StreamEvent.Error(parsed.message))
              return@flow
            }
            ParsedChunk.Ignore -> Unit
          }
        }

        if (currentCoroutineContext().isActive) {
          emit(when {
            !finished -> StreamEvent.Error("连接提前结束，回答可能不完整，请重试。")
            !hasAnswer -> StreamEvent.Error("没有收到回答，请重试或检查模型设置。")
            else -> StreamEvent.Completed(usedModel = effectiveModel, routedToVision = routedToVision)
          })
        }
      }
    } catch (e: IOException) {
      if (currentCoroutineContext().isActive) {
        emit(StreamEvent.Error("网络请求失败：${e.message ?: "请检查网络连接"}"))
      }
    } finally {
      watcher.complete()
    }
  }.flowOn(Dispatchers.IO)

  suspend fun testConnection(baseUrl: String, apiKey: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val trimmedKey = apiKey.trim()
      if (trimmedKey.isEmpty()) {
        return@withContext Result.failure(IOException("API Key 不能为空"))
      }
      val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { AppSettings.DEFAULT_BASE_URL }
      val request = try {
        Request.Builder()
          .url("$cleanBase/models")
          .header("Authorization", "Bearer $trimmedKey")
          .get()
          .build()
      } catch (_: IllegalArgumentException) {
        return@withContext Result.failure(IOException("Base URL 格式无效，请以 http:// 或 https:// 开头。"))
      }

      val call = okHttpClient.newCall(request)
      val watcher = call.watchCancellation()
      try {
        call.execute().use { response ->
          if (response.isSuccessful) {
            val body = response.body?.string().orEmpty()
            val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            if (root?.get("data") is JsonArray) Result.success(Unit)
            else Result.failure(IOException("接口没有返回模型列表，请检查接口地址。"))
          } else {
            val body = runCatching { response.body?.string() }.getOrNull()
            Result.failure(IOException(DeepSeekSseParser.parseErrorMessage(response.code, body)))
          }
        }
      } catch (e: IOException) {
        Result.failure(IOException("连接失败：${e.message ?: "请检查 Base URL 或网络"}"))
      } finally {
        watcher.complete()
      }
    }

  // A child job is cancelled as soon as the parent starts cancelling. Waiting for
  // parent completion would leave a blocked socket read alive until timeout.
  private suspend fun Call.watchCancellation() = Job(currentCoroutineContext().job).also { watcher ->
    watcher.invokeOnCompletion { cause -> if (cause != null) cancel() }
  }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .build()
  }
}
