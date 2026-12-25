package io.legado.app.lib.theme

import android.content.Context
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.defaultSharedPreferences

object ThemeRuntimeKeys {

    private const val legacyNightMigratedKey = "themeNightExtMigrated"

    /**
     * 日夜成对的偏好键：新加一对只在这里登一次。
     *
     * 旧值迁移（[migrateLegacyNightValues]）、按模式取键（[activeColorKey]）、以及需要遍历全部
     * 主题键的地方（[allKeys]）都从这一张表来，不再各写一份清单。
     *
     * 前 20 对是「日夜键拆分」前日夜共用旧键的那些；后 8 对是后来补的日夜键。
     */
    private val nightPairs = listOf(
        PreferKey.fontScale to PreferKey.fontScaleN,
        PreferKey.uiFontPath to PreferKey.uiFontPathN,
        PreferKey.titleFontPath to PreferKey.titleFontPathN,
        PreferKey.uiFontColor to PreferKey.uiFontColorN,
        PreferKey.titleFontColor to PreferKey.titleFontColorN,
        PreferKey.uiCornerScale to PreferKey.uiCornerScaleN,
        PreferKey.uiLayoutAlpha to PreferKey.uiLayoutAlphaN,
        PreferKey.dialogAlpha to PreferKey.dialogAlphaN,
        PreferKey.searchFieldAlpha to PreferKey.searchFieldAlphaN,
        PreferKey.inputFieldAlpha to PreferKey.inputFieldAlphaN,
        PreferKey.menuAlpha to PreferKey.menuAlphaN,
        PreferKey.menuItemAlpha to PreferKey.menuItemAlphaN,
        PreferKey.menuItemBgColor to PreferKey.menuItemBgColorN,
        PreferKey.uiCornerSearchFollow to PreferKey.uiCornerSearchFollowN,
        PreferKey.uiCornerReplyFollow to PreferKey.uiCornerReplyFollowN,
        PreferKey.themeCardColor to PreferKey.themeCardColorN,
        PreferKey.themeMutedColor to PreferKey.themeMutedColorN,
        PreferKey.themeSearchFieldBackgroundColor to PreferKey.themeSearchFieldBackgroundColorN,
        PreferKey.themeTabBackgroundColor to PreferKey.themeTabBackgroundColorN,
        PreferKey.themeShelfColor to PreferKey.themeShelfColorN,
        PreferKey.themeCardShadow to PreferKey.themeCardShadowN,
        PreferKey.themeCardBackgroundBlur to PreferKey.themeCardBackgroundBlurN,
        PreferKey.dialogFontScale to PreferKey.dialogFontScaleN,
        PreferKey.uiSecondTextColor to PreferKey.uiSecondTextColorN,
        PreferKey.themeDividerColor to PreferKey.themeDividerColorN,
        PreferKey.themeDialogBgColor to PreferKey.themeDialogBgColorN,
        PreferKey.themeMenuBgColor to PreferKey.themeMenuBgColorN,
        PreferKey.cardTextColor to PreferKey.cardTextColorN,
        PreferKey.inputBgColor to PreferKey.inputBgColorN,
        PreferKey.inputBorderColor to PreferKey.inputBorderColorN,
    )

    fun migrateLegacyNightValues(context: Context) {
        val prefs = context.defaultSharedPreferences
        if (prefs.getBoolean(legacyNightMigratedKey, false)) return
        val all = prefs.all
        val editor = prefs.edit()
        nightPairs.forEach { (dayKey, nightKey) ->
            if (!all.containsKey(nightKey)) {
                when (val value = all[dayKey]) {
                    is Int -> editor.putInt(nightKey, value)
                    is Boolean -> editor.putBoolean(nightKey, value)
                    is String -> editor.putString(nightKey, value)
                    is Float -> editor.putFloat(nightKey, value)
                    is Long -> editor.putLong(nightKey, value)
                }
            }
        }
        editor.putBoolean(legacyNightMigratedKey, true)
        editor.commit()
    }

    fun fontScale(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.fontScaleN else PreferKey.fontScale

    fun uiFontPath(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiFontPathN else PreferKey.uiFontPath

    fun titleFontPath(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.titleFontPathN else PreferKey.titleFontPath

    fun uiFontColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiFontColorN else PreferKey.uiFontColor

    fun titleFontColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.titleFontColorN else PreferKey.titleFontColor

    fun uiCornerScale(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiCornerScaleN else PreferKey.uiCornerScale

    fun uiLayoutAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiLayoutAlphaN else PreferKey.uiLayoutAlpha

    fun dialogAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.dialogAlphaN else PreferKey.dialogAlpha

    fun searchFieldAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.searchFieldAlphaN else PreferKey.searchFieldAlpha

    fun inputFieldAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.inputFieldAlphaN else PreferKey.inputFieldAlpha

    fun menuAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.menuAlphaN else PreferKey.menuAlpha

    fun menuItemAlpha(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.menuItemAlphaN else PreferKey.menuItemAlpha

    fun menuItemBgColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.menuItemBgColorN else PreferKey.menuItemBgColor

    fun dialogFontScale(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.dialogFontScaleN else PreferKey.dialogFontScale
    fun uiSecondTextColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiSecondTextColorN else PreferKey.uiSecondTextColor
    fun themeDividerColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeDividerColorN else PreferKey.themeDividerColor
    fun themeDialogBgColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeDialogBgColorN else PreferKey.themeDialogBgColor
    fun themeMenuBgColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeMenuBgColorN else PreferKey.themeMenuBgColor
    fun cardTextColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.cardTextColorN else PreferKey.cardTextColor
    fun inputBgColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.inputBgColorN else PreferKey.inputBgColor
    fun inputBorderColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.inputBorderColorN else PreferKey.inputBorderColor

    fun uiCornerSearchFollow(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiCornerSearchFollowN else PreferKey.uiCornerSearchFollow

    fun uiCornerReplyFollow(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.uiCornerReplyFollowN else PreferKey.uiCornerReplyFollow

    fun themeCardColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeCardColorN else PreferKey.themeCardColor

    fun themeMutedColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeMutedColorN else PreferKey.themeMutedColor

    fun themeSearchFieldBackgroundColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeSearchFieldBackgroundColorN else PreferKey.themeSearchFieldBackgroundColor

    fun themeTabBackgroundColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeTabBackgroundColorN else PreferKey.themeTabBackgroundColor

    fun themeShelfColor(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeShelfColorN else PreferKey.themeShelfColor

    fun themeCardShadow(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeCardShadowN else PreferKey.themeCardShadow

    fun themeCardBackgroundBlur(isNight: Boolean = AppConfig.isNightTheme): String =
        if (isNight) PreferKey.themeCardBackgroundBlurN else PreferKey.themeCardBackgroundBlur

    /**
     * 把「白天或夜间任意一个键」归一成当前模式该用的键。
     * 以前只覆盖 5 组颜色键，后来补的 7 组颜色键没登记，走这里时不会随日夜切换。
     */
    fun activeColorKey(key: String, isNight: Boolean = AppConfig.isNightTheme): String {
        val pair = nightPairs.firstOrNull { it.first == key || it.second == key } ?: return key
        return if (isNight) pair.second else pair.first
    }

    /** 全部日夜成对键（日 + 夜），给需要整体迁移/清理/备份的地方用。 */
    fun allKeys(): Set<String> = nightPairs.flatMap { listOf(it.first, it.second) }.toSet()
}
