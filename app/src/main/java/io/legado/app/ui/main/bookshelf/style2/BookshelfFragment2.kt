package io.legado.app.ui.main.bookshelf.style2

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.Rect
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.widget.SearchView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.isGone
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.transparentNavBar
import io.legado.app.ui.book.group.GroupEditDialog
import io.legado.app.ui.book.info.BookInfoNavigator
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.main.bookshelf.BookshelfGridSettings
import io.legado.app.ui.main.bookshelf.BookshelfLayoutParams
import io.legado.app.ui.main.bookshelf.BookshelfSort
import io.legado.app.ui.main.bookshelf.compose.BookshelfBookItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfFolderItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfHeaderBar
import io.legado.app.ui.main.bookshelf.compose.BookshelfItemUi
import io.legado.app.ui.main.bookshelf.compose.BookshelfListItem
import io.legado.app.ui.main.bookshelf.compose.BookshelfShelfGrid
import io.legado.app.ui.main.bookshelf.compose.BookshelfShelfList
import io.legado.app.ui.main.bookshelf.compose.bookshelfHeaderSlot
import io.legado.app.ui.main.bookshelf.compose.BookshelfSnapshotStore
import io.legado.app.ui.main.bookshelf.compose.buildBookshelfItems
import io.legado.app.ui.main.bookshelf.compose.rememberBookshelfListRenderConfig
import io.legado.app.ui.main.bookshelf.compose.updateBookshelfItemUpdating
import io.legado.app.ui.widget.compose.ComposeLazyGridFastScroller
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.ComposeLazyListFastScroller
import io.legado.app.utils.applyMainBottomBarPadding
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChangeFirst
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 书架界面
 */
class BookshelfFragment2() : BaseBookshelfFragment(0),
    SearchView.OnQueryTextListener {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    // 外壳改成代码里建 View（不再用 fragment_bookshelf2.xml）：Compose 顶栏 + SwipeRefresh + ComposeView + 空提示
    private lateinit var rootView: android.widget.LinearLayout
    private lateinit var composeHeader: androidx.compose.ui.platform.ComposeView
    private lateinit var refreshLayout: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var composeBookshelf: androidx.compose.ui.platform.ComposeView
    private lateinit var tvEmptyMsg: android.widget.TextView

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        rootView = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        composeHeader = androidx.compose.ui.platform.ComposeView(ctx).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val body = android.widget.FrameLayout(ctx).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        refreshLayout = androidx.swiperefreshlayout.widget.SwipeRefreshLayout(ctx).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        composeBookshelf = androidx.compose.ui.platform.ComposeView(ctx).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        refreshLayout.addView(composeBookshelf)
        body.addView(refreshLayout)
        tvEmptyMsg = android.widget.TextView(ctx).apply {
            text = ctx.getString(R.string.bookshelf_empty)
            gravity = android.view.Gravity.CENTER
            val margin = (16 * resources.displayMetrics.density).toInt()
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
            ).apply {
                setMargins(margin, margin, margin, margin)
            }
            visibility = View.GONE
        }
        body.addView(tvEmptyMsg)
        rootView.addView(composeHeader)
        rootView.addView(body)
        return rootView
    }
    private var bookshelfLayout by mutableIntStateOf(AppConfig.bookshelfLayout)
    private var bookGroups: List<BookGroup> = emptyList()
    private var booksFlowJob: Job? = null
    override var groupId = BookGroup.IdRoot
    override var books: List<Book> = emptyList()
    private var shelfDisplays: List<BookShelfDisplay> = emptyList()
    private var enableRefresh = true
    override var onlyUpdateRead = false
    private var bookshelfMargin by mutableIntStateOf(AppConfig.bookshelfMargin)
    private var itemCount = 0
    private var totalRows = 0
    private val useComposeGrid get() = BookshelfGridSettings.isGrid()
    private val useComposeList get() = !BookshelfGridSettings.isGrid()
    private data class ComposeScrollPosition(val index: Int, val offset: Int)
    private val composeScrollPositions = mutableMapOf<Long, ComposeScrollPosition>()
    private var composeItems by mutableStateOf<List<BookshelfItemUi>>(emptyList())
    private var composeGroupId by mutableStateOf(BookGroup.IdRoot)
    private var composeDataVersion by mutableStateOf(0)
    private var composeCanScrollBackward by mutableStateOf(false)
    private var composePendingScrollRestoreGroupId by mutableStateOf<Long?>(null)
    private var composeScrollToTopTick by mutableStateOf(0)
    private var composeListItemStyle by mutableIntStateOf(AppConfig.bookshelfListItemStyle)
    private var composeListIntroLines by mutableIntStateOf(AppConfig.bookshelfListIntroLines)
    /** 顶栏标题（书架 / 书架(分组名)） */
    private var headerTitle by mutableStateOf("")
    /** 顶栏设置变更时 +1，触发 Compose 顶栏重读 TopBarConfig */
    private var topBarRefreshTick by mutableStateOf(0)

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        BookshelfGridSettings.ensureMigrated()
        initComposeHeader()
        initRecyclerView()
        initComposeBookshelf()
        initBookGroupData()
        initBooksData()
    }

    private fun initComposeHeader() {
        composeHeader.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeHeader.setContent {
            LegadoComposeTheme {
                val context = LocalContext.current
                val topBarTick = topBarRefreshTick
                val topBarConfig = remember(topBarTick) {
                    TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
                }
                val isEInk = AppConfig.isEInkMode
                val transparentBar = !isEInk && context.transparentNavBar
                val barColor = if (isEInk) Color.White else Color.Transparent
                val contentColor = if (isEInk) Color.Black else Color(context.titleTextColor)
                val secondaryColor = contentColor.copy(alpha = 0.66f)
                val searchBarColor = if (transparentBar || isEInk) {
                    contentColor.copy(alpha = 0.10f)
                } else {
                    Color.White.copy(alpha = 0.18f)
                }
                BookshelfHeaderBar(
                    title = headerTitle.ifBlank { getString(R.string.bookshelf) },
                    bookCount = books.size,
                    topBarConfig = topBarConfig,
                    backgroundColor = barColor,
                    contentColor = contentColor,
                    secondaryColor = secondaryColor,
                    searchBarColor = searchBarColor,
                    onTitleClick = {},
                    onSearchClick = {
                        startActivity(Intent(requireContext(), SearchActivity::class.java))
                    },
                    onMoreClick = {
                        showModernBookshelfMenu(composeHeader)
                    }
                )
            }
        }
    }

    private fun initRecyclerView() {
        refreshLayout.setColorSchemeColors(accentColor)
        refreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        bindRefreshScrollCallback()
        refreshLayout.setOnRefreshListener {
            refreshLayout.isRefreshing = false
            activityViewModel.upToc(books, onlyUpdateRead)
        }
        composeBookshelf.isGone = false
    }

    private fun bindRefreshScrollCallback() {
        refreshLayout.setOnChildScrollUpCallback { _, _ ->
            composeCanScrollBackward
        }
    }

    private fun initComposeBookshelf() {
        composeBookshelf.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeBookshelf.setContent {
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
        val currentGroupId = composeGroupId
        val pendingScrollRestoreGroupId = composePendingScrollRestoreGroupId
        val canScrollBackward by remember {
            derivedStateOf {
                gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        DisposableEffect(currentGroupId) {
            onDispose {
                composeScrollPositions[currentGroupId] = ComposeScrollPosition(
                    index = gridState.firstVisibleItemIndex,
                    offset = gridState.firstVisibleItemScrollOffset
                )
            }
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(currentGroupId, pendingScrollRestoreGroupId, composeDataVersion) {
            if (pendingScrollRestoreGroupId == currentGroupId && composeDataVersion > 0) {
                val scrollPosition = composeScrollPositions[currentGroupId]
                if (scrollPosition != null && composeItems.isNotEmpty()) {
                    val targetIndex = scrollPosition.index.coerceAtMost(composeItems.lastIndex)
                    val targetOffset = if (targetIndex == scrollPosition.index) {
                        scrollPosition.offset
                    } else {
                        0
                    }
                    gridState.scrollToItem(targetIndex, targetOffset)
                } else {
                    gridState.scrollToItem(0)
                }
                composePendingScrollRestoreGroupId = null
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
        val immersive = BookshelfGridSettings.immersive()
        BookshelfShelfGrid(
            items = composeItems,
            state = gridState,
            columns = BookshelfGridSettings.columns(landscape),
            topPadding = marginDp + 24.dp,
            bottomPadding = marginDp + bottomBarPadding,
            fastScrollerEnabled = AppConfig.showBookshelfFastScroller,
            header = bookshelfHeaderSlot(
                items = composeItems,
                onClick = ::onComposeItemClick,
                onLongClick = ::onComposeItemLongClick,
                fragment = this@BookshelfFragment2,
                lifecycle = viewLifecycleOwner.lifecycle,
            ),
            // 沉浸网格：贴边、1dp 间距、条目不留内边距
            itemPadding = if (immersive) null else null,
            minCellWidth = if (BookshelfGridSettings.adaptiveColumns()) {
                (BookshelfGridSettings.coverWidthDp() + 8).dp
            } else null,
            horizontalPadding = if (immersive) 0.dp else 8.dp,
            spacing = if (immersive) 1.dp else 0.dp,
            fragment = this@BookshelfFragment2,
            lifecycle = viewLifecycleOwner.lifecycle,
            onClick = ::onComposeItemClick,
            onLongClick = ::onComposeItemLongClick,
            onMoreClick = { item, _ -> onComposeItemLongClick(item) },
        )
    }

    @Composable
    private fun BookshelfListContent() {
        val listState = rememberLazyListState()
        val currentGroupId = composeGroupId
        val pendingScrollRestoreGroupId = composePendingScrollRestoreGroupId
        val canScrollBackward by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > 0
            }
        }
        val marginDp = with(LocalDensity.current) { bookshelfMargin.toDp() }
        val bottomBarPadding = with(LocalDensity.current) {
            resources.getDimensionPixelSize(R.dimen.main_content_bottom_bar_padding).toDp()
        }
        val renderConfig = rememberBookshelfListRenderConfig()
        DisposableEffect(currentGroupId) {
            onDispose {
                composeScrollPositions[currentGroupId] = ComposeScrollPosition(
                    index = listState.firstVisibleItemIndex,
                    offset = listState.firstVisibleItemScrollOffset
                )
            }
        }
        LaunchedEffect(canScrollBackward) {
            composeCanScrollBackward = canScrollBackward
        }
        LaunchedEffect(currentGroupId, pendingScrollRestoreGroupId, composeDataVersion) {
            if (pendingScrollRestoreGroupId == currentGroupId && composeDataVersion > 0) {
                val scrollPosition = composeScrollPositions[currentGroupId]
                if (scrollPosition != null && composeItems.isNotEmpty()) {
                    val targetIndex = scrollPosition.index.coerceAtMost(composeItems.lastIndex)
                    val targetOffset = if (targetIndex == scrollPosition.index) {
                        scrollPosition.offset
                    } else {
                        0
                    }
                    listState.scrollToItem(targetIndex, targetOffset)
                } else {
                    listState.scrollToItem(0)
                }
                composePendingScrollRestoreGroupId = null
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
            topPadding = marginDp + 24.dp,
            bottomPadding = marginDp + bottomBarPadding,
            listLayout = bookshelfLayout,
            cardStyle = composeListItemStyle,
            introMaxLines = composeListIntroLines,
            renderConfig = renderConfig,
            fastScrollerEnabled = AppConfig.showBookshelfFastScroller,
            header = bookshelfHeaderSlot(
                items = composeItems,
                onClick = ::onComposeItemClick,
                onLongClick = ::onComposeItemLongClick,
                fragment = this@BookshelfFragment2,
                lifecycle = viewLifecycleOwner.lifecycle,
            ),
            itemVerticalPadding = marginDp,
            fragment = this@BookshelfFragment2,
            lifecycle = viewLifecycleOwner.lifecycle,
            onClick = ::onComposeItemClick,
            onLongClick = ::onComposeItemLongClick,
            onMoreClick = { item, _ -> onComposeItemLongClick(item) },
        )
    }

    override fun upGroup(data: List<BookGroup>) {
        if (data != bookGroups) {
            bookGroups = data
            if (shelfDisplays.isEmpty() && composeItems.isEmpty()) {
                restoreComposeSnapshot(currentComposeSnapshotKey())
            } else {
                updateComposeItems(shelfDisplays)
                saveComposeSnapshot(currentComposeSnapshotKey(), composeItems)
            }
            itemCount = getItemCount()
            tvEmptyMsg.isGone = itemCount > 0
            refreshLayout.isEnabled = enableRefresh && itemCount > 0
        }
    }

    override fun upSort() {
        initBooksData()
    }

    private fun initBooksData() {
        if (groupId == BookGroup.IdRoot) {
            if (isAdded) {
                headerTitle = getString(R.string.bookshelf)
                refreshLayout.isEnabled = true
                enableRefresh = true
                onlyUpdateRead = false
            }
        } else {
            bookGroups.firstOrNull {
                groupId == it.groupId
            }?.let {
                headerTitle = "${getString(R.string.bookshelf)}(${it.groupName})"
                refreshLayout.isEnabled = it.enableRefresh
                enableRefresh = it.enableRefresh
                onlyUpdateRead = it.onlyUpdateRead
            }
        }
        booksFlowJob?.cancel()
        booksFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            val snapshotKey = currentComposeSnapshotKey()
            restoreComposeSnapshot(snapshotKey)
            appDb.bookDao.flowShelfByGroup(groupId).map { list ->
                val sortedList = sortShelfDisplays(list, AppConfig.getBookSortByGroupId(groupId))
                val items = buildBookshelfItems(
                    groups = bookGroups,
                    books = sortedList,
                    isRootGroup = groupId == BookGroup.IdRoot,
                    groupId = groupId,
                    isUpdating = ::isUpdate
                )
                sortedList to items
            }.flowWithLifecycleAndDatabaseChangeFirst(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("书架更新出错", it)
            }.conflate().flowOn(Dispatchers.Default).collect { (list, items) ->
                shelfDisplays = list
                books = list.map { it.toMinimalBook() }
                composeItems = items
                composeDataVersion++
                itemCount = getItemCount()
                tvEmptyMsg.isGone = itemCount > 0
                refreshLayout.isEnabled = enableRefresh && itemCount > 0
                saveComposeSnapshot(snapshotKey, items)
                delay(100)
            }
        }
    }

    fun back(): Boolean {
        if (groupId != BookGroup.IdRoot) {
            switchGroup(BookGroup.IdRoot)
            return true
        }
        return false
    }

    fun switchToGroupId(targetGroupId: Long) {
        switchGroup(targetGroupId)
    }

    override fun onQueryTextSubmit(query: String?): Boolean {
        SearchActivity.start(requireContext(), query)
        return false
    }

    override fun onQueryTextChange(newText: String?): Boolean {
        return false
    }

    override fun gotoTop() {
        composeScrollToTopTick++
    }

    private fun isUpdate(bookUrl: String): Boolean {
        return activityViewModel.isUpdate(bookUrl)
    }

    private fun updateComposeItems() {
        updateComposeItems(shelfDisplays)
    }

    private fun updateComposeItems(list: List<BookShelfDisplay>) {
        composeItems = buildBookshelfItems(
            groups = bookGroups,
            books = list,
            isRootGroup = groupId == BookGroup.IdRoot,
            groupId = groupId,
            isUpdating = ::isUpdate
        )
        composeDataVersion++
    }

    private fun currentComposeSnapshotKey(): String {
        return BookshelfSnapshotStore.buildKey(
            style = "style2",
            groupId = groupId,
            sort = AppConfig.getBookSortByGroupId(groupId),
            tagFilter = "",
            groups = bookGroups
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
        books = shelfDisplays.map { it.toMinimalBook() }
        composeDataVersion++
        itemCount = items.size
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
        when (item) {
            is BookshelfBookItemUi -> startActivityForBook(item.display.toMinimalBook())
            is BookshelfFolderItemUi -> {
                switchGroup(item.group.groupId)
            }
        }
    }

    private fun switchGroup(targetGroupId: Long) {
        if (groupId == targetGroupId) {
            return
        }
        groupId = targetGroupId
            composeGroupId = targetGroupId
            composePendingScrollRestoreGroupId = targetGroupId
            composeItems = emptyList()
            composeDataVersion = 0
            composeCanScrollBackward = false
            tvEmptyMsg.isGone = true
        initBooksData()
    }

    private fun onComposeItemLongClick(item: BookshelfItemUi) {
        when (item) {
            is BookshelfBookItemUi -> lifecycleScope.launch {
                val book = withContext(IO) { appDb.bookDao.getBook(item.display.bookUrl) } ?: return@launch
                BookInfoNavigator.open(requireContext(), book)
            }
            is BookshelfFolderItemUi -> showDialogFragment(GroupEditDialog(item.group))
        }
    }

    fun getItemCount(): Int {
        return if (groupId == BookGroup.IdRoot) {
            bookGroups.size + books.size
        } else {
            books.size
        }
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
            updateComposeItems()
        }
        observeEvent<String>(EventBus.BOOKSHELF_STRUCTURE_CHANGED) {
            rebuildBookshelfContent()
        }
        observeEvent<Boolean>(EventBus.TOP_BAR_CHANGED) {
            topBarRefreshTick++
        }
    }

    private fun rebuildBookshelfContent() {
        if (!isAdded) return
        val targetGroupId = groupId
        dismissBookshelfTransientUi()
        io.legado.app.help.config.CoverCollectionManager.invalidateCache()
        val params = BookshelfLayoutParams.read()
        bookshelfLayout = params.layout
        bookshelfMargin = params.margin
        composeListItemStyle = params.listItemStyle
        composeListIntroLines = params.introLines
        composeScrollPositions.clear()
        composeItems = emptyList()
        composeCanScrollBackward = false
        composePendingScrollRestoreGroupId = targetGroupId
        composeDataVersion = 0
        composeGroupId = targetGroupId
        composeBookshelf.isGone = false
        bindRefreshScrollCallback()
        tvEmptyMsg.isGone = true
        initBooksData()
    }

    private fun updateComposeItemUpdating(bookUrl: String) {
        composeItems = updateBookshelfItemUpdating(
            items = composeItems,
            bookUrl = bookUrl,
            isUpdating = ::isUpdate
        )
    }

    private fun sortShelfDisplays(
        list: List<BookShelfDisplay>,
        sort: Int
    ): List<BookShelfDisplay> = BookshelfSort.sort(list, sort)
}
