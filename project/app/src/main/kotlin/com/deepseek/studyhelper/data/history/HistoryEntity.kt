package com.deepseek.studyhelper.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "query_history")
data class HistoryEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0L,
  val timestamp: Long,
  val prompt: String,
  val model: String,
  val imageThumbnailPath: String?,
  val reasoningText: String,
  val answerText: String,
)
