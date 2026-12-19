package io.legado.app.help.book.highlight

/**
 * 排版快照里「显示位置 ↔ canonical 位置」的不可变映射（移植自阅读Ng 的 NativeHighlightPositionMap）。
 *
 * 位置口径是 UTF-16 边界，区间半开；阅读进度、朗读仍用版面自己的位置，
 * 这张表只负责翻译高亮的两个端点。当正文经过净化/替换/插入段评气泡后，
 * 显示文本和 canonical 文本不再一一对应，就需要靠 run 表翻译。
 */
class HighlightPositionMap private constructor(
    val canonicalText: String,
    val displayText: String,
    internal val displayBodyStart: Int,
    private val runs: List<Run>
) {

    data class Range(val start: Int, val endExclusive: Int)

    private data class Run(
        val displayStart: Int,
        val displayEnd: Int,
        val canonicalStart: Int,
        val canonicalEnd: Int
    ) {
        val isLinear: Boolean
            get() = displayEnd - displayStart == canonicalEnd - canonicalStart

        fun toCanonical(position: Int, end: Boolean): Int = when {
            position == displayStart -> canonicalStart
            position == displayEnd -> canonicalEnd
            isLinear -> canonicalStart + position - displayStart
            end -> canonicalEnd
            else -> canonicalStart
        }

        fun toDisplay(position: Int, end: Boolean): Int = when {
            position == canonicalStart -> displayStart
            position == canonicalEnd -> displayEnd
            isLinear -> displayStart + position - canonicalStart
            end -> displayEnd
            else -> displayStart
        }
    }

    /** 显示边界处：起点用右侧 run、终点用左侧 run，避免相邻 run 抢边界 */
    fun toCanonical(displayPos: Int, end: Boolean = false): Int? {
        if (runs.isEmpty() || displayPos < 0 || displayPos > displayText.length) return null
        var low = 0
        var high = runs.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (runs[middle].displayStart <= displayPos) low = middle + 1 else high = middle
        }
        var index = low - 1
        if (end && index > 0 && runs[index].displayStart == displayPos) index--
        return runs[index].toCanonical(displayPos, end)
    }

    /** canonical 边界 → 显示边界，优先取端点自己拥有的那一侧 */
    fun toDisplayPosition(canonicalPos: Int, end: Boolean = false): Int? {
        if (canonicalPos < 0 || canonicalPos > canonicalText.length) return null
        var preferred: Int? = null
        var boundary: Int? = null
        for (run in runs) {
            if (run.canonicalStart == run.canonicalEnd ||
                canonicalPos < run.canonicalStart || canonicalPos > run.canonicalEnd
            ) continue
            val position = run.toDisplay(canonicalPos, end)
            val ownsPosition = if (end) canonicalPos > run.canonicalStart else canonicalPos < run.canonicalEnd
            if (ownsPosition) {
                preferred = preferred?.let { if (end) maxOf(it, position) else minOf(it, position) }
                    ?: position
            } else if ((end && canonicalPos == 0) || (!end && canonicalPos == canonicalText.length)) {
                boundary = boundary?.let { if (end) maxOf(it, position) else minOf(it, position) }
                    ?: position
            }
        }
        return preferred ?: boundary
    }

    /** canonical 区间在本快照里可见的那一段；被隐藏则返回 null */
    fun toDisplayRange(canonicalStart: Int, canonicalEnd: Int): Range? {
        if (canonicalStart < 0 || canonicalEnd <= canonicalStart) return null
        val end = canonicalEnd.coerceAtMost(canonicalText.length)
        if (canonicalStart >= end) return null
        var displayStart = Int.MAX_VALUE
        var displayEnd = -1
        for (run in runs) {
            val from = maxOf(canonicalStart, run.canonicalStart)
            val to = minOf(end, run.canonicalEnd)
            if (from >= to) continue
            displayStart = minOf(displayStart, run.toDisplay(from, end = false))
            displayEnd = maxOf(displayEnd, run.toDisplay(to, end = true))
        }
        return if (displayStart < displayEnd) Range(displayStart, displayEnd) else null
    }

    class Builder(val canonicalText: String) {
        private val display = StringBuilder()
        private val runs = ArrayList<Run>()
        private var cached: HighlightPositionMap? = null

        /**
         * 追加一段实际排版出来的文字。
         * 等长片段线性映射；canonical 长度为 0 的片段用于锚定“生成的字符”（缩进、气泡等）；
         * 不等长替换独占整段 canonical 范围；被隐藏的片段直接不 append。
         */
        fun append(text: String, canonicalStart: Int, canonicalEnd: Int): Builder {
            require(
                canonicalStart >= 0 && canonicalEnd >= canonicalStart &&
                    canonicalEnd <= canonicalText.length
            ) { "Highlight run is outside the canonical text" }
            if (text.isEmpty()) return this
            val start = display.length
            display.append(text)
            val run = Run(start, display.length, canonicalStart, canonicalEnd)
            val previous = runs.lastOrNull()
            if (previous != null && previous.canonicalEnd == canonicalStart &&
                ((previous.isLinear && run.isLinear) ||
                    (previous.canonicalStart == canonicalStart && canonicalStart == canonicalEnd))
            ) {
                runs[runs.lastIndex] = previous.copy(displayEnd = run.displayEnd, canonicalEnd = canonicalEnd)
            } else {
                runs.add(run)
            }
            cached = null
            return this
        }

        fun snapshot(displayBodyStart: Int = 0): HighlightPositionMap {
            require(displayBodyStart in 0..display.length) { "Body start is outside the display text" }
            return cached?.takeIf { it.displayBodyStart == displayBodyStart }
                ?: HighlightPositionMap(
                    canonicalText,
                    display.toString(),
                    displayBodyStart,
                    runs.toList()
                ).also { cached = it }
        }
    }
}
