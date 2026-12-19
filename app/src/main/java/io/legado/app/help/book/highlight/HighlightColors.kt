package io.legado.app.help.book.highlight

/**
 * 高亮背景预设色（含 ~0x80 alpha 半透明，作为取色器种子）。
 * 移植自 阅读T / 阅读Ng 的高亮调色板。
 */
object HighlightColors {

    val bg = intArrayOf(
        0x80FFF176.toInt(), // 黄
        0x80AED581.toInt(), // 绿
        0x804FC3F7.toInt(), // 蓝
        0x80F06292.toInt(), // 粉
        0x80FFB74D.toInt()  // 橙
    )

    val names = arrayOf("黄", "绿", "蓝", "粉", "橙")
}