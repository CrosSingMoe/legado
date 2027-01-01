@file:Suppress("DEPRECATION")

package io.legado.app.ui.main.bookshelf.style1

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentStatePagerAdapter
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.dao.BookShelfDisplay
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.widget.LockableViewPager
import io.legado.app.help.book.BookGroupHelper
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.lib.theme.transparentNavBar
import io.legado.app.ui.book.group.GroupEditDialog
import io.legado.app.ui.book.group.GroupManageDialog
import io.legado.app.ui.book.search.SearchActivity
import io.legado.app.ui.main.bookshelf.BaseBookshelfFragment
import io.legado.app.ui.main.bookshelf.compose.BookshelfHeaderBar
import io.legado.app.ui.main.bookshelf.filter.BookshelfFilter
import io.legado.app.ui.main.bookshelf.filter.BookshelfFilterCounts
import io.legado.app.ui.main.bookshelf.filter.BookshelfFilterSheet
import io.legado.app.ui.main.bookshelf.filter.BookshelfQuickFilter
import io.legado.app.ui.main.bookshelf.filter.computeBookshelfFilterCounts
import io.legado.app.ui.main.bookshelf.style1.books.BooksFragment
import io.legado.app.ui.widget.compose.ComposeTextInputDialog
import io.legado.app.utils.isCreated
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 书架界面（style1：单页 ViewPager 分组）
 *
 * 顶栏改为 Compose 的 [BookshelfHeaderBar]：左上角标题（点开底部筛选面板）+ 正下方固定搜索栏。
 */
class BookshelfFragment1() : BaseBookshelfFragment(0) {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    // 外壳改成代码里建 View（不再用 fragment_bookshelf1.xml）：Compose 顶栏 + 锁定 ViewPager
    private lateinit var composeBookshelfHeader: androidx.compose.ui.platform.ComposeView
    private lateinit var viewPagerBookshelf: LockableViewPager

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        composeBookshelfHeader = androidx.compose.ui.platform.ComposeView(ctx).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        viewPagerBookshelf = LockableViewPager(ctx).apply {
            // FragmentStatePagerAdapter 要求容器 ViewPager 有稳定 id（原来在 fragment_bookshelf1.xml 里）
            id = R.id.view_pager_bookshelf
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(composeBookshelfHeader)
        root.addView(viewPagerBookshelf)
        return root
    }
    private val adapter by lazy { TabFragmentPageAdapter(childFragmentManager) }
    private val bookGroups = mutableListOf<BookGroup>()
    private val fragmentMap = hashMapOf<Long, BooksFragment>()
    private val groupShelfCache = hashMapOf<Long, List<BookShelfDisplay>>()
    private var currentGroupIndex = 0
    private var structureVersion = 0
    /** 顶栏设置变更时 +1，触发 Compose 顶栏重读 TopBarConfig */
    private var topBarRefreshTick by mutableStateOf(0)

    private var headerTitle by mutableStateOf("")
    private var headerCount by mutableStateOf(0)
    /** 顶栏分组标签栏当前选中的分组 */
    private var headerSelectedGroupId by mutableStateOf<Long?>(null)
    /** 首页顶栏样式：0 点击标题选分组 / 1 分组标签栏（左右滑动切换） */
    private var homeTopBarStyle by mutableIntStateOf(AppConfig.bookshelfHomeTopBarStyle)
    private var filter by mutableStateOf(BookshelfFilter())
    private var showFilterSheet by mutableStateOf(false)
    private var filterCounts by mutableStateOf(BookshelfFilterCounts())
    private var customTags by mutableStateOf(AppConfig.bookshelfCustomTags)
    private var quickFilters by mutableStateOf(loadQuickFilters())
    /** 数据库里全部分组（含没有书的系统分类），筛选面板用；分页仍用 bookGroups（只有有书的） */
    private var allGroups by mutableStateOf<List<BookGroup>>(emptyList())

    override val groupId: Long get() = selectedGroup?.groupId ?: 0

    override val showBookshelfFilterMenu: Boolean get() = true

    override fun onBookshelfFilterMenuClick() {
        showFilterSheet = true
    }

    override val books: List<Book>
        get() {
            val fragment = fragmentMap[groupId]
            return fragment?.getBooks() ?: emptyList()
        }

    override var onlyUpdateRead = false

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        initView()
        initBookGroupData()
    }

    private val selectedGroup: BookGroup?
        get() = bookGroups.getOrNull(viewPagerBookshelf.currentItem)

    private fun initView() {
        initComposeHeader()
        loadAllGroups()
        viewPagerBookshelf.setEdgeEffectColor(primaryColor)
        viewPagerBookshelf.offscreenPageLimit = 1
        viewPagerBookshelf.swipeEnabled = AppConfig.bottomBarLayoutMode != "sidebar"
        viewPagerBookshelf.adapter = adapter
        viewPagerBookshelf.addOnPageChangeListener(
            object : androidx.viewpager.widget.ViewPager.SimpleOnPageChangeListener() {
                override fun onPageSelected(position: Int) {
                    if (position !in bookGroups.indices) return
                    currentGroupIndex = position
                    AppConfig.saveTabPosition = position
                    val group = bookGroups[position]
                    headerSelectedGroupId = group.groupId
                    fragmentMap[group.groupId]?.setFilter(filter)
                    updateHeaderTitle()
                    refreshHeaderCounts()
                }
            }
        )
        updateHeaderTitle()
    }

    private fun initComposeHeader() {
        composeBookshelfHeader.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeBookshelfHeader.setContent {
            val context = LocalContext.current
            val topBarTick = topBarRefreshTick
            val topBarConfig = remember(topBarTick) {
                TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
            }
            val isEInk = AppConfig.isEInkMode
            val transparentBar = !isEInk && context.transparentNavBar
            // 默认顶栏样式下底色统一透明（与发现/订阅/统计/我的对齐）；壁纸/常规顶栏背景交给 MainTopBarBackdrop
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
                bookCount = headerCount,
                topBarConfig = topBarConfig,
                backgroundColor = barColor,
                contentColor = contentColor,
                secondaryColor = secondaryColor,
                searchBarColor = searchBarColor,
                onTitleClick = { showFilterSheet = true },
                onSearchClick = {
                    startActivity(Intent(requireContext(), SearchActivity::class.java))
                },
                onMoreClick = {
                    showModernBookshelfMenu(composeBookshelfHeader)
                },
                showGroupTabs = homeTopBarStyle == 1,
                groupTabs = allGroups.filter { it.show },
                selectedGroupId = headerSelectedGroupId,
                onGroupSelect = { group ->
                    showFilterSheet = false
                    switchToGroupId(group.groupId)
                }
            )
            if (showFilterSheet) {
                BookshelfFilterSheet(
                    filter = filter,
                    counts = filterCounts,
                    groups = allGroups,
                    currentGroupId = selectedGroup?.groupId,
                    customTags = customTags,
                    quickFilters = quickFilters,
                    onFilterChange = { applyFilter(it) },
                    onSelectGroup = { group ->
                        showFilterSheet = false
                        // 换分组时清掉作者/标签等筛选，否则会残留成看不见的交集
                        applyFilter(BookshelfFilter())
                        switchToGroupId(group.groupId)
                    },
                    onAddTag = { showAddTagDialog() },
                    onToggleGroupShow = { group, show -> setGroupShow(group, show) },
                    onEditGroup = { group ->
                        showFilterSheet = false
                        // 点的是某一组的「编辑」，打开的必须是那一组的编辑框；
                        // 以前这里把 group 丢掉、直接开分组列表，等于三个入口都只有「管理」。
                        showDialogFragment(GroupEditDialog(group))
                    },
                    onManageGroups = {
                        showFilterSheet = false
                        showDialogFragment<GroupManageDialog>()
                    },
                    onSaveQuickFilter = { showSaveQuickFilterDialog() },
                    onApplyQuickFilter = { applyFilter(it.filter) },
                    onDeleteQuickFilter = { deleteQuickFilter(it) },
                    onDismiss = { showFilterSheet = false }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewPagerBookshelf.swipeEnabled = AppConfig.bottomBarLayoutMode != "sidebar"
        homeTopBarStyle = AppConfig.bookshelfHomeTopBarStyle
    }

    // ---------------- 筛选 / 计数 ----------------

    private fun applyFilter(value: BookshelfFilter) {
        filter = value
        fragmentMap[groupId]?.setFilter(value)
        refreshHeaderCounts()
        updateHeaderTitle()
    }

    private fun refreshHeaderCounts() {
        val current = groupShelfCache[groupId].orEmpty()
        filterCounts = computeBookshelfFilterCounts(current, customTags)
        headerCount = current.count { filter.matches(it) }
    }

    private fun showAddTagDialog() {
        showDialogFragment(
            ComposeTextInputDialog.create(
                title = "新建标签",
                hint = "标签名",
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = { text ->
                    val tag = text.trim()
                    if (tag.isNotEmpty() && tag !in customTags) {
                        customTags = customTags + tag
                        AppConfig.bookshelfCustomTags = customTags
                        refreshHeaderCounts()
                    }
                }
            )
        )
    }

    private fun showSaveQuickFilterDialog() {
        showDialogFragment(
            ComposeTextInputDialog.create(
                title = "创建快捷筛选",
                hint = "筛选名称",
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = { text ->
                    val name = text.trim()
                    if (name.isNotEmpty()) {
                        val item = BookshelfQuickFilter(
                            id = System.currentTimeMillis().toString(),
                            name = name,
                            filter = filter
                        )
                        quickFilters = quickFilters + item
                        AppConfig.bookshelfQuickFilters = quickFilters.map { it.toJson() }
                        toastOnUi("已保存「$name」")
                    }
                }
            )
        )
    }

    private fun deleteQuickFilter(item: BookshelfQuickFilter) {
        quickFilters = quickFilters.filterNot { it.id == item.id }
        AppConfig.bookshelfQuickFilters = quickFilters.map { it.toJson() }
    }

    private fun setGroupShow(group: BookGroup, show: Boolean) {
        lifecycleScope.launch(IO) {
            BookGroupHelper.setGroupShow(group, show)
            val groups = appDb.bookGroupDao.all
            withContext(Dispatchers.Main) { allGroups = groups }
        }
    }

    /** 读全部分组；顶栏标签和 ViewPager 页签用同一份可见分组（`show`），空分组也能切过去 */
    private fun loadAllGroups() {
        lifecycleScope.launch(IO) {
            val groups = appDb.bookGroupDao.all
            withContext(Dispatchers.Main) {
                allGroups = groups
                val visible = groups.filter { it.show }
                if (visible != bookGroups) {
                    bookGroups.clear()
                    bookGroups.addAll(visible)
                    adapter.notifyDataSetChanged()
                    selectSavedGroup()
                } else {
                    updateHeaderTitle()
                }
            }
        }
    }

    // ---------------- 分组 ----------------

    @Synchronized
    override fun upGroup(data: List<BookGroup>) {
        if (data.isEmpty()) {
            appDb.bookGroupDao.enableGroup(BookGroup.IdAll)
        }
        loadAllGroups()
        updateHeaderTitle()
    }

    override fun upSort() {
        adapter.notifyDataSetChanged()
    }

    private fun selectSavedGroup() {
        viewPagerBookshelf.post {
            if (bookGroups.isEmpty()) {
                updateHeaderTitle()
                refreshHeaderCounts()
                return@post
            }
            val target = AppConfig.saveTabPosition.coerceIn(0, bookGroups.lastIndex)
            switchToGroup(target)
        }
    }

    override fun gotoTop() {
        fragmentMap[groupId]?.gotoTop()
    }

    /** 当前生效的筛选显示在顶栏标题上，没有筛选才显示分组名；多个维度用 · 连接。 */
    private fun activeFilterTitle(): String? {
        val parts = buildList {
            if (filter.authors.isNotEmpty()) add(filter.authors.joinToString("、"))
            if (filter.tags.isNotEmpty()) add(filter.tags.joinToString("、"))
            if (filter.untaggedOnly) add("#无标签")
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun updateHeaderTitle() {
        headerSelectedGroupId = selectedGroup?.groupId
        headerTitle = activeFilterTitle()
            ?: selectedGroup?.groupName
            ?: getString(R.string.bookshelf)
    }

    fun onShelfDisplaysChanged(groupId: Long, books: List<BookShelfDisplay>) {
        groupShelfCache[groupId] = books
        if (groupId != this.groupId) return
        refreshHeaderCounts()
    }

    private fun switchToGroup(index: Int) {
        if (index !in bookGroups.indices) return
        currentGroupIndex = index
        viewPagerBookshelf.setCurrentItem(index, false)
        AppConfig.saveTabPosition = index
        fragmentMap[groupId]?.setFilter(filter)
        updateHeaderTitle()
        refreshHeaderCounts()
    }

    fun switchToGroupId(groupId: Long) {
        val index = bookGroups.indexOfFirst { it.groupId == groupId }
        if (index >= 0) {
            switchToGroup(index)
        } else {
            toastOnUi("这个分类下还没有书")
        }
    }

    /** 左右滑动内容区时切到相邻分组（Compose 内容吞掉横向手势后由 BooksFragment 回调） */
    fun switchToAdjacentGroup(step: Int) {
        if (bookGroups.isEmpty()) return
        val target = (viewPagerBookshelf.currentItem + step)
            .coerceIn(0, bookGroups.lastIndex)
        if (target != viewPagerBookshelf.currentItem) {
            switchToGroup(target)
        }
    }

    override fun showBookTagManageAlert() {
        val group = selectedGroup ?: return
        val targetBooks = groupShelfCache[group.groupId].orEmpty()
        val tags = targetBooks
            .flatMap { BookTagHelper.parse(it.customTag) }
            .distinct()
            .sorted()
        if (tags.isEmpty()) {
            toastOnUi(R.string.bookshelf_tag_none)
            return
        }
        val checked = BooleanArray(tags.size) { true }
        val labels = tags.map { tag ->
            "$tag (${targetBooks.count { BookTagHelper.has(it.customTag, tag) }})"
        }
        showDialogFragment(
            io.legado.app.ui.widget.compose.ComposeMultiChoiceDialog.create(
                title = "${group.groupName} · ${getString(R.string.bookshelf_tag_manage)}",
                labels = labels,
                checked = checked,
                message = getString(R.string.bookshelf_tag_manage_hint),
                positiveText = getString(android.R.string.ok),
                negativeText = getString(android.R.string.cancel),
                onPositive = { result ->
                    val keepTags = tags.filterIndexed { index, _ -> result[index] }.toSet()
                    lifecycleScope.launch(IO) {
                        val fullBooks = appDb.bookDao.getBooksSafe(targetBooks.map { it.bookUrl })
                        fullBooks.forEach { book ->
                            val normalized = BookTagHelper.join(
                                BookTagHelper.parse(book.customTag).filter { it in keepTags }
                            )
                            if (normalized != book.customTag) {
                                book.customTag = normalized
                                appDb.bookDao.update(book)
                            }
                        }
                        postEvent(EventBus.BOOKSHELF_REFRESH, "")
                    }
                }
            )
        )
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.BOOKSHELF_REFRESH) {
            homeTopBarStyle = AppConfig.bookshelfHomeTopBarStyle
            refreshHeaderCounts()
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
        structureVersion++
        fragmentMap.clear()
        viewPagerBookshelf.post {
            if (!isAdded) return@post
            adapter.notifyDataSetChanged()
            if (bookGroups.any { it.groupId == targetGroupId }) {
                switchToGroupId(targetGroupId)
            } else {
                selectSavedGroup()
            }
            refreshHeaderCounts()
        }
    }

    private inner class TabFragmentPageAdapter(fm: FragmentManager) :
        FragmentStatePagerAdapter(fm, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

        override fun getPageTitle(position: Int): CharSequence {
            return bookGroups[position].groupName
        }

        /**
         * 确定视图位置是否更改时调用
         * @return POSITION_NONE 已更改,刷新视图. POSITION_UNCHANGED 未更改,不刷新视图
         */
        override fun getItemPosition(any: Any): Int {
            val fragment = any as BooksFragment
            if (fragment.structureVersion != structureVersion) {
                return POSITION_NONE
            }
            val position = fragment.position
            val group = bookGroups.getOrNull(position)
            if (fragment.groupId != group?.groupId) {
                return POSITION_NONE
            }
            val bookSort = group.getRealBookSort()
            fragment.setEnableRefresh(group.enableRefresh)
            if (fragment.bookSort != bookSort) {
                fragment.upBookSort(bookSort)
            }
            return POSITION_UNCHANGED
        }

        override fun getItem(position: Int): Fragment {
            val group = bookGroups[position]
            onlyUpdateRead = group.onlyUpdateRead
            return BooksFragment(position, group)
        }

        override fun getCount(): Int {
            return bookGroups.size
        }

        override fun instantiateItem(container: ViewGroup, position: Int): Any {
            var fragment = super.instantiateItem(container, position) as BooksFragment
            val group = bookGroups[position]
            /**
             * Activity recreate 会复用之前的 Fragment，不正确的需要重新创建
             */
            if (fragment.isCreated && getItemPosition(fragment) == POSITION_NONE) {
                destroyItem(container, position, fragment)
                fragment = super.instantiateItem(container, position) as BooksFragment
            }
            fragmentMap[group.groupId] = fragment
            fragment.structureVersion = structureVersion
            fragment.setFilter(filter)
            return fragment
        }

    }

    private companion object {
        fun loadQuickFilters(): List<BookshelfQuickFilter> =
            AppConfig.bookshelfQuickFilters.mapNotNull { BookshelfQuickFilter.fromJson(it) }
    }
}
