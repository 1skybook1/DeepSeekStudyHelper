package com.deepseek.studyhelper.network

data class ConversationTurn(
  val role: String,
  val text: String,
  val imageDataUrl: String? = null,
)

sealed interface StreamEvent {
  data class ThinkingDelta(val text: String) : StreamEvent
  data class ContentDelta(val text: String) : StreamEvent
  data class Completed(val usedModel: String, val routedToVision: Boolean) : StreamEvent
  data class Error(val message: String) : StreamEvent
}

sealed interface ParsedChunk {
  data class Delta(val reasoning: String?, val content: String?) : ParsedChunk
  data object Done : ParsedChunk
  data class ApiError(val message: String) : ParsedChunk
  data object Ignore : ParsedChunk
}
