package com.deepseek.studyhelper.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.deepseek.studyhelper.data.history.HistoryDatabase
import com.deepseek.studyhelper.data.history.HistoryEntity
import com.deepseek.studyhelper.data.history.HistoryRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryRepositoryTest {

  private lateinit var db: HistoryDatabase
  private lateinit var thumbDir: File
  private lateinit var repo: HistoryRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, HistoryDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    thumbDir = File(context.cacheDir, "test_history_thumbs_${System.nanoTime()}").apply { mkdirs() }
    repo = HistoryRepository(db.historyDao(), thumbDir)
  }

  @After
  fun tearDown() {
    db.close()
    thumbDir.deleteRecursively()
  }

  @Test
  fun insertAndPruneKeepsNewestEntriesAndDeletesOldThumbnails() = runTest {
    val files = (1..5).map { idx ->
      File(thumbDir, "thumb_$idx.jpg").apply { writeText("img$idx") }
    }

    (1..5).forEach { idx ->
      repo.insertAndPrune(
        entry = HistoryEntity(
          timestamp = idx * 1000L,
          prompt = "Q$idx",
          model = "deepseek-flash",
          imageThumbnailPath = files[idx - 1].absolutePath,
          reasoningText = "",
          answerText = "A$idx",
        ),
        maxKeep = 3,
      )
    }

    val remaining = repo.observeAll().first()
    assertEquals(listOf("Q5", "Q4", "Q3"), remaining.map { it.prompt })
    assertFalse(files[0].exists())
    assertFalse(files[1].exists())
    assertTrue(files[2].exists())
    assertTrue(files[3].exists())
    assertTrue(files[4].exists())
  }

  @Test
  fun deleteByIdAndClearAllCleanRowsAndThumbnails() = runTest {
    val f1 = File(thumbDir, "a.jpg").apply { writeText("a") }
    val f2 = File(thumbDir, "b.jpg").apply { writeText("b") }

    val id1 = repo.insertAndPrune(
      HistoryEntity(timestamp = 10L, prompt = "P1", model = "m", imageThumbnailPath = f1.absolutePath, reasoningText = "", answerText = "R1")
    )
    repo.insertAndPrune(
      HistoryEntity(timestamp = 20L, prompt = "P2", model = "m", imageThumbnailPath = f2.absolutePath, reasoningText = "", answerText = "R2")
    )

    repo.deleteById(id1)
    assertFalse(f1.exists())
    assertEquals(1, repo.observeAll().first().size)

    repo.clearAll()
    assertFalse(f2.exists())
    assertTrue(repo.observeAll().first().isEmpty())
  }
}
