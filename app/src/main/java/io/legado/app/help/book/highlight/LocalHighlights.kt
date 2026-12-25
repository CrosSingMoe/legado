package io.legado.app.help.book.highlight

import io.legado.app.data.entities.BookHighlight

/**
 * 当前章节的本地高亮缓存。
 *
 * 阅读页绘制时频繁调用（每行每列），所以这里只做内存命中，
 * 真正的 DB 读取与「按原文重锚定」在 [refresh] 时一次算完。
 */
object LocalHighlights {

    /** 渲染用的高亮区间（已按当前排版重锚定） */
    data class Range(
        val id: Long,
        val start: Int,
        val end: Int,
        val color: Int,
        val style: String,
        val hasNote: Boolean
    )

    @Volatile
    private var bookUrl: String = ""

    @Volatile
    private var chapterIndex: Int = -1

    @Volatile
    private var ranges: List<Range> = emptyList()

    @Volatile
    private var rawItems: List<BookHighlight> = emptyList()

    @Volatile
    var revision: Long = 0L
        private set

    /**
     * @param chapterText 重排后的整章文本（口径见 [HighlightTextBuilder]），
     *                    传 null 表示不重锚定、直接沿用存量偏移
     */
    suspend fun refresh(url: String, chapter: Int, chapterText: String? = null) {
        if (url.isBlank() || chapter < 0) {
            clear()
            return
        }
        val loaded = runCatching { BookHighlightStore.byChapter(url, chapter) }
            .getOrDefault(emptyList()) +
            runCatching { BookHighlightStore.spanning(url, chapter) }.getOrDefault(emptyList())
        val distinct = loaded.distinctBy { it.id }
        bookUrl = url
        chapterIndex = chapter
        rawItems = distinct
        ranges = distinct.mapNotNull { item ->
            val endChapter = item.endChapterIndex.takeIf { it >= 0 } ?: item.chapterIndex
            when {
                // 跨章划线的中间章节：整章都算划到
                chapter > item.chapterIndex && chapter < endChapter ->
                    Range(
                        id = item.id,
                        start = 0,
                        end = chapterText?.length ?: 0,
                        color = item.color,
                        style = item.style,
                        hasNote = !item.note.isNullOrBlank()
                    ).takeIf { it.end > 0 }

                chapterText == null -> item.toRange()

                else -> {
                    val rawEnd = if (chapter == endChapter) item.endPos else chapterText.length
                    val hint = if (item.canonicalStart >= 0 && chapter == item.chapterIndex) {
                        HighlightCanonical.toRaw(chapterText, item.canonicalStart)
                    } else {
                        item.startPos
                    }
                    val anchor = HighlightAnchor.reanchor(
                        text = chapterText,
                        start = hint,
                        end = rawEnd.coerceAtMost(chapterText.length),
                        bookText = item.text
                    ) ?: return@mapNotNull null
                    item.toRange(anchor)
                }
            }
        }
        revision++
    }

    fun clear() {
        bookUrl = ""
        chapterIndex = -1
        ranges = emptyList()
        rawItems = emptyList()
        revision++
    }

    fun currentChapter(): Int = chapterIndex

    fun rangesAt(chapter: Int): List<Range> =
        if (chapter == chapterIndex) ranges else emptyList()

    fun itemsAt(chapter: Int): List<BookHighlight> =
        if (chapter == chapterIndex) rawItems else emptyList()

    fun findByPos(chapter: Int, pos: Int): BookHighlight? = itemsAt(chapter)
        .firstOrNull { pos >= it.startPos && pos < it.endPos }

    /** 写入/更新后调用，让界面重新绘制 */
    suspend fun reload(chapterText: String? = null) {
        if (bookUrl.isBlank() || chapterIndex < 0) return
        refresh(bookUrl, chapterIndex, chapterText)
    }

    fun bookUrlOrEmpty(): String = bookUrl

    private fun BookHighlight.toRange(anchor: HighlightAnchor.Anchor? = null): Range =
        Range(
            id = id,
            start = anchor?.start ?: startPos,
            end = anchor?.end ?: endPos,
            color = color,
            style = style,
            hasNote = !note.isNullOrBlank()
        )
}
