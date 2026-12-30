package com.deepseek.studyhelper.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
  @Query("SELECT * FROM query_history ORDER BY timestamp DESC, id DESC")
  fun observeAll(): Flow<List<HistoryEntity>>

  @Query("SELECT * FROM query_history ORDER BY timestamp DESC, id DESC")
  suspend fun getAllOrdered(): List<HistoryEntity>

  @Query("SELECT * FROM query_history WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): HistoryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: HistoryEntity): Long

  @Query("DELETE FROM query_history WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM query_history WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)

  @Query("DELETE FROM query_history")
  suspend fun clearAll()
}
