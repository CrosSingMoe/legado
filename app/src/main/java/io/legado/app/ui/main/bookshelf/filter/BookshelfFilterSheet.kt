package io.legado.app.ui.main.bookshelf.filter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppDialogStyle

private enum class FilterTab(val label: String) {
    GROUP("分组"), TAG("标签"), AUTHOR("作者")
}

/**
 * 书架顶栏点击「全部▾」的下拉选择框：
 * 先选 分组 / 标签 / 作者，下面的列表显示该类型下的分类（分组 / 标签 / 作者），
 * 点一条就按它筛选书籍。
 */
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
    var tab by remember { mutableStateOf(FilterTab.GROUP) }
    val baseDensity = LocalDensity.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val panelShape = RoundedCornerShape(style.panelRadius)
    val popupWidth = (screenWidth * 0.68f).coerceIn(200.dp, 320.dp)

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
                    .width(popupWidth)
                    .heightIn(max = screenHeight * 0.6f)
                    .clip(panelShape)
                    .background(style.surface)
                    .border(1.dp, style.stroke, panelShape)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterTab.entries.forEach { item ->
                        val selected = item == tab
                        Text(
                            text = item.label,
                            color = if (selected) style.accent else style.secondaryText,
                            fontSize = 13.sp,
                            fontFamily = style.bodyFontFamily,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) style.accent.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .clickable { tab = item }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                HorizontalDivider(color = style.stroke)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    when (tab) {
                        FilterTab.GROUP -> {
                            groups.forEach { group ->
                                FilterMenuRow(
                                    text = group.groupName,
                                    selected = group.groupId == currentGroupId,
                                    style = style
                                ) { onSelectGroup(group) }
                            }
                        }
                        FilterTab.TAG -> {
                            FilterMenuRow(
                                text = "全部",
                                selected = filter.tags.isEmpty() && !filter.untaggedOnly,
                                style = style
                            ) {
                                onFilterChange(filter.copy(tags = emptySet(), untaggedOnly = false))
                            }
                            val tags = (customTags + counts.tags.map { it.first }).distinct()
                            tags.forEach { tag ->
                                FilterMenuRow(
                                    text = tag,
                                    selected = tag in filter.tags,
                                    style = style
                                ) {
                                    onFilterChange(filter.copy(tags = setOf(tag), untaggedOnly = false))
                                }
                            }
                        }
                        FilterTab.AUTHOR -> {
                            FilterMenuRow(
                                text = "全部",
                                selected = filter.authors.isEmpty(),
                                style = style
                            ) {
                                onFilterChange(filter.copy(authors = emptySet()))
                            }
                            counts.authors.forEach { (author, _) ->
                                FilterMenuRow(
                                    text = author,
                                    selected = author in filter.authors,
                                    style = style
                                ) {
                                    onFilterChange(filter.copy(authors = setOf(author)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterMenuRow(
    text: String,
    selected: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) style.accent.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = if (selected) style.accent else style.primaryText,
            fontSize = 14.sp,
            fontFamily = style.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Text(
                text = "✓",
                color = style.accent,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
