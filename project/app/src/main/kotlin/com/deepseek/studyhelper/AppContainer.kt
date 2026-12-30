package com.deepseek.studyhelper

import android.content.Context
import com.deepseek.studyhelper.data.SettingsRepository
import com.deepseek.studyhelper.data.history.HistoryDatabase
import com.deepseek.studyhelper.data.history.HistoryRepository
import com.deepseek.studyhelper.network.DeepSeekApiClient
import java.io.File

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  val thumbnailDir: File = File(appContext.filesDir, "history_thumbs").apply { mkdirs() }
  val settingsRepository: SettingsRepository = SettingsRepository(appContext)
  val historyDatabase: HistoryDatabase = HistoryDatabase.getInstance(appContext)
  val historyRepository: HistoryRepository = HistoryRepository(
    dao = historyDatabase.historyDao(),
    thumbnailDir = thumbnailDir,
  )
  val deepSeekApiClient: DeepSeekApiClient = DeepSeekApiClient()
}
