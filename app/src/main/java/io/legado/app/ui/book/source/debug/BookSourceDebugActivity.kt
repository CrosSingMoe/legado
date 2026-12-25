package io.legado.app.ui.book.source.debug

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import io.legado.app.help.source.clearExploreKindsCache
import io.legado.app.help.source.exploreKinds
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

/**
 * 书源调试页（Compose 版）。
 *
 * 取代 activity_source_debug.xml：顶栏 + 搜索框 + 辅助 chips 面板 + RecyclerView。
 */
class BookSourceDebugActivity :
    VMBaseActivity<ComposeRootBinding, BookSourceDebugModel>() {

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<BookSourceDebugModel>()

    private val adapter by lazy { BookSourceDebugAdapter(this) }
    private val recyclerView by lazy {
        androidx.recyclerview.widget.RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setEdgeEffectColor(primaryColor)
            adapter = this@BookSourceDebugActivity.adapter
            applyNavigationBarPadding()
        }
    }

    private var queryState by mutableStateOf("")
    private var helpVisible by mutableStateOf(true)
    private var loading by mutableStateOf(false)
    private var myText by mutableStateOf("我的")
    private var fxText by mutableStateOf("系统::http://xxx")

    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it?.let {
            submit(it)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        viewModel.init(intent.getStringExtra("key")) {
            initHelpView()
        }
        viewModel.observe { state, msg ->
            lifecycleScope.launch {
                adapter.addItem(msg)
                if (state == -1 || state == 1000) {
                    loading = false
                }
            }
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
                focusedContainerColor = Color(settings.row),
                unfocusedContainerColor = Color(settings.row),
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
                        text = stringResource(R.string.debug_source),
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
                            text = stringResource(R.string.search_book_key),
                            color = settings.secondaryText
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            helpVisible = false
                            startSearch(queryState.ifBlank { "我的" })
                        }
                    ),
                    shape = RoundedCornerShape(settings.panelRadiusPx),
                    colors = fieldColors
                )
                if (helpVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .background(Color(settings.row))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("调试搜索 >> 输入关键字，如：", color = settings.secondaryText, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(myText) { submit(myText) }
                            Chip("系统") { submit("系统") }
                        }
                        Text("调试发现 >> 输入发现URL，如：", color = settings.secondaryText, fontSize = 12.sp)
                        Chip(fxText) { submit(fxText) }
                        Text("调试详情页 >> 输入详情页URL，如：", color = settings.secondaryText, fontSize = 12.sp)
                        Chip("https://m.qidian.com/book/1015609210") {
                            submit("https://m.qidian.com/book/1015609210")
                        }
                        Text("调试目录页 >> 输入目录页URL，如：", color = settings.secondaryText, fontSize = 12.sp)
                        Chip("++https://www.zhaishuyuan.com/read/30394") {
                            prefixAutoComplete("++")
                        }
                        Text("调试正文页 >> 输入正文页URL，如：", color = settings.secondaryText, fontSize = 12.sp)
                        Chip("--https://www.zhaishuyuan.com/chapter/30394/20940996") {
                            prefixAutoComplete("--")
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { recyclerView }
                    )
                    if (loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = settings.accent
                            )
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Chip(text: String, onClick: () -> Unit) {
        val palette = rememberAppManagementPalette()
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(palette.settings.row),
            contentColor = palette.settings.primaryText,
            onClick = onClick
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = 13.sp,
                maxLines = 1
            )
        }
    }

    private fun submit(key: String) {
        queryState = key
        helpVisible = false
        startSearch(key)
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.debug_source),
            labels = listOf(
                "扫描二维码",
                "搜索源码",
                "详情源码",
                "目录源码",
                "正文源码",
                "刷新发现",
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> qrCodeResult.launch(null)
                1 -> showDialogFragment(TextDialog("html", viewModel.searchSrc))
                2 -> showDialogFragment(TextDialog("html", viewModel.bookSrc))
                3 -> showDialogFragment(TextDialog("html", viewModel.tocSrc))
                4 -> showDialogFragment(TextDialog("html", viewModel.contentSrc))
                5 -> lifecycleScope.launch {
                    viewModel.bookSource?.clearExploreKindsCache()
                    adapter.clearItems()
                    helpVisible = true
                    initExploreKinds()
                }

                6 -> showHelp("debugHelp")
            }
        }
    }

    private fun initHelpView() {
        viewModel.bookSource?.ruleSearch?.checkKeyWord?.let {
            if (it.isNotBlank()) {
                myText = it
            }
        }
        initExploreKinds()
    }

    private fun initExploreKinds() {
        lifecycleScope.launch {
            val exploreKinds = viewModel.bookSource?.exploreKinds()?.filter {
                !it.url.isNullOrBlank()
            }
            exploreKinds?.firstOrNull()?.let {
                fxText = "${it.title}::${it.url}"
                if (it.title.startsWith("ERROR:")) {
                    adapter.addItem("获取发现出错\n${it.url}")
                    helpVisible = false
                    return@launch
                }
            }
            val titles = exploreKinds?.map { it.title ?: "" }
            if (!titles.isNullOrEmpty()) {
                // 长按选择发现由 Compose Chip 弹选择器替代不了长按，这里保留表情：点击弹选择
                fxText = fxText
            }
        }
    }

    private fun prefixAutoComplete(prefix: String) {
        val query = queryState
        if (query.isBlank() || query.length <= 2) {
            queryState = prefix
        } else {
            if (!query.startsWith(prefix)) {
                submit("$prefix$query")
            } else {
                submit(query)
            }
        }
    }

    private fun startSearch(key: String) {
        adapter.clearItems()
        loading = true
        viewModel.startDebug(key, {
            loading = true
        }, {
            toastOnUi("未获取到书源")
        })
    }
}
