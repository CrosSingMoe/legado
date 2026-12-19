package io.legado.app.help.book.highlight

/**
 * 高亮位置重锚定（移植自阅读T的 HighlightAnchor，纯函数、无 Android 依赖）。
 *
 * 高亮存的是章节内绝对偏移，而净化/替换规则/重新分段都会改变正文长度，
 * 于是偏移整体漂移。以创建时保存的原文 [BookHighlight.text] 在重排后的章节文本里
 * 就近搜回真实位置；文本已不存在（被净化删掉）则返回 null，调用方应隐藏该高亮。
 */
object HighlightAnchor {

    /** 重锚后的章内半开区间 [start, end) */
    data class Anchor(val start: Int, val end: Int)

    fun reanchor(text: String, start: Int, end: Int, bookText: String): Anchor? {
        if (bookText.isEmpty()) return Anchor(start, end)
        if (text.isEmpty()) return null
        // 没漂移的常见情形：原位就对得上，省掉整章搜索
        if (start in 0..text.length - bookText.length && text.startsWith(bookText, start)) {
            return Anchor(start, start + bookText.length)
        }
        val hit = nearestOccurrence(text, bookText, start) ?: return null
        return Anchor(hit, hit + bookText.length)
    }

    /** 跳转落点：重锚后的起点；无从重锚时沿用存量偏移 */
    fun jumpPos(text: String, start: Int, bookText: String): Int {
        if (bookText.isEmpty()) return start
        return reanchor(text, start, start, bookText)?.start ?: start
    }

    /** 取距离 target 最近的一处出现，前后等距时取靠前者 */
    private fun nearestOccurrence(text: String, pattern: String, target: Int): Int? {
        val before = text.lastIndexOf(pattern, target.coerceIn(0, text.length))
        val after = if (target <= text.length) text.indexOf(pattern, target) else -1
        return when {
            before < 0 -> if (after < 0) null else after
            after < 0 -> before
            target - before <= after - target -> before
            else -> after
        }
    }
}

/**
 * 把已排版的章节重建为「字符偏移 == 章内 pos」的字符串（移植自阅读T的 HighlightTextBuilder）。
 * 口径与版面一致：行内累加列文字、补到 charSize、段末追加 '\n'。
 */
object HighlightTextBuilder {

    data class LineInput(
        val columnTexts: List<String>,
        val charSize: Int,
        val isParagraphEnd: Boolean
    )

    fun build(lines: List<LineInput>): String {
        val sb = StringBuilder()
        for (line in lines) {
            var count = 0
            for (text in line.columnTexts) {
                sb.append(text)
                count += text.length
            }
            while (count < line.charSize) {
                sb.append(' ')
                count++
            }
            if (line.isParagraphEnd) sb.append('\n')
        }
        return sb.toString()
    }
}
