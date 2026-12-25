package io.legado.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.legado.app.data.entities.BookFreehandStroke
import io.legado.app.data.entities.BookHighlight
import kotlinx.coroutines.flow.Flow

@Dao
interface BookHighlightDao {

    @Query("select * from book_highlights where bookUrl = :bookUrl and chapterIndex = :chapterIndex order by startPos")
    fun flowByChapter(bookUrl: String, chapterIndex: Int): Flow<List<BookHighlight>>

    @Query("select * from book_highlights where bookUrl = :bookUrl order by chapterIndex, startPos")
    fun flowByBook(bookUrl: String): Flow<List<BookHighlight>>

    @Query("select * from book_highlights where bookUrl = :bookUrl and chapterIndex = :chapterIndex order by startPos")
    suspend fun byChapter(bookUrl: String, chapterIndex: Int): List<BookHighlight>

    @Query("select * from book_highlights where bookUrl = :bookUrl order by chapterIndex, startPos")
    suspend fun byBook(bookUrl: String): List<BookHighlight>

    /** 跨章划线：起点在前面的章节、终点覆盖到当前章节 */
    @Query(
        "select * from book_highlights where bookUrl = :bookUrl " +
            "and chapterIndex < :chapterIndex and endChapterIndex >= :chapterIndex " +
            "order by chapterIndex, startPos"
    )
    suspend fun spanning(bookUrl: String, chapterIndex: Int): List<BookHighlight>

    @Query("select * from book_highlights where id = :id limit 1")
    suspend fun byId(id: Long): BookHighlight?

    @Query("select * from book_highlights order by bookUrl, chapterIndex, startPos")
    suspend fun all(): List<BookHighlight>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(highlight: BookHighlight): Long

    @Update
    suspend fun update(highlight: BookHighlight)

    @Delete
    suspend fun delete(highlight: BookHighlight)

    @Query("delete from book_highlights where id = :id")
    suspend fun deleteById(id: Long)

    @Query("delete from book_highlights where bookUrl = :bookUrl")
    suspend fun deleteByBook(bookUrl: String)

    // ---------------- 自由画线 ----------------

    @Query("select * from book_strokes where bookUrl = :bookUrl and chapterIndex = :chapterIndex order by id")
    suspend fun strokesByChapter(bookUrl: String, chapterIndex: Int): List<BookFreehandStroke>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStroke(stroke: BookFreehandStroke): Long

    @Delete
    suspend fun deleteStroke(stroke: BookFreehandStroke)

    @Query("delete from book_strokes where bookUrl = :bookUrl and chapterIndex = :chapterIndex")
    suspend fun clearStrokes(bookUrl: String, chapterIndex: Int)
}
