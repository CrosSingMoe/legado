package io.legado.app.lib.theme

import android.content.Context
import androidx.core.graphics.ColorUtils
import io.legado.app.help.config.AppConfig

/**
 * 弹窗 / 菜单 / 卡片共用的外观 token。
 *
 * 三层（弹窗、浮层菜单、卡片）的圆角、描边、阴影都从这里取，避免各写一套 dp 值。
 * 圆角本身仍然由 `UiCorner.panelRadius`（吃主题的圆角系数）推导。
 */
object AppSurfaceTokens {

    /** 弹窗/菜单统一阴影 */
    const val DialogShadowDp = 14

    /** 统一描边宽度 */
    const val BorderWidthDp = 1

    fun radiusDp(context: Context): Float = context.composePanelRadius().value

    fun actionRadiusDp(context: Context): Float = context.composeActionRadius().value

    /** 没显式设置面板边框色时，用一贯的描边色（浅色主题淡黑、深色主题淡白） */
    fun borderColor(context: Context): Int {
        return UiCorner.panelBorderColor(context)
            ?: ColorUtils.setAlphaComponent(
                if (AppConfig.isNightTheme) android.graphics.Color.WHITE else android.graphics.Color.BLACK,
                0x24
            )
    }
}
