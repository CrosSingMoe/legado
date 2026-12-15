package io.legado.app.ui.book.read

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.help.http.okHttpClient
import io.legado.app.help.http.text
import io.legado.app.help.webView.PooledWebView
import io.legado.app.help.webView.WebViewPool
import io.legado.app.ui.book.read.config.ReaderSheetStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.dpToPx
import io.legado.app.utils.toastOnUi
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URL

/**
 * 划词搜索 WebView 弹窗（Compose 版）。
 *
 * 取代 dialog_selection_web_search.xml：搜索栏 / 引擎选择 / 进度条 Compose 化，
 * WebView 通过 AndroidView 复用 WebViewPool。
 */
class SelectionWebSearchDialog private constructor() : ComposeDialogFragment() {

    constructor(query: String) : this() {
        arguments = Bundle().apply {
            putString("query", query)
        }
    }

    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom
    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private lateinit var pooledWebView: PooledWebView
    private lateinit var webView: WebView
    private var currentEngineId: String = ""
    private var currentQuery: String = ""
    private var clearHistoryOnNextFinish = false
    private var currentSearchEngine: ContentSelectConfig.SearchEngine? = null
    private var currentSearchRootHost: String? = null
    private var webViewUserAgent: String = ""
    private var pendingShowAfterLoad = false

    private var queryText by mutableStateOf("")
    private var engines by mutableStateOf<List<ContentSelectConfig.SearchEngine>>(emptyList())
    private var progress by mutableIntStateOf(0)
    private var showProgress by mutableStateOf(false)

    override fun onAttach(context: Context) {
        super.onAttach(context)
        pooledWebView = WebViewPool.acquire(context)
        webView = pooledWebView.realWebView
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val height = (resources.displayMetrics.heightPixels * 0.9f).toInt()
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, height)
            window.setDimAmount(0.32f)
            window.attributes = window.attributes.apply { gravity = Gravity.BOTTOM }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val sheetPalette = ReaderSheetStyle.resolve(requireContext())
                val textColor = Color(sheetPalette.textColor)
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(sheetPalette.surface), shape)
                        .border(1.dp, Color(sheetPalette.stroke), shape)
                ) {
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
                                tint = textColor
                            )
                        }
                        OutlinedTextField(
                            value = queryText,
                            onValueChange = { queryText = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search),
                                    color = Color(sheetPalette.secondaryTextColor)
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { loadSearch(queryText) }
                            ),
                            shape = RoundedCornerShape(style.actionRadius),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = textColor,
                                unfocusedTextColor = textColor,
                                focusedContainerColor = Color(sheetPalette.panel),
                                unfocusedContainerColor = Color(sheetPalette.panel),
                                cursorColor = Color(sheetPalette.accentColor),
                                focusedBorderColor = Color(sheetPalette.accentColor).copy(alpha = 0.55f),
                                unfocusedBorderColor = Color(sheetPalette.stroke),
                                focusedPlaceholderColor = Color(sheetPalette.secondaryTextColor),
                                unfocusedPlaceholderColor = Color(sheetPalette.secondaryTextColor)
                            )
                        )
                        IconButton(onClick = { showMoreMenu() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_menu),
                                tint = textColor
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        engines.forEach { engine ->
                            EngineChip(
                                name = engine.name,
                                selected = engine.id == currentEngineId,
                                palette = sheetPalette
                            ) {
                                currentEngineId = engine.id
                                ContentSelectConfig.selectSearchEngine(requireContext(), engine.id)
                                loadSearch(queryText)
                            }
                        }
                    }
                    if (showProgress) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            color = Color(sheetPalette.accentColor),
                            trackColor = Color(sheetPalette.stroke).copy(alpha = 0.35f)
                        )
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { webView }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prepareWebView()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                pendingShowAfterLoad = true
                hideWebViewWhileLoading()
                showProgress = true
                progress = 8
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                showProgress = false
                injectHideCssRepeated()
                showWebViewAfterCss()
                if (clearHistoryOnNextFinish) {
                    clearHistoryOnNextFinish = false
                    webView.post { webView.clearHistory() }
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    showProgress = false
                    AppLog.putDebug(
                        "Selection web search load error " +
                            "url=${request.url} " +
                            "code=${error?.errorCode} " +
                            "desc=${error?.description}"
                    )
                }
                super.onReceivedError(view, request, error)
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                if (request?.isForMainFrame == true) {
                    AppLog.putDebug(
                        "Selection web search http error " +
                            "url=${request.url} " +
                            "status=${errorResponse?.statusCode}"
                    )
                }
                super.onReceivedHttpError(view, request, errorResponse)
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                return interceptSearchDocument(request)
                    ?: super.shouldInterceptRequest(view, request)
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress = newProgress
                if (newProgress >= 100) {
                    showProgress = false
                    showWebViewAfterCss()
                } else {
                    pendingShowAfterLoad = true
                    hideWebViewWhileLoading()
                    showProgress = true
                }
            }
        }
        currentQuery = arguments?.getString("query").orEmpty().trim()
        queryText = currentQuery
        currentEngineId = ContentSelectConfig.currentSearchEngine(requireContext()).id
        renderEngines()
        loadSearch(currentQuery)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun prepareWebView() {
        webView.run {
            stopLoading()
            clearHistory()
            setBackgroundColor(AndroidColor.TRANSPARENT)
            visibility = View.VISIBLE
            alpha = 0f
            isNestedScrollingEnabled = true
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                blockNetworkImage = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                textZoom = 100
                userAgentString = WebSettings.getDefaultUserAgent(requireContext())
            }
            webViewUserAgent = settings.userAgentString
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_MOVE,
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> Unit
                }
                false
            }
            resumeTimers()
            onResume()
        }
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.more_menu),
            labels = listOf(
                getString(R.string.refresh),
                getString(R.string.edit)
            )
        ) { index ->
            when (index) {
                0 -> webView.reload()
                1 -> showEngineManageDialog()
            }
        }
    }

    private fun showEngineManageDialog() {
        SelectionSearchEngineManageDialog {
            val list = ContentSelectConfig.searchEngines(requireContext())
            if (list.none { it.id == currentEngineId }) {
                currentEngineId = list.first().id
            }
            renderEngines()
            currentQuery.takeIf { it.isNotBlank() }?.let { loadSearch(it) }
        }.show(parentFragmentManager, "selectionSearchEngineManage")
    }

    private fun renderEngines() {
        engines = ContentSelectConfig.searchEngines(requireContext())
    }

    private fun loadSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            requireContext().toastOnUi(R.string.cannot_empty)
            return
        }
        currentQuery = query
        if (queryText != query) {
            queryText = query
        }
        val engine = ContentSelectConfig.searchEngines(requireContext())
            .firstOrNull { it.id == currentEngineId }
            ?: ContentSelectConfig.currentSearchEngine(requireContext()).also {
                currentEngineId = it.id
            }
        currentSearchEngine = engine
        currentSearchRootHost = rootHostOf(engine.url)
        clearHistoryOnNextFinish = true
        pendingShowAfterLoad = true
        hideWebViewWhileLoading()
        webView.loadUrl(ContentSelectConfig.buildSearchUrl(engine, query))
    }

    private fun hideWebViewWhileLoading() {
        if (!::webView.isInitialized) return
        webView.alpha = 0f
    }

    private fun showWebViewAfterCss() {
        if (!pendingShowAfterLoad || !::webView.isInitialized) return
        pendingShowAfterLoad = false
        injectHideCss()
        webView.postDelayed({
            if (isAdded && ::webView.isInitialized) {
                webView.alpha = 1f
            }
        }, 80L)
    }

    private fun injectHideCssRepeated() {
        injectHideCss()
        listOf(150L, 500L, 1200L).forEach { delay ->
            webView.postDelayed({
                if (isAdded && ::webView.isInitialized) {
                    injectHideCss()
                }
            }, delay)
        }
    }

    private fun injectHideCss() {
        val css = currentSearchEngine
            ?.takeIf { it.id == currentEngineId }
            ?.hideCss
            ?: ContentSelectConfig.searchEngines(requireContext())
                .firstOrNull { it.id == currentEngineId }
                ?.hideCss
            ?.takeIf { it.isNotBlank() }
            ?: return
        val js = """
            (function() {
                try {
                    var css = ${JSONObject.quote(css)};
                    var id = 'legado-selection-search-hide-css';
                    var style = document.getElementById(id);
                    if (!style) {
                        style = document.createElement('style');
                        style.id = id;
                        (document.head || document.documentElement).appendChild(style);
                    }
                    style.textContent = css;
                } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { result ->
            if (result == null) {
                AppLog.putDebug("Selection web search hideCss evaluateJavascript returned null")
            }
        }
    }

    private fun interceptSearchDocument(request: WebResourceRequest?): WebResourceResponse? {
        request ?: return null
        if (!request.isForMainFrame) return null
        if (!request.method.equals("GET", ignoreCase = true)) return null
        val engine = currentSearchEngine ?: return null
        val css = engine.hideCss?.takeIf { it.isNotBlank() } ?: return null
        val url = request.url?.toString().orEmpty()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return null
        }
        if (!matchesCurrentSearchHost(url)) {
            return null
        }
        return runCatching {
            val response = okHttpClient.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
                .newCall(buildInterceptRequest(url, request))
                .execute()
            response.use { res ->
                if (!res.isSuccessful || res.code == 204 || res.code == 205 || res.code == 304) {
                    return null
                }
                val body = res.body
                val contentType = body.contentType()
                val mimeType = contentType?.toString()?.substringBefore(";") ?: "text/html"
                if (!mimeType.contains("html", ignoreCase = true)) {
                    return null
                }
                val html = body.text()
                val injectedHtml = injectCssIntoHtml(html, css)
                val bytes = injectedHtml.toByteArray(contentType?.charset() ?: Charsets.UTF_8)
                val headers = res.headers.toMultimap()
                    .mapValues { it.value.joinToString(",") }
                    .toMutableMap()
                    .apply {
                        remove("content-length")
                        remove("Content-Length")
                        remove("content-encoding")
                        remove("Content-Encoding")
                    }
                WebResourceResponse(
                    mimeType,
                    contentType?.charset()?.name() ?: "UTF-8",
                    res.code,
                    res.message.ifBlank { "OK" },
                    headers,
                    ByteArrayInputStream(bytes)
                )
            }
        }.onFailure {
            AppLog.putDebug("Selection web search intercept failed url=$url error=${it.localizedMessage}")
        }.getOrNull()
    }

    private fun buildInterceptRequest(url: String, request: WebResourceRequest): Request {
        return Request.Builder()
            .url(url)
            .apply {
                request.requestHeaders.forEach { (key, value) ->
                    if (!key.equals("accept-encoding", true) &&
                        !key.equals("content-length", true) &&
                        value.isNotBlank()
                    ) {
                        header(key, value)
                    }
                }
                CookieManager.getInstance().getCookie(url)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { header("Cookie", it) }
                header("Accept-Encoding", "identity")
                webViewUserAgent.takeIf { it.isNotBlank() }
                    ?.let { header("User-Agent", it) }
            }
            .get()
            .build()
    }

    private fun injectCssIntoHtml(html: String, css: String): String {
        val style = """<style id="legado-selection-search-hide-css">${css.forHtmlStyle()}</style>"""
        val headOpen = Regex("<head(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
        headOpen.find(html)?.let { match ->
            return html.replaceRange(match.range, "${match.value}$style")
        }
        val htmlOpen = Regex("<html(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
        htmlOpen.find(html)?.let { match ->
            return html.replaceRange(match.range, "${match.value}<head>$style</head>")
        }
        return "$style$html"
    }

    private fun String.forHtmlStyle(): String {
        return replace(Regex("</style", RegexOption.IGNORE_CASE), "<\\/style")
    }

    private fun matchesCurrentSearchHost(url: String): Boolean {
        val expectedRoot = currentSearchRootHost ?: return false
        val actualRoot = rootHostOf(url) ?: return false
        return actualRoot == expectedRoot
    }

    private fun rootHostOf(url: String): String? {
        return runCatching {
            val host = URL(url).host.lowercase().trim('.')
            val parts = host.split('.').filter { it.isNotBlank() }
            if (parts.size >= 2) {
                "${parts[parts.size - 2]}.${parts.last()}"
            } else {
                host
            }
        }.getOrNull()
    }

    private fun handleBack() {
        if (!::webView.isInitialized || !webView.canGoBack()) {
            dismissAllowingStateLoss()
            return
        }
        val history = webView.copyBackForwardList()
        val previousIndex = history.currentIndex - 1
        val previousUrl = if (previousIndex >= 0) {
            history.getItemAtIndex(previousIndex)?.url.orEmpty()
        } else {
            ""
        }
        if (previousUrl.isBlank() || previousUrl == WebViewPool.BLANK_HTML) {
            dismissAllowingStateLoss()
        } else {
            webView.goBack()
        }
    }

    override fun onDestroyView() {
        clearHistoryOnNextFinish = false
        pendingShowAfterLoad = false
        currentSearchEngine = null
        currentSearchRootHost = null
        if (::webView.isInitialized) {
            webView.setOnTouchListener(null)
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
        }
        if (::pooledWebView.isInitialized) {
            WebViewPool.release(pooledWebView)
        }
        super.onDestroyView()
    }

    private companion object {
        const val MENU_REFRESH = 1
        const val MENU_EDIT = 2
    }
}

@androidx.compose.runtime.Composable
private fun EngineChip(
    name: String,
    selected: Boolean,
    palette: ReaderSheetStyle.Palette,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                Color(if (selected) palette.panelStrong else palette.panel)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = name,
            color = Color(if (selected) palette.accentColor else palette.secondaryTextColor),
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}
