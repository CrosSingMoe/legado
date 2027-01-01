package io.legado.app.ui.main.bookshelf.style1.books

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.compose.foundation.layout.fillMaxSize
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.primaryTextColor
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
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
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.LocalConfig
import io.legado.app.lib.dialogs.alert
import io.legado.app.model.AutoTask
import io.legado.app.model.CacheBook
import io.legado.app.model.SourceCallBack
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import kotlinx.coroutines.flow.first
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.widget.ModernActionPopup
import io.legado.app.ui.main.MainViewModel
import io.legado.app.ui.main.bookshelf.BookshelfGridSettings
import io.legado.app.ui.main.bookshelf.BookshelfLayoutParams
import io.legado.app.ui.main.bookshelf.BookshelfSort
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfShelfGrid
import io.legado.app.ui.main.bookshelf.compose.BookshelfShelfList
import io.legado.app.ui.main.bookshelf.compose.bookshelfHeaderSlot
import io.legado.app.ui.main.bookshelf.filter.BookshelfFilter
import io.legado.app.ui.main.bookshelf.compose.BookshelfSnapshotStore
import io.legado.app.ui.main.bookshelf.compose.buildBookshelfItems
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.main.bookshelf.compose.updateBookshelfItemUpdating
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.lib.dialogs.selector
import io.legado.app.utils.toastOnUi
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
import kotlin.math.abs

/**
 * 书架界面
 */
class BooksFragment() : BaseFragment(0) {

    constructor(position: Int, group: BookGroup) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        bundle.putLong("groupId", group.groupId)
        bundle.putInt("bookSort", group.getRealBookSort())
        bundle.putBoolean("enableRefresh", group.enableRefresh)
        bundle.putBoolean("onlyUpdateRead", group.onlyUpdateRead)
        arguments = bundle
    }

    // 外壳改成代码里建 View（不再用 fragment_books.xml）：FrameLayout + SwipeRefresh + ComposeView + 空提示
    private lateinit var rootView: FrameLayout
    private lateinit var refreshLayout: SwipeRefreshLayout
    private lateinit var composeBookshelf: ComposeView
    private lateinit var tvEmptyMsg: TextView

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        rootView = FrameLayout(ctx)
        refreshLayout = SwipeRefreshLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        composeBookshelf = ComposeView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        refreshLayout.addView(composeBookshelf)
        rootView.addView(refreshLayout)
        tvEmptyMsg = TextView(ctx).apply {
            text = ctx.getString(R.string.bookshelf_empty)
            gravity = Gravity.CENTER
            val margin = (16 * resources.displayMetrics.density).toInt()
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                setMargins(margin, margin, margin, margin)
            }
            visibility = View.GONE
        }
        rootView.addView(tvEmptyMsg)
        return rootView
    }
    private val activityViewModel by activityViewModels<MainViewModel>()
    /** 视图（0 列表 / 1 紧凑列表 / 2 网格）；列数按横竖屏另取，见 [BookshelfGridSettings]。 */
    private val bookshelfView get() = BookshelfGridSettings.view()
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
    private val useComposeList get() = !BookshelfGridSettings.isGrid()
    private val useComposeGrid get() = BookshelfGridSettings.isGrid()
    private var composeItems by mutableStateOf<List<BookshelfItemUi>>(emptyList())
    private var selectionMode by mutableStateOf(false)
    private var selectedUrls by mutableStateOf<Set<String>>(emptySet())
    private var itemActionMenuPopup: io.legado.app.ui.widget.ModernActionPopup.Handle? = null
    private var shelfDisplays: List<BookShelfDisplay> = emptyList()
    private var composeCanScrollBackward by mutableStateOf(false)
    private var composeScrollToTopTick by mutableStateOf(0)
    private var composeImmediateScrollToTopTick by mutableStateOf(0)
    private var composeListItemStyle by mutableIntStateOf(AppConfig.bookshelfListItemStyle)
    private var composeListIntroLines by mutableIntStateOf(AppConfig.bookshelfListIntroLines)
    private var scrollToTopWhenReturnFromRead = false

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        // 旧布局值（网格 2..6 列）在第一次进书架时迁成「网格 + 列数」，只跑一次
        BookshelfGridSettings.ensureMigrated()
        arguments?.let {
            position = it.getInt("position", 0)
            groupId = it.getLong("groupId", -1)
            bookSort = it.getInt("bookSort", 0)
            enableRefresh = it.getBoolean("enableRefresh", true)
            onlyUpdateRead = it.getBoolean("onlyUpdateRead", false)
            refreshLayout.isEnabled = enableRefresh
        }
        initViews()
        upRecyclerData()
    }

    override fun onResume() {
        super.onResume()
        if (scrollToTopWhenReturnFromRead) {
            scrollToTopWhenReturnFromRead = false
            rootView.post {
                scrollBookshelfToTop(immediate = true)
            }
        }
    }

    private fun initViews() {
        composeBookshelf.isGone = false
        bindRefreshScrollCallback()
        applyTopOverlaySpace()
        refreshLayout.setColorSchemeColors(accentColor)
        refreshLayout.setOnRefreshListener {
            refreshLayout.isRefreshing = false
            activityViewModel.upToc(getBooks(), onlyUpdateRead)
        }
        initComposeBookshelf()
        startLastUpdateTimeJob()
    }

    private fun bindRefreshScrollCallback() {
        refreshLayout.setOnChildScrollUpCallback { _, _ -> composeCanScrollBackward }
    }

    private fun initComposeBookshelf() {
        composeBookshelf.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeBookshelf.setContent {
            val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        // 书封/列表项上的横向拖动会被 Compose 的 clickable/滚动吃掉，
                        // 到不了外层 ViewPager；这里自己识别一次，左右滑切相邻分组。
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                totalDrag += dragAmount
                                change.consume()
                            },
                            onDragEnd = {
                                if (abs(totalDrag) >= swipeThreshold) {
                                    val parent = parentFragment as? io.legado.app.ui.main.bookshelf.style1.BookshelfFragment1
                                    parent?.switchToAdjacentGroup(if (totalDrag < 0f) 1 else -1)
                                }
                                totalDrag = 0f
                            },
                            onDragCancel = { totalDrag = 0f }
                        )
                    }
            ) {
                if (useComposeGrid) {
                    BookshelfGridContent()
                } else {
                    BookshelfListContent()
                }
                if (selectionMode) {
                    BookshelfSelectionBar()
                }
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
        val landscape =
            LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        // 沉浸网格：只有网格视图下才贴边，间距 1dp、条目不留内边距
        val immersive = BookshelfGridSettings.immersive()
        val gridColumns = BookshelfGridSettings.columns(landscape)
        BookshelfShelfGrid(
            items = composeItems,
            state = gridState,
            columns = gridColumns,
            topPadding = contentTopPadding,
            bottomPadding = marginDp + bottomBarPadding,
            fastScrollerEnabled = AppConfig.showBookshelfFastScroller,
            modifier = lazyModifier,
            header = bookshelfHeaderSlot(
                items = composeItems,
                onClick = ::onComposeItemClick,
                onLongClick = ::onComposeItemLongClick,
                fragment = this@BooksFragment,
                lifecycle = viewLifecycleOwner.lifecycle,
            ),
            itemPadding = if (immersive) null else marginDp.coerceAtLeast(2.dp),
            // 关掉「固定列数」后列数由封面宽推出，等价 md3 的 GridCells.Adaptive
            minCellWidth = if (BookshelfGridSettings.adaptiveColumns()) {
                (BookshelfGridSettings.coverWidthDp() + 8).dp
            } else null,
            horizontalPadding = if (immersive) 0.dp else 8.dp,
            spacing = if (immersive) 1.dp else 0.dp,
            fragment = this@BooksFragment,
            lifecycle = viewLifecycleOwner.lifecycle,
            onClick = ::onComposeItemClick,
            onLongClick = ::onComposeItemLongClick,
            onMoreClick = ::onComposeItemMoreClick,
            selectedUrls = selectedUrls,
        )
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
        BookshelfShelfList(
            items = composeItems,
            state = listState,
            topPadding = contentTopPadding,
            bottomPadding = marginDp + bottomBarPadding,
            listLayout = bookshelfView,
            cardStyle = composeListItemStyle,
            introMaxLines = composeListIntroLines,
            renderConfig = renderConfig,
            fastScrollerEnabled = AppConfig.showBookshelfFastScroller,
            modifier = lazyModifier,
            header = bookshelfHeaderSlot(
                items = composeItems,
                onClick = ::onComposeItemClick,
                onLongClick = ::onComposeItemLongClick,
                fragment = this@BooksFragment,
                lifecycle = viewLifecycleOwner.lifecycle,
            ),
            itemVerticalPadding = marginDp.coerceAtLeast(2.dp),
            fragment = this@BooksFragment,
            lifecycle = viewLifecycleOwner.lifecycle,
            onClick = ::onComposeItemClick,
            onLongClick = ::onComposeItemLongClick,
            onMoreClick = ::onComposeItemMoreClick,
            selectedUrls = selectedUrls,
        )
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
            refreshLayout.setProgressViewOffset(
                true,
                (topOverlaySpace - 28.dpToPx()).coerceAtLeast(0),
                topOverlaySpace + 56.dpToPx()
            )
        } else {
            refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        }
    }

    fun upBookSort(sort: Int) {
        rootView.post {
            arguments?.putInt("bookSort", sort)
            bookSort = sort
            upRecyclerData()
        }
    }

    fun setEnableRefresh(enable: Boolean) {
        enableRefresh = enable
        refreshLayout.isEnabled = enable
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
                tvEmptyMsg.isGone = itemCount > 0
                refreshLayout.isEnabled = enableRefresh && itemCount > 0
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
        val spanCount = BookshelfGridSettings.columns(
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )
        if (spanCount >= 2) {
            totalRows = if (itemCount % spanCount == 0) {
                itemCount / spanCount
            } else {
                itemCount / spanCount + 1
            }
        }
        tvEmptyMsg.isGone = itemCount > 0
        refreshLayout.isEnabled = enableRefresh && itemCount > 0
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
        val url = (item as? BookshelfBookItemUi)?.display?.bookUrl
        if (selectionMode && url != null) {
            toggleSelection(url)
            return
        }
        (item as? BookshelfBookItemUi)?.display?.toMinimalBook()?.let(::open)
    }

    private fun onComposeItemLongClick(item: BookshelfItemUi) {
        val url = (item as? BookshelfBookItemUi)?.display?.bookUrl
        if (selectionMode && url != null) {
            toggleSelection(url)
            return
        }
        // 书架页长按直接进书籍详情页，不再弹更多菜单（更多菜单走卡片右侧「更多」按钮）
        (item as? BookshelfBookItemUi)?.display?.toMinimalBook()?.let(::openBookInfo)
    }

    /** 书籍卡片右侧「更多」：锚点用那个按钮自己的 view，菜单紧贴按钮弹 */
    private fun onComposeItemMoreClick(item: BookshelfItemUi, anchor: View) {
        showBookActionMenu(item, anchor)
    }

    private fun showBookActionMenu(item: BookshelfItemUi, anchor: View) {
        val bookUrl = (item as? BookshelfBookItemUi)?.display?.bookUrl ?: return
        val pinned = bookUrl in AppConfig.bookshelfPinnedBooks
        val actions = buildList {
            add(ModernActionPopup.Action(
                title = if (pinned) getString(R.string.bookshelf_unpin) else getString(R.string.bookshelf_pin)
            ) { togglePin(bookUrl) })
            add(ModernActionPopup.Action(getString(R.string.book_info)) {
                lifecycleScope.launch {
                    val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
                    openBookInfo(book)
                }
            })
            add(ModernActionPopup.Action(getString(R.string.delete)) { confirmDeleteBook(bookUrl) })
            add(ModernActionPopup.Action("多选") {
                selectionMode = true
                selectedUrls = setOf(bookUrl)
            })
            add(ModernActionPopup.Action(getString(R.string.action_download)) { downloadBook(bookUrl) })
            add(ModernActionPopup.Action(getString(R.string.clear_cache)) { clearBookCache(bookUrl) })
            add(ModernActionPopup.Action(getString(R.string.export)) { exportBook(bookUrl) })
            add(ModernActionPopup.Action("贴标签") { editBookTag(bookUrl) })
            add(ModernActionPopup.Action(getString(R.string.move_to_group)) { moveBookToGroup(bookUrl) })
        }
        // 菜单按字数从少到多排（字少的在前，字多的在后）
        itemActionMenuPopup = ModernActionPopup.show(anchor, actions.sortedBy { it.title.length }, itemActionMenuPopup)
    }

    /** 删除这本书（跟书架管理页一个流程：确认 → 删库 → 通知书源 → 重整书架） */
    private fun confirmDeleteBook(bookUrl: String) {
        lifecycleScope.launch {
            val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
            alert(title = getString(R.string.delete), message = getString(R.string.sure_del)) {
                yesButton {
                    lifecycleScope.launch {
                        val source = withContext(IO) { appDb.bookSourceDao.getBookSource(book.origin) }
                        SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, source, book)
                        withContext(IO) {
                            AutoTask.delete(AutoTask.bookTaskId(book.bookUrl))
                            book.delete()
                            if (book.isLocal) {
                                LocalBook.deleteBook(book, LocalConfig.deleteBookOriginal)
                            }
                        }
                        upRecyclerData()
                    }
                }
                noButton()
            }
        }
    }

    /** 下载（离线缓存）这本书 */
    private fun downloadBook(bookUrl: String) {
        lifecycleScope.launch {
            val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
            CacheBook.start(requireContext(), book, book.durChapterIndex, book.lastChapterIndex)
            toastOnUi(R.string.download_start)
        }
    }

    /** 清理这本书的缓存（跟书架管理页的「清理缓存」同一个实现） */
    private fun clearBookCache(bookUrl: String) {
        lifecycleScope.launch {
            val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
            withContext(IO) { BookHelp.clearCache(book) }
            toastOnUi(R.string.clear_cache_success)
        }
    }

    /** 导出：打开缓存/导出页（按当前分组） */
    private fun exportBook(bookUrl: String) {
        startActivity<io.legado.app.ui.book.cache.CacheActivity> {
            putExtra("groupId", groupId)
        }
    }

    /** 贴标签：编辑这本书的 customTag */
    private fun editBookTag(bookUrl: String) {
        lifecycleScope.launch {
            val book = withContext(IO) { appDb.bookDao.getBook(bookUrl) } ?: return@launch
            showComposeTextInputDialog(
                title = "贴标签",
                hint = "多个标签用空格或逗号分隔",
                initialValue = BookTagHelper.parse(book.customTag).joinToString(" "),
            ) { input ->
                val tags = input.split(',', '，', ' ')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                book.customTag = BookTagHelper.join(tags)
                lifecycleScope.launch {
                    withContext(IO) { appDb.bookDao.updateCustomTag(bookUrl, book.customTag) }
                    upRecyclerData()
                }
            }
        }
    }

    /** 移入分组：弹一个分组列表选 */
    private fun moveBookToGroup(bookUrl: String) {
        lifecycleScope.launch {
            val groups = withContext(IO) { appDb.bookGroupDao.flowSelect().first() }
            showComposeChoiceListDialog(
                title = getString(R.string.move_to_group),
                labels = groups.map { it.groupName }
            ) { index ->
                val group = groups.getOrNull(index) ?: return@showComposeChoiceListDialog
                lifecycleScope.launch {
                    withContext(IO) {
                        val book = appDb.bookDao.getBook(bookUrl) ?: return@withContext
                        appDb.bookDao.update(book.copy(group = group.groupId))
                    }
                    upRecyclerData()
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

    private fun toggleSelection(url: String) {
        selectedUrls = if (url in selectedUrls) selectedUrls - url else selectedUrls + url
    }

    private fun exitSelection() {
        selectionMode = false
        selectedUrls = emptySet()
    }

    private fun allVisibleBookUrls(): List<String> =
        composeItems.mapNotNull { (it as? BookshelfBookItemUi)?.display?.bookUrl }

    private fun batchPin() {
        val urls = selectedUrls
        if (urls.isEmpty()) return
        AppConfig.bookshelfPinnedBooks = AppConfig.bookshelfPinnedBooks + urls
        exitSelection()
        upRecyclerData()
        toastOnUi("已置顶 ${urls.size} 本")
    }

    private fun batchDelete() {
        val urls = selectedUrls.toList()
        if (urls.isEmpty()) return
        alert(title = getString(R.string.delete), message = "确定删除选中的 ${urls.size} 本书吗？") {
            yesButton {
                lifecycleScope.launch {
                    withContext(IO) {
                        urls.forEach { url ->
                            val book = appDb.bookDao.getBook(url) ?: return@forEach
                            val source = appDb.bookSourceDao.getBookSource(book.origin)
                            SourceCallBack.callBackBook(SourceCallBack.DEL_BOOK_SHELF, source, book)
                            AutoTask.delete(AutoTask.bookTaskId(book.bookUrl))
                            book.delete()
                            if (book.isLocal) {
                                LocalBook.deleteBook(book, LocalConfig.deleteBookOriginal)
                            }
                        }
                    }
                    exitSelection()
                    upRecyclerData()
                }
            }
            noButton()
        }
    }

    private fun batchTag() {
        if (selectedUrls.isEmpty()) return
        showComposeTextInputDialog(
            title = "贴标签",
            hint = "多个标签用空格或逗号分隔",
            initialValue = ""
        ) { input ->
            val tags = input.split(',', '，', ' ')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val urlList = selectedUrls.toList()
            lifecycleScope.launch {
                withContext(IO) {
                    urlList.forEach { url ->
                        val book = appDb.bookDao.getBook(url) ?: return@forEach
                        book.customTag = BookTagHelper.join(tags)
                        appDb.bookDao.updateCustomTag(url, book.customTag)
                    }
                }
                exitSelection()
                upRecyclerData()
            }
        }
    }

    private fun batchMoveGroup() {
        if (selectedUrls.isEmpty()) return
        lifecycleScope.launch {
            val groups = withContext(IO) { appDb.bookGroupDao.flowSelect().first() }
            showComposeChoiceListDialog(
                title = getString(R.string.move_to_group),
                labels = groups.map { it.groupName }
            ) { index ->
                val group = groups.getOrNull(index) ?: return@showComposeChoiceListDialog
                val urlList = selectedUrls.toList()
                lifecycleScope.launch {
                    withContext(IO) {
                        urlList.forEach { url ->
                            val book = appDb.bookDao.getBook(url) ?: return@forEach
                            appDb.bookDao.update(book.copy(group = group.groupId))
                        }
                    }
                    exitSelection()
                    upRecyclerData()
                }
            }
        }
    }

    @Composable
    private fun BookshelfSelectionBar() {
        val context = LocalContext.current
        val accent = Color(context.accentColor)
        val textColor = Color(context.primaryTextColor)
        val barColor = Color(context.themeCardColorOrDefault())
        // 底部导航栏会盖住贴合屏幕底部的操作条：抬高到和列表底部留白一致的高度
        val bottomBarPadding = with(LocalDensity.current) {
            context.resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = bottomBarPadding + 4.dp
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(barColor)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "已选 ${selectedUrls.size}",
                    color = accent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                SelectionBarAction("全选", textColor) {
                    selectedUrls = allVisibleBookUrls().toSet()
                }
                SelectionBarAction("反选", textColor) {
                    selectedUrls = allVisibleBookUrls().toSet() - selectedUrls
                }
                SelectionBarAction("置顶", textColor) { batchPin() }
                SelectionBarAction("删除", textColor) { batchDelete() }
                SelectionBarAction("标签", textColor) { batchTag() }
                SelectionBarAction("分组", textColor) { batchMoveGroup() }
                SelectionBarAction("取消", textColor) { exitSelection() }
            }
        }
    }

    @Composable
    private fun SelectionBarAction(text: String, color: Color, onClick: () -> Unit) {
        Text(
            text = text,
            color = color,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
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
            val params = BookshelfLayoutParams.read()
            bookshelfMargin = params.margin
            composeListItemStyle = params.listItemStyle
            composeListIntroLines = params.introLines
            updateComposeItems(shelfDisplays)
            startLastUpdateTimeJob()
        }
    }

    private fun sortShelfDisplays(
        list: List<BookShelfDisplay>,
        sort: Int
    ): List<BookShelfDisplay> = BookshelfSort.sort(list, sort)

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
