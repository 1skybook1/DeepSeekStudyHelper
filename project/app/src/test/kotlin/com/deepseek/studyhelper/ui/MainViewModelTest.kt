package com.deepseek.studyhelper.ui

import com.deepseek.studyhelper.data.model.AppSettings
import com.deepseek.studyhelper.data.model.PanelShortcut
import com.deepseek.studyhelper.data.model.ShortcutActionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class MainViewModelTest {

  @Test
  fun shortcutReorderAndCrudMutateListPredictably() {
    val initial = AppSettings.defaultShortcuts()
    val added = ShortcutListEditor.upsert(
      list = initial,
      item = PanelShortcut(
        id = "custom_1",
        iconKey = "code",
        settingName = "代码审查",
        promptText = "解释代码bug",
        actionMode = ShortcutActionMode.SCREENSHOT_AND_SEND,
      ),
    )
    assertEquals(4, added.size)
    assertEquals("custom_1", added.last().id)

    val edited = ShortcutListEditor.upsert(
      list = added,
      item = added.last().copy(settingName = "代码排错"),
    )
    assertEquals(4, edited.size)
    assertEquals("代码排错", edited.last().settingName)

    val movedUp = ShortcutListEditor.move(edited, fromIndex = 3, toIndex = 1)
    assertEquals("custom_1", movedUp[1].id)

    val deleted = ShortcutListEditor.deleteById(movedUp, "custom_1")
    assertEquals(3, deleted.size)
  }
}
