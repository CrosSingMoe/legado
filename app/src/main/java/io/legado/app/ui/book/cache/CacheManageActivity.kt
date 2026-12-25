package io.legado.app.ui.book.cache

import android.os.Bundle
import android.graphics.Color
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.R as AppCompatR
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.AppCloudStorage
import io.legado.app.lib.cloud.CloudStorageType
import io.legado.app.lib.cloud.S3ContainerScope
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.utils.gone
import io.legado.app.utils.cnCompare
import io.legado.app.utils.applyTint
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

class CacheManageActivity :
    VMBaseActivity<ComposeRootBinding, CacheManageViewModel>(),
    CacheManageAdapter.Callback,
    CacheChapterDialog.Callback {

    companion object {
        const val EXTRA_INITIAL_SEARCH_KEY = "initialSearchKey"
    }

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<CacheManageViewModel>()
    private val recyclerView by lazy {
        androidx.recyclerview.widget.RecyclerView(this)
    }
    private var modeState by mutableStateOf(CacheManageMode.BOOK)
    private var tabSelectedState by mutableStateOf(CacheManageMode.BOOK)
    private var summaryState by mutableStateOf("")
    private var loadingState by mutableStateOf(false)
    private var emptyState by mutableStateOf<String?>(null)
    private var searchVisible by mutableStateOf(false)
    private var searchQueryState by mutableStateOf("")
    private var sortLabelState by mutableStateOf("")
    private var cloudLabelState by mutableStateOf("")
    private var cloudVisible by mutableStateOf(false)

    private val adapter by lazy { CacheManageAdapter(this, this) }
    private var audioTaskReloadJob: Job? = null
    private var lastMissingTaskReloadAt = 0L
    private val handledTerminalTaskReloads = hashSetOf<String>()
    private var cloudContainerId: String? = null
    private var containerMenuItem: MenuItem? = null
    private var sortMenuItem: MenuItem? = null
    private var searchMenuItem: MenuItem? = null
    private var rawItems: List<CacheBookItem> = emptyList()
    private var searchKey: String = ""
    private var sortMode: CacheManageSortMode = CacheManageSortMode.RECENT

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initView()
        observeData()
        observeTasks()
        val initialSearchKey = intent.getStringExtra(EXTRA_INITIAL_SEARCH_KEY).orEmpty().trim()
        if (initialSearchKey.isNotBlank()) {
            searchKey = initialSearchKey
        }
        viewModel.load(CacheManageMode.BOOK)
    }

    override fun onResume() {
        super.onResume()
        invalidateOptionsMenu()
    }

    private fun initView() {
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
        (recyclerView.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        sortLabelState = getString(R.string.cache_manage_sort_current, getString(sortMode.titleRes))
        initComposeContent()
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    if (searchVisible) {
                        OutlinedTextField(
                            value = searchQueryState,
                            onValueChange = {
                                searchQueryState = it
                                updateSearchKey(it)
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = getString(R.string.cache_manage_search_book),
                                    color = settings.secondaryText
                                )
                            },
                            shape = RoundedCornerShape(settings.panelRadiusPx),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = settings.primaryText,
                                unfocusedTextColor = settings.primaryText,
                                focusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                                unfocusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                                cursorColor = settings.accent,
                                focusedBorderColor = settings.accent,
                                unfocusedBorderColor = settings.divider
                            )
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.cache_manage_title),
                            modifier = Modifier.weight(1f),
                            color = settings.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        if (searchVisible) {
                            searchVisible = false
                            searchQueryState = ""
                            updateSearchKey("")
                        } else {
                            searchVisible = true
                        }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = getString(R.string.cache_manage_search_book),
                            tint = settings.primaryText
                        )
                    }
                    IconButton(onClick = {
                        sortLabelState = getString(R.string.cache_manage_sort_current, getString(sortMode.titleRes))
                        showSortSelector()
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_baseline_sort_24),
                            contentDescription = sortLabelState,
                            tint = settings.primaryText
                        )
                    }
                    if (cloudVisible) {
                        IconButton(onClick = { showContainerSelector() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_outline_cloud_24),
                                contentDescription = cloudLabelState,
                                tint = settings.primaryText
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(androidx.compose.ui.graphics.Color(settings.row), RoundedCornerShape(settings.panelRadiusPx))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeTab(
                        text = stringResource(R.string.cache_manage_books),
                        selected = tabSelectedState == CacheManageMode.BOOK,
                        accent = settings.accent,
                        primary = settings.primaryText,
                        modifier = Modifier.weight(1f)
                    ) { switchMode(CacheManageMode.BOOK) }
                    ModeTab(
                        text = stringResource(R.string.cache_manage_audio),
                        selected = tabSelectedState == CacheManageMode.AUDIO,
                        accent = settings.accent,
                        primary = settings.primaryText,
                        modifier = Modifier.weight(1f)
                    ) { switchMode(CacheManageMode.AUDIO) }
                    ModeTab(
                        text = stringResource(R.string.cache_manage_manga),
                        selected = tabSelectedState == CacheManageMode.MANGA,
                        accent = settings.accent,
                        primary = settings.primaryText,
                        modifier = Modifier.weight(1f)
                    ) { switchMode(CacheManageMode.MANGA) }
                }
                if (summaryState.isNotBlank()) {
                    Text(
                        text = summaryState,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                        color = settings.secondaryText,
                        fontSize = 13.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { recyclerView }
                    )
                    if (loadingState) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(36.dp),
                            color = settings.accent
                        )
                    }
                    val empty = emptyState
                    if (!loadingState && empty != null) {
                        Text(
                            text = empty,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            color = settings.secondaryText,
                            fontSize = 14.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.cache_manage_upload_all),
                        palette = palette.miuix,
                        onClick = { uploadAll() },
                        modifier = Modifier.weight(1f)
                    )
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.cache_manage_delete_all),
                        palette = palette.miuix,
                        onClick = { deleteAll() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        searchMenuItem = menu.add(0, MENU_SEARCH, 0, R.string.cache_manage_search_book).apply {
            setIcon(R.drawable.ic_search)
            actionView = SearchView(this@CacheManageActivity).also(::setupSearchView)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW)
            setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
                override fun onMenuItemActionExpand(item: MenuItem): Boolean = true

                override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                    updateSearchKey("")
                    return true
                }
            })
        }
        sortMenuItem = menu.add(0, MENU_SORT, 1, R.string.cache_manage_sort_title).apply {
            setIcon(R.drawable.ic_baseline_sort_24)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        containerMenuItem = menu.add(0, MENU_CONTAINER, 2, R.string.s3_bucket).apply {
            setIcon(R.drawable.ic_outline_cloud_24)
            setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        updateSortButton()
        updateContainerMenu()
        return true
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == MENU_SORT) {
            showSortSelector()
            return true
        }
        if (item.itemId == MENU_CONTAINER) {
            showContainerSelector()
            return true
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun setupSearchView(view: SearchView) {
        view.applyTint(primaryTextColor)
        view.queryHint = getString(R.string.cache_manage_search_book)
        view.isSubmitButtonEnabled = false
        view.maxWidth = Int.MAX_VALUE
        hideSearchActionButtons(view)
        view.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                updateSearchKey(query.orEmpty())
                view.clearFocus()
                view.post { hideSearchActionButtons(view) }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                updateSearchKey(newText.orEmpty())
                view.post { hideSearchActionButtons(view) }
                return true
            }
        })
    }

    private fun hideSearchActionButtons(view: SearchView) {
        view.findViewById<View?>(AppCompatR.id.search_close_btn)?.gone()
        view.findViewById<View?>(AppCompatR.id.search_go_btn)?.gone()
        view.findViewById<View?>(AppCompatR.id.search_voice_btn)?.gone()
    }

    private fun updateContainerMenu() {

        val containers = AppCloudStorage.listContainers().filter { it.enabled }

        if (AppCloudStorage.type != CloudStorageType.S3) {

            cloudContainerId = containers.firstOrNull()?.id

            cloudVisible = false

            return

        }

        cloudContainerId = AppCloudStorage.selectedContainer(S3ContainerScope.CACHE)?.id

            ?: containers.firstOrNull()?.id

        cloudVisible = true

        cloudLabelState = containers.firstOrNull { it.id == cloudContainerId }

            ?.let(AppCloudStorage::containerDisplayLabel)

            ?: getString(R.string.s3_bucket)

    }

    private fun showContainerSelector() {
        lifecycleScope.launch {
            val containers = withContext(Dispatchers.IO) {
                AppCloudStorage.listContainers().filter { it.enabled }
            }
            if (containers.isEmpty()) {
                toastOnUi(R.string.cloud_storage_config_required)
                return@launch
            }
            val selected = cloudContainerId ?: AppCloudStorage.selectedContainer(S3ContainerScope.CACHE)?.id
            selector(getString(R.string.s3_bucket), containers.map(AppCloudStorage::containerDisplayLabel)) { _, index ->
                val container = containers.getOrNull(index) ?: return@selector
                if (container.id == selected) return@selector
                AppCloudStorage.selectContainer(S3ContainerScope.CACHE, container.id)
                cloudContainerId = container.id
                updateContainerMenu()
                viewModel.clearDisplay()
                viewModel.load()
            }
        }
    }

    private fun observeData() {
        viewModel.itemsLiveData.observe(this) { items ->
            rawItems = items
            applyFilters()
        }
        viewModel.summaryLiveData.observe(this) { summary ->
            summaryState = getString(
                R.string.cache_manage_summary_state,
                summary.bookCount,
                summary.cachedChapterCount
            )
        }
        viewModel.loadingLiveData.observe(this) { loading ->
            loadingState = loading
        }
    }

    private fun updateSearchKey(key: String) {
        val value = key.trim()
        if (searchKey == value) return
        searchKey = value
        applyFilters()
    }

    private fun showSortSelector() {
        val modes = CacheManageSortMode.entries
        selector(getString(R.string.cache_manage_sort_title), modes.map { getString(it.titleRes) }) { _, index ->
            val mode = modes.getOrNull(index) ?: return@selector
            if (sortMode == mode) return@selector
            sortMode = mode
            updateSortButton()
            applyFilters()
        }
    }

    private fun updateSortButton() {
        sortLabelState =
            getString(R.string.cache_manage_sort_current, getString(sortMode.titleRes))
    }

    private fun applyFilters() {
        val items = rawItems
            .asSequence()
            .filter { it.matchesSearch(searchKey) }
            .sortedWith(sortMode.comparator())
            .toList()
        adapter.setItems(items)
        emptyState = if (items.isEmpty()) {
            getString(R.string.cache_manage_empty, getString(viewModel.mode.titleRes))
        } else {
            null
        }
    }

    private fun observeTasks() {
        lifecycleScope.launch {
            AudioCacheTaskManager.states.collectLatest { states ->
                adapter.updateTaskStates(states)
                if (viewModel.mode == CacheManageMode.AUDIO) {
                    reloadAudioItemsWhenNeeded(states)
                }
            }
        }
        lifecycleScope.launch {
            WebDavTaskManager.states.collectLatest { states ->
                adapter.updateWebDavTaskStates(states)
                reloadItemsWhenWebDavTaskFinished(states)
            }
        }
    }

    private fun reloadItemsWhenWebDavTaskFinished(states: Map<String, WebDavTaskState>) {
        states.values
            .filter { !it.active && it.status.isTerminalForListRefresh() }
            .forEach { state ->
                val key = "webdav:${state.key}:${state.type}:${state.status}"
                if (handledTerminalTaskReloads.add(key)) {
                    viewModel.load()
                }
            }
    }
    private fun reloadAudioItemsWhenNeeded(states: Map<String, AudioCacheTaskState>) {
        val stateValues = states.values
        val activeTaskBookUrls = stateValues
            .asSequence()
            .filter { it.active }
            .mapTo(hashSetOf<String>()) { it.bookUrl }
        if (activeTaskBookUrls.isNotEmpty()) {
            val visibleBookUrls = hashSetOf<String>()
            adapter.getItems().forEach { item ->
                if (item.sourceVariants.isEmpty()) {
                    visibleBookUrls.add(item.book.bookUrl)
                } else {
                    item.sourceVariants.forEach { visibleBookUrls.add(it.book.bookUrl) }
                }
            }
            val missingActiveTasks = activeTaskBookUrls - visibleBookUrls
            if (missingActiveTasks.isNotEmpty()) {
                val now = System.currentTimeMillis()
                if (now - lastMissingTaskReloadAt > MISSING_TASK_RELOAD_INTERVAL_MS && !viewModel.isLoading()) {
                    lastMissingTaskReloadAt = now
                    scheduleAudioTaskReload(MISSING_TASK_RELOAD_DELAY_MS)
                }
            }
        }
        stateValues
            .filter { !it.active && it.status.isTerminalForListRefresh() }
            .forEach { state ->
                val key = "${state.bookUrl}:${state.status}:${state.completedChapters}:${state.totalChapters}"
                if (handledTerminalTaskReloads.add(key)) {
                    scheduleAudioTaskReload(TERMINAL_TASK_RELOAD_DELAY_MS)
                }
            }
    }

    private fun scheduleAudioTaskReload(delayMs: Long) {
        if (audioTaskReloadJob?.isActive == true) return
        audioTaskReloadJob = lifecycleScope.launch {
            delay(delayMs)
            if (viewModel.mode == CacheManageMode.AUDIO && !viewModel.isLoading()) {
                viewModel.load(CacheManageMode.AUDIO)
            }
        }
    }

    private fun switchMode(mode: CacheManageMode) {
        if (viewModel.mode == mode) return
        updateTabs(mode)
        rawItems = emptyList()
        applyFilters()
        viewModel.load(mode)
    }

    private fun updateTabs(mode: CacheManageMode) {
        tabSelectedState = mode
        modeState = mode
    }

    override fun openChapters(item: CacheBookItem) {
        if (item.localCachedCount <= 0) {
            toastOnUi(R.string.cache_manage_download_first)
            return
        }
        showDialogFragment(CacheChapterDialog.newInstance(item.book))
    }

    override fun upload(item: CacheBookItem) {
        selectSyncStrategy(R.string.cache_manage_upload_strategy_title) { strategy ->
            val queued = WebDavTaskManager.enqueueCacheUpload(item) {
                viewModel.uploadCacheItem(item, strategy)
            }
            toastOnUi(if (queued) R.string.cache_manage_upload_queued else R.string.cache_manage_webdav_task_duplicate)
        }
    }

    override fun download(item: CacheBookItem) {
        selectSyncStrategy(R.string.cache_manage_download_strategy_title) { strategy ->
            val queued = WebDavTaskManager.enqueueCacheDownload(item) {
                viewModel.downloadRemoteCache(item, strategy)
            }
            toastOnUi(if (queued) R.string.cache_manage_download_queued else R.string.cache_manage_webdav_task_duplicate)
        }
    }

    override fun selectSyncAction(item: CacheBookItem) {
        val actions = listOf(
            R.string.cache_manage_upload to { upload(item) },
            R.string.action_download to { download(item) }
        )
        selector(getString(R.string.cache_manage_sync_action), actions.map { getString(it.first) }) { _, index ->
            actions.getOrNull(index)?.second?.invoke()
        }
    }

    override fun restoreToBookshelf(item: CacheBookItem) {
        lifecycleScope.launch {
            kotlin.runCatching {
                viewModel.restoreCacheToBookshelf(item)
            }.onSuccess { success ->
                if (success) {
                    toastOnUi(
                        if (item.inBookshelf) R.string.cache_manage_use_cache_success
                        else R.string.cache_manage_add_bookshelf_success
                    )
                    viewModel.load()
                } else {
                    toastOnUi(R.string.cache_manage_no_cache)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    override fun deleteBookCache(item: CacheBookItem) {
        selectDeleteTarget(
            item = item,
            localAvailable = item.localCachedCount > 0,
            remoteAvailable = item.hasRemoteCache()
        ) { target ->
            confirmDeleteTarget(target, 1) {
                viewModel.deleteBookCache(item, target) { result ->
                    toastDeleteResult(result)
                }
            }
        }
    }

    override fun stopAudioCache(item: CacheBookItem) {
        AudioCacheTaskManager.togglePause(item.book.bookUrl)
    }

    override fun selectSource(item: CacheBookItem) {
        val variants = item.sourceVariants
        if (variants.size <= 1) return
        val labels: List<CharSequence> = variants.map { variant ->
            buildString {
                append(
                    if (variant.sourceAvailable) {
                        variant.sourceName
                    } else {
                        getString(R.string.cache_manage_source_deleted, variant.sourceName)
                    }
                )
                append(" · ")
                append(variant.cacheCountText(this@CacheManageActivity))
            }
        }
        selector(getString(R.string.cache_manage_select_source), labels) { _, index ->
            val variant = variants.getOrNull(index) ?: return@selector
            viewModel.selectSource(item.groupKey, variant.sourceKey)
        }
    }

    private fun uploadAll() {
        val items = adapter.getItems().filter { it.cachedCount > 0 && !it.hasLockedCacheTask() }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        val queued = items.count { item ->
            WebDavTaskManager.enqueueCacheUpload(item) {
                viewModel.uploadCacheItem(item)
            }
        }
        toastOnUi(getString(R.string.cache_manage_batch_upload_queued, queued))
    }

    private fun deleteAll() {
        val items = adapter.getItems().filter {
            !it.hasLockedCacheTask() && (it.localCachedCount > 0 || it.hasRemoteCache())
        }
        if (items.isEmpty()) {
            toastOnUi(R.string.cache_manage_batch_empty)
            return
        }
        val localAvailable = items.any { it.localCachedCount > 0 }
        val remoteAvailable = items.any { it.hasRemoteCache() }
        selectDeleteTarget(localAvailable = localAvailable, remoteAvailable = remoteAvailable) { target ->
            val targets = items.filter { item -> target.canDelete(item) }
            if (targets.isEmpty()) {
                toastOnUi(R.string.cache_manage_batch_empty)
                return@selectDeleteTarget
            }
            confirmDeleteTarget(target, targets.size) {
                viewModel.deleteBookCaches(targets, target) { result ->
                    toastDeleteResult(result)
                }
            }
        }
    }

    private fun selectDeleteTarget(
        item: CacheBookItem? = null,
        localAvailable: Boolean,
        remoteAvailable: Boolean,
        onSelected: (CacheDeleteTarget) -> Unit
    ) {
        val targets = CacheDeleteTarget.entries.filter { target ->
            when (target) {
                CacheDeleteTarget.LOCAL -> localAvailable
                CacheDeleteTarget.REMOTE -> remoteAvailable
                CacheDeleteTarget.BOTH -> localAvailable && remoteAvailable
            }
        }
        if (targets.isEmpty()) {
            toastOnUi(R.string.cache_manage_no_cache)
            return
        }
        if (targets.size == 1) {
            onSelected(targets.first())
            return
        }
        val title = item?.let { getString(R.string.cache_manage_delete_book_title, it.book.name) }
            ?: getString(R.string.delete)
        selector(title, targets.map { getString(it.labelRes) }) { _, index ->
            targets.getOrNull(index)?.let(onSelected)
        }
    }

    private fun confirmDeleteTarget(
        target: CacheDeleteTarget,
        count: Int,
        onConfirmed: () -> Unit
    ) {
        val message = when (target) {
            CacheDeleteTarget.LOCAL -> getString(R.string.cache_manage_delete_local_confirm, count)
            CacheDeleteTarget.REMOTE -> getString(R.string.cache_manage_delete_remote_confirm, count)
            CacheDeleteTarget.BOTH -> getString(R.string.cache_manage_delete_both_confirm, count)
        }
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = message,
            dangerPositive = true,
            onPositive = { onConfirmed() }
        )
    }

    private fun selectSyncStrategy(
        titleRes: Int,
        onSelected: (CacheSyncStrategy) -> Unit
    ) {
        val strategies = CacheSyncStrategy.entries
        selector(getString(titleRes), strategies.map { getString(it.labelRes) }) { _, index ->
            strategies.getOrNull(index)?.let(onSelected)
        }
    }

    private fun toastDeleteResult(result: CacheDeleteResult) {
        result.messageRes?.let {
            toastOnUi(it)
            return
        }
        toastOnUi(result.errorMessage ?: getString(R.string.error))
    }

    override fun onCacheChanged() {
        viewModel.load()
    }

    override fun openCacheChapter(book: Book, chapter: BookChapter) {
        val target = book.apply {
            durChapterIndex = chapter.index
            durChapterTitle = chapter.title
            durChapterPos = 0
        }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                appDb.bookDao.update(target)
            }
            startActivityForBook(target)
        }
    }
}

private fun CacheTaskStatus.isTerminalForListRefresh(): Boolean {
    return this == CacheTaskStatus.COMPLETED ||
        this == CacheTaskStatus.PAUSED ||
        this == CacheTaskStatus.CANCELLED ||
        this == CacheTaskStatus.FAILED
}

private fun WebDavTaskStatus.isTerminalForListRefresh(): Boolean {
    return this == WebDavTaskStatus.COMPLETED ||
        this == WebDavTaskStatus.CANCELLED ||
        this == WebDavTaskStatus.FAILED
}

private const val MISSING_TASK_RELOAD_INTERVAL_MS = 2500L
private const val MISSING_TASK_RELOAD_DELAY_MS = 250L
private const val TERMINAL_TASK_RELOAD_DELAY_MS = 600L
private const val MENU_SEARCH = 0x53ff
private const val MENU_SORT = 0x5400
private const val MENU_CONTAINER = 0x5401

enum class CacheManageSortMode(val titleRes: Int) {
    RECENT(R.string.cache_manage_sort_time),
    LAST_READ(R.string.cache_manage_sort_last_read),
    NAME(R.string.cache_manage_sort_name);

    fun comparator(): Comparator<CacheBookItem> {
        return when (this) {
            RECENT -> Comparator { o1, o2 ->
                o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt()).takeIf { it != 0 }
                    ?: o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName)
            }
            LAST_READ -> Comparator { o1, o2 ->
                o2.lastReadAt().compareTo(o1.lastReadAt()).takeIf { it != 0 }
                    ?: o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName).takeIf { it != 0 }
                    ?: o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt())
            }
            NAME -> Comparator { o1, o2 ->
                o1.book.name.cnCompare(o2.book.name).takeIf { it != 0 }
                    ?: o1.sourceName.cnCompare(o2.sourceName).takeIf { it != 0 }
                    ?: o2.lastCacheUpdatedAt().compareTo(o1.lastCacheUpdatedAt())
            }
        }
    }
}

private fun CacheBookItem.matchesSearch(key: String): Boolean {
    if (key.isBlank()) return true
    return book.name.contains(key, ignoreCase = true) ||
        book.author.contains(key, ignoreCase = true) ||
        sourceName.contains(key, ignoreCase = true) ||
        sourceVariants.any {
            it.book.name.contains(key, ignoreCase = true) ||
                it.book.author.contains(key, ignoreCase = true) ||
                it.sourceName.contains(key, ignoreCase = true)
        }
}

private fun CacheBookItem.lastCacheUpdatedAt(): Long {
    val variantTime = sourceVariants.maxOfOrNull {
        maxOf(it.localUpdatedAt, it.remoteUpdatedAt)
    } ?: 0L
    return maxOf(localUpdatedAt, remoteUpdatedAt, variantTime)
}

private fun CacheBookItem.lastReadAt(): Long {
    val variantTime = sourceVariants.maxOfOrNull { variant ->
        variant.book.durChapterTime.takeIf { variant.inBookshelf } ?: 0L
    } ?: 0L
    val itemTime = book.durChapterTime.takeIf { inBookshelf } ?: 0L
    return maxOf(itemTime, variantTime)
}

private fun CacheBookItem.hasLockedCacheTask(): Boolean {
    if (AudioCacheTaskManager.snapshot(book.bookUrl).locksCacheActions()) return true
    if (WebDavTaskManager.snapshot(cacheKey)?.active == true) return true
    return sourceVariants.any {
        AudioCacheTaskManager.snapshot(it.book.bookUrl).locksCacheActions() ||
            WebDavTaskManager.snapshot(it.cacheKey)?.active == true
    }
}

private fun AudioCacheTaskState?.locksCacheActions(): Boolean {
    return this?.active == true || this?.status == CacheTaskStatus.PAUSED
}

private fun CacheDeleteTarget.canDelete(item: CacheBookItem): Boolean {
    return when (this) {
        CacheDeleteTarget.LOCAL -> item.localCachedCount > 0
        CacheDeleteTarget.REMOTE -> item.hasRemoteCache()
        CacheDeleteTarget.BOTH -> item.localCachedCount > 0 || item.hasRemoteCache()
    }
}



@androidx.compose.runtime.Composable
private fun ModeTab(
    text: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    primary: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        modifier = modifier
            .height(34.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = if (selected) accent else primary
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (selected) accent else primary,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
    }
}
