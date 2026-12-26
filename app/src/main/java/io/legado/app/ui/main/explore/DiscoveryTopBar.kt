package io.legado.app.ui.main.explore

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.TopBarConfig
import io.legado.app.ui.widget.compose.AppSearchField
import io.legado.app.ui.widget.compose.MainTopBarBackdrop
import io.legado.app.ui.widget.compose.MainTopBarMetrics
import io.legado.app.ui.widget.compose.rememberAppSettingPalette
import io.legado.app.ui.widget.compose.titleRowHeight
import io.legado.app.ui.widget.compose.titleRowTopPadding

/**
 * 发现页的「发现」标题行。
 *
 * 尺寸和背景跟书架 / 我的 / 主界面顶栏同规格：
 * - 状态栏内边距 + 左右 16dp；
 * - 顶距 / 行高跟随顶栏设置（默认 8+42dp，常规 5+36dp）；
 * - 背景读取 TopBarConfig（常规顶栏画壁纸，默认顶栏透明）。
 */
@Composable
fun DiscoveryTitleRow(
    topBarConfig: TopBarConfig.Config,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.discovery)
) {
    val palette = rememberAppSettingPalette()
    MainTopBarBackdrop(
        config = topBarConfig,
        defaultColor = Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    start = MainTopBarMetrics.HorizontalPadding,
                    end = MainTopBarMetrics.HorizontalPadding,
                    top = topBarConfig.titleRowTopPadding()
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarConfig.titleRowHeight()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = palette.primaryText,
                    fontSize = 20.sp,
                    fontFamily = palette.titleFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(MainTopBarMetrics.TitleToSearchSpacing))
        }
    }
}

/**
 * 发现页（经典发现）的顶栏：标题行 + 搜索栏。
 *
 * 搜索栏用全应用统一的 [AppSearchField]，和书架 / 我的 同一套样式（读界面主题里的
 * 搜索框底色、不透明度、边框、圆角设置）。经典发现的搜索是实时筛选，所以这里用可输入模式。
 */
@Composable
fun DiscoverySearchHeader(
    topBarConfig: TopBarConfig.Config,
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.screen_find),
    title: String = stringResource(R.string.discovery),
    showGroupButton: Boolean = false,
    onGroupClick: () -> Unit = {},
    onMoreClick: (() -> Unit)? = null
) {
    val palette = rememberAppSettingPalette()
    MainTopBarBackdrop(
        config = topBarConfig,
        defaultColor = Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    start = MainTopBarMetrics.HorizontalPadding,
                    end = MainTopBarMetrics.HorizontalPadding,
                    top = topBarConfig.titleRowTopPadding()
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarConfig.titleRowHeight()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = palette.primaryText,
                    fontSize = 20.sp,
                    fontFamily = palette.titleFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.weight(1f))
                if (showGroupButton) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_groups),
                        contentDescription = stringResource(R.string.group),
                        tint = palette.primaryText,
                        modifier = Modifier
                            .clickable(onClick = onGroupClick)
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                if (onMoreClick != null) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_more_vert),
                        contentDescription = stringResource(R.string.more_menu),
                        tint = palette.primaryText,
                        modifier = Modifier
                            .clickable(onClick = onMoreClick)
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(MainTopBarMetrics.TitleToSearchSpacing))
            AppSearchField(
                query = query,
                hint = hint,
                palette = palette,
                onQueryChange = onQueryChange
            )
            Spacer(modifier = Modifier.height(MainTopBarMetrics.SearchBottomPadding))
        }
    }
}

/**
 * 统一搜索栏（只读点击版）：给新版发现（MainTopBarView 的搜索行）用，
 * 样式和书架 / 我的 的 AppSearchField 完全一致。
 */
@Composable
fun DiscoverySearchField(
    onClick: () -> Unit,
    hint: String = stringResource(R.string.search)
) {
    AppSearchField(
        query = "",
        hint = hint,
        palette = rememberAppSettingPalette(),
        onQueryChange = {},
        readOnly = true,
        onClick = onClick
    )
}
