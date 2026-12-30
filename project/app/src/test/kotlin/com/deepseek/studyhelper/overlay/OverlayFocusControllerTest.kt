package com.deepseek.studyhelper.overlay

import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayFocusControllerTest {

  @Test
  fun startsNotFocusableAndTogglesFlagCorrectlyForImeAndDismiss() {
    val controller = OverlayFocusController()
    val baseFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

    assertFalse(controller.isFocusable())
    assertTrue((controller.currentFlags(baseFlags) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)

    assertTrue(controller.onInputTapped())
    assertFalse(controller.onInputTapped())
    assertTrue(controller.isFocusable())
    assertEquals(0, controller.currentFlags(baseFlags) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)

    assertTrue(controller.onSendOrCloseKeyboard())
    assertFalse(controller.isFocusable())
    assertTrue((controller.currentFlags(baseFlags) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)

    controller.onInputTapped()
    assertTrue(controller.isFocusable())
    assertTrue(controller.onMinimizeOrCollapse())
    assertFalse(controller.isFocusable())
    assertTrue((controller.currentFlags(baseFlags) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)
  }
}
