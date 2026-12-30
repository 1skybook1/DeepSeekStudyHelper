package com.deepseek.studyhelper.network

import com.deepseek.studyhelper.data.model.AppSettings
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeepSeekApiClientTest {

  private lateinit var server: MockWebServer
  private lateinit var client: DeepSeekApiClient

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    client = DeepSeekApiClient(OkHttpClient())
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun streamsThinkingContentAndCompletedEventWithRoutedModelFlag() = runTest {
    val sseBody = buildString {
      appendLine("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先看题目\"}}]}")
      appendLine()
      appendLine("data: {\"choices\":[{\"delta\":{\"content\":\"答案是 \"}}]}")
      appendLine()
      appendLine("data: {\"choices\":[{\"delta\":{\"content\":\"2\"}}]}")
      appendLine()
      appendLine("data: [DONE]")
      appendLine()
    }
    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "text/event-stream")
        .setBody(sseBody)
    )

    val settings = AppSettings(
      baseUrl = server.url("/").toString().trimEnd('/'),
      defaultModel = "deepseek-v4-pro",
      visionFallbackModel = "deepseek-flash",
      thinkingEnabled = true,
    )
    val events = client.streamChat(
      settings = settings,
      apiKey = "sk-test-key",
      turns = listOf(ConversationTurn("user", "1+1=?", "data:image/jpeg;base64,AAA")),
    ).toList()

    val req = server.takeRequest()
    assertEquals("Bearer sk-test-key", req.getHeader("Authorization"))
    assertEquals("/chat/completions", req.path)

    assertEquals(
      listOf(
        StreamEvent.ThinkingDelta("先看题目"),
        StreamEvent.ContentDelta("答案是 "),
        StreamEvent.ContentDelta("2"),
        StreamEvent.Completed(usedModel = "deepseek-flash", routedToVision = true),
      ),
      events,
    )
  }

  @Test
  fun emitsReadableErrorOnUnauthorizedResponseAndBlankApiKey() = runTest {
    val settings = AppSettings(baseUrl = server.url("/").toString().trimEnd('/'))

    val missingKeyEvents = client.streamChat(settings, "", listOf(ConversationTurn("user", "hi"))).toList()
    assertEquals(1, missingKeyEvents.size)
    assertTrue((missingKeyEvents.first() as StreamEvent.Error).message.contains("API Key"))

    server.enqueue(
      MockResponse()
        .setResponseCode(401)
        .setBody("""{"error":{"message":"Authentication Fails"}}""")
    )
    val authErrEvents = client.streamChat(settings, "sk-bad", listOf(ConversationTurn("user", "hi"))).toList()
    assertEquals(1, authErrEvents.size)
    assertTrue((authErrEvents.first() as StreamEvent.Error).message.contains("API Key"))
  }

  @Test
  fun testConnectionReturnsSuccessOrFailure() = runTest {
    server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[{"id":"deepseek-flash"}]}"""))
    val ok = client.testConnection(server.url("/").toString().trimEnd('/'), "sk-ok")
    assertTrue(ok.isSuccess)
    assertEquals("/models", server.takeRequest().path)

    server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"invalid"}}"""))
    val fail = client.testConnection(server.url("/").toString().trimEnd('/'), "sk-bad")
    assertTrue(fail.isFailure)
  }

  @Test
  fun malformedBaseUrlReturnsReadableErrorWithoutThrowing() = runTest {
    val badSettings = AppSettings(baseUrl = "api.deepseek.com")
    val events = client.streamChat(
      settings = badSettings,
      apiKey = "sk-test",
      turns = listOf(ConversationTurn("user", "hi")),
    ).toList()
    assertEquals(1, events.size)
    assertTrue(events.first() is StreamEvent.Error)

    val testResult = client.testConnection("not-a-valid-url", "sk-test")
    assertTrue(testResult.isFailure)
  }
}
