package io.legado.app.help.book.highlight

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import io.legado.app.help.reader.ReaderAssetFormat
import io.legado.app.help.reader.ReaderAssetPayload
import io.legado.app.help.reader.ReaderAssetReferences

/**
 * 兼容 legado_md3 的「高亮规则」JSON（裸数组，字段是 pattern / targetScope / textColor /
 * bgImage / np* 那一套），把它翻译成 ARC 自己的 [HighlightRule]。
 *
 * 为什么单独一层而不是改 [HighlightPackageParser] 的字段名：ARC 的规则以 `keyword` 为准，
 * 老索引、导出包、`identity()` 去重都拿它当主键；md3 的 JSON 只是另一种来源，翻译进来之后
 * 一切照旧走 ARC 的口径。
 *
 * 翻译口径：
 * - `pattern` → `keyword` + `isRegex = true`（md3 的 pattern 一定是正则；内联 `(?m)` 原样保留）
 * - `targetScope` 0/1/2 直接对应；同时写 `titleOnly`，老编辑页与老逻辑才看得懂
 * - `textColor` / `bgColor` / 边框 / 字号偏移 / 字重 / 斜体 → 结构化字段
 * - `underlineMode` 1..5 原样；6（删除线）转成 CSS；7（荧光）没有原生等价物，降级并提示
 * - `bgImageFit` / `bgImageScale` / `np*` 原样
 * - `bgImage` / `fontPath` 是 md3 那台设备上的绝对路径，导不进来：丢掉并给一条兼容提示，
 *   用户之后在编辑页重新选图即可
 */
internal object HighlightMd3Rules {

    private const val MAX_KEYWORD = 16384
    private const val MAX_CSS = 32768

    /** md3 的规则对象带 `pattern`，ARC 的带 `keyword`——按这个区分来源。 */
    private fun isMd3Rule(value: JsonElement): Boolean =
        value.isJsonObject && value.asJsonObject.has("pattern") &&
            !value.asJsonObject.has("keyword")

    fun isMd3Array(array: JsonArray): Boolean =
        array.size() > 0 && array.all(::isMd3Rule)

    fun parse(
        array: JsonArray,
        assetResolver: ((String) -> ByteArray?)? = null
    ): HighlightPackage {
        val warnings = arrayListOf<String>()
        val assets = LinkedHashMap<String, ByteArray>()
        val readerAssets = LinkedHashMap<String, ReaderAssetPayload>()
        var imageDropped = 0
        var fontDropped = 0
        var glowDowngraded = 0
        val rules = array.mapIndexedNotNull { index, element ->
            runCatching {
                val obj = element.asJsonObject
                val keyword = obj.string("pattern")
                require(keyword.isNotEmpty()) { "pattern 为空" }
                require(keyword.length <= MAX_KEYWORD) { "正则表达式过长" }
                val scope = obj.integer("targetScope", 0).coerceIn(0, 2)
                var css = ""
                val underlineMode = obj.integer("underlineMode", 0)
                val nativeMode = when (underlineMode) {
                    in 1..5 -> underlineMode
                    // 删除线在 ARC 里是 CSS 的事，原生画线只有 1..5。
                    6 -> { css = "text-decoration-line:line-through"; 0 }
                    // 荧光笔（7）没有对应实现：保留底色/字色，画线降级为无。
                    else -> { if (underlineMode == 7) glowDowngraded++; 0 }
                }
                // md3 的下划线颜色是独立字段，没有原生字段可落，转成 CSS 的 text-decoration-color；
                // NativeHighlights 画原生画线时会优先读它，其次才退回文字颜色。
                obj.argb("underlineColor")?.let { color ->
                    val decl = "text-decoration-color:" + HighlightStyle.cssColor(color)
                    css = if (css.isEmpty()) decl else "$css;$decl"
                }
                val bgImageName = obj.string("bgImage")
                var assetId: String? = null
                if (bgImageName.isNotBlank()) {
                    val bytes = assetResolver?.invoke(bgImageName)
                    if (bytes != null && bytes.size <= HighlightPackageParser.MAX_IMAGE_BYTES &&
                        HighlightPackageParser.imageMime(bytes) != null
                    ) {
                        assetId = HighlightPackageParser.sha256(bytes)
                        assets.putIfAbsent(assetId, bytes)
                    } else {
                        imageDropped++
                    }
                }
                // md3 的 fontPath 指向包里的字体文件。把字体作为阅读素材导入，并写进
                // font-family，让 WebView 和原生画字都走同一个字体。
                val fontName = obj.string("fontPath")
                var importedFontId: String? = null
                if (fontName.isNotBlank()) {
                    val bytes = assetResolver?.invoke(fontName)
                    val valid = bytes != null && bytes.size.toLong() <= ReaderAssetFormat.MAX_FILE_BYTES &&
                        runCatching { ReaderAssetFormat.inspect(bytes).kind == "font" }.getOrDefault(false)
                    if (valid && bytes != null) {
                        val id = HighlightPackageParser.sha256(bytes)
                        importedFontId = id
                        readerAssets.putIfAbsent(
                            id,
                            ReaderAssetPayload(
                                id = id,
                                name = fontName.substringAfterLast('/').substringAfterLast('\\').take(256),
                                bytes = bytes
                            )
                        )
                    } else {
                        fontDropped++
                    }
                }
                importedFontId?.let { id ->
                    val decl = "font-family:'" + ReaderAssetReferences.fontFamily(id) + "'"
                    css = if (css.isEmpty()) decl else "$css;$decl"
                }
                require(css.length <= MAX_CSS) { "样式过长" }
                HighlightRule(
                    name = obj.string("name").ifBlank { keyword.take(60) }.take(512),
                    keyword = keyword,
                    isRegex = true,
                    isMultiline = false,
                    enabled = obj.bool("enabled", true),
                    sortOrder = obj.integer("sortOrder", obj.integer("position", index)),
                    global = true,
                    bookUrl = null,
                    targetScope = scope,
                    titleOnly = scope == 1,
                    styleType = "textColor",
                    styleCssText = css,
                    asset = assetId,
                    textColor = obj.argb("textColor"),
                    bgColor = obj.argb("bgColor"),
                    borderColor = obj.argb("borderColor"),
                    borderColorNight = obj.argb("borderColorNight"),
                    borderWidth = obj.float("borderWidth", 1f),
                    borderRadius = obj.float("borderRadius", 4f),
                    fontSizeOffset = obj.integer("fontSizeOffset", 0),
                    fontWeight = obj.integer("fontWeight", 400),
                    isItalic = obj.bool("isItalic"),
                    underlineMode = nativeMode,
                    underlineWidth = obj.float("underlineWidth", 1f),
                    underlineOffset = obj.float("underlineOffset", 3f),
                    underlineSvgPath = obj.string("underlineSvgPath").ifBlank { null },
                    underlineColorNight = obj.argb("underlineColorNight"),
                    bgImageFit = obj.integer("bgImageFit", 0),
                    bgImageScale = obj.float("bgImageScale", 1f),
                    npLeft = obj.float("npLeft", 0.1f),
                    npRight = obj.float("npRight", 0.1f),
                    npTop = obj.float("npTop", 0.1f),
                    npBottom = obj.float("npBottom", 0.1f),
                    nightFollowDay = obj.bool("nightFollowDay", true),
                    textColorNight = obj.argb("textColorNight"),
                    bgColorNight = obj.argb("bgColorNight"),
                ).normalized().let { rule ->
                    val issue = HighlightMatcher.validationError(rule)
                    if (issue != null) {
                        warnings.add(rule.displayName() + "：表达式不可用：" + issue)
                    }
                    rule.copy(importWarning = issue?.let { "表达式不可用：$it" }.orEmpty())
                }
            }.getOrElse {
                warnings.add("第 ${index + 1} 条未导入：${it.message ?: "格式错误"}")
                null
            }
        }.sortedBy { it.sortOrder }
        require(rules.isNotEmpty()) {
            warnings.joinToString("\n").ifBlank { "没有可导入的高亮规则" }
        }
        if (imageDropped > 0) {
            warnings.add("$imageDropped 条规则带的是原设备上的背景图，导入后不可用；可在编辑页重新选图")
        }
        if (fontDropped > 0) {
            warnings.add("$fontDropped 条规则引用的字体文件缺失或格式不支持，将使用当前阅读字体")
        }
        if (glowDowngraded > 0) {
            warnings.add("$glowDowngraded 条「荧光」规则没有对应实现，已降级为只保留字色/底色")
        }
        return HighlightPackage(
            rules = rules,
            assets = assets,
            warnings = warnings,
            resources = readerAssets.values.toList()
        )
    }

    private fun JsonObject.string(key: String, fallback: String = ""): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString ?: fallback
    private fun JsonObject.bool(key: String, fallback: Boolean = false): Boolean =
        get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean ?: fallback
    private fun JsonObject.integer(key: String, fallback: Int): Int =
        get(key)?.takeIf { it.isJsonPrimitive }?.asInt ?: fallback
    private fun JsonObject.float(key: String, fallback: Float): Float =
        get(key)?.takeIf { it.isJsonPrimitive }?.asFloat ?: fallback
    private fun JsonObject.argb(key: String): Int? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asInt
}
