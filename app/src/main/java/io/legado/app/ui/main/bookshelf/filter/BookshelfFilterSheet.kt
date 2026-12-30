package io.legado.app.ui.main.bookshelf.filter

import androidx.compose.foundation.background
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

/**
 * 书架筛选面板：标签 / 分类 / 作者 三个 Tab，外加可保存的 QuickFilter。
 *
 * 外观统一走 [AppDialogStyle]：主题里的圆角系数、弹窗不透明度、弹窗字号、卡片颜色、字体都生效。
 * 文案暂用中文字面量，避免一次引入大量 string 资源。
 */
private enum class FilterTab(val label: String) {
    TAG("标签"), GROUP("分类"), AUTHOR("作者")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfFilterSheet(
    filter: BookshelfFilter,
    counts: BookshelfFilterCounts,
    groups: List<BookGroup>,
    currentGroupId: Long?,
    customTags: List<String>,
    quickFilters: List<BookshelfQuickFilter>,
    onFilterChange: (BookshelfFilter) -> Unit,
    onSelectGroup: (BookGroup) -> Unit,
    onAddTag: () -> Unit,
    onToggleGroupShow: (BookGroup, Boolean) -> Unit,
    onEditGroup: (BookGroup) -> Unit,
    onManageGroups: () -> Unit,
    onSaveQuickFilter: () -> Unit,
    onApplyQuickFilter: (BookshelfQuickFilter) -> Unit,
    onDeleteQuickFilter: (BookshelfQuickFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val style = rememberAppDialogStyle()
    var tab by remember { mutableStateOf(FilterTab.TAG) }
    val baseDensity = LocalDensity.current
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val panelShape = RoundedCornerShape(style.panelRadius)

    Popup(
        alignment = Alignment.BottomStart,
        offset = IntOffset(0, with(baseDensity) { 4.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = baseDensity.density,
                fontScale = baseDensity.fontScale * style.fontScale
            )
        ) {
            Column(
                modifier = Modifier
                    .width((screenWidth - 24.dp).coerceAtMost(420.dp))
                    .heightIn(max = screenHeight * 0.72f)
                    .verticalScroll(rememberScrollState())
                    .clip(panelShape)
                    .background(style.surface)
                    .border(1.dp, style.stroke, panelShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "筛选书籍",
                        color = style.primaryText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = style.titleFontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    if (!filter.isEmpty) {
                        Text(
                            text = "清除",
                            color = style.accent,
                            fontSize = 14.sp,
                            fontFamily = style.bodyFontFamily,
                            modifier = Modifier
                                .clickable { onFilterChange(filter.clear()) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                // Tab 切换
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterTab.entries.forEach { item ->
                        FilterChip(
                            text = item.label,
                            count = null,
                            selected = item == tab,
                            style = style
                        ) { tab = item }
                    }
                }

                HorizontalDivider(color = style.stroke)

                when (tab) {
                    FilterTab.TAG -> TagTabContent(
                        filter = filter,
                        counts = counts,
                        customTags = customTags,
                        style = style,
                        onFilterChange = onFilterChange,
                        onAddTag = onAddTag
                    )

                    FilterTab.GROUP -> GroupTabContent(
                        counts = counts,
                        groups = groups,
                        currentGroupId = currentGroupId,
                        style = style,
                        onSelectGroup = onSelectGroup,
                        onToggleGroupShow = onToggleGroupShow,
                        onEditGroup = onEditGroup,
                        onManageGroups = onManageGroups
                    )

                    FilterTab.AUTHOR -> AuthorTabContent(
                        filter = filter,
                        counts = counts,
                        style = style,
                        onFilterChange = onFilterChange
                    )
                }

                HorizontalDivider(color = style.stroke)

                QuickFilterContent(
                    quickFilters = quickFilters,
                    style = style,
                    onSaveQuickFilter = onSaveQuickFilter,
                    onApplyQuickFilter = onApplyQuickFilter,
                    onDeleteQuickFilter = onDeleteQuickFilter
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagTabContent(
    filter: BookshelfFilter,
    counts: BookshelfFilterCounts,
    customTags: List<String>,
    style: AppDialogStyle,
    onFilterChange: (BookshelfFilter) -> Unit,
    onAddTag: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部", counts.total, filter.isEmpty, style) {
                onFilterChange(filter.clear())
            }
            FilterChip("#无标签", counts.untagged, filter.untaggedOnly, style) {
                onFilterChange(filter.toggleUntagged())
            }
            BookshelfReadState.entries.forEach { state ->
                FilterChip(
                    text = state.label(),
                    count = counts.readStateCount(state),
                    selected = state in filter.readStates,
                    style = style
                ) {
                    onFilterChange(filter.toggleReadState(state))
                }
            }
            FilterChip(
                "本地",
                counts.local,
                filter.sourceFilter == BookshelfSourceFilter.LOCAL,
                style
            ) {
                onFilterChange(filter.toggleSource(BookshelfSourceFilter.LOCAL))
            }
            FilterChip(
                "在线",
                counts.online,
                filter.sourceFilter == BookshelfSourceFilter.ONLINE,
                style
            ) {
                onFilterChange(filter.toggleSource(BookshelfSourceFilter.ONLINE))
            }
        }

        SectionTitle("我的标签", style)
        val allTags = (customTags + counts.tags.map { it.first }).distinct()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allTags.forEach { tag ->
                FilterChip(
                    text = tag,
                    count = counts.tagCount(tag),
                    selected = tag in filter.tags,
                    style = style
                ) {
                    onFilterChange(filter.toggleTag(tag))
                }
            }
            FilterChip("＋ 标签", null, false, style, onClick = onAddTag)
        }
        if (allTags.isEmpty()) {
            Text(
                text = "还没有自定义标签，点「＋ 标签」建一个",
                color = style.secondaryText,
                fontSize = 13.sp,
                fontFamily = style.bodyFontFamily
            )
        }
    }
}

@Composable
private fun GroupTabContent(
    counts: BookshelfFilterCounts,
    groups: List<BookGroup>,
    currentGroupId: Long?,
    style: AppDialogStyle,
    onSelectGroup: (BookGroup) -> Unit,
    onToggleGroupShow: (BookGroup, Boolean) -> Unit,
    onEditGroup: (BookGroup) -> Unit,
    onManageGroups: () -> Unit
) {
    val systemGroups = groups.filter { it.groupId < 0 && it.groupId != BookGroup.IdRoot }
    val userGroups = groups.filter { it.groupId > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("系统分类", style)
        systemGroups.forEach { group ->
            GroupRow(
                name = group.groupName,
                count = counts.groups[group.groupId] ?: 0,
                selected = group.groupId == currentGroupId,
                shown = group.show,
                style = style,
                onSelect = { onSelectGroup(group) },
                onShowChange = { onToggleGroupShow(group, it) },
                onEdit = { onEditGroup(group) }
            )
        }
        SectionTitle("自定义分类", style)
        if (userGroups.isEmpty()) {
            Text(
                text = "还没有自定义分类",
                color = style.secondaryText,
                fontSize = 13.sp,
                fontFamily = style.bodyFontFamily
            )
        }
        userGroups.forEach { group ->
            GroupRow(
                name = group.groupName,
                count = counts.groups[group.groupId] ?: 0,
                selected = group.groupId == currentGroupId,
                shown = group.show,
                style = style,
                onSelect = { onSelectGroup(group) },
                onShowChange = { onToggleGroupShow(group, it) },
                onEdit = { onEditGroup(group) }
            )
        }
        FilterChip("分组管理", null, false, style, onClick = onManageGroups)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthorTabContent(
    filter: BookshelfFilter,
    counts: BookshelfFilterCounts,
    style: AppDialogStyle,
    onFilterChange: (BookshelfFilter) -> Unit
) {
    if (counts.authors.isEmpty()) {
        Text(
            text = "书架上还没有作者信息",
            color = style.secondaryText,
            fontSize = 13.sp,
            fontFamily = style.bodyFontFamily
        )
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        counts.authors.forEach { (author, count) ->
            FilterChip(author, count, author in filter.authors, style) {
                onFilterChange(filter.toggleAuthor(author))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickFilterContent(
    quickFilters: List<BookshelfQuickFilter>,
    style: AppDialogStyle,
    onSaveQuickFilter: () -> Unit,
    onApplyQuickFilter: (BookshelfQuickFilter) -> Unit,
    onDeleteQuickFilter: (BookshelfQuickFilter) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("快捷筛选", style)
        if (quickFilters.isEmpty()) {
            Text(
                text = "还没有快捷筛选。调好条件后点「＋ 创建筛选」，下次一点就能用",
                color = style.secondaryText,
                fontSize = 13.sp,
                fontFamily = style.bodyFontFamily
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickFilters.forEach { quickFilter ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            text = quickFilter.name,
                            count = null,
                            selected = false,
                            style = style
                        ) { onApplyQuickFilter(quickFilter) }
                        Text(
                            text = "✕",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            fontFamily = style.bodyFontFamily,
                            modifier = Modifier
                                .clickable { onDeleteQuickFilter(quickFilter) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        FilterChip("＋ 创建筛选", null, false, style, onClick = onSaveQuickFilter)
    }
}

@Composable
private fun GroupRow(
    name: String,
    count: Int,
    selected: Boolean,
    shown: Boolean,
    style: AppDialogStyle,
    onSelect: () -> Unit,
    onShowChange: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val shape = RoundedCornerShape(style.actionRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (selected) style.accent.copy(alpha = 0.14f) else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            color = if (selected) style.accent else style.primaryText,
            fontSize = 14.sp,
            fontFamily = style.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            color = style.secondaryText,
            fontSize = 13.sp,
            fontFamily = style.bodyFontFamily,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Text(
            text = "编辑",
            color = style.secondaryText,
            fontSize = 13.sp,
            fontFamily = style.bodyFontFamily,
            modifier = Modifier
                .clickable(onClick = onEdit)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
        LegadoMiuixSwitch(
            checked = shown,
            onCheckedChange = onShowChange,
            palette = style.toMiuixPalette(),
            modifier = Modifier.size(width = 42.dp, height = 24.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String, style: AppDialogStyle) {
    Text(
        text = text,
        color = style.secondaryText,
        fontSize = 13.sp,
        fontFamily = style.bodyFontFamily,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun FilterChip(
    text: String,
    count: Int?,
    selected: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(style.actionRadius)
    val bg = if (selected) style.accent else style.fieldSurface
    val fg = if (selected) style.onAccent else style.primaryText
    Box(
        modifier = Modifier
            .background(bg, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = if (count == null) text else "$text $count",
            color = fg,
            fontSize = 13.sp,
            fontFamily = style.bodyFontFamily,
            maxLines = 1
        )
    }
}

private fun BookshelfReadState.label(): String = when (this) {
    BookshelfReadState.NONE -> "未读"
    BookshelfReadState.READING -> "阅读中"
    BookshelfReadState.PENDING -> "待读…"
    BookshelfReadState.FINISHED -> "已读完"
}
