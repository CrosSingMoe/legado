package io.legado.app.ui.book.searchContent

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.IntentData
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.isLocal
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.recycler.UpLinearLayoutManager
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/**
 * 全文搜索页（Compose 版）。
 *
 * 取代 activity_search_content.xml：顶栏搜索框 + 结果列表 + 底部信息条 + 停止按钮。
 */
class SearchContentActivity :
    VMBaseActivity<ComposeRootBinding, SearchContentViewModel>(),
    SearchContentAdapter.Callback {

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<SearchContentViewModel>()
    private val adapter by lazy { SearchContentAdapter(this, this) }
    private val mLayoutManager by lazy { UpLinearLayoutManager(this) }

    private val recyclerView by lazy {
        androidx.recyclerview.widget.RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = mLayoutManager
            addItemDecoration(VerticalDivider(this@SearchContentActivity))
            adapter = this@SearchContentActivity.adapter
        }
    }

    private var durChapterIndex = 0
    private var searchJob: Job? = null
    private var initJob: Job? = null

    private var queryState by mutableStateOf("")
    private var infoText by mutableStateOf("")
    private var searching by mutableStateOf(false)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        val searchResultList = IntentData.get<List<SearchResult>>("searchResultList")
        val position = intent.getIntExtra("searchResultIndex", 0)
        val noSearchResult = searchResultList == null
        val bookUrl = intent.getStringExtra("bookUrl") ?: return
        viewModel.initBook(bookUrl) {
            initSearchResultList(searchResultList, position)
            initBook(!noSearchResult)
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val keyboard = LocalSoftwareKeyboardController.current
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = settings.primaryText,
                unfocusedTextColor = settings.primaryText,
                focusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                unfocusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                cursorColor = settings.accent,
                focusedBorderColor = settings.accent,
                unfocusedBorderColor = settings.divider
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .composeRootInsets()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    Text(
                        text = stringResource(R.string.search_content),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    IconButton(onClick = { showMoreMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.more_menu),
                            tint = settings.primaryText
                        )
                    }
                }
                OutlinedTextField(
                    value = queryState,
                    onValueChange = { queryState = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search),
                            color = settings.secondaryText
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            startContentSearch(queryState.trim())
                        }
                    ),
                    shape = RoundedCornerShape(settings.panelRadiusPx),
                    colors = fieldColors
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { recyclerView }
                    )
                    if (searching) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = settings.accent
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color(settings.row))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = infoText.ifBlank {
                            stringResource(R.string.search_content_size) + ": 0"
                        },
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    IconButton(
                        onClick = {
                            mLayoutManager.scrollToPositionWithOffset(0, 0)
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_up),
                            contentDescription = "top",
                            tint = settings.primaryText
                        )
                    }
                    IconButton(
                        onClick = {
                            if (adapter.itemCount > 0) {
                                mLayoutManager.scrollToPositionWithOffset(
                                    adapter.itemCount - 1,
                                    0
                                )
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_drop_down),
                            contentDescription = "bottom",
                            tint = settings.primaryText
                        )
                    }
                    if (searching) {
                        IconButton(onClick = { searchJob?.cancel() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_baseline_close),
                                contentDescription = "stop",
                                tint = settings.accent
                            )
                        }
                    }
                }
            }
        }
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.search_content),
            labels = listOf(
                "启用替换：" + if (SearchContentViewModel.replaceEnabled) "开" else "关",
                "正则替换：" + if (SearchContentViewModel.regexReplace) "开" else "关"
            )
        ) { index ->
            when (index) {
                0 -> SearchContentViewModel.replaceEnabled =
                    !SearchContentViewModel.replaceEnabled
                1 -> SearchContentViewModel.regexReplace =
                    !SearchContentViewModel.regexReplace
            }
        }
    }

    private fun initSearchResultList(list: List<SearchResult>?, position: Int) {
        list ?: return
        viewModel.searchResultList.addAll(list)
        viewModel.searchResultCounts = list.size
        adapter.setItems(list)
        recyclerView.scrollToPosition(position)
    }

    @SuppressLint("SetTextI18n")
    private fun initBook(submit: Boolean = true) {
        infoText = getString(R.string.search_content_size) + ": ${viewModel.searchResultCounts}"
        viewModel.book?.let {
            initCacheFileNames(it)
            durChapterIndex = it.durChapterIndex
            intent.getStringExtra("searchWord")?.let { searchWord ->
                queryState = searchWord
                if (submit) startContentSearch(searchWord)
            }
        }
    }

    private fun initCacheFileNames(book: Book) {
        initJob = lifecycleScope.launch {
            withContext(IO) {
                viewModel.cacheChapterNames.addAll(BookHelp.getChapterFiles(book))
            }
            adapter.notifyItemRangeChanged(0, adapter.itemCount, true)
        }
    }

    override fun observeLiveBus() {
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, chapter) ->
            viewModel.book?.bookUrl?.let { bookUrl ->
                if (book.bookUrl == bookUrl) {
                    viewModel.cacheChapterNames.addAll(BookHelp.getChapterCacheFileNames(book, chapter))
                    adapter.notifyItemChanged(chapter.index, true)
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    fun startContentSearch(query: String) {
        if (query.isBlank()) return
        searchJob?.cancel()
        adapter.clearItems()
        viewModel.searchResultList.clear()
        viewModel.searchResultCounts = 0
        viewModel.lastQuery = query
        searching = true
        searchJob = lifecycleScope.launch(IO) {
            initJob?.join()
            kotlin.runCatching {
                appDb.bookChapterDao.getChapterList(viewModel.bookUrl)
                    .forEach { bookChapter ->
                        ensureActive()
                        val searchResults = if (isLocalBook || BookHelp.getChapterCacheFileNames(
                                viewModel.book ?: return@forEach,
                                bookChapter
                            ).any(viewModel.cacheChapterNames::contains)
                        ) {
                            viewModel.searchChapter(query, bookChapter)
                        } else {
                            return@forEach
                        }
                        ensureActive()
                        if (searchResults.isNotEmpty()) {
                            viewModel.searchResultList.addAll(searchResults)
                            withContext(Dispatchers.Main) {
                                infoText = getString(R.string.search_content_size) +
                                    ": ${viewModel.searchResultCounts}"
                                adapter.addItems(searchResults)
                            }
                        }
                    }
                if (viewModel.searchResultCounts == 0) {
                    val noSearchResult =
                        SearchResult(resultText = getString(R.string.search_content_empty))
                    withContext(Dispatchers.Main) {
                        adapter.addItem(noSearchResult)
                    }
                }
            }.onFailure {
                AppLog.put("全文搜索出错\n${it.localizedMessage}", it)
            }
            withContext(Dispatchers.Main) {
                searching = false
            }
        }
    }

    private val isLocalBook: Boolean
        get() = viewModel.book?.isLocal == true

    override fun openSearchResult(searchResult: SearchResult, index: Int) {
        searchJob?.cancel()
        postEvent(EventBus.SEARCH_RESULT, viewModel.searchResultList as List<SearchResult>)
        val searchData = Intent()
        val key = System.currentTimeMillis()
        IntentData.put("searchResult$key", searchResult)
        IntentData.put("searchResultList$key", viewModel.searchResultList)
        searchData.putExtra("key", key)
        searchData.putExtra("index", index)
        setResult(RESULT_OK, searchData)
        finish()
    }

    override fun durChapterIndex(): Int {
        return durChapterIndex
    }
}
