package io.legado.app.help.book.highlight

import io.legado.app.data.entities.BookHighlight

/**
 * 当前章节的本地高亮缓存。
 *
 * 阅读页绘制时频繁调用（每行每列），所以这里只做内存命中，
 * 真正的 DB 读取由 [refresh] 在换章/刷新内容时触发。
 */
object LocalHighlights {

    @Volatile
    private var bookUrl: String = ""

    @Volatile
    private var chapterIndex: Int = -1

    @Volatile
    private var items: List<BookHighlight> = emptyList()

    @Volatile
    var revision: Long = 0L
        private set

    suspend fun refresh(url: String, chapter: Int) {
        if (url.isBlank() || chapter < 0) {
            clear()
            return
        }
        val loaded = runCatching { BookHighlightStore.byChapter(url, chapter) }.getOrDefault(emptyList())
        bookUrl = url
        chapterIndex = chapter
        items = loaded
        revision++
    }

    fun clear() {
        bookUrl = ""
        chapterIndex = -1
        items = emptyList()
        revision++
    }

    fun currentChapter(): Int = chapterIndex

    /** 该章节的全部高亮（未加载或章节不匹配时为空） */
    fun rangesAt(chapter: Int): List<BookHighlight> =
        if (chapter == chapterIndex) items else emptyList()

    fun findByPos(chapter: Int, pos: Int): BookHighlight? = rangesAt(chapter)
        .firstOrNull { pos >= it.startPos && pos < it.endPos }

    /** 写入/更新后调用，让界面重新绘制 */
    suspend fun reload() {
        if (bookUrl.isBlank() || chapterIndex < 0) return
        refresh(bookUrl, chapterIndex)
    }
}
