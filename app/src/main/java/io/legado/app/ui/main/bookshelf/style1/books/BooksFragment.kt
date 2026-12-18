package io.legado.app.ui.main.bookshelf.style1.books

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.isGone
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.FragmentBooksBinding
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.main.MainViewModel
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfGridItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItem
import io.legado.app.ui.main.bookshelf.filter.BookshelfFilter
import io.legado.app.ui.main.bookshelf.compose.BookshelfSnapshotStore
import io.legado.app.ui.main.bookshelf.compose.buildBookshelfItems
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.main.bookshelf.compose.updateBookshelfItemUpdating
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.lib.dialogs.selector
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.cnCompare
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChangeFirst
import io.legado.app.utils.observeEvent
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 书架界面
 */
class BooksFragment() : BaseFragment(R.layout.fragment_books) {

    constructor(position: Int, group: BookGroup) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        bundle.putLong("groupId", group.groupId)
        bundle.putInt("bookSort", group.getRealBookSort())
        bundle.putBoolean("enableRefresh", group.enableRefresh)
        bundle.putBoolean("onlyUpdateRead", group.onlyUpdateRead)
        arguments = bundle
    }

    private val binding by viewBinding(FragmentBooksBinding::bind)
    private val activityViewModel by activityViewModels<MainViewModel>()
    private val bookshelfLayout by lazy { AppConfig.bookshelfLayout }
    private var booksFlowJob: Job? = null
    var position = 0
        private set
    var groupId = -1L
        private set
    var bookSort = 0
        private set
    var structureVersion = 0
    private var upLastUpdateTimeJob: Job? = null
    private var enableRefresh = true
    private var onlyUpdateRead = false
    private var filter: BookshelfFilter = BookshelfFilter()
    private var bookshelfMargin by mutableIntStateOf(AppConfig.bookshelfMargin)
    private var itemCount = 0
    private var totalRows = 0
    private var topOverlaySpace by mutableStateOf(0)
    private var topOverlayEnabled by mutableStateOf(false)
    private val useComposeList get() = bookshelfLayout < 2
    private val useComposeGrid get() = bookshelfLayout >= 2
    private var composeItems by mutableStateOf<List<BookshelfItemUi>>(emptyList())
    private var shelfDisplays: List<BookShelfDisplay> = emptyList()
    private var composeCanScrollBackward by mutableStateOf(false)
    private var composeScrollToTopTick by mutableStateOf(0)
    private var composeImmediateScrollToTopTick by mutableStateOf(0)
    private var composeListItemStyle by mutableIntStateOf(AppConfig.bookshelfListItemStyle)
    private var composeListIntroLines by mutableIntStateOf(AppConfig.bookshelfListIntroLines)
    private var scrollToTopWhenReturnFromRead = false

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        arguments?.let {
            position = it.getInt("position", 0)
            groupId = it.getLong("groupId", -1)
            bookSort = it.getInt("bookSort", 0)
            enableRefresh = it.getBoolean("enableRefresh", true)
            onlyUpdateRead = it.getBoolean("onlyUpdateRead", false)
            binding.refreshLayout.isEnabled = enableRefresh
        }
        initViews()
        upRecyclerData()
    }

    override fun onResume() {
        super.onResume()
        if (scrollToTopWhenReturnFromRead) {
            scrollToTopWhenReturnFromRead = false
            binding.root.post {
                scrollBookshelfToTop(immediate = true)
            }
        }
    }

    private fun initViews() {
        binding.composeBookshelf.isGone = false
        bindRefreshScrollCallback()
        applyTopOverlaySpace()
        binding.refreshLayout.setColorSchemeColors(accentColor)
        binding.refreshLayout.setOnRefreshListener {
            binding.refreshLayout.isRefreshing = false
            activityViewModel.upToc(getBooks(), onlyUpdateRead)
        }
        initComposeBookshelf()
        startLastUpdateTimeJob()
    }

    private fun bindRefreshScrollCallback() {
        binding.refreshLayout.setOnChildScrollUpCallback { _, _ -> composeCanScrollBackward }
    }

    private fun initComposeBookshelf() {
        binding.composeBookshelf.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeBookshelf.setContent {
            if (useComposeGrid) {
                BookshelfGridContent()
            } else {
                BookshelfListContent()
            }
        }
    }

    @Composable
    private fun BookshelfGridContent() {
        val gridState = rememberLazyGridState()
        val canScrollBackward by remember {
            derivedStateOf {
                gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val topExtraDp = with(LocalDensity.current) {
            val topExtra = if (topOverlayEnabled) {
                topOverlaySpace + resources.getDimensionPixelSize(R.dimen.bookshelf_top_overlay_gap)
            } else {
                resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
            }
            topExtra.toDp()
        }
        val lazyModifier = if (topOverlayEnabled) {
            Modifier
                .fillMaxSize()
                .padding(top = topExtraDp)
                .clipToBounds()
        } else {
            Modifier.fillMaxSize()
        }
        val contentTopPadding = if (topOverlayEnabled) {
            marginDp
        } else {
            topExtraDp + marginDp
        }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(composeImmediateScrollToTopTick) {
            if (composeImmediateScrollToTopTick > 0) {
                gridState.scrollToItem(0)
            }
        }
        LaunchedEffect(composeScrollToTopTick) {
            if (composeScrollToTopTick > 0) {
                if (AppConfig.isEInkMode) {
                    gridState.scrollToItem(0)
                } else {
                    gridState.animateScrollToItem(0)
                }
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(bookshelfLayout.coerceAtLeast(2)),
                state = gridState,
                modifier = lazyModifier,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    top = contentTopPadding,
                    end = 8.dp,
                    bottom = marginDp + bottomBarPadding + 12.dp
                )
            ) {
                items(
                    items = composeItems,
                    key = { it.key },
                    contentType = { it.contentType }
                ) { item ->
                    BookshelfGridItem(
                        item = item,
                        modifier = Modifier.padding(marginDp.coerceAtLeast(2.dp)),
                        fragment = this@BooksFragment,
                        lifecycle = viewLifecycleOwner.lifecycle,
                        onClick = ::onComposeItemClick,
                        onLongClick = ::onComposeItemLongClick,
                        onMoreClick = ::onComposeItemLongClick
                    )
                }
            }
            ComposeLazyGridFastScroller(
                state = gridState,
                enabled = AppConfig.showBookshelfFastScroller,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }

    @Composable
    private fun BookshelfListContent() {
        val listState = rememberLazyListState()
        val canScrollBackward by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val topExtraDp = with(LocalDensity.current) {
            val topExtra = if (topOverlayEnabled) {
                topOverlaySpace + resources.getDimensionPixelSize(R.dimen.bookshelf_top_overlay_gap)
            } else {
                resources.getDimensionPixelSize(R.dimen.bookshelf_content_margin_top)
            }
            topExtra.toDp()
        }
        val lazyModifier = if (topOverlayEnabled) {
            Modifier
                .fillMaxSize()
                .padding(top = topExtraDp)
                .clipToBounds()
        } else {
            Modifier.fillMaxSize()
        }
        val contentTopPadding = if (topOverlayEnabled) {
            marginDp
        } else {
            topExtraDp + marginDp
        }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        val renderConfig = rememberBookshelfListRenderConfig()
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(composeImmediateScrollToTopTick) {
            if (composeImmediateScrollToTopTick > 0) {
                listState.scrollToItem(0)
            }
        }
        LaunchedEffect(composeScrollToTopTick) {
            if (composeScrollToTopTick > 0) {
                if (AppConfig.isEInkMode) {
                    listState.scrollToItem(0)
                } else {
                    listState.animateScrollToItem(0)
                }
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = lazyModifier,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    top = contentTopPadding,
                    end = 8.dp,
                    bottom = marginDp + bottomBarPadding + 12.dp
                )
            ) {
                items(
                    items = composeItems,
                    key = { it.key },
                    contentType = { it.contentType }
                ) { item ->
                    BookshelfListItem(
                        item = item,
                        listLayout = bookshelfLayout,
                        cardStyle = composeListItemStyle,
                        introMaxLines = composeListIntroLines,
                        renderConfig = renderConfig,
                        modifier = Modifier.padding(vertical = marginDp.coerceAtLeast(2.dp)),
                        fragment = this@BooksFragment,
                        lifecycle = viewLifecycleOwner.lifecycle,
                        onClick = ::onComposeItemClick,
                        onLongClick = ::onComposeItemLongClick,
                        onMoreClick = ::onComposeItemLongClick
                    )
                }
            }
            ComposeLazyListFastScroller(
                state = listState,
                enabled = AppConfig.showBookshelfFastScroller,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }

    fun setTopOverlaySpace(space: Int, overlay: Boolean) {
        topOverlaySpace = space
        topOverlayEnabled = overlay
        view?.post {
            applyTopOverlaySpace()
        }
    }

    private fun applyTopOverlaySpace() {
        if (view == null) return
        if (topOverlayEnabled) {
            binding.refreshLayout.setProgressViewOffset(
                true,
                (topOverlaySpace - 28.dpToPx()).coerceAtLeast(0),
                topOverlaySpace + 56.dpToPx()
            )
        } else {
            binding.refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        }
    }

    fun upBookSort(sort: Int) {
        binding.root.post {
            arguments?.putInt("bookSort", sort)
            bookSort = sort
            upRecyclerData()
        }
    }

    fun setEnableRefresh(enable: Boolean) {
        enableRefresh = enable
        binding.refreshLayout.isEnabled = enable
    }

    /** 新的组合筛选（标签/阅读状态/来源/分类/作者 + QuickFilter） */
    fun setFilter(value: BookshelfFilter) {
        if (filter == value) return
        filter = value
        upRecyclerData()
    }

    fun setBookTagFilter(tag: String) {
        val normalized = tag.trim()
        setFilter(
            filter.copy(
                tags = if (normalized.isBlank()) emptySet() else setOf(normalized),
                untaggedOnly = false
            )
        )
    }

    /**
     * 更新书籍列表信息
     */
    private fun upRecyclerData() {
        booksFlowJob?.cancel()
        booksFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            val snapshotKey = currentComposeSnapshotKey()
            restoreComposeSnapshot(snapshotKey)
            appDb.bookDao.flowShelfByGroup(groupId).map { list ->
                val sortedList = sortShelfDisplays(list, bookSort)
                val filteredList = if (filter.isEmpty) {
                    sortedList
                } else {
                    sortedList.filter { filter.matches(it) }
                }
                Triple(
                    sortedList,
                    filteredList,
                    buildBookshelfItems(
                        groups = emptyList(),
                        books = filteredList,
                        isRootGroup = false,
                        groupId = groupId,
                        isUpdating = ::isUpdate
                    )
                )
            }.flowWithLifecycleAndDatabaseChangeFirst(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("书架更新出错", it)
            }.conflate().flowOn(Dispatchers.Default).collect { (allBooks, list, items) ->
                shelfDisplays = list
                (parentFragment as? io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1)
                    ?.onShelfDisplaysChanged(groupId, allBooks)
                itemCount = list.size
                binding.tvEmptyMsg.isGone = itemCount > 0
                binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                composeItems = items
                saveComposeSnapshot(snapshotKey, items)
                delay(100)
            }
        }
    }
    private fun startLastUpdateTimeJob() {
        upLastUpdateTimeJob?.cancel()
        if (!AppConfig.showLastUpdateTime || !useComposeList) {
            return
        }
        upLastUpdateTimeJob = viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    updateComposeItems(shelfDisplays)
                    delay(30 * 1000)
                }
            }
        }
    }

    fun getBooks(): List<Book> {
        return shelfDisplays.map { it.toMinimalBook() }
    }

    private fun BookShelfDisplay.hasCustomTag(tag: String): Boolean {
        return BookTagHelper.has(customTag, tag)
    }

    private fun Book.hasCustomTag(tag: String): Boolean {
        return BookTagHelper.has(customTag, tag)
    }

    fun gotoTop() {
        scrollBookshelfToTop(immediate = false)
    }

    private fun scrollBookshelfToTop(immediate: Boolean) {
        if (immediate) {
            composeImmediateScrollToTopTick++
        } else {
            composeScrollToTopTick++
        }
    }
    fun getBooksCount(): Int {
        return composeItems.size
    }

    override fun onDestroyView() {
        super.onDestroyView()
        composeItems = emptyList()
        composeCanScrollBackward = false
    }
    private fun open(book: Book) {
        scrollToTopWhenReturnFromRead = AppConfig.bookshelfReturnToTopAfterRead
        startActivityForBook(book)
    }

    private fun openBookInfo(book: Book) {
        BookInfoNavigator.open(requireContext(), book)
    }

    private fun isUpdate(bookUrl: String): Boolean {
        return activityViewModel.isUpdate(bookUrl)
    }

    private fun updateComposeItems(list: List<BookShelfDisplay>) {
        composeItems = buildBookshelfItems(
            groups = emptyList(),
            books = list,
            isRootGroup = false,
            groupId = groupId,
            isUpdating = ::isUpdate
        )
    }

    private fun currentComposeSnapshotKey(): String {
        return BookshelfSnapshotStore.buildKey(
            style = "style1",
            groupId = groupId,
            sort = bookSort,
            tagFilter = filter.toSnapshotKey(),
            groups = emptyList()
        )
    }

    private fun restoreComposeSnapshot(snapshotKey: String) {
        BookshelfSnapshotStore.getMemory(snapshotKey)?.let { items ->
            applyComposeSnapshot(snapshotKey, items)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch(IO) {
            val items = BookshelfSnapshotStore.read(snapshotKey) ?: return@launch
            withContext(Dispatchers.Main) {
                if (!isAdded || currentComposeSnapshotKey() != snapshotKey || composeItems.isNotEmpty()) {
                    return@withContext
                }
                applyComposeSnapshot(snapshotKey, items)
            }
        }
    }

    private fun applyComposeSnapshot(
        snapshotKey: String,
        items: List<BookshelfItemUi>
    ) {
        if (currentComposeSnapshotKey() != snapshotKey || items.isEmpty()) {
            return
        }
        composeItems = items
        shelfDisplays = items.mapNotNull { (it as? BookshelfBookItemUi)?.display }
        itemCount = shelfDisplays.size
        val spanCount = bookshelfLayout
        if (spanCount >= 2) {
            totalRows = if (itemCount % spanCount == 0) {
                itemCount / spanCount
            } else {
                itemCount / spanCount + 1
            }
        }
        binding.tvEmptyMsg.isGone = itemCount > 0
        binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
    }

    private fun saveComposeSnapshot(
        snapshotKey: String,
        items: List<BookshelfItemUi>
    ) {
        viewLifecycleOwner.lifecycleScope.launch(IO) {
            BookshelfSnapshotStore.save(snapshotKey, items)
        }
    }

    private fun onComposeItemClick(item: BookshelfItemUi) {
        (item as? BookshelfBookItemUi)?.display?.toMinimalBook()?.let(::open)
    }

    private fun onComposeItemLongClick(item: BookshelfItemUi) {
        val bookUrl = (item as? BookshelfBookItemUi)?.display?.bookUrl ?: return
        val pinned = bookUrl in AppConfig.bookshelfPinnedBooks
        val actions = listOf(
            if (pinned) getString(R.string.bookshelf_unpin) else getString(R.string.bookshelf_pin),
            getString(R.string.book_info)
        )
        activity?.selector(actions) { _, _, index ->
            when (index) {
                0 -> togglePin(bookUrl)
                else -> lifecycleScope.launch {
                    val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
                    openBookInfo(book)
                }
            }
        }
    }

    /** 置顶：只影响排序，不改书籍数据；置顶的书始终排最前 */
    private fun togglePin(bookUrl: String) {
        val pinned = AppConfig.bookshelfPinnedBooks
        AppConfig.bookshelfPinnedBooks = if (bookUrl in pinned) pinned - bookUrl else pinned + bookUrl
        toastOnUi(
            if (bookUrl in AppConfig.bookshelfPinnedBooks) R.string.bookshelf_pinned_toast
            else R.string.bookshelf_unpinned_toast
        )
        upRecyclerData()
    }

    private fun updateComposeItemUpdating(bookUrl: String) {
        composeItems = updateBookshelfItemUpdating(
            items = composeItems,
            bookUrl = bookUrl,
            isUpdating = ::isUpdate
        )
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.UP_BOOKSHELF) {
            updateComposeItemUpdating(it)
        }
        observeEvent<String>(EventBus.BOOKSHELF_REFRESH) {
            bookshelfMargin = AppConfig.bookshelfMargin
            composeListItemStyle = AppConfig.bookshelfListItemStyle
            composeListIntroLines = AppConfig.bookshelfListIntroLines
            updateComposeItems(shelfDisplays)
            startLastUpdateTimeJob()
        }
    }

    private fun sortShelfDisplays(
        list: List<BookShelfDisplay>,
        sort: Int
    ): List<BookShelfDisplay> {
        val sorted = when (sort) {
            1 -> list.sortedByDescending { it.latestChapterTime }
            2 -> list.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
            3 -> list.sortedBy { it.order }
            4 -> list.sortedByDescending { max(it.latestChapterTime, it.durChapterTime) }
            5 -> list.sortedWith { o1, o2 -> o1.author.cnCompare(o2.author) }
            else -> list.sortedByDescending { it.durChapterTime }
        }
        // 置顶的书始终排最前，其余保持所选排序
        val pinned = AppConfig.bookshelfPinnedBooks
        if (pinned.isEmpty()) return sorted
        return sorted.sortedByDescending { it.bookUrl in pinned }
    }

    /** 快照键要能区分不同筛选条件，否则换筛选会读到旧快照 */
    private fun BookshelfFilter.toSnapshotKey(): String {
        if (isEmpty) return ""
        return buildString {
            if (untaggedOnly) append("#untagged;")
            tags.sorted().forEach { append(it).append(';') }
            readStates.sortedBy { it.ordinal }.forEach { append("r:").append(it.name).append(';') }
            sourceFilter?.let { append("s:").append(it.name).append(';') }
            groupIds.sorted().forEach { append("g:").append(it).append(';') }
            authors.sorted().forEach { append("a:").append(it).append(';') }
        }
    }

    private fun Book.toShelfDisplay(): BookShelfDisplay {
        return BookShelfDisplay(
            bookUrl = bookUrl,
            origin = origin,
            originName = originName,
            name = name,
            author = author,
            intro = intro,
            customIntro = customIntro,
            customTag = customTag,
            coverUrl = coverUrl,
            customCoverUrl = customCoverUrl,
            type = type,
            group = group,
            latestChapterTitle = latestChapterTitle,
            latestChapterTime = latestChapterTime,
            lastCheckCount = lastCheckCount,
            totalChapterNum = totalChapterNum,
            durChapterTitle = durChapterTitle,
            durChapterIndex = durChapterIndex,
            durChapterTime = durChapterTime,
            canUpdate = canUpdate,
            order = order,
            readConfig = readConfig
        )
    }
}
