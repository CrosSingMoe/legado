package io.legado.app.ui.book.changesource

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.legado.app.help.book.isWebFile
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
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.startActivity
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 换源界面（Compose 外壳版）。
 *
 * 取代 dialog_book_change_source.xml：顶部搜索栏 / 菜单 / 底部进度栏 Compose 化，
 * 列表本体继续使用既有 ChangeBookSourceAdapter（AndroidView 承载）。
 */
class ChangeBookSourceDialog() : ComposeDialogFragment(),
    ChangeBookSourceAdapter.CallBack {

    constructor(name: String, author: String) : this() {
        arguments = Bundle().apply {
            putString("name", name)
            putString("author", author)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val groups = linkedSetOf<String>()
    private val callBack: CallBack? get() = activity as? CallBack
    private val viewModel: ChangeBookSourceViewModel by viewModels()
    private val waitDialog by lazy { WaitDialog(requireContext()) }
    private val adapter by lazy { ChangeBookSourceAdapter(requireContext(), viewModel, this) }
    private val recycler: RecyclerView by lazy {
        RecyclerView(requireContext()).apply {
            layoutManager = LinearLayoutManager(requireContext())
        }
    }
    private val editSourceResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            val origin = it.data?.getStringExtra("origin") ?: return@registerForActivityResult
            viewModel.startSearch(origin)
        }

    private var title by mutableStateOf("")
    private var subtitle by mutableStateOf("")
    private var searchMode by mutableStateOf(false)
    private var searchQuery by mutableStateOf("")
    private var searching by mutableStateOf(false)
    private var bottomText by mutableStateOf("")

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
                        if (isViewAlive()) {
                            updateGroupState()
                        }
                        viewModel.startSearch()
                    }
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeEvent<String>(EventBus.SOURCE_CHANGED) {
            adapter.notifyItemRangeChanged(
                0,
                adapter.itemCount,
                bundleOf(Pair("upCurSource", oldBookUrl))
            )
        }
        recycler.addItemDecoration(VerticalDivider(requireContext()))
        recycler.adapter = adapter
        viewModel.initData(arguments, callBack?.oldBook, activity is ReadBookActivity)
        title = viewModel.name
        subtitle = viewModel.author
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
        recycler.adapter = null
        super.onDestroyView()
    }

    private fun initLiveData() {
        viewModel.searchStateData.observe(viewLifecycleOwner) {
            searching = it
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                viewModel.searchDataFlow.conflate().collect {
                    adapter.setItems(it)
                    delay(1000)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(STARTED) {
                viewModel.changeSourceProgress
                    .drop(1)
                    .collect { (count, name) ->
                        bottomText = getString(
                            R.string.change_source_progress,
                            adapter.itemCount,
                            count,
                            viewModel.totalSourceCount,
                            name
                        )
                        delay(500)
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

    private fun updateGroupState() {
        // 触发 Compose 重组（分组标题由 updateGroupState 的调用方读取）
        val current = AppConfig.searchGroup
        title = viewModel.name
        subtitle = viewModel.author
        // 分组变化不需要额外状态，菜单打开时会实时读取 groups
        @Suppress("UNUSED_VARIABLE")
        val unused = current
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = style.primaryText,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        color = style.secondaryText,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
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
                        factory = { recycler }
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
                            recycler.scrollToPosition(0)
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_drop_up),
                                contentDescription = stringResource(R.string.go_to_top),
                                tint = style.primaryText
                            )
                        }
                        IconButton(onClick = {
                            if (adapter.itemCount > 0) {
                                recycler.scrollToPosition(adapter.itemCount - 1)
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
            }
        }
    }

    private fun showMoreMenu() {
        val checkMark = "✓ "
        val labels = listOf(
            getString(R.string.book_source_manage),
            getString(R.string.refresh_list),
            (if (AppConfig.changeSourceCheckAuthor) checkMark else "") + getString(R.string.checkAuthor),
            (if (AppConfig.changeSourceLoadWordCount) checkMark else "") + getString(R.string.load_word_count),
            (if (AppConfig.changeSourceLoadInfo) checkMark else "") + getString(R.string.load_info),
            (if (AppConfig.changeSourceLoadToc) checkMark else "") + getString(R.string.load_toc),
            getString(R.string.group) + if (AppConfig.searchGroup.isNotEmpty()) "(${AppConfig.searchGroup})" else "",
            getString(R.string.close)
        )
        showComposeActionListDialog(
            title = getString(R.string.more_menu),
            labels = labels
        ) { index ->
            when (index) {
                0 -> startActivity<BookSourceActivity>()
                1 -> viewModel.startRefreshList()
                2 -> {
                    AppConfig.changeSourceCheckAuthor = !AppConfig.changeSourceCheckAuthor
                    viewModel.refresh()
                }
                3 -> {
                    AppConfig.changeSourceLoadWordCount = !AppConfig.changeSourceLoadWordCount
                    viewModel.onLoadWordCountChecked(AppConfig.changeSourceLoadWordCount)
                }
                4 -> AppConfig.changeSourceLoadInfo = !AppConfig.changeSourceLoadInfo
                5 -> AppConfig.changeSourceLoadToc = !AppConfig.changeSourceLoadToc
                6 -> showGroupPicker()
                7 -> dismissAllowingStateLoss()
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
            updateGroupState()
            lifecycleScope.launch(IO) {
                viewModel.stopSearch()
                if (viewModel.refresh()) {
                    viewModel.startSearch()
                }
            }
        }
    }

    private fun scrollToDurSource() {
        adapter.getItems().forEachIndexed { index, searchBook ->
            if (searchBook.bookUrl == oldBookUrl) {
                (recycler.layoutManager as? LinearLayoutManager)
                    ?.scrollToPositionWithOffset(index, 60.dpToPx())
                return
            }
        }
    }

    override fun changeTo(searchBook: SearchBook) {
        val oldBookType = callBack?.oldBook?.type ?: 0
        if (searchBook.sameBookTypeLocal(oldBookType)) {
            changeSource(searchBook) {
                dismissAllowingStateLoss()
            }
        } else {
            showComposeConfirmDialog(
                title = getString(R.string.book_type_different),
                message = getString(R.string.soure_change_source),
                onPositive = {
                    changeSource(searchBook) {
                        dismissAllowingStateLoss()
                    }
                }
            )
        }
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

    private fun changeSource(searchBook: SearchBook, onSuccess: (() -> Unit)? = null) {
        waitDialog.setText(R.string.load_toc)
        waitDialog.show()
        val book = viewModel.bookMap[searchBook.primaryStr()] ?: searchBook.toBook()
        if (book.isWebFile) {
            val source = appDb.bookSourceDao.getBookSource(book.origin)
            if (source == null) {
                AppLog.put("书源不存在", null, true)
                return
            }
            waitDialog.dismiss()
            callBack?.changeTo(source, book, emptyList())
            onSuccess?.invoke()
            return
        }
        val coroutine = viewModel.getToc(book, { toc, source ->
            waitDialog.dismiss()
            callBack?.changeTo(source, book, toc)
            onSuccess?.invoke()
        }, {
            waitDialog.dismiss()
            AppLog.put("换源获取目录出错\n$it", it, true)
        })
        waitDialog.setOnCancelListener {
            coroutine.cancel()
        }
    }

    interface CallBack {
        val oldBook: Book?
        fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>)
    }
}
