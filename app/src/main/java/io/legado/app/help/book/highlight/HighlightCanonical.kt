package io.legado.app.help.book.highlight

/**
 * canonical 偏移（对齐 ng 的 TYPE_TEXT_HIGHLIGHT_CANONICAL）。
 *
 * 排版会在行内补空格/缩进，同一段文字在「版面文本」和「压缩空白后的文本」里偏移不同；
 * 页面差异也会让同一句话出现多次。这里把章节文本压成单空格形式，记录 canonical 位置，
 * 重锚时先用 canonical 换算回原始位置当搜索锚点，重复文本里就能挑到靠近原处的那一处。
 */
object HighlightCanonical {

    /** canonical 文本 + 每个 canonical 字符对应的原始下标 */
    data class Encoded(val text: String, val rawOf: IntArray)

    fun encode(raw: String): Encoded {
        val builder = StringBuilder(raw.length)
        val map = IntArray(raw.length)
        var size = 0
        var previousSpace = false
        raw.forEachIndexed { index, char ->
            if (char.isWhitespace()) {
                if (!previousSpace) {
                    builder.append(' ')
                    map[size++] = index
                    previousSpace = true
                }
            } else {
                builder.append(char)
                map[size++] = index
                previousSpace = false
            }
        }
        return Encoded(builder.toString(), map.copyOf(size))
    }

    /** 原始偏移 → canonical 偏移 */
    fun toCanonical(raw: String, rawPos: Int): Int {
        if (rawPos <= 0) return 0
        var canonical = 0
        var previousSpace = false
        val end = rawPos.coerceAtMost(raw.length)
        for (index in 0 until end) {
            val char = raw[index]
            if (char.isWhitespace()) {
                if (!previousSpace) {
                    canonical++
                    previousSpace = true
                }
            } else {
                canonical++
                previousSpace = false
            }
        }
        return canonical
    }

    /** canonical 偏移 → 原始偏移 */
    fun toRaw(encoded: Encoded, canonicalPos: Int): Int {
        if (canonicalPos <= 0) return 0
        val index = canonicalPos.coerceIn(0, encoded.rawOf.size) - 1
        return encoded.rawOf[index]
    }

    /** 便捷：直接算出原始文本里的落点 */
    fun toRaw(raw: String, canonicalPos: Int): Int =
        toRaw(encode(raw), canonicalPos)
}
