package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 统一的管理类页面框架（Phase 0 基础设施）。
 *
 * 取代传统「Activity + RecyclerView + Adapter」的列表页模式：
 * - 顶部：标题 + 搜索 + 操作按钮（复用 [AppManagementScaffold]）
 * - 内容：LazyColumn + 分组卡片（[ManageSection] / [ManageRow]）
 * - 底部：多选操作栏
 *
 * 典型用法（书源/订阅/缓存等管理页）：
 * ```
 * ComposeManageScreen(
 *     title = getString(R.string.book_source_manage),
 *     items = sources,
 *     selectedCount = selected.size,
 *     totalCount = sources.size,
 *     onBack = { finish() },
 *     onSearchChange = { query = it },
 *     searchQuery = query,
 * ) { palette ->
 *     ManageSection("已启用", palette) {
 *         sources.forEach { ManageRow(it.name, it.subtitle, palette) { ... } }
 *     }
 * }
 * ```
 */
@Composable
fun ComposeManageScreen(
    title: String,
    selectedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    searchQuery: String? = null,
    searchHint: String? = null,
    onSearchChange: ((String) -> Unit)? = null,
    topActions: List<AppManagementAction> = emptyList(),
    bottomActions: List<AppManagementAction> = emptyList(),
    onBack: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onInvertSelection: (() -> Unit)? = null,
    emptyText: String? = null,
    isEmpty: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(12.dp, 10.dp, 12.dp, 18.dp),
    content: LazyListScope.(AppManagementPalette) -> Unit
) {
    AppManagementScaffold(
        title = title,
        selectedCount = selectedCount,
        totalCount = totalCount,
        modifier = modifier,
        searchQuery = searchQuery,
        searchHint = searchHint,
        onSearchChange = onSearchChange,
        topActions = topActions,
        bottomActions = bottomActions,
        onBack = onBack,
        onSelectAll = onSelectAll,
        onInvertSelection = onInvertSelection
    ) { palette ->
        if (isEmpty && !emptyText.isNullOrBlank()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(
                    text = emptyText,
                    color = palette.settings.secondaryText,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content(palette)
            }
        }
    }
}

/**
 * 管理页的分组区块：标题 + 卡片容器。
 */
@Composable
fun ManageSection(
    title: String?,
    palette: AppManagementPalette = rememberAppManagementPalette(),
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = palette.settings.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
            )
        }
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Color(palette.settings.row))
        ) {
            content()
        }
    }
}

/**
 * 分组内的操作数列表的 LazyListScope 扩展，便于在 ComposeManageScreen 里直接写。
 */
fun LazyListScope.manageSection(
    key: String,
    title: String?,
    palette: AppManagementPalette,
    content: LazyListScope.() -> Unit
) {
    item(key = "section_$key") {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    color = palette.settings.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
                )
            }
        }
    }
    content()
    item(key = "space_$key") { Spacer(Modifier.height(4.dp)) }
}