package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.utils.ImageTypeUtils
import io.legado.app.utils.getPrefString

/**
 * 五个主界面（书架 / 发现 / 订阅 / 统计 / 我的）顶栏共用的尺寸规格。
 *
 * 和 MainTopBarView 里的 dimen 对齐：
 * - 默认顶栏：状态栏下 8dp + 标题行 42dp（bookshelf_title_row_margin_top / bookshelf_title_select_height）
 * - 常规顶栏：上下 5dp + 标题行 36dp（top_bar_regular_action_size）
 */
object MainTopBarMetrics {
    val HorizontalPadding = 16.dp
    val DefaultTopPadding = 8.dp
    val DefaultTitleHeight = 42.dp
    val RegularVerticalPadding = 5.dp
    val RegularTitleHeight = 36.dp
    val TitleToSearchSpacing = 6.dp
    val SearchBottomPadding = 8.dp
}

fun TopBarConfig.Config.isRegularTopBar(): Boolean = style == TopBarConfig.STYLE_REGULAR

fun TopBarConfig.Config.titleRowTopPadding() =
    if (isRegularTopBar()) {
        MainTopBarMetrics.RegularVerticalPadding
    } else {
        MainTopBarMetrics.DefaultTopPadding
    }

fun TopBarConfig.Config.titleRowHeight() =
    if (isRegularTopBar()) {
        MainTopBarMetrics.RegularTitleHeight
    } else {
        MainTopBarMetrics.DefaultTitleHeight
    }

/**
 * 主界面顶栏背景层。
 *
 * 常规顶栏：画顶栏壁纸 + 背景色 + 圆角（与 MainTopBarView.renderBackgroundLayer 同一套参数，
 * 壁纸不透明度 / 裁切 / 九宫格都生效）；
 * 默认顶栏：不画壁纸，沿用调用方给的主题底色（MainTopBarView 默认样式也是透明底）。
 */
@Composable
fun MainTopBarBackdrop(
    config: TopBarConfig.Config,
    defaultColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!config.isRegularTopBar()) {
        Box(modifier.background(defaultColor)) { content() }
        return
    }
    val context = LocalContext.current
    val isNight = AppConfig.isNightTheme
    val radius = remember(config.cornerScale) {
        (TopBarConfig.cornerRadius(context, config) / context.resources.displayMetrics.density).dp
    }
    val state = remember(
        config.wallpaperPath,
        config.wallpaperAlpha,
        config.wallpaperScaleType,
        config.backgroundColor,
        isNight
    ) {
        val file = TopBarConfig.currentWallpaperFile(context, isNight)
        val alpha = config.wallpaperAlpha.coerceIn(0, 100) / 100f
        val nineSlice = config.wallpaperScaleType == ThemeConfig.PANEL_BG_NINE_SLICE
        ComposeThemeImageState(
            file = file,
            animated = ImageTypeUtils.isAnimatedImage(file),
            alpha = alpha,
            crop = if (nineSlice) null else topBarWallpaperCrop(config),
            nineSlice = nineSlice,
            sliceLeft = context.getPrefString(PreferKey.topBarNineSliceLeft)?.toFloatOrNull() ?: (1f / 3f),
            sliceRight = context.getPrefString(PreferKey.topBarNineSliceRight)?.toFloatOrNull() ?: (1f / 3f),
            sliceTop = context.getPrefString(PreferKey.topBarNineSliceTop)?.toFloatOrNull() ?: (1f / 3f),
            sliceBottom = context.getPrefString(PreferKey.topBarNineSliceBottom)?.toFloatOrNull() ?: (1f / 3f),
            sliceStretch = context.getPrefString(PreferKey.topBarNineSliceStretch) ?: "all",
            fallbackColor = TopBarConfig.withOpacity(
                TopBarConfig.resolveBackgroundColor(config),
                config.wallpaperAlpha
            )
        )
    }
    Box(modifier) {
        ComposeThemeImageLayer(
            state = state,
            modifier = Modifier.matchParentSize(),
            cornerRadius = radius,
            stableWidthScale = true
        )
        content()
    }
}

private fun topBarWallpaperCrop(config: TopBarConfig.Config): ComposeThemeImageCrop? {
    val left = config.wallpaperCropLeft ?: return null
    val top = config.wallpaperCropTop ?: return null
    val right = config.wallpaperCropRight ?: return null
    val bottom = config.wallpaperCropBottom ?: return null
    if (right <= left || bottom <= top) return null
    return ComposeThemeImageCrop(left, top, right, bottom)
}
