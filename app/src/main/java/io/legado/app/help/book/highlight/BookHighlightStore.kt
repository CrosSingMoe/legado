package io.legado.app.help.book.highlight

import io.legado.app.data.appDb
import io.legado.app.data.entities.BookFreehandStroke
import io.legado.app.data.entities.BookHighlight
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray

/**
 * 本地高亮 / 批注 / 自由画线的读写入口。
 *
 * 高亮按「章节内字符偏移」存，画线按「归一化坐标 + 分页标识」存，
 * 所以换字号重排后高亮仍能落到同一段文字，画线只是位置近似。
 */
object BookHighlightStore {

    // ---------------- 高亮 / 批注 ----------------

    fun flowByChapter(bookUrl: String, chapterIndex: Int) =
        appDb.bookHighlightDao.flowByChapter(bookUrl, chapterIndex)

    fun flowByBook(bookUrl: String) = appDb.bookHighlightDao.flowByBook(bookUrl)

    suspend fun byBook(bookUrl: String): List<BookHighlight> =
        appDb.bookHighlightDao.byBook(bookUrl)

    suspend fun byChapter(bookUrl: String, chapterIndex: Int) =
        appDb.bookHighlightDao.byChapter(bookUrl, chapterIndex)

    suspend fun spanning(bookUrl: String, chapterIndex: Int) =
        appDb.bookHighlightDao.spanning(bookUrl, chapterIndex)

    suspend fun byId(id: Long) = appDb.bookHighlightDao.byId(id)

    suspend fun addHighlight(
        bookUrl: String,
        chapterIndex: Int,
        chapterTitle: String?,
        startPos: Int,
        endPos: Int,
        text: String,
        color: Int = 0,
        note: String? = null,
        style: String = "highlight",
        endChapterIndex: Int = -1,
        canonicalStart: Int = -1,
        canonicalEnd: Int = -1,
    ): Long = appDb.bookHighlightDao.insert(
        BookHighlight(
            bookUrl = bookUrl,
            chapterIndex = chapterIndex,
            chapterTitle = chapterTitle,
            startPos = startPos,
            endPos = endPos,
            text = text,
            color = color,
            note = note,
            style = style,
            endChapterIndex = endChapterIndex,
            canonicalStart = canonicalStart,
            canonicalEnd = canonicalEnd,
            createdAt = System.currentTimeMillis()
        )
    )

    suspend fun updateNote(highlight: BookHighlight, note: String?) {
        appDb.bookHighlightDao.update(highlight.copy(note = note))
    }

    suspend fun updateColor(highlight: BookHighlight, color: Int) {
        appDb.bookHighlightDao.update(highlight.copy(color = color))
    }

    suspend fun updateStyle(highlight: BookHighlight, style: String) {
        appDb.bookHighlightDao.update(highlight.copy(style = style))
    }

    suspend fun delete(highlight: BookHighlight) = appDb.bookHighlightDao.delete(highlight)

    suspend fun deleteById(id: Long) = appDb.bookHighlightDao.deleteById(id)

    suspend fun clearBook(bookUrl: String) = appDb.bookHighlightDao.deleteByBook(bookUrl)

    /** 命中一段已存在的高亮（用于点击高亮区弹出批注） */
    suspend fun findAt(
        bookUrl: String,
        chapterIndex: Int,
        pos: Int
    ): BookHighlight? = appDb.bookHighlightDao.byChapter(bookUrl, chapterIndex)
        .firstOrNull { pos >= it.startPos && pos < it.endPos }

    // ---------------- 自由画线 ----------------

    private data class Point(val x: Float, val y: Float)

    suspend fun strokes(bookUrl: String, chapterIndex: Int, pageKey: String): List<Stroke> {
        return appDb.bookHighlightDao.strokesByChapter(bookUrl, chapterIndex)
            .filter { it.pageKey == pageKey || it.pageKey.isEmpty() }
            .map { it.toStroke() }
    }

    suspend fun addStroke(
        bookUrl: String,
        chapterIndex: Int,
        pageKey: String,
        color: Int,
        width: Float,
        points: List<Pair<Float, Float>>
    ): Long {
        val json = GSON.toJson(points.map { Point(it.first, it.second) })
        return appDb.bookHighlightDao.insertStroke(
            BookFreehandStroke(
                bookUrl = bookUrl,
                chapterIndex = chapterIndex,
                pageKey = pageKey,
                color = color,
                width = width,
                points = json,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeStroke(stroke: Stroke) {
        appDb.bookHighlightDao.deleteStroke(
            BookFreehandStroke(
                id = stroke.id,
                bookUrl = stroke.bookUrl,
                chapterIndex = stroke.chapterIndex,
                pageKey = stroke.pageKey,
                color = stroke.color,
                width = stroke.width,
                points = "",
                createdAt = stroke.createdAt
            )
        )
    }

    suspend fun clearStrokes(bookUrl: String, chapterIndex: Int) =
        appDb.bookHighlightDao.clearStrokes(bookUrl, chapterIndex)

    data class Stroke(
        val id: Long,
        val bookUrl: String,
        val chapterIndex: Int,
        val pageKey: String,
        val color: Int,
        val width: Float,
        /** 归一化 0..1 的坐标序列 */
        val points: List<Pair<Float, Float>>,
        val createdAt: Long
    )

    private fun BookFreehandStroke.toStroke(): Stroke {
        val parsed = runCatching {
            GSON.fromJsonArray<Point>(points).getOrThrow()
        }.getOrDefault(emptyList())
        return Stroke(
            id = id,
            bookUrl = bookUrl,
            chapterIndex = chapterIndex,
            pageKey = pageKey,
            color = color,
            width = width,
            points = parsed.map { it.x to it.y },
            createdAt = createdAt
        )
    }
}
