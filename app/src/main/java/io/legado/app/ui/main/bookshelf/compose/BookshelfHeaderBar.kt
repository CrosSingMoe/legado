package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
 * 书架头部：左上角标题（点击弹出底部筛选）+ 正下方固定搜索栏（显示 「搜索 N 本书」）。
 *
 * 顶栏规格和背景跟 MainTopBarView 对齐：
 * - 顶栏高度按 TopBarConfig 的样式走（默认 8+42dp / 常规 5+36dp）；
 * - 背景也跟顶栏设置走（常规样式画壁纸/圆角/不透明度，默认样式沿用传入的主题底色）。
 */
@Composable
fun BookshelfHeaderBar(
    title: String,
    bookCount: Int,
    topBarConfig: TopBarConfig.Config,
    backgroundColor: Color,
    contentColor: Color,
    secondaryColor: Color,
    searchBarColor: Color,
    onTitleClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleActions: @Composable RowScope.() -> Unit = {}
) {
    MainTopBarBackdrop(
        config = topBarConfig,
        defaultColor = backgroundColor,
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
                Row(
                    modifier = Modifier
                        .clickable(onClick = onTitleClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = contentColor,
                        fontSize = 20.sp,
                        fontFamily = rememberAppSettingPalette().titleFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_expand_more),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                titleActions()
                Icon(
                    painter = painterResource(id = R.drawable.ic_more_vert),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .clickable(onClick = onMoreClick)
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(MainTopBarMetrics.TitleToSearchSpacing))
            AppSearchField(
                query = "",
                hint = "搜索 $bookCount 本书",
                palette = rememberAppSettingPalette(),
                onQueryChange = {},
                readOnly = true,
                onClick = onSearchClick
            )
            Spacer(modifier = Modifier.height(MainTopBarMetrics.SearchBottomPadding))
        }
    }
}
