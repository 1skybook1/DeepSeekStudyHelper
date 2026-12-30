package com.deepseek.studyhelper.overlay

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.widget.NestedScrollView

class FocusableOverlayContainer @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

  var onBackPressed: (() -> Boolean)? = null
  var onOutsideTouch: (() -> Unit)? = null

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
      if (onBackPressed?.invoke() == true) {
        return true
      }
    }
    return super.dispatchKeyEvent(event)
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (event.action == MotionEvent.ACTION_OUTSIDE) {
      onOutsideTouch?.invoke()
    }
    return super.onTouchEvent(event)
  }
}

class MaxHeightScrollView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
) : NestedScrollView(context, attrs) {

  var maxHeightPx: Int = (220f * resources.displayMetrics.density).toInt()

  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
    val maxSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
    super.onMeasure(widthMeasureSpec, maxSpec)
  }
}
