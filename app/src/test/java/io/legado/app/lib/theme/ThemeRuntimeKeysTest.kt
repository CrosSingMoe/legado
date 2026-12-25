package io.legado.app.lib.theme

import io.legado.app.constant.PreferKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 日夜成对键的登记表：迁移、按模式取键、allKeys 都必须覆盖全部颜色/透明度/字体键。
 */
class ThemeRuntimeKeysTest {

    private val colorPairs = listOf(
        PreferKey.themeCardColor to PreferKey.themeCardColorN,
        PreferKey.themeMutedColor to PreferKey.themeMutedColorN,
        PreferKey.themeSearchFieldBackgroundColor to PreferKey.themeSearchFieldBackgroundColorN,
        PreferKey.themeTabBackgroundColor to PreferKey.themeTabBackgroundColorN,
        PreferKey.themeShelfColor to PreferKey.themeShelfColorN,
        PreferKey.uiSecondTextColor to PreferKey.uiSecondTextColorN,
        PreferKey.themeDividerColor to PreferKey.themeDividerColorN,
        PreferKey.themeDialogBgColor to PreferKey.themeDialogBgColorN,
        PreferKey.themeMenuBgColor to PreferKey.themeMenuBgColorN,
        PreferKey.cardTextColor to PreferKey.cardTextColorN,
        PreferKey.inputBgColor to PreferKey.inputBgColorN,
        PreferKey.inputBorderColor to PreferKey.inputBorderColorN,
    )

    private val otherPairs = listOf(
        PreferKey.searchFieldAlpha to PreferKey.searchFieldAlphaN,
        PreferKey.inputFieldAlpha to PreferKey.inputFieldAlphaN,
        PreferKey.menuAlpha to PreferKey.menuAlphaN,
        PreferKey.dialogFontScale to PreferKey.dialogFontScaleN,
        PreferKey.fontScale to PreferKey.fontScaleN,
        PreferKey.uiFontPath to PreferKey.uiFontPathN,
    )

    @Test
    fun allKeysCoversEveryNightPair() {
        val keys = ThemeRuntimeKeys.allKeys()
        (colorPairs + otherPairs).forEach { (day, night) ->
            assertTrue("缺日键 $day", day in keys)
            assertTrue("缺夜键 $night", night in keys)
        }
    }

    @Test
    fun activeColorKeyRedirectsAllColorPairs() {
        colorPairs.forEach { (day, night) ->
            assertEquals(day, ThemeRuntimeKeys.activeColorKey(day, false))
            assertEquals(night, ThemeRuntimeKeys.activeColorKey(day, true))
            assertEquals(night, ThemeRuntimeKeys.activeColorKey(night, true))
            assertEquals(day, ThemeRuntimeKeys.activeColorKey(night, false))
        }
    }

    @Test
    fun activeColorKeyLeavesUnknownKeyAlone() {
        assertEquals("unknown", ThemeRuntimeKeys.activeColorKey("unknown", true))
        assertEquals("unknown", ThemeRuntimeKeys.activeColorKey("unknown", false))
    }
}
