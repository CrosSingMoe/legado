package io.legado.app.help.book.highlight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 结构化样式（md3 口径）落到 CSS 声明上的口径：
 * 结构字段先落、styleType 只补空、raw CSS 最后覆盖。
 */
class HighlightStructuredStyleTest {

    private val day = HighlightStyle.Palette()
    private val night = HighlightStyle.Palette(night = true)

    private fun css(rule: HighlightRule, palette: HighlightStyle.Palette = day) =
        HighlightStyle.declarations(rule, palette) { "" }

    @Test
    fun textColorAndBackgroundBecomeCss() {
        val values = css(HighlightRule(textColor = 0xFFFF8C00.toInt(), bgColor = 0x40FF0000))
        assertEquals("rgba(255,140,0,1.000)", values["color"])
        assertEquals("rgba(255,0,0,0.251)", values["background-color"])
    }

    @Test
    fun borderCarriesWidthAndRadius() {
        val values = css(
            HighlightRule(
                borderColor = 0xFF112233.toInt(),
                borderWidth = 1.5f,
                borderRadius = 6f,
            )
        )
        assertEquals("1.50px solid rgba(17,34,51,1.000)", values["border"])
        assertEquals("6.0px", values["border-radius"])
    }

    @Test
    fun noBorderColourMeansNoBorderKeys() {
        val values = css(HighlightRule(borderWidth = 3f, borderRadius = 8f))
        assertNull(values["border"])
        assertNull(values["border-radius"])
    }

    @Test
    fun rawCssOverridesStructuredColour() {
        val values = css(HighlightRule(textColor = 0xFFFF0000.toInt(), styleCssText = "color:#123456"))
        assertEquals("#123456", values["color"])
    }

    @Test
    fun nightColoursOnlyApplyWhenNightFollowDayIsOff() {
        val rule = HighlightRule(
            textColor = 0xFFFF0000.toInt(),
            bgColor = 0xFF0000FF.toInt(),
            textColorNight = 0xFF00FF00.toInt(),
            bgColorNight = 0xFFFFFF00.toInt(),
        )
        // 默认 nightFollowDay = true：夜里也用白天那套，老规则行为不变。
        assertEquals("rgba(255,0,0,1.000)", css(rule, night)["color"])
        val overridden = rule.copy(nightFollowDay = false)
        assertEquals("rgba(0,255,0,1.000)", css(overridden, night)["color"])
        assertEquals("rgba(255,255,0,1.000)", css(overridden, night)["background-color"])
        assertEquals("rgba(255,0,0,1.000)", css(overridden, day)["color"])
    }

    @Test
    fun typographyBecomesDeclarations() {
        val values = css(HighlightRule(fontSizeOffset = 4, fontWeight = 600, isItalic = true))
        assertEquals("calc(1em + 4px)", values["font-size"])
        assertEquals("600", values["font-weight"])
        assertEquals("italic", values["font-style"])
    }

    @Test
    fun regularWeightAndZeroOffsetStaySilent() {
        val values = css(HighlightRule(fontSizeOffset = 0, fontWeight = 400, isItalic = false))
        assertNull(values["font-size"])
        assertNull(values["font-weight"])
        assertNull(values["font-style"])
    }

    @Test
    fun targetScopeResolvesLegacyTitleOnly() {
        assertEquals(0, HighlightRule().resolvedTargetScope())
        assertEquals(1, HighlightRule(titleOnly = true).resolvedTargetScope())
        assertEquals(2, HighlightRule(targetScope = 2).resolvedTargetScope())
        // 显式作用域优先于老开关：导入的「仅正文」规则不能被旧字段翻回「仅标题」。
        assertEquals(2, HighlightRule(targetScope = 2, titleOnly = true).resolvedTargetScope())
        assertEquals(1, HighlightRule(titleOnly = true).normalized().targetScope)
    }
}
