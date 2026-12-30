package com.deepseek.studyhelper.overlay

import android.view.WindowManager

class OverlayFocusController {
  private var focusable: Boolean = false

  fun isFocusable(): Boolean = focusable

  fun onInputTapped(): Boolean {
    if (focusable) return false
    focusable = true
    return true
  }

  fun onSendOrCloseKeyboard(): Boolean {
    if (!focusable) return false
    focusable = false
    return true
  }

  fun onMinimizeOrCollapse(): Boolean {
    if (!focusable) return false
    focusable = false
    return true
  }

  fun currentFlags(baseFlags: Int): Int {
    return if (focusable) {
      baseFlags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
    } else {
      baseFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    }
  }

  @Suppress("DEPRECATION")
  fun currentSoftInputMode(): Int {
    return if (focusable) {
      WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
    } else {
      WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
    }
  }
}
