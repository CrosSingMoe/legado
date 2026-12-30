package io.legado.app.help.config

import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import androidx.core.graphics.toColorInt
import org.json.JSONObject
import splitties.init.appCtx
import java.io.File

/**
 * 把 Reeden(.red) 主题包里的阅读排版数据（reader_schema/schema.json 的 layoutConfig）
 * 转换成 Arc 的 LayoutProfile（原生排版）。
 *
 * red 的 layoutConfig 是一个嵌套 JSON 字符串，字段单位与 Arc 不同，这里做映射。
 * 只做"尽力映射"，无法映射的字段忽略，不影响主界面主题导入。
 */
object RedLayoutImporter {

    /**
     * @param schemaFile red 包里的 reader_schema/<id>/schema.json
     * @param profileName 生成的排版包名称
     * @param resourceDir red 包解压根目录（用于查找背景图/字体）
     * @param schemaBgImage red 包内 reader_schema/<id>/bg.img（可空）
     * @return 生成的 LayoutProfile（未保存，调用方决定 save）
     */
    fun buildProfile(
        schemaFile: File,
        profileName: String,
        resourceDir: File,
        schemaBgImage: File?
    ): LayoutProfile? {
        val root = runCatching {
            JSONObject(schemaFile.readText(Charsets.UTF_8))
        }.getOrNull() ?: return null

        // 新版 Reeden 主题的 reader_schema 可能只带颜色/背景图，没有 layoutConfig（排版参数）：
        // 这种情况也生成一个排版包（默认排版 + schema 里的颜色/背景图），而不是直接放弃。
        val layoutJson = root.optString("layoutConfig", "")
        val lc = if (layoutJson.isBlank()) {
            JSONObject()
        } else {
            runCatching { JSONObject(layoutJson) }.getOrNull() ?: return null
        }

        val config = ReadBookConfig.Config()

        // 字号（red fontSize 是 sp，直接取整）
        val redFontSize = lc.optDouble("fontSize", Double.NaN).takeIf { it.isFinite() && it > 0 }
        redFontSize?.let {
            config.textSize = it.toInt().coerceIn(5, 80)
        }
        val baseFont = redFontSize ?: 18.0

        // 行距：red lineSpacing 是像素行高，Arc lineSpacingExtra 是"行高倍数×10"。
        // 换算：lineSpacingExtra = (red行高px / 字号px) × 10
        lc.optDouble("lineSpacing", Double.NaN).takeIf { it.isFinite() && it > 0 }?.let {
            val multiple = it / baseFont
            config.lineSpacingExtra = (multiple * 10).toInt().coerceIn(0, 120)
        }
        // 字距：red letterSpacing 是像素，Arc letterSpacing 是 em 倍数。
        // 换算：em = red_px / 字号px
        lc.optDouble("letterSpacing", Double.NaN).takeIf { it.isFinite() }?.let {
            val em = it / baseFont
            config.letterSpacing = em.toFloat().coerceIn(-1f, 2f)
        }
        // 段距：red paragraphSpacing 是像素，Arc paragraphSpacing 是"行高倍数×10"。
        // 换算：paragraphSpacing = (red_px / 字号px) × 10
        lc.optDouble("paragraphSpacing", Double.NaN).takeIf { it.isFinite() && it > 0 }?.let {
            val multiple = it / baseFont
            config.paragraphSpacing = (multiple * 10).toInt().coerceIn(0, 120)
        }
        // 字重：red 1-9 档 -> Arc 100-900
        lc.optInt("textFontWeight", -1).takeIf { it in 1..9 }?.let {
            config.textBold = (it * 100).coerceIn(100, 900)
        }
        // 标题
        lc.optBoolean("titleBoldEnabled", false).let { enabled ->
            if (enabled) {
                val titleWeight = lc.optInt("titleFontBold", -1)
                if (titleWeight in 1..9) config.titleSize = 0 // 标题字号差由 titleSize 控制，这里保留默认
            }
        }
        lc.optDouble("titleFontSizeDiff", Double.NaN).takeIf { it.isFinite() && it != 0.0 }?.let {
            config.titleSize = it.toInt().coerceIn(0, 60)
        }
        lc.optDouble("titleMarginTop", Double.NaN).takeIf { it.isFinite() }?.let {
            config.titleTopSpacing = it.toInt().coerceIn(0, 300)
        }
        lc.optDouble("titlePaddingBottom", Double.NaN).takeIf { it.isFinite() }?.let {
            config.titleBottomSpacing = it.toInt().coerceIn(0, 300)
        }
        // 页边距
        lc.optDouble("paddingLeft", Double.NaN).takeIf { it.isFinite() }?.let {
            config.paddingLeft = it.toInt().coerceIn(0, 200)
        }
        lc.optDouble("paddingRight", Double.NaN).takeIf { it.isFinite() }?.let {
            config.paddingRight = it.toInt().coerceIn(0, 200)
        }
        lc.optDouble("contentPaddingTop", Double.NaN).takeIf { it.isFinite() }?.let {
            config.paddingTop = it.toInt().coerceIn(0, 300)
        }
        lc.optDouble("contentPaddingBottom", Double.NaN).takeIf { it.isFinite() }?.let {
            config.paddingBottom = it.toInt().coerceIn(0, 300)
        }
        // 页眉页脚 padding（负值归 0）
        lc.optDouble("headerPaddingTop", Double.NaN).takeIf { it.isFinite() }?.let {
            config.headerPaddingTop = it.toInt().coerceIn(0, 150)
        }
        lc.optDouble("headerPaddingBottom", Double.NaN).takeIf { it.isFinite() }?.let {
            config.headerPaddingBottom = it.toInt().coerceIn(0, 150)
        }
        lc.optDouble("headerPaddingLeft", Double.NaN).takeIf { it.isFinite() }?.let {
            config.headerPaddingLeft = it.toInt().coerceIn(0, 200)
        }
        lc.optDouble("headerPaddingRight", Double.NaN).takeIf { it.isFinite() }?.let {
            config.headerPaddingRight = it.toInt().coerceIn(0, 200)
        }
        lc.optDouble("footerPaddingTop", Double.NaN).takeIf { it.isFinite() }?.let {
            config.footerPaddingTop = it.toInt().coerceIn(0, 150)
        }
        lc.optDouble("footerPaddingBottom", Double.NaN).takeIf { it.isFinite() }?.let {
            config.footerPaddingBottom = it.toInt().coerceIn(0, 150)
        }
        lc.optDouble("footerPaddingLeft", Double.NaN).takeIf { it.isFinite() }?.let {
            config.footerPaddingLeft = it.toInt().coerceIn(0, 200)
        }
        lc.optDouble("footerPaddingRight", Double.NaN).takeIf { it.isFinite() }?.let {
            config.footerPaddingRight = it.toInt().coerceIn(0, 200)
        }
        // 页眉页脚内容槽位
        config.tipHeaderLeft = mapStatusItem(lc.optString("statusItemTypeHeaderLeft", "none"))
        config.tipHeaderMiddle = mapStatusItem(lc.optString("statusItemTypeHeaderCenter", "none"))
        config.tipHeaderRight = mapStatusItem(lc.optString("statusItemTypeHeaderRight", "none"))
        config.tipFooterLeft = mapStatusItem(lc.optString("statusItemTypeFooterLeft", "none"))
        config.tipFooterMiddle = mapStatusItem(lc.optString("statusItemTypeFooterCenter", "none"))
        config.tipFooterRight = mapStatusItem(lc.optString("statusItemTypeFooterRight", "none"))
        // 页眉页脚模式：有内容则显示
        config.headerMode = ReadTipConfig.HEADER_MODE_SHOW
        config.footerMode = ReadTipConfig.FOOTER_MODE_SHOW
        // 下划线
        when (lc.optString("lineUnderlineStyle", "none")) {
            "solid", "line" -> config.underlineMode = 1
            "dashed", "dash" -> config.underlineMode = 2
            else -> config.underlineMode = 0
        }
        lc.optDouble("lineUnderlineHeight", Double.NaN).takeIf { it.isFinite() }?.let {
            config.underlineStrokeWidth = it.toFloat().coerceIn(0.5f, 4f)
        }
        lc.optDouble("lineUnderlineDashLength", Double.NaN).takeIf { it.isFinite() }?.let {
            config.underlineDashLength = it.toFloat().coerceIn(2f, 30f)
        }

        // 颜色：优先用 schema 顶层，其次 lightColorSchema
        val light = root.optJSONObject("lightColorSchema")
        val textColor = root.optString("textColor").ifBlank { light?.optString("textColor").orEmpty() }
        val bgColor = root.optString("backgroundColor").ifBlank { light?.optString("backgroundColor").orEmpty() }
        applyTextColor(config, textColor)
        applyBgColor(config, bgColor)

        // 背景图：reader_schema bg.img 优先
        var bgFile = ""
        if (schemaBgImage != null && schemaBgImage.isFile) {
            bgFile = schemaBgImage.name
            config.bgType = 2
            config.bgStr = schemaBgImage.name
        }

        // 高亮规则绑定
        val boundIds = parseBoundHighlightIds(lc)

        val profile = LayoutProfile(
            id = "layout_red_${java.util.UUID.randomUUID()}",
            name = profileName.ifBlank { "RED 排版" },
            renderMode = LayoutProfile.MODE_NATIVE,
            readConfigJson = GSON.toJson(config),
            highlightRuleIds = boundIds,
            bgFile = bgFile
        )
        return profile
    }

    private fun applyTextColor(config: ReadBookConfig.Config, color: String) {
        parseColor(color)?.let { config.setCurTextColor(it) }
    }

    private fun applyBgColor(config: ReadBookConfig.Config, color: String) {
        if (color.isBlank()) return
        if (config.bgType == 2) return // 已有背景图优先
        runCatching {
            config.bgType = 0
            config.bgStr = color
        }
    }

    private fun parseColor(value: String): Int? {
        return runCatching { value.toColorInt() }.getOrNull()
    }

    private fun parseBoundHighlightIds(lc: JSONObject): List<String>? {
        val arr = lc.optJSONArray("boundHighlightRuleIds") ?: return null
        val ids = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "")
            if (v.isNotBlank()) ids.add(v)
        }
        return ids.ifEmpty { null }
    }

    /** red 的 statusItemType 字符串 -> Arc ReadTipConfig 常量 */
    private fun mapStatusItem(type: String): Int = when (type.lowercase()) {
        "chaptername", "chaptertitle", "title" -> ReadTipConfig.chapterTitle
        "time" -> ReadTipConfig.time
        "battery" -> ReadTipConfig.battery
        "batterypercent", "batterypercentage" -> ReadTipConfig.batteryPercentage
        "pageinchapter", "page" -> ReadTipConfig.page
        "pageinbook", "pagetotal", "pageandtotal" -> ReadTipConfig.pageAndTotal
        "progress", "bookprogress", "totalprogress" -> ReadTipConfig.totalProgress
        "bookname" -> ReadTipConfig.bookName
        "none", "" -> ReadTipConfig.none
        else -> ReadTipConfig.none
    }
}
