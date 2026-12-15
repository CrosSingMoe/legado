package io.legado.app.ui.book.changesource

import android.app.Dialog
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle.State.STARTED
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.book.BookHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * 单章换源弹窗（Compose 外壳版）。
 *
 * 取代 dialog_chapter_change_source.xml：顶部搜索栏 / 菜单 / 底部栏 / 目录浮层 Compose 化，
 * 搜索列表与目录列表继续使用既有 Adapter（AndroidView 承载）。
 */
class ChangeChapterSourceDialog() : ComposeDialogFragment(),
    ChangeChapterSourceAdapter.CallBack,
    ChangeChapterTocAdapter.Callback {

    constructor(name: String, author: String, chapterIndex: Int, chapterTitle: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
            putInt("chapterIndex", chapterIndex)
            putString("chapterTitle", chapterTitle)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val groups = linkedSetOf<String>()
    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeChapterSourceViewModel by viewModels()
    private val editSourceResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            viewModel.startSearch()
        }
    private val searchBookAdapter by lazy {
        ChangeChapterSourceAdapter(requireContext(), viewModel, this)
    }
    private val tocAdapter by lazy {
        ChangeChapterTocAdapter(requireContext(), this)
    }
    private val searchRecycler: RecyclerView by lazy {
        RecyclerView(requireContext()).apply {
            layoutManager = LinearLayoutManager(requireContext())
        }
    }
    private val tocRecycler: RecyclerView by lazy {
        RecyclerView(requireContext()).apply {
            layoutManager = LinearLayoutManager(requireContext())
        }
    }

    private var title by mutableStateOf("")
    private var searchMode by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")
    private var searching by mutableStateOf(false)
    private var bottomText by mutableStateOf("")
    private var tocVisible by mutableStateOf(false)
    private var tocLoading by mutableStateOf(false)
    private var searchBook: SearchBook? = null

    private val contentSuccess: (content: String) -> Unit = contentSuccess@{
        if (!isViewAlive()) return@contentSuccess
        tocLoading = false
        callBack?.replaceContent(it)
        dismissAllowingStateLoss()
    }

    private val searchFinishCallback: (isEmpty: Boolean) -> Unit = callback@{ isEmpty ->
        if (!isEmpty) return@callback
        val searchGroup = AppConfig.searchGroup
        if (searchGroup.isNotEmpty()) {
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                showComposeConfirmDialog(
                    title = "搜索结果为空",
                    message = "${searchGroup}分组搜索结果为空,是否切换到全部分组",
                    onPositive = {
                        AppConfig.searchGroup = ""
                        viewModel.startSearch()
                    }
                )
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                handleBack()
                true
            } else {
                false
            }
        }
        (dialog as? ComponentDialog)?.onBackPressedDispatcher?.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBack()
                }
            }
        )
        return dialog
    }

    private fun handleBack() {
        if (tocVisible) {
            tocVisible = false
        } else {
            dismissAllowingStateLoss()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeEvent<String>(EventBus.SOURCE_CHANGED) {
            searchBookAdapter.notifyItemRangeChanged(
                0,
                searchBookAdapter.itemCount,
                bundleOf(Pair("upCurSource", oldBookUrl))
            )
        }
        searchRecycler.addItemDecoration(VerticalDivider(requireContext()))
        searchRecycler.adapter = searchBookAdapter
        tocRecycler.adapter = tocAdapter
        viewModel.initData(arguments, callBack?.oldBook, activity is ReadBookActivity)
        title = viewModel.chapterTitle
        bottomText = callBack?.oldBook?.originName.orEmpty()
        viewModel.searchFinishCallback = searchFinishCallback
        initLiveData()
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.searchFinishCallback = null
    }

    override fun onDestroyView() {
        viewModel.searchFinishCallback = null
        searchRecycler.adapter = null
        tocRecycler.adapter = null
        super.onDestroyView()
    }

    private fun initLiveData() {
        viewModel.searchStateData.observe(viewLifecycleOwner) {
            searching = it
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                viewModel.searchDataFlow.conflate().collect {
                    searchBookAdapter.setItems(it)
                    delay(1000)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                appDb.bookSourceDao.flowEnabledGroups().conflate().collect {
                    groups.clear()
                    groups.addAll(it)
                }
            }
        }
    }

    private fun isViewAlive(): Boolean {
        return view != null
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(style.surface)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { handleBack() }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.back),
                                    tint = style.primaryText
                                )
                            }
                            if (searchMode) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        viewModel.screen(it)
                                    },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.search),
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
                                    text = title,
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
                                    searchQuery = ""
                                    viewModel.screen(null)
                                } else {
                                    searchMode = true
                                }
                            }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_screen),
                                    contentDescription = stringResource(R.string.screen),
                                    tint = style.primaryText
                                )
                            }
                            IconButton(onClick = { viewModel.startOrStopSearch() }) {
                                Icon(
                                    painter = painterResource(
                                        if (searching) R.drawable.ic_stop_black_24dp
                                        else R.drawable.ic_refresh_black_24dp
                                    ),
                                    contentDescription = stringResource(
                                        if (searching) R.string.stop else R.string.refresh
                                    ),
                                    tint = style.primaryText
                                )
                            }
                            IconButton(onClick = { showMoreMenu() }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_more_vert),
                                    contentDescription = stringResource(R.string.more_menu),
                                    tint = style.primaryText
                                )
                            }
                        }
                        if (searching) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = style.accent
                            )
                        }
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            factory = { searchRecycler }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bottomText,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { scrollToDurSource() }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                color = style.primaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = {
                                searchRecycler.scrollToPosition(0)
                            }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_drop_up),
                                    contentDescription = stringResource(R.string.go_to_top),
                                    tint = style.primaryText
                                )
                            }
                            IconButton(onClick = {
                                if (searchBookAdapter.itemCount > 0) {
                                    searchRecycler.scrollToPosition(searchBookAdapter.itemCount - 1)
                                }
                            }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_drop_down),
                                    contentDescription = stringResource(R.string.go_to_bottom),
                                    tint = style.primaryText
                                )
                            }
                        }
                    }
                    if (tocVisible) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(style.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { tocVisible = false }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_down),
                                    contentDescription = stringResource(R.string.back),
                                    tint = style.primaryText
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { tocRecycler }
                                )
                                if (tocLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(44.dp),
                                        color = style.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showMoreMenu() {
        val checkMark = "✓ "
        val labels = listOf(
            getString(R.string.book_source_manage),
            (if (AppConfig.changeSourceCheckAuthor) checkMark else "") + getString(R.string.checkAuthor),
            (if (AppConfig.changeSourceLoadWordCount) checkMark else "") + getString(R.string.load_word_count),
            (if (AppConfig.changeSourceLoadInfo) checkMark else "") + getString(R.string.load_info),
            (if (AppConfig.changeSourceLoadToc) checkMark else "") + getString(R.string.load_toc),
            getString(R.string.group) + if (AppConfig.searchGroup.isNotEmpty()) "(${AppConfig.searchGroup})" else ""
        )
        showComposeActionListDialog(
            title = getString(R.string.more_menu),
            labels = labels
        ) { index ->
            when (index) {
                0 -> startActivity<BookSourceActivity>()
                1 -> {
                    AppConfig.changeSourceCheckAuthor = !AppConfig.changeSourceCheckAuthor
                    viewModel.refresh()
                }
                2 -> {
                    AppConfig.changeSourceLoadWordCount = !AppConfig.changeSourceLoadWordCount
                    viewModel.onLoadWordCountChecked(AppConfig.changeSourceLoadWordCount)
                }
                3 -> AppConfig.changeSourceLoadInfo = !AppConfig.changeSourceLoadInfo
                4 -> AppConfig.changeSourceLoadToc = !AppConfig.changeSourceLoadToc
                5 -> showGroupPicker()
            }
        }
    }

    private fun showGroupPicker() {
        val labels = listOf(getString(R.string.all_source)) + groups.toList()
        val selectedIndex = if (AppConfig.searchGroup.isEmpty()) {
            0
        } else {
            groups.toList().indexOf(AppConfig.searchGroup) + 1
        }
        showComposeChoiceListDialog(
            title = getString(R.string.group),
            labels = labels,
            selectedIndex = selectedIndex
        ) { index ->
            AppConfig.searchGroup = if (index == 0) "" else labels.getOrNull(index).orEmpty()
            lifecycleScope.launch(IO) {
                viewModel.stopSearch()
                if (viewModel.refresh()) {
                    viewModel.startSearch()
                }
            }
        }
    }

    private fun scrollToDurSource() {
        searchBookAdapter.getItems().forEachIndexed { index, searchBook ->
            if (searchBook.bookUrl == oldBookUrl) {
                (searchRecycler.layoutManager as? LinearLayoutManager)
                    ?.scrollToPositionWithOffset(index, 60.dpToPx())
                return
            }
        }
    }

    override fun openToc(searchBook: SearchBook) {
        if (!isViewAlive()) return
        this.searchBook = searchBook
        tocAdapter.setItems(null)
        tocVisible = true
        tocLoading = true
        val book = searchBook.toBook()
        viewModel.getToc(book, tocSuccess@{ toc: List<BookChapter>, _: BookSource ->
            if (!isViewAlive()) return@tocSuccess
            tocAdapter.durChapterIndex =
                BookHelp.getDurChapter(viewModel.chapterIndex, viewModel.chapterTitle, toc)
            tocLoading = false
            tocAdapter.setItems(toc)
            tocRecycler.scrollToPosition((tocAdapter.durChapterIndex - 5).coerceAtLeast(0))
        }, tocError@{
            if (!isViewAlive()) return@tocError
            tocLoading = false
            tocVisible = false
            AppLog.put("单章换源获取目录出错\n$it", it, true)
        })
    }

    override val oldBookUrl: String?
        get() = callBack?.oldBook?.bookUrl

    override fun topSource(searchBook: SearchBook) {
        viewModel.topSource(searchBook)
    }

    override fun bottomSource(searchBook: SearchBook) {
        viewModel.bottomSource(searchBook)
    }

    override fun editSource(searchBook: SearchBook) {
        editSourceResult.launch {
            putExtra("sourceUrl", searchBook.origin)
        }
    }

    override fun disableSource(searchBook: SearchBook) {
        viewModel.disableSource(searchBook)
    }

    override fun deleteSource(searchBook: SearchBook) {
        viewModel.del(searchBook)
        if (oldBookUrl == searchBook.bookUrl) {
            viewModel.autoChangeSource(callBack?.oldBook?.type) { book, toc, source ->
                callBack?.changeTo(source, book, toc)
            }
        }
    }

    override fun setBookScore(searchBook: SearchBook, score: Int) {
        viewModel.setBookScore(searchBook, score)
    }

    override fun getBookScore(searchBook: SearchBook): Int {
        return viewModel.getBookScore(searchBook)
    }

    override fun clickChapter(bookChapter: BookChapter, nextChapterUrl: String?) {
        if (!isViewAlive()) return
        searchBook?.let {
            tocLoading = true
            viewModel.getContent(it.toBook(), bookChapter, nextChapterUrl, contentSuccess, contentError@{ msg ->
                if (!isViewAlive()) return@contentError
                tocLoading = false
                tocVisible = false
                toastOnUi(msg)
            })
        }
    }

    interface CallBack {
        val oldBook: Book?
        fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>)
        fun replaceContent(content: String)
    }
}
