package io.legado.app.ui.main.bookshelf.compose

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller

/**
 * 书架网格 / 列表的**共用外壳**。
 *
 * 标签页版（style1 的 `BooksFragment`）和文件夹版（`BookshelfFragment2`）以前各自写一份
 * `LazyVerticalGrid` / `LazyColumn`：内边距、快速滚动条、item 调用全是复制粘贴，改一处漏一处。
 * 这里只留排版外壳；滚动位置恢复、顶部悬浮栏这些各自独有的逻辑仍在各自的 Fragment 里。
 *
 * 两版的差别用参数表达：
 * - [topPadding] / [bottomPadding]：内容上下让位（顶部悬浮栏、底部导航条）
 * - [itemPadding]：网格条目的外扩间距（标签页版用书架边距，文件夹版为 0）
 */

private val ShelfHorizontalPadding = 8.dp
private val ShelfBottomExtraPadding = 12.dp

@Composable
fun BookshelfShelfGrid(
    items: List<BookshelfItemUi>,
    state: LazyGridState,
    columns: Int,
    topPadding: Dp,
    bottomPadding: Dp,
    fastScrollerEnabled: Boolean,
    modifier: Modifier = Modifier,
    /** 顶部额外内容（例如立体书架），横跨整个网格宽度。 */
    header: (@Composable () -> Unit)? = null,
    itemPadding: Dp? = null,
    /** 非空时列数由这个最小格宽推出（关闭「固定列数」后的自适应排布）。 */
    minCellWidth: Dp? = null,
    /** 非空时把条目限制在这个宽度（关闭「固定封面宽」时为 null，铺满列宽）。 */
    coverWidth: Dp? = null,
    /** 左右内容边距；沉浸网格传 0。 */
    horizontalPadding: Dp = ShelfHorizontalPadding,
    /** 格子之间的间距；沉浸网格传 1dp。 */
    spacing: Dp = 0.dp,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit,
    onMoreClick: ((BookshelfItemUi, View) -> Unit)? = null,
) {
    var itemModifier: Modifier = Modifier
    coverWidth?.let { itemModifier = itemModifier.then(Modifier.width(it)) }
    itemPadding?.let { itemModifier = itemModifier.then(Modifier.padding(it)) }
    val columnsSpec = minCellWidth?.let { GridCells.Adaptive(it) }
        ?: GridCells.Fixed(columns.coerceAtLeast(2))
    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = columnsSpec,
            state = state,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                top = topPadding,
                end = horizontalPadding,
                bottom = bottomPadding + ShelfBottomExtraPadding,
            ),
        ) {
            if (header != null) {
                item(span = { GridItemSpan(maxLineSpan) }) { header() }
            }
            items(
                items = items,
                key = { it.key },
                contentType = { it.contentType },
            ) { item ->
                BookshelfGridItem(
                    item = item,
                    modifier = itemModifier,
                    fragment = fragment,
                    lifecycle = lifecycle,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onMoreClick = onMoreClick,
                )
            }
        }
        ComposeLazyGridFastScroller(
            state = state,
            enabled = fastScrollerEnabled,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
fun BookshelfShelfList(
    items: List<BookshelfItemUi>,
    state: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    listLayout: Int,
    cardStyle: Int,
    introMaxLines: Int,
    renderConfig: BookshelfListRenderConfig,
    fastScrollerEnabled: Boolean,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    itemVerticalPadding: Dp = 0.dp,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit,
    onMoreClick: ((BookshelfItemUi, View) -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = ShelfHorizontalPadding,
                top = topPadding,
                end = ShelfHorizontalPadding,
                bottom = bottomPadding + ShelfBottomExtraPadding,
            ),
        ) {
            if (header != null) {
                item { header() }
            }
            items(
                items = items,
                key = { it.key },
                contentType = { it.contentType },
            ) { item ->
                BookshelfListItem(
                    item = item,
                    listLayout = listLayout,
                    cardStyle = cardStyle,
                    introMaxLines = introMaxLines,
                    renderConfig = renderConfig,
                    modifier = Modifier.padding(vertical = itemVerticalPadding.coerceAtLeast(2.dp)),
                    fragment = fragment,
                    lifecycle = lifecycle,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onMoreClick = onMoreClick,
                )
            }
        }
        ComposeLazyListFastScroller(
            state = state,
            enabled = fastScrollerEnabled,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}
