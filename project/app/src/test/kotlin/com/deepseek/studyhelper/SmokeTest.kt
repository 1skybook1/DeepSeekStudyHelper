package com.deepseek.studyhelper

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
  @Test
  fun applicationIdMatchesExpected() {
    assertEquals("com.deepseek.studyhelper", BuildConfig.APPLICATION_ID)
  }
}
