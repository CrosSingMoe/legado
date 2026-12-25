package io.legado.app.ui.main.bookshelf.compose

import android.view.View
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.legado.app.R
import splitties.init.appCtx
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.rememberThemeUiPalette
import io.legado.app.lib.theme.titleTypeface
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.ui.widget.compose.appSettingPanelBackground
import io.legado.app.utils.toTimeAgo

sealed interface BookshelfItemUi {
    val key: String
    val contentType: String
}

data class BookshelfFolderItemUi(
    val group: BookGroup
) : BookshelfItemUi {
    override val key: String = "folder:${group.groupId}"
    override val contentType: String = "folder"
}

data class BookshelfBookItemUi(
    val display: BookShelfDisplay,
    val isUpdating: Boolean,
    val unreadCount: Int,
    val hasNewChapter: Boolean,
    val tags: List<String>,
    val lastUpdateText: String?,
    val pinned: Boolean = false,
    val progressText: String? = null
) : BookshelfItemUi {
    override val key: String = "book:${display.bookUrl}"
    override val contentType: String = "book"
}

fun buildBookshelfItems(
    groups: List<BookGroup>,
    books: List<BookShelfDisplay>,
    isRootGroup: Boolean,
    groupId: Long,
    isUpdating: (String) -> Boolean
): List<BookshelfItemUi> {
    val configuredTags = AppConfig.bookshelfGroupTags[groupId].orEmpty()
    val hiddenTags = AppConfig.bookshelfHiddenTags[groupId].orEmpty()
    val pinnedBooks = AppConfig.bookshelfPinnedBooks
    val bookItems = books.map { book ->
        val userTags = book.displayUserTags(configuredTags, hiddenTags)
        BookshelfBookItemUi(
            display = book,
            isUpdating = !book.isLocal && isUpdating(book.bookUrl),
            unreadCount = book.getUnreadChapterNum(),
            hasNewChapter = book.lastCheckCount > 0,
            tags = userTags.take(4),
            lastUpdateText = if (AppConfig.showLastUpdateTime && !book.isLocal) {
                book.latestChapterTime.toTimeAgo()
            } else {
                null
            },
            pinned = book.bookUrl in pinnedBooks,
            progressText = book.progressText()
        )
    }
    if (!isRootGroup) {
        return bookItems
    }
    return groups.map(::BookshelfFolderItemUi) + bookItems
}

/** 阅读进度文案：已读完 / 读至 x/总 / null（没进度不显示） */
private fun BookShelfDisplay.progressText(): String? {
    val total = totalChapterNum
    if (total <= 0) return null
    return when {
        durChapterIndex >= total - 1 -> "已读完"
        durChapterTime <= 0L && durChapterIndex <= 0 -> null
        else -> "读至 ${durChapterIndex + 1}/$total"
    }
}

private fun BookShelfDisplay.displayUserTags(
    configuredTags: List<String>,
    hiddenTags: Set<String>
): List<String> {
    val userTags = BookTagHelper.parse(customTag)
    val visibleConfiguredTags = configuredTags
        .filterNot { configured -> hiddenTags.any { it.equals(configured, ignoreCase = true) } }
    val candidateTags = visibleConfiguredTags.ifEmpty { userTags }
    return candidateTags.filter { candidate ->
        userTags.any { it.equals(candidate, ignoreCase = true) }
    }.distinctBy { it.lowercase() }
}

fun updateBookshelfItemUpdating(
    items: List<BookshelfItemUi>,
    bookUrl: String,
    isUpdating: (String) -> Boolean
): List<BookshelfItemUi> {
    var changed = false
    val updatedItems = items.map { item ->
        if (item is BookshelfBookItemUi && item.display.bookUrl == bookUrl) {
            val nextUpdating = !item.display.isLocal && isUpdating(bookUrl)
            if (nextUpdating != item.isUpdating) {
                changed = true
                item.copy(isUpdating = nextUpdating)
            } else {
                item
            }
        } else {
            item
        }
    }
    return if (changed) updatedItems else items
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfGridItem(
    item: BookshelfItemUi,
    modifier: Modifier = Modifier,
    fragment: Fragment? = null,
    lifecycle: Lifecycle? = null,
    onClick: (BookshelfItemUi) -> Unit,
    onLongClick: (BookshelfItemUi) -> Unit,
    onMoreClick: ((BookshelfItemUi, View) -> Unit)? = null
) {
    val context = LocalContext.current
    val themeSignature = rememberThemeUiPalette().signature
    val showBookName = AppConfig.showBookname
    val titleFontFamily = remember(context, themeSignature) {
        FontFamily(context.titleTypeface())
    }
    val titleColorArgb = context.titleTextColor
    val titleColor = remember(context, themeSignature, titleColorArgb) {
        Color(titleColorArgb)
    }
    // 主题里的「卡片左右/上下内边距」在网格布局也要生效（默认仍是 4dp）
    val gridPadH = AppConfig.cardPaddingH.takeIf { it >= 0 }?.dp ?: 4.dp
    val gridPadV = AppConfig.cardPaddingV.takeIf { it >= 0 }?.dp ?: 4.dp
    // 书籍卡片开关：网格视图里每本书额外包一层卡片（跟管理页卡片同款，走界面主题卡片设置）
    val bookCard = AppConfig.bookshelfBookCard
    val cardPalette = if (bookCard) rememberBookshelfListRenderConfig() else null
    val cardCornerDp = AppConfig.cardCorner.takeIf { it >= 0 }?.dp
        ?: cardPalette?.palette?.panelRadius
    val cardRadiusPx = cardCornerDp?.let { with(LocalDensity.current) { it.toPx() } } ?: 0f
    val cardModifier = if (cardPalette != null && cardCornerDp != null) {
        Modifier
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(cardCornerDp))
            .appSettingPanelBackground(
                normalColor = cardPalette.palette.rowColor,
                panelImage = cardPalette.panelImage,
                borderColor = cardPalette.palette.borderColor,
                radiusPx = cardRadiusPx
            )
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(cardModifier)
            .combinedClickable(
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) }
            )
            .padding(horizontal = gridPadH, vertical = gridPadV),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.TopEnd
        ) {
            BookshelfCover(
                item = item,
                modifier = Modifier.fillMaxWidth(),
                fragment = fragment,
                lifecycle = lifecycle
            )
            if (item is BookshelfBookItemUi) {
                BookshelfStatusBadge(item)
                if (item.pinned) {
                    BookshelfPinBadge(modifier = Modifier.align(Alignment.TopStart))
                }
            }
            if (showBookName == 2) {
                Text(
                    text = item.displayName,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = titleFontFamily,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showBookName == 0) {
            Text(
                text = item.displayName,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                color = titleColor,
                fontSize = 12.sp,
                fontFamily = titleFontFamily,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val progress = (item as? BookshelfBookItemUi)?.progressText
            if (progress != null) {
                Text(
                    text = progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 1.dp),
                    color = titleColor.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontFamily = titleFontFamily,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BookshelfCover(
    item: BookshelfItemUi,
    modifier: Modifier,
    fragment: Fragment?,
    lifecycle: Lifecycle?
) {
    BookshelfComposeCover(
        item = item,
        modifier = modifier,
        fragment = fragment,
        lifecycle = lifecycle
    )
}

@Composable
private fun BookshelfStatusBadge(item: BookshelfBookItemUi) {
    if (item.isUpdating) {
        CircularProgressIndicator(
            modifier = Modifier
                .padding(5.dp)
                .size(20.dp),
            strokeWidth = 2.dp,
            color = Color(LocalContext.current.accentColor)
        )
        return
    }
    if (!AppConfig.showUnread || item.unreadCount <= 0) return
    val badgeColor = if (item.hasNewChapter) {
        Color(LocalContext.current.accentColor)
    } else {
        Color.Black.copy(alpha = 0.55f)
    }
    Text(
        text = item.unreadCount.coerceAtMost(99999).toString(),
        modifier = Modifier
            .padding(5.dp)
            .clip(CircleShape)
            .background(badgeColor)
            .widthIn(min = 20.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}

private val BookshelfItemUi.displayName: String
    get() = when (this) {
        is BookshelfBookItemUi -> display.name
        is BookshelfFolderItemUi -> group.groupName
    }

/** 置顶角标，网格和列表共用 */
@Composable
fun BookshelfPinBadge(modifier: Modifier = Modifier) {
    Text(
        text = appCtx.getString(R.string.bookshelf_pin_badge),
        modifier = modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        color = Color.White,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
    )
}
