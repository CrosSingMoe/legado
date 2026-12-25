package io.legado.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Config 的 equals/hashCode 都从 toMap 派生：任何字段（含九宫格五栏）都不能被漏掉。
 */
class ThemeConfigEqualityTest {

    private fun base() = ThemeConfig.Config(
        themeName = "t",
        isNightTheme = false,
        primaryColor = "#112233",
        accentColor = "#445566",
        backgroundColor = "#ffffff",
        bottomBackground = "#eeeeee",
        transparentNavBar = false,
        backgroundImgPath = null,
        backgroundImgBlur = 0,
    )

    @Test
    fun nineSliceFieldsParticipateInEquality() {
        val a = base().copy(panelNineSliceLeft = 0.1f)
        val b = base().copy(panelNineSliceLeft = 0.2f)
        assertNotEquals(a, b)
    }

    @Test
    fun nineSliceFieldsAreAllInToMap() {
        val config = base().copy(
            panelNineSliceLeft = 0.1f,
            panelNineSliceRight = 0.2f,
            panelNineSliceTop = 0.3f,
            panelNineSliceBottom = 0.4f,
            panelNineSliceStretch = "horizontal",
        )
        val map = config.toMap()
        assertEquals(0.1f, map["panelNineSliceLeft"] as Float)
        assertEquals(0.2f, map["panelNineSliceRight"] as Float)
        assertEquals(0.3f, map["panelNineSliceTop"] as Float)
        assertEquals(0.4f, map["panelNineSliceBottom"] as Float)
        assertEquals("horizontal", map["panelNineSliceStretch"])
    }

    @Test
    fun equalConfigsHaveEqualHashCode() {
        val a = base().copy(panelNineSliceLeft = 0.1f, cardColor = "#101010")
        val b = base().copy(panelNineSliceLeft = 0.1f, cardColor = "#101010")
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }
}
