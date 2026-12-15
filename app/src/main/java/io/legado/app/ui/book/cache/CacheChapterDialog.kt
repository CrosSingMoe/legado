package io.legado.app.ui.book.cache

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.bundleOf
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.isAudio
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 章节缓存管理弹窗（Compose 外壳版）。
 *
 * 取代 dialog_cache_chapters.xml：搜索栏 / 筛选 / 选择栏 Compose 化，列表沿用 CacheChapterAdapter。
 */
class CacheChapterDialog : ComposeDialogFragment(), CacheChapterAdapter.Callback {

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by activityViewModels<CacheManageViewModel>()
    private val adapter by lazy { CacheChapterAdapter(requireContext(), this) }
    private val recycler: RecyclerView by lazy {
        RecyclerView(requireContext()).apply {
            layoutManager = LinearLayoutManager(requireContext())
        }
    }
    private val book: Book by lazy {
        requireArguments().getParcelable<Book>("book")!!
    }
    private var chapterLoadJob: Job? = null
    private var filter = CacheChapterFilter.ALL

    private var searchMode by mutableStateOf(false)
    private var query by mutableStateOf("")
    private var loading by mutableStateOf(false)
    private var emptyText by mutableStateOf<String?>(null)
    private var selectionMode by mutableStateOf(false)
    private var selectedCount by mutableIntStateOf(0)
    private var currentFilter by mutableStateOf(CacheChapterFilter.ALL)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recycler.adapter = adapter
        loadChapters()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(style.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { dismissAllowingStateLoss() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.back),
                                tint = style.primaryText
                            )
                        }
                        if (searchMode) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = {
                                    query = it
                                    loadChapters(it)
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.cache_manage_search_chapter),
                                        color = style.secondaryText
                                    )
                                },
                                shape = RoundedCornerShape(style.actionRadius),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = style.primaryText,
                                    unfocusedTextColor = style.primaryText,
                                    focusedContainerColor = style.fieldSurface,
                                    unfocusedContainerColor = style.fieldSurface,
                                    cursorColor = style.accent,
                                    focusedBorderColor = style.accent.copy(alpha = 0.55f),
                                    unfocusedBorderColor = style.stroke,
                                    focusedPlaceholderColor = style.secondaryText,
                                    unfocusedPlaceholderColor = style.secondaryText
                                )
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.cache_manage_chapters),
                                modifier = Modifier.weight(1f),
                                color = style.primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            if (searchMode) {
                                searchMode = false
                                query = ""
                                loadChapters()
                            } else {
                                searchMode = true
                            }
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_screen),
                                contentDescription = stringResource(R.string.search),
                                tint = style.primaryText
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterButton(
                            text = stringResource(R.string.cache_manage_all_chapters),
                            selected = currentFilter == CacheChapterFilter.ALL,
                            style = style,
                            modifier = Modifier.weight(1f),
                            onClick = { switchFilter(CacheChapterFilter.ALL) }
                        )
                        FilterButton(
                            text = stringResource(R.string.cache_manage_cached),
                            selected = currentFilter == CacheChapterFilter.CACHED,
                            style = style,
                            modifier = Modifier.weight(1f),
                            onClick = { switchFilter(CacheChapterFilter.CACHED) }
                        )
                        FilterButton(
                            text = stringResource(R.string.cache_manage_not_cached),
                            selected = currentFilter == CacheChapterFilter.UNCACHED,
                            style = style,
                            modifier = Modifier.weight(1f),
                            onClick = { switchFilter(CacheChapterFilter.UNCACHED) }
                        )
                    }
                    Text(
                        text = stringResource(R.string.cache_manage_long_press_hint),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = style.secondaryText,
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { recycler }
                        )
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp),
                                color = style.accent
                            )
                        }
                        val message = emptyText
                        if (!loading && message != null) {
                            Text(
                                text = message,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp),
                                color = style.secondaryText,
                                fontSize = 14.sp
                            )
                        }
                    }
                    if (selectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.cache_manage_selected_count,
                                    selectedCount
                                ),
                                modifier = Modifier.weight(1f),
                                color = style.primaryText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.select_all),
                                palette = palette,
                                onClick = {
                                    adapter.selectAllVisible()
                                    updateSelectionBar()
                                },
                                minWidth = 52.dp,
                                minHeight = 32.dp,
                                insidePadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.cache_manage_cache_selected),
                                palette = palette,
                                onClick = { cacheSelectedChapters() },
                                modifier = Modifier.alpha(if (selectedCount > 0) 1f else 0.45f),
                                minWidth = 52.dp,
                                minHeight = 32.dp,
                                insidePadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.delete),
                                palette = palette,
                                onClick = { deleteSelectedChapters() },
                                modifier = Modifier.alpha(if (selectedCount > 0) 1f else 0.45f),
                                danger = true,
                                minWidth = 52.dp,
                                minHeight = 32.dp,
                                insidePadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onChapterClick(item: CacheChapterItem) {
        if (!adapter.selectionMode) {
            callback?.openCacheChapter(book, item.chapter)
            return
        }
        adapter.toggleSelection(item)
        updateSelectionBar()
    }

    override fun onChapterLongClick(item: CacheChapterItem) {
        if (!adapter.selectionMode) {
            adapter.setSelectionMode(true)
        }
        adapter.toggleSelection(item)
        updateSelectionBar()
    }

    private fun switchFilter(newFilter: CacheChapterFilter) {
        if (filter == newFilter) return
        filter = newFilter
        currentFilter = newFilter
        adapter.setSelectionMode(false)
        updateSelectionBar()
        loadChapters(query)
    }

    private fun updateSelectionBar() {
        selectionMode = adapter.selectionMode
        selectedCount = adapter.getSelectedItems().size
    }

    private fun loadChapters(key: String? = null) {
        chapterLoadJob?.cancel()
        val searchKey = key?.trim()
        val shouldDebounce = !searchKey.isNullOrBlank()
        if (!shouldDebounce) {
            loading = true
        }
        lateinit var job: Job
        job = lifecycleScope.launch(start = CoroutineStart.LAZY) {
            try {
                if (shouldDebounce) {
                    delay(SEARCH_DEBOUNCE_MS)
                    if (chapterLoadJob !== job) return@launch
                    loading = true
                }
                val items = viewModel.getChapterItems(book, searchKey, filter)
                if (chapterLoadJob !== job) return@launch
                adapter.setItems(items)
                emptyText = if (items.isEmpty()) {
                    getString(R.string.chapter_list_empty)
                } else {
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (chapterLoadJob !== job) return@launch
                emptyText = e.localizedMessage
            } finally {
                if (chapterLoadJob === job) {
                    loading = false
                }
            }
        }
        chapterLoadJob = job
        job.start()
    }

    private fun cacheSelectedChapters() {
        val items = adapter.getSelectedItems().filterNot { it.cached }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        lifecycleScope.launch {
            kotlin.runCatching {
                if (book.isAudio) {
                    viewModel.cacheAudioChapters(book, items.map { it.chapter })
                } else {
                    viewModel.cacheBookChapters(book, items.map { it.chapter })
                }
            }.onSuccess { count ->
                callback?.onCacheChanged()
                adapter.setSelectionMode(false)
                updateSelectionBar()
                if (book.isAudio && count > 0) {
                    toastOnUi(getString(R.string.cache_manage_audio_cache_started, count))
                    dismissAllowingStateLoss()
                } else {
                    loadChapters(query)
                    toastOnUi(getString(R.string.cache_manage_cache_selected_done, count))
                }
            }.onFailure {
                toastOnUi(getString(R.string.cache_manage_cache_failed, it.localizedMessage))
            }
        }
    }

    private fun deleteSelectedChapters() {
        val items = adapter.getSelectedItems().filter { it.cached }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.cache_manage_delete_selected_confirm, items.size),
            dangerPositive = true,
            onPositive = {
                loading = true
                lifecycleScope.launch {
                    kotlin.runCatching {
                        viewModel.deleteChapterCaches(book, items.map { it.chapter })
                    }.onSuccess {
                        callback?.onCacheChanged()
                        adapter.setSelectionMode(false)
                        updateSelectionBar()
                        loadChapters(query)
                        toastOnUi(R.string.delete_success)
                    }.onFailure {
                        loading = false
                        toastOnUi(
                            getString(
                                R.string.cache_manage_delete_chapter_failed,
                                it.localizedMessage
                            )
                        )
                    }
                }
            }
        )
    }

    private val callback: Callback?
        get() = activity as? Callback

    interface Callback {
        fun onCacheChanged()
        fun openCacheChapter(book: Book, chapter: BookChapter) {}
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 180L

        fun newInstance(book: Book): CacheChapterDialog {
            return CacheChapterDialog().apply {
                arguments = bundleOf("book" to book)
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun FilterButton(
    text: String,
    selected: Boolean,
    style: io.legado.app.ui.widget.compose.AppDialogStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        modifier = modifier
            .height(34.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (selected) style.accent else style.primaryText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
