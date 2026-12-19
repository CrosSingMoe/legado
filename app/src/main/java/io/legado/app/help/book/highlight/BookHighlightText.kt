package io.legado.app.help.book.highlight

import io.legado.app.ui.book.read.page.entities.TextChapter
import io.legado.app.ui.book.read.page.entities.column.TextBaseColumn

/**
 * 本章「偏移即章内 pos」的纯文本，按 阅读T 的做法缓存到 [TextChapter] 上。
 *
 * 两个关键约束（也是本文件存在的理由）：
 * 1. 只在排版完成（[TextChapter.isCompleted]）后生成并缓存——排版线程一边追加 page/line/column，
 *    一边在 UI 线程遍历这些 ArrayList 会直接抛 ConcurrentModificationException；
 * 2. 每完成一页就把缓存置空（[TextChapter.onLayoutPageCompleted]），重排后不会用半章旧文本去锚高亮。
 */
object BookHighlightText {

    fun chapterText(textChapter: TextChapter): String? {
        textChapter.highlightText?.let { return it }
        if (!textChapter.isCompleted) return null
        val text = runCatching { build(textChapter) }.getOrNull() ?: return null
        textChapter.highlightText = text
        return text
    }

    private fun build(textChapter: TextChapter): String {
        val pages = textChapter.pages.toList()
        if (pages.isEmpty()) throw IllegalStateException("empty pages")
        val lines = ArrayList<HighlightTextBuilder.LineInput>()
        pages.forEach { page ->
            page.lines.toList().forEach { line ->
                if (line.isReadAloudOnly) return@forEach
                lines.add(
                    HighlightTextBuilder.LineInput(
                        columnTexts = line.columns.toList().map { column ->
                            (column as? TextBaseColumn)?.charData ?: ""
                        },
                        charSize = line.charSize,
                        isParagraphEnd = line.isParagraphEnd
                    )
                )
            }
        }
        return HighlightTextBuilder.build(lines)
    }
}
