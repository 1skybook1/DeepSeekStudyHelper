package com.deepseek.studyhelper

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
  @Test
  fun applicationIdMatchesExpected() {
    val expected = if (BuildConfig.DEBUG) "com.deepseek.studyhelper.debug" else "com.deepseek.studyhelper"
    assertEquals(expected, BuildConfig.APPLICATION_ID)
  }
}
