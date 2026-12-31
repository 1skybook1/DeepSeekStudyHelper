package com.deepseek.studyhelper.ui

import com.deepseek.studyhelper.data.history.HistoryEntity
import com.deepseek.studyhelper.ui.screens.filterHistory
import com.deepseek.studyhelper.ui.screens.validApiBase
import org.junit.Assert.*
import org.junit.Test

class ScreenInputTest {
  @Test fun filtersQuestionsAndAnswersIgnoringCaseAndOuterSpaces() {
    val item = HistoryEntity(1L, 0L, "三角函数", "model", null, "", "sin x")
    val items = listOf(item)
    assertSame(items, filterHistory(items, " "))
    assertEquals(items, filterHistory(items, " 三角 "))
    assertEquals(items, filterHistory(items, "SIN"))
    assertTrue(filterHistory(items, "model").isEmpty())
  }

  @Test fun validatesCustomEndpointsBeforeSendingOrSaving() {
    assertTrue(validApiBase(" https://api.example/v1/ "))
    listOf("", "wrong", "http://example.org", "https://key:pass@example.org",
      "https://example.org/v1?q=1", "https://example.org/#test").forEach {
      assertFalse(validApiBase(it))
    }
  }
}
