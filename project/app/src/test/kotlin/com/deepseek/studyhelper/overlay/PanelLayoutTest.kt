package com.deepseek.studyhelper.overlay

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.deepseek.studyhelper.R
import com.deepseek.studyhelper.databinding.OverlayQueryPanelBinding
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "zh-rCN-w320dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PanelLayoutTest {
  @Test fun longAnswerLeavesSendAndStopButtonsVisibleOnNarrowScreens() {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val context = ContextThemeWrapper(app, R.style.Theme_StudyHelper)
    val panel = OverlayQueryPanelBinding.inflate(LayoutInflater.from(context))
    panel.tvAnswer.visibility = View.VISIBLE
    panel.tvAnswer.text = "解题步骤\n".repeat(150)
    panel.responseActionsBar.visibility = View.VISIBLE
    panel.btnStop.visibility = View.VISIBLE
    panel.etPrompt.setText("第一行\n第二行\n第三行")
    val width = 296 * 2
    val height = 640 * 2
    panel.root.measure(
      View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
      View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST),
    )
    panel.root.layout(0, 0, width, panel.root.measuredHeight)
    assertTrue(panel.btnClose.right <= panel.panelTopBar.width)
    assertTrue(panel.responseScroll.canScrollVertically(1))
    assertTrue(panel.toolsRow.top >= panel.responseScroll.bottom)
    assertTrue(panel.btnStop.width >= 44 * 2)
    assertTrue(panel.promptRow.top >= panel.toolsRow.bottom)
    assertTrue(panel.promptRow.bottom <= panel.root.height)
    assertTrue(panel.btnSend.right <= panel.promptRow.width)
  }
}
