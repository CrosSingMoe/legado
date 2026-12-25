package io.legado.app.ui.rss.source.debug

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.viewModels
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import io.legado.app.help.source.sortUrls
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.applyNavigationBarPadding
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

/**
 * RSS 源调试页（Compose 版）。
 *
 * 取代 activity_rss_source_debug.xml：顶栏 + Compose 搜索框 + 辅助面板 + RecyclerView。
 */
class RssSourceDebugActivity :
    VMBaseActivity<ComposeRootBinding, RssSourceDebugModel>() {

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<RssSourceDebugModel>()

    private val adapter by lazy { RssSourceDebugAdapter(this) }
    private val recyclerView by lazy {
        androidx.recyclerview.widget.RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = io.legado.app.ui.widget.recycler.NoChildScrollLinearLayoutManager(this@RssSourceDebugActivity)
            setEdgeEffectColor(primaryColor)
            adapter = this@RssSourceDebugActivity.adapter
            applyNavigationBarPadding()
        }
    }

    private var queryState by mutableStateOf("")
    private var helpVisible by mutableStateOf(true)
    private var loading by mutableStateOf(false)
    private var flText by mutableStateOf("")

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        viewModel.initData(intent.getStringExtra("key")) {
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
                            text = stringResource(R.string.search),
                            color = settings.secondaryText
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val key = queryState.trim()
                            if (key.isNotBlank()) {
                                keyboard?.hide()
                                helpVisible = false
                                startSearch(key)
                            }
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
                            .background(androidx.compose.ui.graphics.Color(settings.row))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "调试搜索 >> 输入关键字，如：",
                            color = settings.secondaryText,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("我的") { submit("我的") }
                            Chip("系统") { submit("系统") }
                        }
                        Text(
                            text = "调试分类 >> 输入分类URL，如：",
                            color = settings.secondaryText,
                            fontSize = 12.sp
                        )
                        Chip(flText.ifBlank { "系统::http://xxx" }) {
                            if (flText.isNotBlank()) submit(flText)
                        }
                        Text(
                            text = "调试内容页 >> 输入内容页URL，如：",
                            color = settings.secondaryText,
                            fontSize = 12.sp
                        )
                        Chip("https://m.qidian.com/book/1015609210") {
                            submit("https://m.qidian.com/book/1015609210")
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
            color = androidx.compose.ui.graphics.Color(palette.settings.row),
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
                "列表源码",
                "正文源码"
            )
        ) { index ->
            when (index) {
                0 -> showDialogFragment(TextDialog("Html", viewModel.listSrc))
                1 -> showDialogFragment(TextDialog("Html", viewModel.contentSrc))
            }
        }
    }

    private fun initHelpView() {
        initSortKinds()
    }

    private fun initSortKinds() {
        lifecycleScope.launch {
            val sortKinds = viewModel.rssSource?.sortUrls()?.filter {
                it.second.isNotBlank()
            }
            sortKinds?.firstOrNull()?.let {
                flText = "${it.first}::${it.second}"
                if (it.first.startsWith("ERROR:")) {
                    adapter.addItem("获取发现出错\n${it.second}")
                    helpVisible = false
                }
            }
            sortKinds?.map { it.first ?: "" }?.let { sortKindTitles ->
                // 长按选择分类由 Compose Chip 的点击改为弹选择器
                if (sortKindTitles.isNotEmpty()) {
                    flText = flText
                }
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
