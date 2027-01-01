package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.BookGroup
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
 *
 * [showGroupTabs] 为 true 时换成旧版分组顶栏：第一行是一排可左右滑动、
 * 点击切换的分组标签，右边是「更多」，下面仍是搜索栏。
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
    showGroupTabs: Boolean = false,
    groupTabs: List<BookGroup> = emptyList(),
    selectedGroupId: Long? = null,
    onGroupSelect: (BookGroup) -> Unit = {},
    titleActions: @Composable RowScope.() -> Unit = {}
) {
    val palette = rememberAppSettingPalette()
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
            if (showGroupTabs) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topBarConfig.titleRowHeight()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GroupTabRow(
                        groups = groupTabs,
                        selectedGroupId = selectedGroupId,
                        contentColor = contentColor,
                        secondaryColor = secondaryColor,
                        selectedBackground = searchBarColor,
                        bodyFontFamily = palette.bodyFontFamily,
                        onGroupSelect = onGroupSelect,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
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
            } else {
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
                            fontFamily = palette.titleFontFamily,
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
            }
            Spacer(modifier = Modifier.height(MainTopBarMetrics.TitleToSearchSpacing))
            AppSearchField(
                query = "",
                hint = "搜索 $bookCount 本书",
                palette = palette,
                onQueryChange = {},
                readOnly = true,
                onClick = onSearchClick
            )
            Spacer(modifier = Modifier.height(MainTopBarMetrics.SearchBottomPadding))
        }
    }
}

@Composable
private fun GroupTabRow(
    groups: List<BookGroup>,
    selectedGroupId: Long?,
    contentColor: Color,
    secondaryColor: Color,
    selectedBackground: Color,
    bodyFontFamily: FontFamily,
    onGroupSelect: (BookGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedGroupId, groups) {
        val index = groups.indexOfFirst { it.groupId == selectedGroupId }
        if (index >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == index }
            if (!visible) listState.animateScrollToItem(index)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(groups, key = { it.groupId }) { group ->
            val selected = group.groupId == selectedGroupId
            Text(
                text = group.groupName,
                color = if (selected) contentColor else secondaryColor,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) selectedBackground else Color.Transparent)
                    .clickable { onGroupSelect(group) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
