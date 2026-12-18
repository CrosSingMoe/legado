package io.legado.app.ui.main.bookshelf.filter

import io.legado.app.constant.BookType
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.BookTagHelper

/**
 * 书架筛选模型。
 *
 * 阅读状态是四态互斥划分（未读 / 阅读中 / 待读 / 已读完）：
 * - 未读：从未打开过（durChapterTime 为 0 且进度为 0）
 * - 阅读中：读过，但仍有未读章节
 * - 待读：读到了最新章节，书还没读完（等更新）
 * - 已读完：进度到达最后一章
 */
enum class BookshelfReadState {
    NONE, READING, PENDING, FINISHED;

    fun matches(display: BookShelfDisplay): Boolean {
        val total = display.totalChapterNum
        val index = display.durChapterIndex
        val started = display.durChapterTime > 0L || index > 0
        val finished = total > 0 && index >= total - 1
        if (finished) return this == FINISHED
        return when (this) {
            NONE -> !started
            READING -> started && display.getUnreadChapterNum() > 0
            PENDING -> started && display.getUnreadChapterNum() <= 0
            FINISHED -> false
        }
    }
}

/** 来源筛选：本地 / 在线 */
enum class BookshelfSourceFilter {
    LOCAL, ONLINE;

    fun matches(display: BookShelfDisplay): Boolean = when (this) {
        LOCAL -> display.isLocal
        ONLINE -> !display.isLocal
    }
}

/**
 * 书架筛选条件。[untaggedOnly] 与 [tags] 互斥（#无标签 是标签域里的"空值"选项）。
 */
data class BookshelfFilter(
    val tags: Set<String> = emptySet(),
    val untaggedOnly: Boolean = false,
    val readStates: Set<BookshelfReadState> = emptySet(),
    val sourceFilter: BookshelfSourceFilter? = null,
    val groupIds: Set<Long> = emptySet(),
    val authors: Set<String> = emptySet()
) {

    val isEmpty: Boolean
        get() = tags.isEmpty() && !untaggedOnly && readStates.isEmpty() &&
                sourceFilter == null && groupIds.isEmpty() && authors.isEmpty()

    fun matches(display: BookShelfDisplay): Boolean {
        if (readStates.isNotEmpty() && readStates.none { it.matches(display) }) return false
        if (sourceFilter != null && !sourceFilter.matches(display)) return false
        if (groupIds.isNotEmpty() && display.group !in groupIds) return false
        if (authors.isNotEmpty() && display.author.trim() !in authors) return false
        if (untaggedOnly && BookTagHelper.parse(display.customTag).isNotEmpty()) return false
        if (tags.isNotEmpty()) {
            val bookTags = BookTagHelper.parse(display.customTag)
            if (bookTags.none { it in tags }) return false
        }
        return true
    }

    /** 选中多个阅读状态时取并集；再次点同一项取消选中 */
    fun toggleReadState(state: BookshelfReadState): BookshelfFilter {
        val next = if (state in readStates) readStates - state else readStates + state
        return copy(readStates = next)
    }

    fun toggleTag(tag: String): BookshelfFilter {
        val next = if (tag in tags) tags - tag else tags + tag
        return copy(tags = next, untaggedOnly = false)
    }

    fun toggleUntagged(): BookshelfFilter {
        return if (untaggedOnly) copy(untaggedOnly = false)
        else copy(untaggedOnly = true, tags = emptySet())
    }

    fun toggleSource(source: BookshelfSourceFilter): BookshelfFilter {
        return copy(sourceFilter = if (sourceFilter == source) null else source)
    }

    fun toggleAuthor(author: String): BookshelfFilter {
        val next = if (author in authors) authors - author else authors + author
        return copy(authors = next)
    }

    fun toggleGroup(groupId: Long): BookshelfFilter {
        val next = if (groupId in groupIds) groupIds - groupId else groupIds + groupId
        return copy(groupIds = next)
    }

    fun clear(): BookshelfFilter = BookshelfFilter()
}

/**
 * 筛选面板用的实时计数。全部由当前书籍列表算出来，
 * 所以自定义标签/分类新增后 #无标签 的计数会自动下降。
 */
data class BookshelfFilterCounts(
    val total: Int = 0,
    val untagged: Int = 0,
    val readStates: Map<BookshelfReadState, Int> = emptyMap(),
    val local: Int = 0,
    val online: Int = 0,
    val tags: List<Pair<String, Int>> = emptyList(),
    val authors: List<Pair<String, Int>> = emptyList(),
    val groups: Map<Long, Int> = emptyMap()
) {
    fun tagCount(tag: String): Int = tags.firstOrNull { it.first == tag }?.second ?: 0

    fun readStateCount(state: BookshelfReadState): Int = readStates[state] ?: 0
}

/**
 * @param extraTags 面板里已经注册、但当前书籍还没用上的自定义标签（计数 0 也要显示，便于直接点选）
 */
fun computeBookshelfFilterCounts(
    books: List<BookShelfDisplay>,
    extraTags: List<String> = emptyList()
): BookshelfFilterCounts {
    val tagCounts = LinkedHashMap<String, Int>()
    extraTags.forEach { tagCounts[it] = 0 }
    var untagged = 0
    var local = 0
    val readStateCounts = BookshelfReadState.entries.associateWith { 0 }.toMutableMap()
    val authorCounts = LinkedHashMap<String, Int>()
    val groupCounts = HashMap<Long, Int>()

    books.forEach { book ->
        val tags = BookTagHelper.parse(book.customTag)
        if (tags.isEmpty()) {
            untagged++
        } else {
            tags.forEach { tag -> tagCounts[tag] = (tagCounts[tag] ?: 0) + 1 }
        }
        if (book.isLocal) local++
        BookshelfReadState.entries.forEach { state ->
            if (state.matches(book)) {
                readStateCounts[state] = (readStateCounts[state] ?: 0) + 1
            }
        }
        val author = book.author.trim().ifBlank { "-" }
        authorCounts[author] = (authorCounts[author] ?: 0) + 1
        groupCounts[book.group] = (groupCounts[book.group] ?: 0) + 1
        // 系统分类的计数按书籍类型/分组位算（不是 book.group 字段）
        if (book.isLocal) {
            groupCounts[BookGroup.IdLocal] = (groupCounts[BookGroup.IdLocal] ?: 0) + 1
            if (book.group == 0L) {
                groupCounts[BookGroup.IdLocalNone] = (groupCounts[BookGroup.IdLocalNone] ?: 0) + 1
            }
        } else if (book.group == 0L) {
            groupCounts[BookGroup.IdNetNone] = (groupCounts[BookGroup.IdNetNone] ?: 0) + 1
        }
        if (book.isAudio) {
            groupCounts[BookGroup.IdAudio] = (groupCounts[BookGroup.IdAudio] ?: 0) + 1
        }
        if (book.isVideo) {
            groupCounts[BookGroup.IdVideo] = (groupCounts[BookGroup.IdVideo] ?: 0) + 1
        }
        if (book.type and BookType.updateError > 0) {
            groupCounts[BookGroup.IdError] = (groupCounts[BookGroup.IdError] ?: 0) + 1
        }
        groupCounts[BookGroup.IdAll] = (groupCounts[BookGroup.IdAll] ?: 0) + 1
    }

    return BookshelfFilterCounts(
        total = books.size,
        untagged = untagged,
        readStates = readStateCounts,
        local = local,
        online = books.size - local,
        tags = tagCounts.toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }
            .thenBy { it.first }),
        authors = authorCounts.toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }
            .thenBy { it.first }),
        groups = groupCounts
    )
}

/**
 * 可保存的 QuickFilter：名称 + 一份筛选条件的 JSON 快照。
 */
data class BookshelfQuickFilter(
    val id: String,
    val name: String,
    val filter: BookshelfFilter
) {
    fun toJson(): String = io.legado.app.utils.GSON.toJson(this)

    companion object {
        fun fromJson(text: String): BookshelfQuickFilter? {
            return runCatching {
                io.legado.app.utils.GSON.fromJson(text, BookshelfQuickFilter::class.java)
            }.getOrNull()?.takeIf { it.id.isNotBlank() }
        }
    }
}
