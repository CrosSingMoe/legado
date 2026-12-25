package io.legado.app.ui.main.bookshelf

import io.legado.app.data.dao.BookShelfDisplay
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 书架排序的唯一口径。
 *
 * 这里锁住的是「文件夹版曾经没有按作者、也没有置顶」那次回归：排序实现只此一份，
 * 两种书架界面读同一个函数。
 */
class BookshelfSortTest {

    private fun book(
        url: String,
        name: String = url,
        author: String = "",
        order: Int = 0,
        latest: Long = 0,
        dur: Long = 0,
    ) = BookShelfDisplay(
        bookUrl = url,
        origin = "",
        originName = "",
        name = name,
        author = author,
        intro = null,
        customIntro = null,
        customTag = null,
        coverUrl = null,
        customCoverUrl = null,
        type = 0,
        group = 0,
        latestChapterTitle = null,
        latestChapterTime = latest,
        lastCheckCount = 0,
        totalChapterNum = 0,
        durChapterTitle = null,
        durChapterIndex = 0,
        durChapterTime = dur,
        canUpdate = false,
        order = order,
        readConfig = null,
    )

    @Test
    fun sortsByAuthor() {
        val books = listOf(
            book("a", author = "赵六"),
            book("b", author = "阿一"),
            book("c", author = "王五"),
        )
        val authors = BookshelfSort.sort(books, 5, emptySet()).map { it.author }
        assertEquals(listOf("阿一", "王五", "赵六"), authors)
    }

    @Test
    fun sortsManuallyByOrder() {
        val books = listOf(book("a", order = 3), book("b", order = 1), book("c", order = 2))
        assertEquals(listOf("b", "c", "a"), BookshelfSort.sort(books, 3, emptySet()).map { it.bookUrl })
    }

    @Test
    fun defaultsToReadDuration() {
        val books = listOf(book("a", dur = 10), book("b", dur = 30), book("c", dur = 20))
        assertEquals(listOf("b", "c", "a"), BookshelfSort.sort(books, 0, emptySet()).map { it.bookUrl })
    }

    @Test
    fun pinnedBooksComeFirstWithoutBreakingSort() {
        val books = listOf(
            book("a", author = "赵六"),
            book("b", author = "阿一"),
            book("c", author = "王五"),
        )
        val ordered = BookshelfSort.sort(books, 5, setOf("c")).map { it.bookUrl }
        assertEquals(listOf("c", "b", "a"), ordered)
    }

    @Test
    fun emptyPinnedSetKeepsChosenSort() {
        val books = listOf(book("a", latest = 5), book("b", latest = 9))
        assertEquals(listOf("b", "a"), BookshelfSort.sort(books, 1, emptySet()).map { it.bookUrl })
    }
}
