package io.legado.app.ui.rss.article

import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commit
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi

/**
 * RSS 搜索页（Compose 版）。
 *
 * 去掉 activity_rss_search.xml：标题/搜索框 Compose 化，结果列表仍是 RssArticlesFragment。
 */
class RssSearchActivity : VMBaseActivity<ComposeRootBinding, RssSortViewModel>() {

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<RssSortViewModel>()

    private var titleState by mutableStateOf("")
    private var queryState by mutableStateOf("")

    private val fragmentHost: FragmentContainerView by lazy {
        FragmentContainerView(this).apply {
            id = R.id.rss_search_fragment_container
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    override fun onActivityCreated(savedInstanceState: android.os.Bundle?) {
        titleState = getString(R.string.rss_search_hint)
        initComposeContent()
        initData()
        onBackPressedDispatcher.addCallback(this) {
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        queryState = ""
        initData()
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val keyboard = LocalSoftwareKeyboardController.current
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
                        text = titleState.ifBlank {
                            stringResource(R.string.rss_search_hint)
                        },
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                            text = stringResource(R.string.rss_search_hint),
                            color = settings.secondaryText
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val key = queryState.trim()
                            if (key.isNotBlank()) {
                                keyboard?.hide()
                                submitSearch(key)
                            }
                        }
                    ),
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
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { fragmentHost }
                )
            }
        }
    }

    private fun initData() {
        viewModel.initData(intent) {
            val source = viewModel.rssSource
            if (source == null || source.searchUrl.isNullOrBlank()) {
                toastOnUi(R.string.rss_source_empty)
                finish()
                return@initData
            }
            val key = intent.getStringExtra("key").orEmpty()
            if (key.isNotBlank()) {
                queryState = key
                submitSearch(key)
            }
        }
    }

    private fun submitSearch(key: String) {
        val source = viewModel.rssSource ?: return
        val searchUrl = source.searchUrl ?: return
        viewModel.searchKey = key
        titleState = key
        fragmentHost.post {
            if (isFinishing || isDestroyed) return@post
            supportFragmentManager.commit {
                replace(
                    fragmentHost.id,
                    RssArticlesFragment(getString(R.string.search), searchUrl, key),
                    "rss_search_result"
                )
            }
        }
    }

    companion object {
        fun start(context: Context, sourceUrl: String, key: String? = null) {
            context.startActivity<RssSearchActivity> {
                putExtra("sourceUrl", sourceUrl)
                putExtra("key", key)
            }
        }
    }
}
