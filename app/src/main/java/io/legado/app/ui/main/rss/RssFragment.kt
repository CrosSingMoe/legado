package io.legado.app.ui.main.rss

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.SubMenu
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.help.source.sortUrls
import io.legado.app.help.webView.WebViewPool
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiTitleTypeface
import io.legado.app.lib.theme.primaryColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.main.MainFragmentInterface
import io.legado.app.ui.main.explore.DiscoverySearchHeader
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.rss.article.ReadRecordDialog
import io.legado.app.ui.rss.article.RssArticlesFragment
import io.legado.app.ui.rss.article.RssSearchActivity
import io.legado.app.ui.rss.article.RssSortViewModel
import io.legado.app.ui.rss.favorites.RssFavoritesActivity
import io.legado.app.ui.rss.read.ReadRssActivity
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.rss.source.manage.RssSourceActivity
import io.legado.app.utils.applyMainBottomBarPadding
import io.legado.app.utils.applyStatusBarPadding
import io.legado.app.utils.applyTint
import io.legado.app.utils.dpToPx
import io.legado.app.utils.flowWithLifecycleAndDatabaseChange
import io.legado.app.utils.gone
import io.legado.app.utils.openUrl
import io.legado.app.utils.navigationBarHeight
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.transaction
import io.legado.app.utils.visible
import io.legado.app.ui.widget.SourceSelectDialog
import io.legado.app.ui.widget.RoundedTagBarView
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 订阅页面
 */
class RssFragment() : VMBaseFragment<RssViewModel>(0), MainFragmentInterface,
    RssAdapter.CallBack {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    override val position: Int? get() = arguments?.getInt("position")

    // 外壳改成代码里建 View（不再用 fragment_rss.xml）
    private lateinit var rootView: android.view.ViewGroup
    private lateinit var composeClassicHeader: androidx.compose.ui.platform.ComposeView
    private lateinit var swipeRefreshLayout: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var recyclerView: io.legado.app.ui.widget.recycler.RecyclerViewAtPager2
    private lateinit var rssFragmentContainer: android.widget.FrameLayout
    private lateinit var rssWebContainer: android.widget.FrameLayout
    private lateinit var tvEmptyMsg: android.widget.TextView
    private lateinit var pbRssLoading: android.widget.ProgressBar
    private lateinit var topBar: io.legado.app.ui.widget.MainTopBarView

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val density = resources.displayMetrics.density
        val column = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        rootView = column
        composeClassicHeader = androidx.compose.ui.platform.ComposeView(ctx).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        swipeRefreshLayout = androidx.swiperefreshlayout.widget.SwipeRefreshLayout(ctx).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val content = android.widget.FrameLayout(ctx).apply {
            clipChildren = false
            clipToPadding = false
        }
        swipeRefreshLayout.addView(
            content,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val flContent = android.widget.FrameLayout(ctx).apply {
            clipToPadding = false
            val hm = resources.getDimensionPixelSize(R.dimen.bookshelf_tag_bar_margin_horizontal)
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                marginStart = hm
                marginEnd = hm
            }
        }
        recyclerView = io.legado.app.ui.widget.recycler.RecyclerViewAtPager2(ctx).apply {
            visibility = View.GONE
            layoutManager = androidx.recyclerview.widget.GridLayoutManager(ctx, 1)
        }
        flContent.addView(
            recyclerView,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        rssFragmentContainer = android.widget.FrameLayout(ctx).apply {
            id = R.id.rss_fragment_container
            visibility = View.GONE
        }
        flContent.addView(
            rssFragmentContainer,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        rssWebContainer = android.widget.FrameLayout(ctx).apply {
            visibility = View.GONE
        }
        flContent.addView(
            rssWebContainer,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        tvEmptyMsg = android.widget.TextView(ctx).apply {
            text = ctx.getString(R.string.rss_source_empty)
            gravity = android.view.Gravity.CENTER
            val padding = (24 * density).toInt()
            setPadding(padding, padding, padding, padding)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 14f
            visibility = View.GONE
        }
        flContent.addView(
            tvEmptyMsg,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
            )
        )
        pbRssLoading = android.widget.ProgressBar(ctx).apply {
            visibility = View.GONE
        }
        flContent.addView(
            pbRssLoading,
            android.widget.FrameLayout.LayoutParams(
                (28 * density).toInt(),
                (28 * density).toInt(),
                android.view.Gravity.CENTER
            )
        )
        content.addView(
            flContent,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        topBar = io.legado.app.ui.widget.MainTopBarView(ctx).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(topBar)
        column.addView(composeClassicHeader)
        column.addView(swipeRefreshLayout)
        return column
    }

    override val viewModel by viewModels<RssViewModel>()
    private val sortHostViewModel by viewModels<RssSortViewModel>()
    private val adapter by lazy {
        RssAdapter(requireContext(), this, this, viewLifecycleOwner.lifecycle)
    }

    private var groupsFlowJob: Job? = null
    private var rssFlowJob: Job? = null
    private val groups = linkedSetOf<String>()
    private var groupsMenu: SubMenu? = null
    private var rssWebView: WebView? = null
    private var selectedRssSource: RssSource? = null
    private val rssSources = mutableListOf<RssSource>()
    private val currentSorts = mutableListOf<Pair<String, String>>()
    private var selectedTagIndex = 0
    private var currentSearchKey: String? = null
    private var usingModernRss = false
    private var webSourceVersion = 0L
    private var lastRenderedWebSourceUrl: String? = null
    private var rssTopOverlaySpace = 0
    private var rssTopOverlayEnabled = false
    private var pendingRenderCurrentSort = false
    /** 顶栏设置变更时 +1，触发 Compose 顶栏（经典订阅的「订阅」标题行）重读 TopBarConfig */
    private var topBarRefreshTick by mutableStateOf(0)
    /** 经典订阅的搜索关键字（替换原来的 SearchView） */
    private var classicSearchQuery by mutableStateOf("")
    private var classicGroups by mutableStateOf(emptyList<String>())

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        initClassicHeaderCompose()
        applyWebContainerBottomPadding()
        initGroupData()
        applyRssMode()
    }

    private fun initClassicHeaderCompose() {
        composeClassicHeader.setViewCompositionStrategy(
            androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        composeClassicHeader.setContent {
            LegadoComposeTheme {
                val tick = topBarRefreshTick
                val context = LocalContext.current
                val config = androidx.compose.runtime.remember(tick) {
                    TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
                }
                DiscoverySearchHeader(
                    topBarConfig = config,
                    query = classicSearchQuery,
                    title = getString(R.string.rss),
                    hint = getString(R.string.rss),
                    onQueryChange = { query ->
                        classicSearchQuery = query
                        observeClassicRssSources(query)
                    },
                    showGroupButton = classicGroups.isNotEmpty(),
                    onGroupClick = { showClassicGroupDialog() },
                    onMoreClick = { showClassicRssMenu(composeClassicHeader) }
                )
            }
        }
    }

    private var classicMenuPopup: io.legado.app.ui.widget.ModernActionPopup.Handle? = null

    /** 经典订阅的「更多」菜单（原来在 TitleBar 的 toolbar 菜单里，TitleBar 去掉后挪到 Compose 顶栏） */
    private fun showClassicRssMenu(anchor: View) {
        val actions = listOf(
            io.legado.app.ui.widget.ModernActionPopup.Action(getString(R.string.history)) {
                showDialogFragment<ReadRecordDialog>()
            },
            io.legado.app.ui.widget.ModernActionPopup.Action(getString(R.string.favorite)) {
                startActivity<RssFavoritesActivity>()
            },
            io.legado.app.ui.widget.ModernActionPopup.Action(getString(R.string.rss_source_manage)) {
                startActivity<RssSourceActivity>()
            }
        )
        classicMenuPopup = io.legado.app.ui.widget.ModernActionPopup.show(anchor, actions, classicMenuPopup)
    }

    private fun showClassicGroupDialog() {
        val ctx = context ?: return
        val items = buildList<CharSequence> {
            add(getString(R.string.all))
            addAll(classicGroups)
        }
        ctx.selector(getString(R.string.group), items) { _, which ->
            val target = if (which <= 0) "" else classicGroups.getOrNull(which - 1).orEmpty()
            classicSearchQuery = if (target.isBlank()) "" else "group:$target"
            observeClassicRssSources(classicSearchQuery)
        }
    }

    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<Boolean>(EventBus.TOP_BAR_CHANGED) {
            topBarRefreshTick++
        }
    }

    override fun onResume() {
        super.onResume()
        if (usingModernRss != AppConfig.modernRssPage) {
            applyRssMode()
        }
        if (pendingRenderCurrentSort && usingModernRss) {
            rootView.post {
                if (pendingRenderCurrentSort) {
                    renderCurrentSort()
                }
            }
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu) {
        menuInflater.inflate(R.menu.main_rss, menu)
        groupsMenu = menu.findItem(R.id.menu_group)?.subMenu
        menu.findItem(R.id.menu_rss_star)?.isVisible = !usingModernRss
        menu.findItem(R.id.menu_rss_config)?.isVisible = !usingModernRss
        upGroupsMenu()
    }

    override fun onCompatOptionsItemSelected(item: MenuItem) {
        super.onCompatOptionsItemSelected(item)
        when (item.itemId) {
            R.id.menu_read_record -> showDialogFragment<ReadRecordDialog>()
            R.id.menu_rss_config -> startActivity<RssSourceActivity>()
            R.id.menu_rss_star -> startActivity<RssFavoritesActivity>()
            else -> if (!usingModernRss && item.groupId == R.id.menu_group_text) {
                classicSearchQuery = "group:${item.title}"
                observeClassicRssSources(classicSearchQuery)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        WebViewPool.scheduleDestroyScope(WebViewPool.Scope.RSS)
    }

    override fun onDestroyView() {
        groupsFlowJob?.cancel()
        groupsFlowJob = null
        rssFlowJob?.cancel()
        rssFlowJob = null
        pendingRenderCurrentSort = false
        rssWebView?.let { webView ->
            rssWebContainer.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        rssWebView = null
        WebViewPool.destroyScope(WebViewPool.Scope.RSS)
        super.onDestroyView()
    }

    private fun applyRssMode() {
        usingModernRss = AppConfig.modernRssPage
        composeClassicHeader.isGone = usingModernRss
        topBar.isVisible = usingModernRss
        topBar.showTags(false)
        rssFragmentContainer.isGone = true
        rssWebContainer.isGone = true
        recyclerView.isGone = usingModernRss
        pbRssLoading.gone()
        tvEmptyMsg.gone()
        if (usingModernRss) {
            initModernRssView()
            observeRssSources()
        } else {
            initClassicRecycler()
            observeClassicRssSources()
        }
        activity?.invalidateOptionsMenu()
    }

    private fun upGroupsMenu() = groupsMenu?.transaction { subMenu ->
        subMenu.removeGroup(R.id.menu_group_text)
        groups.forEach {
            subMenu.add(R.id.menu_group_text, Menu.NONE, Menu.NONE, it)
        }
    }

    private fun initClassicRecycler() {
        recyclerView.setEdgeEffectColor(primaryColor)
        recyclerView.clipToPadding = false
        recyclerView.applyMainBottomBarPadding(withInitialPadding = true)
        if (recyclerView.adapter !== adapter) {
            recyclerView.adapter = adapter
        }
        swipeRefreshLayout.setColorSchemeColors(accentColor)
        swipeRefreshLayout.setProgressViewOffset(true, (-28).dpToPx(), 56.dpToPx())
        swipeRefreshLayout.setOnRefreshListener {
            observeClassicRssSources(classicSearchQuery)
        }
        swipeRefreshLayout.setOnChildScrollUpCallback { _, _ ->
            currentRssScrollTarget()?.canScrollVertically(-1) == true
        }
    }

    private fun initModernRssView() {
        topBar.setMode(io.legado.app.ui.widget.MainTopBarView.Mode.RSS)
        topBar.titleText.applyUiTitleTypeface(requireContext())
        topBar.applyStatusBarPadding(withInitialPadding = true)
        topBar.doOnLayout {
            updateModernRssTopBarOverlay()
        }
        swipeRefreshLayout.setColorSchemeColors(accentColor)
        updateModernRssTopBarOverlay()
        swipeRefreshLayout.setOnChildScrollUpCallback { _, _ ->
            currentRssScrollTarget()?.canScrollVertically(-1) == true
        }
        val updateSourceNameWidth = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateRssSourceNameWidth()
        }
        topBar.addOnLayoutChangeListener(updateSourceNameWidth)
        topBar.post(::updateRssSourceNameWidth)
        swipeRefreshLayout.setOnRefreshListener {
            refreshCurrentRssContent()
        }
        topBar.titleSelect.setOnClickListener {
            showSourceSelector()
        }
        topBar.primaryBar.setOnTagClickListener { index ->
            val source = rssSources.getOrNull(index) ?: return@setOnTagClickListener
            if (source.canRenderInModernPage()) {
                selectSource(source, reload = true)
            } else {
                openRssLegacy(source)
            }
        }
        topBar.searchEntry.setOnClickListener {
            openRssSearch()
        }
        topBar.loginButton.setOnClickListener {
            selectedRssSource?.let(::openRssLogin)
        }
        topBar.starButton.setOnClickListener {
            startActivity<RssFavoritesActivity>()
        }
        topBar.refreshButton.setOnClickListener {
            refreshCurrentRssContent(forceWebRefresh = true)
        }
        topBar.searchButton.setOnClickListener {
            openRssSearch()
        }
        topBar.tagsBar.setOnTagClickListener { index ->
            val targetIndex = validRssSortIndex(index) ?: return@setOnTagClickListener
            if (targetIndex == selectedTagIndex) return@setOnTagClickListener
            selectedTagIndex = targetIndex
            topBar.tagsBar.setSelectedIndex(targetIndex)
            renderCurrentSort()
        }
        topBar.setOnHeightChangedListener {
            updateModernRssTopBarOverlay()
        }
    }

    private fun updateModernRssTopBarOverlay() {
        if (!usingModernRss || view == null) return
        val topSpace = topBar.height
        val overlay = topBar.isOverlayMode()
        rssTopOverlaySpace = topSpace
        rssTopOverlayEnabled = overlay
        recyclerView.clipToPadding = true
        recyclerView.setPadding(
            recyclerView.paddingLeft,
            topSpace,
            recyclerView.paddingRight,
            recyclerView.paddingBottom
        )
        rssWebView?.let { webView ->
            applyModernRssWebViewTopSpace(webView)
        }
        (childFragmentManager.findFragmentById(R.id.rss_fragment_container) as? RssArticlesFragment)
            ?.setTopOverlaySpace(topSpace, overlay)
        swipeRefreshLayout.setProgressViewOffset(
            true,
            (topSpace - 28.dpToPx()).coerceAtLeast(0),
            topSpace + 56.dpToPx()
        )
        topBar.bringToFront()
    }

    private fun scheduleModernRssTopBarOverlayUpdate() {
        if (!usingModernRss || view == null) return
        topBar.post {
            updateModernRssTopBarOverlay()
        }
    }

    private fun updateRssSourceNameWidth() {
        val rowWidth = topBar.width
        if (rowWidth <= 0) return
        val actionsWidth = listOf(
            topBar.searchButton,
            topBar.starButton,
            topBar.refreshButton,
            topBar.loginButton
        ).filter { it.isVisible }.sumOf { it.measuredWidth.takeIf { width -> width > 0 } ?: it.layoutParams.width }
        val spacing = 36.dpToPx()
        val maxWidth = (rowWidth - actionsWidth - spacing).coerceIn(96.dpToPx(), 190.dpToPx())
        topBar.titleText.maxWidth = maxWidth
    }

    private fun currentRssScrollTarget(): View? {
        return when {
            usingModernRss && rssWebContainer.isVisible -> rssWebView
            usingModernRss && rssFragmentContainer.isVisible ->
                childFragmentManager.findFragmentById(R.id.rss_fragment_container)
                    ?.view
                    ?.findViewById<View>(R.id.recycler_view)
            else -> recyclerView
        }
    }

    private fun initGroupData() {
        groupsFlowJob?.cancel()
        groupsFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            appDb.rssSourceDao.flowEnabledGroups().catch {
                AppLog.put("订阅页面获取分组数据失败\n${it.localizedMessage}", it)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).conflate().collect {
                groups.clear()
                groups.addAll(it)
                classicGroups = it.toList()
                upGroupsMenu()
            }
        }
    }

    private fun observeClassicRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") -> appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))
                else -> appDb.rssSourceDao.flowEnabled(searchKey)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).catch {
                AppLog.put("订阅页面更新数据出错\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                val currentItems = adapter.getItems()
                if (currentItems.size != it.size || currentItems.zip(it).any { (current, next) ->
                        current.sourceUrl != next.sourceUrl ||
                            current.sourceName != next.sourceName ||
                            current.sourceIcon != next.sourceIcon
                    }) {
                    adapter.setItems(it)
                }
                swipeRefreshLayout.isRefreshing = false
                tvEmptyMsg.visibility = if (it.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun observeRssSources(searchKey: String? = currentSearchKey) {
        currentSearchKey = searchKey
        rssFlowJob?.cancel()
        rssFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            when {
                searchKey.isNullOrEmpty() -> appDb.rssSourceDao.flowEnabled()
                searchKey.startsWith("group:") -> appDb.rssSourceDao.flowEnabledByGroup(searchKey.substringAfter("group:"))
                else -> appDb.rssSourceDao.flowEnabled(searchKey)
            }.flowWithLifecycleAndDatabaseChange(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.RSS_SOURCE_TABLE_NAME
            ).catch {
                AppLog.put("订阅页面更新数据出错\n${it.localizedMessage}", it)
            }.flowOn(IO).collect { sources ->
                swipeRefreshLayout.isRefreshing = false
                rssSources.clear()
                rssSources.addAll(sources)
                renderRssSourceSelector()
                val keep = selectedRssSource?.sourceUrl?.let { key ->
                    sources.firstOrNull { it.sourceUrl == key && it.canRenderInModernPage() }
                }
                val remembered = if (keep == null && searchKey.isNullOrEmpty()) {
                    AppConfig.modernRssSourceUrl?.let { key ->
                        sources.firstOrNull { it.sourceUrl == key && it.canRenderInModernPage() }
                    }
                } else {
                    null
                }
                when {
                    keep != null -> selectSource(keep, reload = false)
                    remembered != null -> selectSource(remembered, reload = true)
                    sources.any { it.canRenderInModernPage() } ->
                        selectSource(sources.first { it.canRenderInModernPage() }, reload = true)
                    else -> renderEmptyState()
                }
            }
        }
    }

    private fun selectSource(source: RssSource, reload: Boolean) {
        val changed = selectedRssSource?.sourceUrl != source.sourceUrl
        selectedRssSource = source
        AppConfig.modernRssSourceUrl = source.sourceUrl
        val hasSearch = !source.searchUrl.isNullOrBlank()
        topBar.setSearchEntryVisible(hasSearch)
        topBar.setTitle(if (topBar.isRegularStyle() && hasSearch) getString(R.string.rss) else source.sourceName)
        topBar.setSearchHint(source.sourceName)
        topBar.loginButton.isVisible = !source.loginUrl.isNullOrBlank()
        topBar.searchButton.isVisible = hasSearch && !topBar.isRegularStyle()
        topBar.searchEntry.isEnabled = hasSearch
        topBar.searchEntry.alpha = if (hasSearch) 1f else 0.58f
        topBar.refreshButton.isVisible = source.ruleArticles.isNullOrBlank()
        renderRssSourceSelector()
        topBar.post(::updateRssSourceNameWidth)
        scheduleModernRssTopBarOverlayUpdate()
        if (changed) {
            selectedTagIndex = 0
        }
        if (changed || reload) {
            viewLifecycleOwner.lifecycleScope.launch {
                presentSource(source)
            }
        }
    }

    private suspend fun presentSource(source: RssSource) {
        if (swipeRefreshLayout.isRefreshing) {
            pbRssLoading.gone()
        } else {
            pbRssLoading.visible()
        }
        if (!source.canRenderInModernPage()) {
            pbRssLoading.gone()
            renderEmptyState()
            return
        }
        tvEmptyMsg.gone()
        sortHostViewModel.url = source.sourceUrl
        sortHostViewModel.rssSource = source
        sortHostViewModel.sourceName = source.sourceName
        sortHostViewModel.searchKey = null

        if (source.ruleArticles.isNullOrBlank()) {
            currentSorts.clear()
            topBar.showTags(false)
            scheduleModernRssTopBarOverlayUpdate()
            renderWebSource(source)
            return
        }

        val sorts = kotlin.runCatching { source.sortUrls() }
            .getOrElse {
                AppLog.put("订阅页面加载分类失败\n${it.localizedMessage}", it)
                listOf(Pair("", source.sourceUrl))
            }.ifEmpty {
                listOf(Pair("", source.sourceUrl))
            }
        currentSorts.clear()
        currentSorts.addAll(sorts.filter { it.first.isNotBlank() }.ifEmpty { sorts })
        selectedTagIndex = validRssSortIndex(selectedTagIndex) ?: currentSorts.indexOfFirst { it.second.isNotBlank() }
            .takeIf { it >= 0 }
            ?: 0
        val visibleTags = currentSorts.filter { it.first.isNotBlank() }
        if (visibleTags.size > 1 || (currentSorts.size == 1 && currentSorts.first().first.isNotBlank())) {
            topBar.showTags(true)
            topBar.tagsBar.submitItems(
                currentSorts.map {
                    io.legado.app.ui.widget.RoundedTagBarView.Item(
                        it.first,
                        if (it.second.isBlank()) 0.55f else 1f
                    )
                },
                selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
            )
        } else {
            topBar.showTags(false)
        }
        scheduleModernRssTopBarOverlayUpdate()
        renderCurrentSort()
    }

    private fun renderCurrentSort() {
        val source = selectedRssSource ?: return
        if (currentSorts.isEmpty()) {
            pbRssLoading.gone()
            renderEmptyState()
            return
        }
        if (!canCommitRssChildFragment()) {
            pendingRenderCurrentSort = true
            return
        }
        pendingRenderCurrentSort = false
        swipeRefreshLayout.isEnabled = true
        selectedTagIndex = selectedTagIndex.coerceIn(0, currentSorts.lastIndex)
        selectedTagIndex = validRssSortIndex(selectedTagIndex) ?: return
        topBar.tagsBar.setSelectedIndex(selectedTagIndex, smooth = false)
        val sort = currentSorts[selectedTagIndex]
        recyclerView.gone()
        rssWebContainer.gone()
        rssFragmentContainer.visible()
        pbRssLoading.gone()
        childFragmentManager.commit {
            replace(
                R.id.rss_fragment_container,
                RssArticlesFragment(sort.first, sort.second, null),
                "rss_articles_${source.sourceUrl}_${selectedTagIndex}"
            )
            runOnCommit {
                (childFragmentManager.findFragmentById(R.id.rss_fragment_container) as? RssArticlesFragment)
                    ?.setTopOverlaySpace(rssTopOverlaySpace, rssTopOverlayEnabled)
                rootView.post {
                    updateModernRssTopBarOverlay()
                }
            }
        }
    }

    private fun canCommitRssChildFragment(): Boolean {
        return isAdded &&
                view != null &&
                !childFragmentManager.isStateSaved &&
                viewLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun renderWebSource(source: RssSource) {
        if (!source.canRenderInModernPage()) {
            renderEmptyState()
            return
        }
        webSourceVersion += 1
        val currentVersion = webSourceVersion
        swipeRefreshLayout.isRefreshing = false
        swipeRefreshLayout.isEnabled = false
        recyclerView.gone()
        rssFragmentContainer.gone()
        rssWebContainer.visible()
        val webView = rssWebView ?: WebView(requireContext()).also { created ->
            created.layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
            created.overScrollMode = View.OVER_SCROLL_NEVER
            created.settings.javaScriptEnabled = true
            created.settings.domStorageEnabled = true
            created.settings.cacheMode = WebSettings.LOAD_DEFAULT
            created.settings.loadsImagesAutomatically = true
            created.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            created.webViewClient = WebViewClient()
            created.webChromeClient = WebChromeClient()
            rssWebContainer.addView(created)
            rssWebView = created
        }
        applyModernRssWebViewTopSpace(webView)
        webView.settings.javaScriptEnabled = source.enableJs
        webView.settings.loadWithOverviewMode = true
        webView.settings.useWideViewPort = true
        webView.stopLoading()
        if (lastRenderedWebSourceUrl != source.sourceUrl) {
            webView.clearHistory()
            webView.loadUrl("about:blank")
        }
        viewModel.launchRssWithHtml(source, {
            if (currentVersion != webSourceVersion || selectedRssSource?.sourceUrl != source.sourceUrl) {
                return@launchRssWithHtml
            }
            pbRssLoading.gone()
            swipeRefreshLayout.isRefreshing = false
            lastRenderedWebSourceUrl = source.sourceUrl
            webView.loadUrl(source.sourceUrl)
        }) { html ->
            if (currentVersion != webSourceVersion || selectedRssSource?.sourceUrl != source.sourceUrl) {
                return@launchRssWithHtml
            }
            pbRssLoading.gone()
            swipeRefreshLayout.isRefreshing = false
            lastRenderedWebSourceUrl = source.sourceUrl
            webView.loadDataWithBaseURL(
                source.sourceUrl,
                html,
                "text/html",
                "utf-8",
                source.sourceUrl
            )
        }
    }

    private fun refreshCurrentRssContent(forceWebRefresh: Boolean = false) {
        if (!usingModernRss) {
            observeClassicRssSources(classicSearchQuery)
            return
        }
        selectedRssSource?.let { source ->
            if (source.ruleArticles.isNullOrBlank()) {
                if (forceWebRefresh) {
                    lastRenderedWebSourceUrl = null
                }
                renderWebSource(source)
            } else {
                val articlesFragment = childFragmentManager.findFragmentById(
                    R.id.rss_fragment_container
                ) as? RssArticlesFragment
                if (rssFragmentContainer.isVisible && articlesFragment != null) {
                    articlesFragment.refreshFromParent {
                        if (view != null) {
                            swipeRefreshLayout.isRefreshing = false
                        }
                    }
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        presentSource(source)
                        swipeRefreshLayout.isRefreshing = false
                    }
                }
            }
        } ?: run {
            swipeRefreshLayout.isRefreshing = false
        }
    }

    private fun renderEmptyState() {
        selectedRssSource = null
        currentSorts.clear()
        topBar.setTitle(getString(R.string.rss))
        topBar.setSearchHint(getString(R.string.rss_search_hint))
        topBar.setSearchEntryVisible(false)
        renderRssSourceSelector()
        topBar.loginButton.gone()
        topBar.searchButton.gone()
        topBar.refreshButton.gone()
        swipeRefreshLayout.isEnabled = true
        topBar.showTags(false)
        recyclerView.gone()
        rssFragmentContainer.gone()
        rssWebContainer.gone()
        pbRssLoading.gone()
        tvEmptyMsg.visible()
    }

    private fun applyWebContainerBottomPadding() {
        val initialPadding = rssWebContainer.paddingBottom
        val webBottomSpace =
            resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding) +
                resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height) +
                5.dpToPx()
        rssWebContainer.setOnApplyWindowInsetsListenerCompat { view, windowInsets ->
            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                initialPadding + windowInsets.navigationBarHeight + webBottomSpace
            )
            windowInsets
        }
    }

    private fun showSourceSelector() {
        if (rssSources.isEmpty()) return
        SourceSelectDialog.show(
            context = requireContext(),
            title = getString(R.string.rss),
            items = rssSources,
            selectedKey = selectedRssSource?.sourceUrl,
            displayName = { it.getDisplayNameGroup() },
            searchTexts = {
                listOfNotNull(it.sourceName, it.sourceUrl, it.sourceGroup)
            },
            itemKey = { it.sourceUrl }
        ) {
            if (it.canRenderInModernPage()) {
                selectSource(it, reload = true)
            } else {
                openRssLegacy(it)
            }
        }
    }

    private fun applyModernRssWebViewTopSpace(webView: WebView) {
        webView.clipToPadding = true
        webView.setPadding(
            webView.paddingLeft,
            rssTopOverlaySpace,
            webView.paddingRight,
            webView.paddingBottom
        )
    }

    private fun validRssSortIndex(index: Int): Int? {
        if (index !in currentSorts.indices) return null
        if (currentSorts[index].second.isNotBlank()) return index
        for (next in index + 1 until currentSorts.size) {
            if (currentSorts[next].second.isNotBlank()) return next
        }
        for (previous in index - 1 downTo 0) {
            if (currentSorts[previous].second.isNotBlank()) return previous
        }
        return null
    }

    private fun renderRssSourceSelector() {
        topBar.setPrimaryItems(
            rssSources.map { RoundedTagBarView.Item(it.sourceName) },
            rssSources.indexOfFirst { it.sourceUrl == selectedRssSource?.sourceUrl }
        )
    }

    private fun openRssSearch() {
        val source = selectedRssSource ?: return
        if (source.searchUrl.isNullOrBlank()) return
        RssSearchActivity.start(requireContext(), source.sourceUrl)
    }

    private fun openRssLogin(rssSource: RssSource) {
        startActivity<SourceLoginActivity> {
            putExtra("type", "rssSource")
            putExtra("key", rssSource.sourceUrl)
        }
    }

    override fun openRss(rssSource: RssSource) {
        openRssLegacy(rssSource)
    }

    private fun openRssLegacy(rssSource: RssSource) {
        if (rssSource.singleUrl) {
            viewModel.getSingleUrl(rssSource) { url ->
                if (url.startsWith("http", true)) {
                    ReadRssActivity.start(
                        requireContext(),
                        true,
                        rssSource.sourceUrl,
                        rssSource.sourceName,
                        url
                    )
                } else {
                    context?.openUrl(url)
                }
            }
        } else {
            viewModel.launchRssWithHtml(rssSource, {
                startActivity<io.legado.app.ui.rss.article.RssSortActivity> {
                    putExtra("sourceUrl", rssSource.sourceUrl)
                }
            }) { html ->
                ReadRssActivity.start(
                    requireContext(),
                    true,
                    rssSource.sourceUrl,
                    rssSource.sourceName,
                    startHtml = html
                )
            }
        }
    }

    private fun RssSource.canRenderInModernPage(): Boolean {
        return !singleUrl
    }

    override fun toTop(rssSource: RssSource) {
        viewModel.topSource(rssSource)
    }

    override fun login(rssSource: RssSource) {
        openRssLogin(rssSource)
    }

    override fun edit(rssSource: RssSource) {
        startActivity<RssSourceEditActivity> {
            putExtra("sourceUrl", rssSource.sourceUrl)
        }
    }

    override fun del(rssSource: RssSource) {
        alert(R.string.draw) {
            setMessage(getString(R.string.sure_del) + "\n" + rssSource.sourceName)
            noButton()
            yesButton {
                viewModel.del(rssSource)
            }
        }
    }

    override fun disable(rssSource: RssSource) {
        viewModel.disable(rssSource)
    }

    fun gotoTop() {
        val target = when {
            rssWebContainer.isVisible -> rssWebView
            else -> childFragmentManager.findFragmentById(R.id.rss_fragment_container)?.view?.findViewById<View>(R.id.recycler_view)
        }
        when (target) {
            is WebView -> target.scrollTo(0, 0)
            is androidx.recyclerview.widget.RecyclerView -> target.scrollToPosition(0)
        }
    }
}
