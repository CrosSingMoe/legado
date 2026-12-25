package io.legado.app.help.book.highlight

/**
 * 划线预设色。
 *
 * 存的是不透明 ARGB（和 ng 的 Bookmark.HIGHLIGHT_COLORS 一致的口径），
 * 绘制时再按样式套透明度：底色走 0x3D，下划线/波浪线/删除线走实色描边。
 */
object HighlightColors {

    val bg = intArrayOf(
        0xFFFFD54F.toInt(), // 黄
        0xFFAED581.toInt(), // 绿
        0xFF4FC3F7.toInt(), // 蓝
        0xFFF06292.toInt(), // 粉
        0xFFFFB74D.toInt(), // 橙
        0xFFA78BFA.toInt(), // 紫
    )

    val names = arrayOf("黄", "绿", "蓝", "粉", "橙", "紫")

    /** 划线样式，值直接落 BookHighlight.style */
    val styles = arrayOf("highlight", "underline", "wavy", "strike")
    val styleNames = arrayOf("底色", "下划线", "波浪线", "删除线")
}
