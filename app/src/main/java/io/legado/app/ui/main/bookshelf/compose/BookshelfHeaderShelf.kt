package io.legado.app.ui.main.bookshelf.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.ui.widget.image.CoverImageView
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 顶部立体书架样式，与 AppConfig.bookshelfHeaderStyle 同值。 */
object BookshelfHeaderStyle {
    const val HIDDEN = 0
    const val COVER = 1
    const val SPINE = 2
}

// 尺寸参照真实书比例：封面宽高 ≈ 2:3，书脊宽高 ≈ 1:5，一屏 3~4 本 / 10 本左右
private val CoverWidth = 86.dp
private val CoverHeight = 122.dp
private val CoverGap = 10.dp
/** 封面之间允许叠住的一截：步长 = 书宽 − 这个值。 */
private val CoverOverlap = 14.dp
private val SpineWidth = 24.dp
private val SpineHeight = 118.dp
private val SpineGap = 3.dp
private val BoardHeight = 12.dp
private val BoardSidePadding = 12.dp
private val RowTopPadding = 10.dp

/** 距离中心多远算「焦点」。 */
private const val FocusHalfSpan = 0.9f

/**
 * 书架顶部的立体书架条：一排立在木板上的书，中间那本朝前抬起，两侧往后退。
 *
 * 两种样式：
 * - [BookshelfHeaderStyle.COVER]「立体书封」：完整封面 + 白边 + Y 轴透视，中间大、两侧略小
 * - [BookshelfHeaderStyle.SPINE]「立体书脊」：浅色书脊 + 竖排书名，高度略有错落
 *
 * 两种样式底下都有一条深色托板（书架板），书底压在板上。
 *
 * 交互：拖动左右滑动；点非焦点书会滚到焦点，点焦点书打开/长按菜单。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfHeaderShelf(
    books: List<BookshelfBookItemUi>,
    style: Int,
    onClick: (BookshelfBookItemUi) -> Unit,
    onLongClick: (BookshelfBookItemUi) -> Unit,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
) {
    if (books.isEmpty() || style !in BookshelfHeaderStyle.COVER..BookshelfHeaderStyle.SPINE) return
    val palette = rememberThemeUiPalette()
    val boardColor = Color(palette.shelfColor)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val isCover = style == BookshelfHeaderStyle.COVER
        val itemWidth = if (isCover) CoverWidth else SpineWidth
        val itemHeight = if (isCover) CoverHeight else SpineHeight
        val gap = if (isCover) CoverGap else SpineGap
        // 封面之间允许重叠：步长 < 书宽，前一本（靠中心那本）会挡住后一本的一小截
        val step = if (isCover) itemWidth - CoverOverlap else itemWidth + gap
        val scroll = rememberScrollState()
        val density = LocalDensity.current
        val stepPx = with(density) { step.toPx() }
        val itemWidthPx = with(density) { itemWidth.toPx() }
        // 书只能在托板的左右范围内显示；整本超出范围就不再画（不是裁一半）
        val shelfLeftPx = with(density) { BoardSidePadding.toPx() }
        val shelfInnerWidth = (maxWidth - BoardSidePadding * 2).coerceAtLeast(0.dp)
        val shelfWidthPx = with(density) { shelfInnerWidth.toPx() }
        val halfStart = ((shelfInnerWidth - itemWidth) / 2f).coerceAtLeast(0.dp)
        val halfStartPx = with(density) { halfStart.toPx() }
        val contentWidth =
            halfStart * 2 + step * (books.size - 1).coerceAtLeast(0) + itemWidth
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BoardSidePadding),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight + RowTopPadding)
                        .horizontalScroll(scroll),
                ) {
                    Box(
                        modifier = Modifier
                            .width(contentWidth)
                            .height(itemHeight + RowTopPadding),
                    ) {
                        books.forEachIndexed { index, book ->
                            // 离中心越近 z 越高：焦点书压住它旁边的书，后一本书在下面
                            val focusIndex = scroll.value / stepPx
                            val z = -abs(index - focusIndex).coerceIn(0f, 8f)
                            // 底边对齐托板：矮一点的书脊不能悬空，靠底部对齐而不是顶部
                            val bookHeight =
                                if (isCover) CoverHeight else SpineHeight - 4.dp * (index % 4)
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = halfStart + step * index,
                                        y = RowTopPadding + itemHeight - bookHeight,
                                    )
                                    .zIndex(z),
                            ) {
                                ShelfEntry(
                                    index = index,
                                    book = book,
                                    isCover = isCover,
                                    boardColor = boardColor,
                                    pitchPx = stepPx,
                                    itemWidthPx = itemWidthPx,
                                    shelfLeftPx = shelfLeftPx,
                                    shelfWidthPx = shelfWidthPx,
                                    halfStartPx = halfStartPx,
                                    scrollState = scroll,
                                    fragment = fragment,
                                    lifecycle = lifecycle,
                                    onOpen = { onClick(book) },
                                    onLongPress = { onLongClick(book) },
                                )
                            }
                        }
                    }
                }
            }
            ShelfBoard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BoardSidePadding),
                boardColor = boardColor,
            )
        }
    }
}

/** 托着书的书架板：上亮下暗的深色横条，带投影和一点厚度。 */
@Composable
private fun ShelfBoard(
    modifier: Modifier = Modifier,
    boardColor: Color,
) {
    val shape = RoundedCornerShape(3.dp)
    val top = lerp(boardColor, Color.White, 0.18f)
    val bottom = lerp(boardColor, Color.Black, 0.35f)
    Box(
        modifier = modifier
            .height(BoardHeight)
            .shadow(elevation = 6.dp, shape = shape, clip = false)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom))),
    )
}

/**
 * 一本立着的书。位置完全由固定节奏推出：中心那本 delta = 0，往两边 delta 递增。
 * 不再用 scaleY 压扁（那会把书压成卡片），改成等比缩放 + Y 轴透视 + 上移。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfEntry(
    index: Int,
    book: BookshelfBookItemUi,
    isCover: Boolean,
    boardColor: Color,
    pitchPx: Float,
    itemWidthPx: Float,
    shelfLeftPx: Float,
    shelfWidthPx: Float,
    halfStartPx: Float,
    scrollState: ScrollState,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val itemWidth = if (isCover) CoverWidth else SpineWidth
    val leftPx = index * pitchPx
    val delta = (leftPx - scrollState.value) / pitchPx
    val distance = abs(delta)
    val lift = ((FocusHalfSpan - distance) / FocusHalfSpan).coerceIn(0f, 1f)
    // 中间书放大 ~8%，两侧略小；重点是等比，不压扁
    val scale = 0.92f + 0.10f * lift
    // 两侧朝中心偏转，中间正对
    val tilt = if (isCover) (-delta.coerceIn(-2f, 2f)) * 9f else 0f
    val alpha = (1f - 0.22f * distance).coerceIn(0.55f, 1f)
    val focused = distance <= FocusHalfSpan
    // 整本书（含缩放后的宽度）是否还在托板范围内；整本超出就不画，不裁半截
    val bookLeftOnScreen = shelfLeftPx + halfStartPx + leftPx - scrollState.value
    val bookCenterX = bookLeftOnScreen + itemWidthPx / 2f
    val drawnHalf = itemWidthPx * scale / 2f
    val insideShelf = bookCenterX - drawnHalf >= shelfLeftPx - 0.5f &&
        bookCenterX + drawnHalf <= shelfLeftPx + shelfWidthPx + 0.5f
    val click: () -> Unit = {
        if (!insideShelf) {
            // 范围外不响应
        } else if (focused) {
            onOpen()
        } else {
            // 让第 i 本居中：contentPadding 与脚本偏移互相抵消，目标滚动量正好是 i * pitch
            scope.launch {
                scrollState.animateScrollTo(leftPx.roundToInt().coerceAtLeast(0))
            }
        }
    }
    // 书脊高度略微错落（每 4 本一个循环），不像一排复制品
    val spineHeight = if (isCover) CoverHeight else SpineHeight - 4.dp * (index % 4)

    Box(
        modifier = Modifier
            .width(itemWidth)
            .height(spineHeight)
            .graphicsLayer {
                cameraDistance = 18f * density.density
                rotationY = tilt
                // 以底边为基点缩放：书底始终贴着托板，不会因为缩放/抬升浮起来
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleX = scale
                scaleY = scale
                this.alpha = if (insideShelf) alpha else 0f
            }
            .then(
                if (isCover) {
                    Modifier
                        .shadow(
                            elevation = if (lift > 0.35f) 8.dp else 4.dp,
                            shape = RoundedCornerShape(2.dp),
                            clip = false,
                        )
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                        .padding(2.dp)
                } else {
                    // 书脊不要外阴影/描边/圆角：浅色底上它们会在书脊外形成一圈灰套子
                    Modifier.clip(RoundedCornerShape(1.dp))
                }
            )
            .combinedClickable(enabled = insideShelf, onClick = click, onLongClick = onLongPress),
    ) {
        if (isCover) {
            BookshelfComposeCover(
                item = book,
                modifier = Modifier.fillMaxSize(),
                fragment = fragment,
                lifecycle = lifecycle,
                fillBounds = true,
            )
        } else {
            // 书脊 = 封面本身被 Crop 成一条竖条（中间那条），颜色随封面走
            // SPINE 样式：无圆角、无投影，避免外面出现灰边
            BookshelfComposeCover(
                item = book,
                modifier = Modifier.fillMaxSize(),
                fragment = fragment,
                lifecycle = lifecycle,
                fillBounds = true,
                style = CoverImageView.CoverStyle.SPINE,
                showNameOverlay = false,
            )
            // 压一层半透明暗色，保证竖排书名在任何封面上都读得清
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
            )
            SpineContent(book = book, number = index + 1)
        }
    }
}

@Composable
private fun SpineContent(
    book: BookshelfBookItemUi,
    number: Int,
) {
    val title = remember(book.display.name) {
        book.display.name.trim().take(8).toCharArray().joinToString("\n")
    }
    val textShadow = remember {
        androidx.compose.ui.graphics.Shadow(
            color = Color.Black.copy(alpha = 0.7f),
            offset = androidx.compose.ui.geometry.Offset(0f, 0f),
            blurRadius = 4f,
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 7.dp, bottom = 5.dp, start = 3.dp, end = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 顶上一条细线（书脊装饰）
        Box(
            modifier = Modifier
                .width(SpineWidth * 0.45f)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.65f))
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = title,
            color = Color.White,
            style = androidx.compose.ui.text.TextStyle(shadow = textShadow),
            fontSize = 11.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.weight(0.4f))
        // 底部编号
        Text(
            text = number.toString(),
            color = Color.White.copy(alpha = 0.8f),
            style = androidx.compose.ui.text.TextStyle(shadow = textShadow),
            fontSize = 7.sp,
        )
    }
}

/**
 * 取当前设置下的顶部书架槽位：关着、或者没有书时返回 null，调用方直接 `header = slot`。
 */
@Composable
fun bookshelfHeaderSlot(
    items: List<BookshelfItemUi>,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit,
    fragment: Fragment?,
    lifecycle: Lifecycle?,
): (@Composable () -> Unit)? {
    val style = AppConfig.bookshelfHeaderStyle
    if (style == BookshelfHeaderStyle.HIDDEN) return null
    val books = remember(items) { items.filterIsInstance<BookshelfBookItemUi>().take(24) }
    if (books.isEmpty()) return null
    return {
        BookshelfHeaderShelf(
            books = books,
            style = style,
            onClick = { onClick(it) },
            onLongClick = { onLongClick(it) },
            fragment = fragment,
            lifecycle = lifecycle,
        )
    }
}
