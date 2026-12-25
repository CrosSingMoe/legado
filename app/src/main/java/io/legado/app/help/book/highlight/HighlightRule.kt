package io.legado.app.help.book.highlight

import androidx.annotation.Keep
import java.util.UUID

/** Images are content-addressed files, never base64 fields in the rule index. */
@Keep
data class HighlightRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val keyword: String = "",
    val isRegex: Boolean = false,
    val isMultiline: Boolean = false,
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val global: Boolean = true,
    val bookUrl: String? = null,
    val sourceBookId: String? = null,
    val titleOnly: Boolean = false,
    val applyToStyledBooks: Boolean = true,
    val groupName: String = "",
    val styleType: String = "textColor",
    val styleColorType: String = "accent",
    val styleMode: String = "",
    val styleCssText: String = "",
    val asset: String? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val importWarning: String = "",
    // ===== 原生画线（0 = 由 CSS/样式类型推导，1 实线 2 虚线 3 波浪 4 双线 5 SVG）=====
    val underlineMode: Int = 0,
    val underlineWidth: Float = 1f,
    val underlineOffset: Float = 3f,
    val underlineSvgPath: String? = null,
    val underlineColorNight: Int? = null,
    // ===== 背景图绘制（0 平铺 1 拉伸 2 裁切 3 九宫格）=====
    val bgImageFit: Int = 0,
    val bgImageScale: Float = 1f,
    val npLeft: Float = 0.1f,
    val npRight: Float = 0.1f,
    val npTop: Float = 0.1f,
    val npBottom: Float = 0.1f,
    // ===== 逐通道夜间模式 =====
    val nightFollowDay: Boolean = true,
    val textColorNight: Int? = null,
    val bgColorNight: Int? = null,
    // ===== 结构化样式（与 legado_md3 同口径）=====
    /** 作用域：0 = 全部，1 = 仅标题，2 = 仅正文。0 且旧的 [titleOnly] 为 true 时按 1 处理。 */
    val targetScope: Int = 0,
    /** 命中字色（ARGB）。与 [styleCssText] 的 color 同源：结构字段先落，raw CSS 后覆盖。 */
    val textColor: Int? = null,
    /** 命中底色（ARGB）。 */
    val bgColor: Int? = null,
    /** 命中边框色（ARGB）；null = 不描边。粗细与圆角只在颜色非空时参与绘制。 */
    val borderColor: Int? = null,
    /** 深色模式边框色：null = 跟随 [borderColor]。 */
    val borderColorNight: Int? = null,
    val borderWidth: Float = 1f,
    val borderRadius: Float = 4f,
    /** 字号偏移（sp），正负 10 以内。 */
    val fontSizeOffset: Int = 0,
    /** 字重：400 = 常规，与正文一致时不覆盖。 */
    val fontWeight: Int = 400,
    val isItalic: Boolean = false
) {
    fun displayName(): String = name.ifBlank { keyword.take(60).ifBlank { "标题高亮" } }
    fun appliesTo(url: String, styled: Boolean): Boolean =
        enabled && (global || bookUrl == url) && (!styled || applyToStyledBooks)

    fun normalized(): HighlightRule = copy(
        underlineMode = underlineMode.coerceIn(0, 5),
        underlineWidth = underlineWidth.coerceIn(0.1f, 10f),
        underlineOffset = underlineOffset.coerceIn(0f, 20f),
        underlineSvgPath = underlineSvgPath?.trim()?.takeIf(String::isNotEmpty),
        bgImageFit = bgImageFit.coerceIn(0, 3),
        bgImageScale = bgImageScale.coerceIn(0.1f, 5f),
        npLeft = npLeft.coerceIn(0f, 0.5f),
        npRight = npRight.coerceIn(0f, 0.5f),
        npTop = npTop.coerceIn(0f, 0.5f),
        npBottom = npBottom.coerceIn(0f, 0.5f),
        targetScope = resolvedTargetScope(),
        borderWidth = borderWidth.coerceIn(0.5f, 10f),
        borderRadius = borderRadius.coerceIn(0f, 24f),
        fontSizeOffset = fontSizeOffset.coerceIn(-10, 10),
        fontWeight = fontWeight.coerceIn(300, 700),
    )

    /**
     * 作用域的最终口径：新字段优先，老的 [titleOnly] 继续有效。
     *
     * 0（全部）与老的 `titleOnly = false` 同义；1 与 `titleOnly = true` 同义；
     * 2 是结构化样式加进来的「仅正文」，老的索引里不存在，读回来只能是 0 或 1。
     */
    fun resolvedTargetScope(): Int = when (targetScope) {
        1, 2 -> targetScope
        else -> if (titleOnly) 1 else 0
    }

    /** 当前阅读配色下是否走夜间那套颜色（[nightFollowDay] 为 true 时永远跟随白天）。 */
    fun usesNightColors(night: Boolean): Boolean = night && !nightFollowDay
}

data class HighlightPackage(
    val rules: List<HighlightRule>,
    val assets: Map<String, ByteArray>,
    val warnings: List<String> = emptyList(),
    val resources: List<io.legado.app.help.reader.ReaderAssetPayload> = emptyList()
)
