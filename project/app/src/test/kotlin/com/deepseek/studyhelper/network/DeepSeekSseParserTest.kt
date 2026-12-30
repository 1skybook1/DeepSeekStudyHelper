package com.deepseek.studyhelper.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepSeekSseParserTest {

  @Test
  fun parsesReasoningAndContentDeltasAndDoneMarker() {
    val reasoning = DeepSeekSseParser.parseDataLine(
      """{"choices":[{"delta":{"reasoning_content":"思考中..."}}]}"""
    )
    assertEquals(ParsedChunk.Delta(reasoning = "思考中...", content = null), reasoning)

    val both = DeepSeekSseParser.parseDataLine(
      """{"choices":[{"delta":{"reasoning_content":"step","content":"答案"}}]}"""
    )
    assertEquals(ParsedChunk.Delta(reasoning = "step", content = "答案"), both)

    assertEquals(ParsedChunk.Done, DeepSeekSseParser.parseDataLine("[DONE]"))
  }

  @Test
  fun handlesMalformedJsonAndEmbeddedApiErrorsGracefully() {
    assertEquals(ParsedChunk.Ignore, DeepSeekSseParser.parseDataLine("{broken"))
    assertEquals(ParsedChunk.Ignore, DeepSeekSseParser.parseDataLine(""))

    val err = DeepSeekSseParser.parseDataLine("""{"error":{"message":"Rate limit exceeded"}}""")
    assertTrue(err is ParsedChunk.ApiError)
    assertTrue((err as ParsedChunk.ApiError).message.contains("Rate limit exceeded"))
  }

  @Test
  fun treatsJsonNullFieldsAsNullInsteadOfLiteralStringNull() {
    val reasoningOnly = DeepSeekSseParser.parseDataLine(
      """{"error":null,"choices":[{"delta":{"reasoning_content":"想一想","content":null}}]}"""
    )
    assertEquals(ParsedChunk.Delta(reasoning = "想一想", content = null), reasoningOnly)

    val contentOnly = DeepSeekSseParser.parseDataLine(
      """{"error":null,"choices":[{"delta":{"reasoning_content":null,"content":"结果是5"}}]}"""
    )
    assertEquals(ParsedChunk.Delta(reasoning = null, content = "结果是5"), contentOnly)

    val bothNull = DeepSeekSseParser.parseDataLine(
      """{"error":null,"choices":[{"delta":{"reasoning_content":null,"content":null}}]}"""
    )
    assertEquals(ParsedChunk.Ignore, bothNull)
  }

  @Test
  fun mapsHttpErrorCodesToReadableMessages() {
    assertTrue(DeepSeekSseParser.parseErrorMessage(401, """{"error":{"message":"bad key"}}""").contains("API Key"))
    assertTrue(DeepSeekSseParser.parseErrorMessage(429, null).contains("频繁"))
    assertTrue(DeepSeekSseParser.parseErrorMessage(400, """{"error":{"message":"invalid image"}}""").contains("invalid image"))
  }
}
