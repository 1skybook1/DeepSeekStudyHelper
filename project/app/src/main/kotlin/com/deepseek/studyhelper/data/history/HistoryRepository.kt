package com.deepseek.studyhelper.data.history

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class HistoryRepository(
  private val dao: HistoryDao,
  private val thumbnailDir: File,
) {
  fun observeAll(): Flow<List<HistoryEntity>> = dao.observeAll()

  suspend fun insertAndPrune(entry: HistoryEntity, maxKeep: Int = DEFAULT_MAX_KEEP): Long =
    withContext(Dispatchers.IO) {
      val insertedId = dao.insert(entry)
      val all = dao.getAllOrdered()
      if (all.size > maxKeep.coerceAtLeast(1)) {
        val toDelete = all.drop(maxKeep.coerceAtLeast(1))
        dao.deleteByIds(toDelete.map { it.id })
        toDelete.forEach { deleteThumbnailSafely(it.imageThumbnailPath) }
      }
      insertedId
    }

  suspend fun deleteById(id: Long) = withContext(Dispatchers.IO) {
    val existing = dao.getById(id)
    dao.deleteById(id)
    deleteThumbnailSafely(existing?.imageThumbnailPath)
  }

  suspend fun clearAll() = withContext(Dispatchers.IO) {
    dao.clearAll()
    if (thumbnailDir.exists()) {
      thumbnailDir.listFiles()?.forEach { file ->
        runCatching { file.delete() }
      }
    }
  }

  private fun deleteThumbnailSafely(path: String?) {
    if (path.isNullOrBlank()) return
    runCatching {
      val file = File(path)
      if (file.exists()) {
        file.delete()
      }
    }
  }

  companion object {
    const val DEFAULT_MAX_KEEP = 100
  }
}
