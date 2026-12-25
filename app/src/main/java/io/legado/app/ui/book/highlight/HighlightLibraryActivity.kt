package io.legado.app.ui.book.highlight

import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookHighlight
import io.legado.app.help.book.highlight.HighlightColors
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.startActivityForBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 全部批注：按书聚合所有划线与想法，可按“只看有想法 / 颜色”筛选。
 *
 * 对齐 ng 的 AllBookmarkScreen（划线/笔记汇总页）——我们这里按书分组，点条目跳回正文。
 */
class HighlightLibraryActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var groups by mutableStateOf<List<Group>>(emptyList())
    private var loaded by mutableStateOf(false)
    private var noteOnly by mutableStateOf(false)
    private var colorFilter by mutableIntStateOf(0)

    private data class Group(
        val bookUrl: String,
        val bookName: String,
        val highlights: List<BookHighlight>
    )

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.setContent {
            LegadoComposeTheme {
                val palette = rememberAppManagementPalette()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .composeRootInsets()
                        .background(palette.settings.page)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.highlight_library_title),
                            color = palette.settings.primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val noteBg = if (noteOnly) palette.settings.accent
                        else Color(palette.settings.row)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(noteBg)
                                .clickable { noteOnly = !noteOnly }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.highlight_filter_note_only),
                                color = if (noteOnly) palette.settings.onAccent
                                else palette.settings.primaryText,
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (colorFilter == 0) palette.settings.accent
                                    else Color(palette.settings.row)
                                )
                                .clickable { colorFilter = 0 },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.highlight_filter_all),
                                color = if (colorFilter == 0) palette.settings.onAccent
                                else palette.settings.secondaryText,
                                fontSize = 10.sp
                            )
                        }
                        HighlightColors.bg.forEach { color ->
                            val selected = colorFilter == color
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 22.dp else 18.dp)
                                    .clip(CircleShape)
                                    .background(Color(displayColor(color)))
                                    .clickable { colorFilter = if (selected) 0 else color }
                            )
                        }
                    }
                    val filtered = groups.mapNotNull { group ->
                        val list = group.highlights.filter {
                            (!noteOnly || !it.note.isNullOrBlank()) &&
                                (colorFilter == 0 || it.color == colorFilter)
                        }
                        if (list.isEmpty()) null else group.copy(highlights = list)
                    }
                    when {
                        filtered.isNotEmpty() -> LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            filtered.forEach { group ->
                                item(key = group.bookUrl) {
                                    Text(
                                        text = "${group.bookName}（${group.highlights.size}）",
                                        color = palette.settings.secondaryText,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(
                                            start = 14.dp, top = 10.dp, bottom = 4.dp
                                        )
                                    )
                                }
                                items(group.highlights, key = { it.id }) { item ->
                                    AppManagementCard(
                                        palette = palette,
                                        insidePadding = PaddingValues(
                                            horizontal = 12.dp,
                                            vertical = 10.dp
                                        ),
                                        drawPanelImage = true,
                                        onClick = { openHighlight(group.bookUrl, item) },
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp, vertical = 3.dp
                                        )
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (item.color != 0)
                                                            Color(displayColor(item.color))
                                                        else palette.settings.accent
                                                    )
                                            )
                                            Text(
                                                text = item.chapterTitle.orEmpty()
                                                    .ifBlank { "第 ${item.chapterIndex + 1} 章" },
                                                color = palette.settings.secondaryText,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 8.dp)
                                            )
                                        }
                                        Text(
                                            text = item.text.replace("\n", " "),
                                            color = palette.settings.primaryText,
                                            fontSize = 13.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                        if (!item.note.isNullOrBlank()) {
                                            Text(
                                                text = item.note.orEmpty(),
                                                color = palette.settings.accent,
                                                fontSize = 12.sp,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        loaded -> Text(
                            text = stringResource(R.string.highlight_library_empty),
                            color = palette.settings.secondaryText,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(24.dp)
                        )

                        else -> Box(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val all = runCatching { appDb.bookHighlightDao.all() }.getOrDefault(emptyList())
                all.groupBy { it.bookUrl }.map { (url, list) ->
                    val name = runCatching { appDb.bookDao.getBook(url)?.name }
                        .getOrNull() ?: url
                    Group(url, name, list)
                }
            }
            groups = result
            loaded = true
        }
    }

    private fun displayColor(color: Int): Int {
        if (!AppConfig.isEInkMode) return color
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val gray = 0.299f * r + 0.587f * g + 0.114f * b
        fun mix(value: Int): Int = (value * 0.45f + gray * 0.55f).toInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
    }

    private fun openHighlight(bookUrl: String, highlight: BookHighlight) {
        lifecycleScope.launch {
            val book = withContext(Dispatchers.IO) {
                runCatching { appDb.bookDao.getBook(bookUrl) }.getOrNull()
            } ?: return@launch
            startActivityForBook(book) {
                putExtra("index", highlight.chapterIndex)
                putExtra("chapterPos", highlight.startPos)
                putExtra("highlightId", highlight.id)
            }
        }
    }
}
