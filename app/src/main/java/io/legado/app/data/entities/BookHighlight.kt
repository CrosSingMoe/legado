package io.legado.app.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 本地高亮 / 批注。
 *
 * 位置用「章节内字符偏移」记：startPos..endPos 对应章节正文的一段文字，
 * 不依赖分页，换字体/字号/屏幕后仍能定位。
 */
@Entity(
    tableName = "book_highlights",
    indices = [Index(value = ["bookUrl", "chapterIndex"])]
)
data class BookHighlight(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0,
    var bookUrl: String = "",
    var chapterIndex: Int = 0,
    var chapterTitle: String? = null,
    /** 章节正文内起点（含） */
    var startPos: Int = 0,
    /** 章节正文内终点（不含） */
    var endPos: Int = 0,
    /** 跨章划线：终点所在章节；-1 表示与起点同章（对齐 ng 的 endChapterIndex） */
    var endChapterIndex: Int = -1,
    /** canonical 起点：压掉排版空白后的章节文本偏移，用于重复文本里就近重锚（ng 的 canonical offset） */
    var canonicalStart: Int = -1,
    /** canonical 终点 */
    var canonicalEnd: Int = -1,
    /** 被高亮的原文，用于偏移失效时兜底重定位 */
    var text: String = "",
    /** ARGB 颜色，0 表示跟随主题强调色 */
    var color: Int = 0,
    /** 批注内容，空则只是高亮 */
    var note: String? = null,
    /** highlight / underline / strike */
    var style: String = "highlight",
    var createdAt: Long = 0
)

/**
 * 本地自由画线。
 *
 * points 是归一化坐标的 JSON（相对当前分页区域 0..1），
 * 这样切换字号导致重排后画线仍能贴在大致位置。
 */
@Entity(
    tableName = "book_strokes",
    indices = [Index(value = ["bookUrl", "chapterIndex"])]
)
data class BookFreehandStroke(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0,
    var bookUrl: String = "",
    var chapterIndex: Int = 0,
    /** 分页标识：章节内第几页（含排版签名，排版变了就视为另一页） */
    var pageKey: String = "",
    var color: Int = 0,
    var width: Float = 2f,
    /** [[x,y],[x,y],...] 归一化 0..1 */
    var points: String = "",
    var createdAt: Long = 0
)
