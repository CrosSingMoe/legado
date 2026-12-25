package io.legado.app.ui.main.bookshelf

import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookshelfLimits
import io.legado.app.utils.cnCompare
import kotlin.math.max

/**
 * 书架排序的**唯一**实现。
 *
 * 标签页版（[io.legado.app.ui.main.bookshelf.style1.books.BooksFragment]）和文件夹版
 * （[io.legado.app.ui.main.bookshelf.style2.BookshelfFragment2]）以前各写一份，
 * 文件夹版漏了「按作者」和「置顶」：同一项设置在两套界面里表现不同，选了按作者反而按时长排。
 * 排序口径只留这里一份，加一种排序只改这一处。
 */
object BookshelfSort {

    /**
     * @param sort 见 [AppConfig.bookshelfSort] 与 `R.array.bookshelf_px_array`：0..5。
     * @param pinned 置顶书籍集合；默认取当前设置，单测可以显式传入。
     */
    fun sort(
        list: List<BookShelfDisplay>,
        sort: Int,
        pinned: Set<String> = AppConfig.bookshelfPinnedBooks,
    ): List<BookShelfDisplay> {
        val sorted = when (sort) {
            1 -> list.sortedByDescending { it.latestChapterTime }
            2 -> list.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
            3 -> list.sortedBy { it.order }
            4 -> list.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
            5 -> list.sortedWith { o1, o2 -> o1.author.cnCompare(o2.author) }
            else -> list.sortedByDescending { it.durChapterTime }
        }
        // 置顶的书始终排最前，其余保持所选排序
        if (pinned.isEmpty()) return sorted
        return sorted.sortedByDescending { it.bookUrl in pinned }
    }
}

/**
 * 书架上会跟着设置变、需要整块重读的那几栏。
 *
 * 两个书架实现的 `BOOKSHELF_REFRESH` 处理、`rebuildBookshelfContent()` 都从这里读，
 * 免得同一个参数在一处夹取、在另一处不夹取。
 */
data class BookshelfLayoutParams(
    val layout: Int,
    val margin: Int,
    val listItemStyle: Int,
    val introLines: Int,
    val showBookName: Int,
) {
    companion object {
        fun read(): BookshelfLayoutParams = BookshelfLayoutParams(
            layout = AppConfig.bookshelfLayout.coerceIn(BookshelfLimits.layout),
            margin = AppConfig.bookshelfMargin.coerceIn(BookshelfLimits.margin),
            listItemStyle = AppConfig.bookshelfListItemStyle,
            introLines = AppConfig.bookshelfListIntroLines,
            showBookName = AppConfig.showBookname,
        )
    }
}
