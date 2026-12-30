package io.legado.app.ui.video

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.view.textclassifier.TextClassifier
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.shuyu.gsyvideoplayer.listener.GSYSampleCallBack
import io.legado.app.R
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.NestedScrollView
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.RssSource
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.help.WebCacheManager
import io.legado.app.help.book.addType
import io.legado.app.help.book.removeType
import io.legado.app.help.config.AppConfig
import io.legado.app.help.gsyVideo.VideoPlayer
import io.legado.app.help.webView.PooledWebView
import io.legado.app.help.webView.WebJsExtensions
import io.legado.app.help.webView.WebJsExtensions.Companion.getInjectionString
import io.legado.app.help.webView.WebJsExtensions.Companion.nameCache
import io.legado.app.help.webView.WebJsExtensions.Companion.nameJava
import io.legado.app.help.webView.WebJsExtensions.Companion.nameSource
import io.legado.app.help.webView.WebViewPool
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.model.VideoPlay
import io.legado.app.service.VideoPlayService
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.model.SourceCallBack
import io.legado.app.ui.association.OnLineImportActivity
import io.legado.app.ui.book.ShelfExitRequestGate
import io.legado.app.ui.book.changesource.ChangeBookSourceDialog
import io.legado.app.ui.book.info.BookInfoViewModel
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.favorites.RssFavoritesDialog
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.video.config.SettingsDialog
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.ui.widget.text.ScrollTextView
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.dpToPx
import io.legado.app.utils.gone
import io.legado.app.utils.invisible
import io.legado.app.utils.longSnackbar
import io.legado.app.utils.observeEvent
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.openUrl
import io.legado.app.utils.sendToClip
import io.legado.app.utils.setHtml
import io.legado.app.utils.setMarkdown
import io.legado.app.utils.setTintMutate
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.toggleSystemBar
import io.legado.app.utils.visible
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.glide.GlideImagesPlugin
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VideoPlayerActivity : VMBaseActivity<ComposeRootBinding, VideoPlayerViewModel>(),
    SettingsDialog.CallBack,
    RssFavoritesDialog.Callback,
    ChangeBookSourceDialog.CallBack {

    companion object {
        const val EXTRA_PREPARE_BOOK_INFO = "prepareBookInfo"
    }

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<VideoPlayerViewModel>()
    private val bookInfoViewModel by viewModels<BookInfoViewModel>()
    private val playerView: VideoPlayer by lazy {
        VideoPlayer(this).apply {
            id = R.id.playerView
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }
    private val introContainer: FrameLayout by lazy { FrameLayout(this) }
    private val introScrollView: NestedScrollView by lazy {
        NestedScrollView(this).apply { addView(introContainer) }
    }
    private val chaptersRv: RecyclerView by lazy { RecyclerView(this) }
    private val volumesRv: RecyclerView by lazy { RecyclerView(this) }
    private var titleState by mutableStateOf("")
    private var bottomPanelVisible by mutableStateOf(false)
    private var detailTabIndex by mutableIntStateOf(0)
    private var bookNameState by mutableStateOf("")
    private var authorState by mutableStateOf("")
    private var sourceTextState by mutableStateOf("")
    private var originTextState by mutableStateOf("")
    private var loginVisibleState by mutableStateOf(false)
    private var chaptersVisible by mutableStateOf(false)
    private var volumesVisible by mutableStateOf(false)
    private var starVisible by mutableStateOf(false)
    private var starFilled by mutableStateOf(false)
    private var customBtnVisible by mutableStateOf(false)
    private var playerHeightPx by mutableIntStateOf(-1)
    private val shelfExitRequestGate = ShelfExitRequestGate()
    private var initIntroView = false
    private val introTextView by lazy {
        initIntroView = true
        val inflater = LayoutInflater.from(this)
        val view = inflater.inflate(R.layout.view_book_intro, introContainer, false) as ScrollTextView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            view.revealOnFocusHint = false
        }
        view
    }
    private var pooledWebView: PooledWebView? = null
    private val imgAvailableWidth by lazy {
        val textView = introTextView
        textView.width - textView.paddingLeft - textView.paddingRight - 8.dpToPx()
    }
    private var initGetter = false
    private val glideImageGetter by lazy {
        initGetter = true
        GlideImageGetter(
            this,
            introTextView,
            lifecycle,
            imgAvailableWidth,
            VideoPlay.source?.getKey()
        )
    }

    private val textViewTagHandler by lazy {
        TextViewTagHandler(object : TextViewTagHandler.OnButtonClickListener {
            override fun onButtonClick(name: String, click: String) {
                viewModel.onButtonClick(this@VideoPlayerActivity, "info button $name" , click)
            }
        })
    }
    private var isNew = true
    private var isFullScreen = false
    private var preparedVideoStarted = false
    private var orientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val bookSourceEditResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                viewModel.upSource {
                    customBtnVisible = (VideoPlay.source as? BookSource)?.customButton == true
                }
            }
        }
    private val rssSourceEditResult =
        registerForActivityResult(StartActivityContract(RssSourceEditActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                viewModel.upSource()
            }
        }
    private val tocActivityResult = registerForActivityResult(TocActivityResult()) {
        it?.let {
            if (it[2] as Boolean) {
                VideoPlay.chapterInVolumeIndex = it[0] as Int
                val durChapterPos = it[1] as Int
                VideoPlay.durVolumeIndex = it[3] as Int
                VideoPlay.chapterInVolumeIndex = it[4] as Int
                VideoPlay.upEpisodes()
                VideoPlay.saveRead(durChapterPos)
                if (VideoPlay.episodes.isNullOrEmpty()) {
                    chaptersVisible = false
                } else {
                    chaptersVisible = true
                    val adapter = chaptersRv.adapter as? ChapterAdapter
                    adapter?.updateData(VideoPlay.episodes)
                }
                upView()
                VideoPlay.startPlay(playerView)
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initCompose()
        playerView.enlargeImageRes = R.drawable.ic_fullscreen
        isNew = intent.getBooleanExtra("isNew", true)
        setupPlayerView()
        setupDetailTabs()
        if (isNew) {
            intent.getStringExtra("videoUrl")?.let {
                VideoPlay.videoUrl = it
                VideoPlay.singleUrl = true
            }
            intent.getStringExtra("videoTitle")?.let {
                titleState = it
                VideoPlay.videoTitle = it
            }
            val sourceKey = intent.getStringExtra("sourceKey")
            val sourceType = intent.getIntExtra("sourceType", 0)
            val bookUrl = intent.getStringExtra("bookUrl")
            val record = intent.getStringExtra("record")
            VideoPlay.inBookshelf = intent.getBooleanExtra("inBookshelf", true)
            if (intent.getBooleanExtra(EXTRA_PREPARE_BOOK_INFO, false)) {
                if (!tryStartPreparedVideoFromCache(sourceKey, sourceType, bookUrl)) {
                    initView()
                    prepareVideoBook()
                }
            } else if (!VideoPlay.initSource(sourceKey, sourceType, bookUrl, record)) {
                finish()
                return
            } else {
                VideoPlay.startPlay(playerView)
                VideoPlay.saveRead()
                initView()
            }
        } else {
            VideoPlay.clonePlayState(playerView)
            playerView.setSurfaceToPlay()
            playerView.startAfterPrepared()
            titleState = VideoPlay.videoTitle.orEmpty()
            initView()
        }
        upView()
        onBackPressedDispatcher.addCallback(this) {
            if (isFullScreen) {
                toggleFullScreen()
                return@addCallback
            }
            finish()
        }
    }

    private fun tryStartPreparedVideoFromCache(
        sourceKey: String?,
        sourceType: Int,
        bookUrl: String?
    ): Boolean {
        if (sourceKey.isNullOrBlank() || bookUrl.isNullOrBlank()) return false
        if (!VideoPlay.initSource(sourceKey, sourceType, bookUrl, null)) return false
        if (VideoPlay.book == null || VideoPlay.toc.isNullOrEmpty()) return false
        intent.getStringExtra("videoTitle")?.takeIf { it.isNotBlank() }?.let {
            titleState = it
            VideoPlay.videoTitle = it
        } ?: run {
            titleState = VideoPlay.book?.name.orEmpty()
        }
        VideoPlay.startPlay(playerView)
        VideoPlay.saveRead()
        initView()
        return true
    }

    private fun initView() {
        viewModel.upStarMenuData.observe(this) { upStarMenu() }
        val book = VideoPlay.book
        if (book == null) {
            bottomPanelVisible = false
            return
        }
        bottomPanelVisible = true
        showBook(book)
        if (VideoPlay.episodes.isNullOrEmpty()) {
            chaptersVisible = false
        } else {
            chaptersVisible = true
            showToc(VideoPlay.episodes!!)
        }
        if (VideoPlay.volumes.isEmpty()) {
            volumesVisible = false
        } else {
            volumesVisible = true
            showVolumes(VideoPlay.volumes)
        }
        selectVideoDetailTab(detailTabIndex)
    }

    private fun setupDetailTabs() {
        selectVideoDetailTab(0)
    }

    private fun selectVideoDetailTab(index: Int) {
        detailTabIndex = index.coerceIn(0, 2)
    }

    private fun prepareVideoBook() {
        bookInfoViewModel.bookData.observe(this) { book ->
            if (preparedVideoStarted) {
                return@observe
            }
            titleState = book.name
            VideoPlay.book = book
            VideoPlay.source = bookInfoViewModel.bookSource
            VideoPlay.inBookshelf = bookInfoViewModel.inBookshelf
            initView()
        }
        bookInfoViewModel.chapterListData.observe(this) { chapters ->
            val book = bookInfoViewModel.getBook(false) ?: return@observe
            if (preparedVideoStarted || chapters.isEmpty()) {
                return@observe
            }
            preparedVideoStarted = true
            VideoPlay.book = book
            VideoPlay.source = bookInfoViewModel.bookSource
            VideoPlay.inBookshelf = bookInfoViewModel.inBookshelf
            VideoPlay.toc = chapters
            VideoPlay.volumes.clear()
            chapters.forEach { chapter ->
                if (chapter.isVolume) {
                    VideoPlay.volumes.add(chapter)
                }
            }
            VideoPlay.chapterInVolumeIndex = book.chapterInVolumeIndex
            VideoPlay.durVolumeIndex = book.durVolumeIndex
            VideoPlay.durChapterPos = book.durChapterPos
            VideoPlay.upEpisodes()
            lifecycleScope.launch(IO) {
                if (!VideoPlay.inBookshelf) {
                    book.addType(BookType.notShelf)
                }
                book.save()
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*chapters.toTypedArray())
            }
            SourceCallBack.callBackBook(
                SourceCallBack.START_READ,
                VideoPlay.source as? BookSource,
                book,
                VideoPlay.chapter
            )
            initView()
            upView()
            VideoPlay.startPlay(playerView)
            VideoPlay.saveRead()
        }
        bookInfoViewModel.initData(intent)
    }

    private fun showBook(book: Book) {
        bookNameState = book.name
        authorState = book.getRealAuthor()
        showBookIntro(book)
        showSourceInfo(book)
        setupSourceActions(book)
    }

    private fun showSourceInfo(book: Book) {
        val sourceName = when (val source = VideoPlay.source) {
            is BookSource -> source.bookSourceName.ifBlank { source.bookSourceUrl }
            is RssSource -> source.sourceName.ifBlank { source.sourceUrl }
            else -> book.origin
        }.ifBlank { getString(R.string.error_no_source) }
        sourceTextState = getString(R.string.origin_format, sourceName)
        originTextState = book.originName.ifBlank { book.origin }
    }

    private fun onChangeSourceClick() {
        val book = VideoPlay.book ?: return
        showDialogFragment(ChangeBookSourceDialog(book.name, book.author))
    }

    private fun onEditSourceClick() {
        val source = VideoPlay.source ?: return
        when (source) {
            is BookSource -> bookSourceEditResult.launch {
                putExtra("sourceUrl", source.getKey())
            }
            is RssSource -> rssSourceEditResult.launch {
                putExtra("sourceUrl", source.getKey())
            }
        }
    }

    private fun onLoginSourceClick() {
        val source = VideoPlay.source ?: return
        when (source) {
            is BookSource -> startActivity<SourceLoginActivity> {
                putExtra("bookType", BookType.video)
            }
            is RssSource -> startActivity<SourceLoginActivity> {
                putExtra("type", "rssSource")
                putExtra("key", source.getKey())
            }
        }
    }

    private fun setupSourceActions(book: Book) {
        val source = VideoPlay.source
        loginVisibleState = !source?.loginUrl.isNullOrBlank()
    }

    inner class CustomWebViewClient : WebViewClient() {
        private val jsStr = getInjectionString
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            request?.let {
                val uri = it.url
                return when (uri.scheme) {
                    "http", "https" -> false
                    "legado", "yuedu" -> {
                        startActivity<OnLineImportActivity> {
                            data = uri
                        }
                        true
                    }

                    else -> {
                        binding.composeView.longSnackbar(R.string.jump_to_another_app, R.string.confirm) {
                            openUrl(uri)
                        }
                        true
                    }
                }
            }
            return true
        }
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            view?.evaluateJavascript(jsStr, null)
        }
        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            view?.post {
                introContainer.requestLayout()
            }
        }
    }

    private fun showBookIntro(book: Book) {
        val intro = book.getDisplayIntro()
        if (intro?.startsWith("<useweb>") == true) {
            val lastIndex = intro.lastIndexOf("<")
            if (lastIndex < 8) {
                introTextView.text = intro
                return
            }
            val html = intro.substring(8, lastIndex)
            val pooledWebView = this.pooledWebView ?: let{
                val pooledWebView = WebViewPool.acquire(this)
                val webView = pooledWebView.realWebView
                webView.onResume()
                webView.webViewClient = CustomWebViewClient()
                webView.addJavascriptInterface(WebCacheManager, nameCache)
                VideoPlay.source?.let {
                    webView.addJavascriptInterface(it, nameSource)
                    val webJsExtensions = WebJsExtensions(it, null, webView)
                    webView.addJavascriptInterface(webJsExtensions, nameJava)
                }
                pooledWebView
            }
            val webView = pooledWebView.realWebView
            if (initIntroView || this.pooledWebView == null) {
                initIntroView = false
                this.pooledWebView = pooledWebView
                introContainer.removeAllViews()
                introContainer.addView(webView)
            }
            val bookUrl = VideoPlay.book?.bookUrl
                ?.takeIf { it.startsWith("http", true) }
                ?.substringBefore(",")
            webView.loadDataWithBaseURL(bookUrl, html, "text/html", "utf-8", bookUrl)
            return
        }
        if (!initIntroView || pooledWebView != null) {
            destroyWeb()
            introContainer.removeAllViews()
            introContainer.addView(introTextView)
        }
        if (intro.isNullOrBlank()) {
            return
        }
        val tvIntro = introTextView
        if (intro.startsWith("<usehtml>")) {
            val lastIndex = intro.lastIndexOf("<")
            if (lastIndex < 9) {
                tvIntro.text = intro
                return
            }
            val html = intro.substring(9, lastIndex)
            tvIntro.setHtml(
                html,
                glideImageGetter,
                textViewTagHandler,
                imgOnLongClickListener = {
                    showDialogFragment(PhotoDialog(it, VideoPlay.source?.getKey()))
                },
                imgOnClickListener = {
                    viewModel.onButtonClick(this@VideoPlayerActivity, "info image" , it)
                }
            )
        } else if (intro.startsWith("<md>")) {
            val lastIndex = intro.lastIndexOf("<")
            if (lastIndex < 4) {
                tvIntro.text = intro
                return
            }
            val mark = intro.substring(4, lastIndex)
            lifecycleScope.launch {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    tvIntro.setTextClassifier(TextClassifier.NO_OP)
                }
                val context = this@VideoPlayerActivity
                val markwon: Markwon
                val markdown = withContext(IO) {
                    markwon = Markwon.builder(context)
                        .usePlugin(
                            GlideImagesPlugin.create(
                                Glide.with(context)
                                    .applyDefaultRequestOptions(
                                        RequestOptions()
                                            .override(imgAvailableWidth)
                                            .encodeQuality(88)
                                    )
                            )
                        )
                        .usePlugin(HtmlPlugin.create())
                        .usePlugin(TablePlugin.create(context))
                        .build()
                    markwon.toMarkdown(mark)
                }
                tvIntro.setMarkdown(
                    markwon,
                    markdown,
                    imgOnLongClickListener = { source ->
                        showDialogFragment(PhotoDialog(source, VideoPlay.source?.getKey()))
                    }
                )
            }
        } else {
            tvIntro.text = intro
        }
    }

    private fun showToc(toc: List<BookChapter>) {
        val recyclerView = chaptersRv
        val layoutManager = LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
        recyclerView.layoutManager = layoutManager
        val adapter = ChapterAdapter(toc,VideoPlay.chapterInVolumeIndex, false) { chapter, index ->
            if (index != VideoPlay.chapterInVolumeIndex) {
                VideoPlay.chapterInVolumeIndex = index
                VideoPlay.saveRead(0)
                upEpisodesView()
                VideoPlay.startPlay(playerView)
            }
        }
        recyclerView.adapter = adapter
        scrollToDurChapter(recyclerView, VideoPlay.chapterInVolumeIndex)
    }

    private fun showVolumes(volumes: List<BookChapter>) {
        val recyclerView = volumesRv
        val layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        recyclerView.layoutManager = layoutManager
        val adapter = ChapterAdapter(volumes,VideoPlay.durVolumeIndex, true) { chapter, index ->
            if (index != VideoPlay.durVolumeIndex) {
                VideoPlay.durVolumeIndex = index
                VideoPlay.chapterInVolumeIndex = 0
                VideoPlay.upEpisodes()
                if (VideoPlay.episodes.isNullOrEmpty()) {
                    chaptersVisible = false
                } else {
                    chaptersVisible = true
                    val adapter = chaptersRv.adapter as? ChapterAdapter
                    adapter?.updateData(VideoPlay.episodes)
                }
                VideoPlay.saveRead(0)
                upVolumesView()
                VideoPlay.startPlay(playerView)
            }
        }
        recyclerView.adapter = adapter
        scrollToDurChapter(recyclerView, VideoPlay.durVolumeIndex)
    }

    private fun scrollToDurChapter(recyclerView: RecyclerView, index: Int) {
        recyclerView.postDelayed({
            val layoutManager = recyclerView.layoutManager as? LinearLayoutManager
            layoutManager?.scrollToPositionWithOffset(index.coerceAtLeast(0), 0)
            val adapter = recyclerView.adapter as? ChapterAdapter
            adapter?.updateSelectedPosition(index)
        }, 200)
    }

    override val oldBook: Book?
        get() = VideoPlay.book

    override fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>) {
        VideoPlay.book = book
        VideoPlay.source = source
        VideoPlay.toc = toc
        VideoPlay.volumes.clear()
        toc.forEach { chapter ->
            if (chapter.isVolume) {
                VideoPlay.volumes.add(chapter)
            }
        }
        VideoPlay.durVolumeIndex = book.durVolumeIndex
        VideoPlay.chapterInVolumeIndex = book.chapterInVolumeIndex
        VideoPlay.upEpisodes()
        initView()
        upView()
        VideoPlay.startPlay(playerView)
        VideoPlay.saveRead()
    }

    private fun upView() {
        upEpisodesView()
        upVolumesView()
    }

    private fun upEpisodesView() {
        if (!VideoPlay.episodes.isNullOrEmpty()) {
            scrollToDurChapter(chaptersRv, VideoPlay.chapterInVolumeIndex)
        }
    }

    private fun upVolumesView() {
        if (!VideoPlay.volumes.isEmpty()) {
            scrollToDurChapter(volumesRv, VideoPlay.durVolumeIndex)
        }
    }

    private fun toggleFullScreen() {
        isFullScreen = !isFullScreen
        toggleSystemBar(!isFullScreen)
        if (isFullScreen) {
            orientation = requestedOrientation
            requestedOrientation = if (VideoPlay.isPortraitVideo) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT //竖屏
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE //横屏
            }
            supportActionBar?.hide()
            bottomPanelVisible = false
            playerView.startWindowFullscreen(this, false, false)
        } else {
            requestedOrientation = orientation
            supportActionBar?.show()
            if (VideoPlay.book != null) {
                bottomPanelVisible = true
                selectVideoDetailTab(detailTabIndex)
            }
            playerView.postDelayed({
                playerView.backFromFull(this)
            }, if (VideoPlay.isPortraitVideo) 300 else 0)
            upView()
        }
    }


    @Suppress("DEPRECATION")
    @SuppressLint("SwitchIntDef")
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (isFullScreen) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            window.addFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
            when (newConfig.orientation) {
                Configuration.ORIENTATION_LANDSCAPE -> {
                    if (!VideoPlay.isPortraitVideo) {
                        toggleFullScreen()
                    }
                }
                Configuration.ORIENTATION_PORTRAIT -> {
                    if (VideoPlay.isPortraitVideo) {
                        toggleFullScreen()
                    }
                }
            }
        }
    }

    private fun initCompose() {
        binding.setContent {
            VideoContent()
        }
    }

    @Composable
    private fun VideoContent() {
        val bg = Color(backgroundColor)
        val primary = Color(primaryTextColor)
        val secondary = Color(secondaryTextColor)
        val accent = Color(accentColor)
        val panelShape = RoundedCornerShape(dimensionResource(R.dimen.ui_panel_radius))
        val panelBg = Color(ContextCompat.getColor(this, R.color.book_info_frost))
        val dividerColor = Color(ContextCompat.getColor(this, R.color.divider))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = null,
                            tint = primary
                        )
                    }
                    Text(
                        text = titleState,
                        color = primary,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (starVisible) {
                        IconButton(onClick = { onStarClick() }) {
                            Icon(
                                painter = painterResource(
                                    if (starFilled) R.drawable.ic_star else R.drawable.ic_star_border
                                ),
                                contentDescription = getString(
                                    if (starFilled) R.string.in_favorites else R.string.out_favorites
                                ),
                                tint = primary
                            )
                        }
                    }
                    if (customBtnVisible) {
                        IconButton(onClick = { onCustomBtnClick() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom),
                                contentDescription = getString(R.string.custom_button),
                                tint = primary
                            )
                        }
                    }
                    IconButton(onClick = { showOverflowMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = getString(R.string.more_menu),
                            tint = primary
                        )
                    }
                }
                val density = LocalDensity.current
                val heightPx = playerHeightPx
                AndroidView(
                    factory = { playerView },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (heightPx > 0) {
                                Modifier.height(with(density) { heightPx.toDp() })
                            } else {
                                Modifier.height(220.dp)
                            }
                        )
                )
                if (bottomPanelVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(panelShape)
                                .background(panelBg)
                                .border(1.dp, dividerColor, panelShape)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VideoDetailTab(
                                    modifier = Modifier.weight(1f),
                                    text = getString(R.string.book_info_tab_intro),
                                    selected = detailTabIndex == 0,
                                    secondary = secondary,
                                    accent = accent
                                ) { selectVideoDetailTab(0) }
                                VideoDetailTab(
                                    modifier = Modifier.weight(1f),
                                    text = getString(R.string.chapter_list),
                                    selected = detailTabIndex == 1,
                                    secondary = secondary,
                                    accent = accent
                                ) { selectVideoDetailTab(1) }
                                VideoDetailTab(
                                    modifier = Modifier.weight(1f),
                                    text = getString(R.string.book_info_tab_info),
                                    selected = detailTabIndex == 2,
                                    secondary = secondary,
                                    accent = accent
                                ) { selectVideoDetailTab(2) }
                            }
                            when (detailTabIndex) {
                                0 -> VideoIntroPanel(primary, secondary)
                                1 -> VideoTocPanel(primary)
                                else -> VideoInfoPanel(secondary, accent)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun VideoDetailTab(
        modifier: Modifier,
        text: String,
        selected: Boolean,
        secondary: Color,
        accent: Color,
        onClick: () -> Unit
    ) {
        Text(
            text = text,
            color = if (selected) accent else secondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = modifier
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp)
        )
    }

    @Composable
    private fun VideoIntroPanel(primary: Color, secondary: Color) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp)
        ) {
            Text(
                text = bookNameState,
                color = primary,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (authorState.isNotBlank()) {
                Text(
                    text = authorState,
                    color = secondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            AndroidView(
                factory = { introScrollView },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 8.dp)
            )
        }
    }

    @Composable
    private fun VideoTocPanel(primary: Color) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp)
        ) {
            if (volumesVisible) {
                AndroidView(
                    factory = { volumesRv },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (chaptersVisible) {
                    AndroidView(
                        factory = { chaptersRv },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
                IconButton(
                    onClick = {
                        VideoPlay.book?.bookUrl?.let {
                            tocActivityResult.launch(it)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chapter_list),
                        contentDescription = getString(R.string.chapter_list),
                        tint = primary
                    )
                }
            }
        }
    }

    @Composable
    private fun VideoInfoPanel(secondary: Color, accent: Color) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sourceTextState,
                    color = secondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                InfoActionButton(getString(R.string.change_book_source_action), accent) {
                    onChangeSourceClick()
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = originTextState,
                    color = secondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                InfoActionButton(getString(R.string.edit_source), accent) {
                    onEditSourceClick()
                }
            }
            if (loginVisibleState) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = getString(R.string.login),
                        color = secondary,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    InfoActionButton(getString(R.string.login), accent) {
                        onLoginSourceClick()
                    }
                }
            }
        }
    }

    @Composable
    private fun InfoActionButton(text: String, accent: Color, onClick: () -> Unit) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }

    private fun setupPlayerView() {
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels
        val layoutParams = playerView.layoutParams
        layoutParams.width = screenWidth
        val videoWidth = playerView.currentVideoWidth
        val videoHeight = playerView.currentVideoHeight
        val height = if (videoWidth > 0 && videoHeight > 0) (screenWidth * videoHeight / videoWidth) else (screenWidth * 9 / 16) //默认16:9
        //高度不超过一半屏幕
        playerHeightPx = if (height < screenHeight / 2) height else screenHeight / 2
        playerView.layoutParams = layoutParams
        playerView.isNeedOrientationUtils = false //关闭自带的屏幕方向控制
        playerView.fullscreenButton.setOnClickListener { toggleFullScreen() }
        playerView.setBackFromFullScreenListener { toggleFullScreen() }
        playerView.setVideoAllCallBack(object : GSYSampleCallBack() {
            @SuppressLint("SourceLockedOrientationActivity")
            override fun onPrepared(url: String?, vararg objects: Any?) {
                super.onPrepared(url, *objects)
                playerView.post {
                    val player = playerView.getCurrentPlayer()
                    if (VideoPlay.lockCurScreen &&  !player.getLockCurScreen()) {
                        player.lockTouchLogic()
                    }
                    //根据实际视频比例再次调整
                    val videoWidth = playerView.currentVideoWidth
                    val videoHeight = playerView.currentVideoHeight
                    if (videoWidth > 0 && videoHeight > 0) {
                        val layoutParams = playerView.layoutParams
                        val parentWidth = playerView.width
                        val aspectRatio = videoHeight.toFloat() / videoWidth.toFloat()
                        val isPortraitVideo = if (aspectRatio > 1.2) true else false
                        VideoPlay.isPortraitVideo = isPortraitVideo
                        if (isFullScreen && isPortraitVideo) {
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT //提前进入了全屏，并且默认横屏了，纠正回来
                            return@post
                        }
                        if (VideoPlay.startFull && VideoPlay.autoPlay && !isFullScreen) {
                            toggleFullScreen()
                            return@post
                        }
                        val height = (parentWidth * aspectRatio).toInt()
                        val displayMetrics = resources.displayMetrics
                        val screenHeight = displayMetrics.heightPixels
                        //高度不超过一半屏幕
                        playerHeightPx = if (height < screenHeight / 2) height else screenHeight / 2
                        playerView.layoutParams = layoutParams
                    }
                }
            }
        })
    }

    private fun upStarMenu() {
        if (VideoPlay.rssStar != null) {
            starVisible = true
            starFilled = true
        } else if (VideoPlay.rssRecord != null) {
            starVisible = true
            starFilled = false
        } else {
            starVisible = false
        }
        customBtnVisible = (VideoPlay.source as? BookSource)?.customButton == true
    }

    private fun onStarClick() {
        viewModel.addFavorite {
            VideoPlay.rssStar?.let { showDialogFragment(RssFavoritesDialog(it)) }
        }
    }

    private fun onCustomBtnClick() {
        (VideoPlay.source as? BookSource)?.let { source ->
            VideoPlay.book?.let { book ->
                SourceCallBack.callBackBtn(
                    this,
                    SourceCallBack.CLICK_CUSTOM_BUTTON,
                    source,
                    book,
                    VideoPlay.chapter,
                    BookType.video
                )
            }
        }
    }

    private fun showOverflowMenu() {
        val labels = mutableListOf<CharSequence>()
        val actions = mutableListOf<() -> Unit>()
        labels += getString(R.string.float_window)
        actions += { startFloatingWindow() }
        labels += getString(R.string.config_settings)
        actions += { showDialogFragment(SettingsDialog(this)) }
        if (!VideoPlay.source?.loginUrl.isNullOrBlank()) {
            labels += getString(R.string.login)
            actions += { onLoginSourceClick() }
        }
        labels += getString(R.string.copy_play_url)
        actions += {
            val url = VideoPlay.videoUrl
            if (url.isNullOrBlank()) {
                toastOnUi("暂无播放地址")
            } else {
                VideoPlay.book?.let {
                    SourceCallBack.callBackBtn(
                        this,
                        SourceCallBack.CLICK_COPY_PLAY_URL,
                        VideoPlay.source as? BookSource,
                        it,
                        VideoPlay.chapter,
                        BookType.video,
                        url
                    ) {
                        sendToClip(url)
                    }
                }
            }
        }
        labels += getString(R.string.open_other_video_player)
        actions += {
            val url = VideoPlay.videoUrl
            if (url.isNullOrBlank()) {
                toastOnUi("暂无播放地址")
            } else {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(url.toUri(), "video/*")
                }
                startActivity(intent)
            }
        }
        labels += getString(R.string.edit_book_source)
        actions += { onEditSourceClick() }
        labels += getString(R.string.log)
        actions += { showDialogFragment<AppLogDialog>() }
        showComposeActionListDialog(title = titleState, labels = labels) { index ->
            actions.getOrNull(index)?.invoke()
        }
    }

    private fun startFloatingWindow() {
        VideoPlay.savePlayState(playerView)
        // 启动悬浮窗服务
        val intent = Intent(this, VideoPlayService::class.java).apply {
            putExtra("isNew", false)
        }
        ContextCompat.startForegroundService(this, intent)
        playerView.needDestroy = false
        finish() //如果在播放器复刻前活动被销毁，会导致状态继承异常（这里服务创建很快，没发现异常）
    }

    override fun observeLiveBus() {

        observeEventSticky<String>(EventBus.VIDEO_SUB_TITLE) {
            titleState = it
        }

        observeEvent<ArrayList<Int>>(EventBus.UP_VIDEO_INFO) {
            it.forEach { value ->
                when (value) {
                    1 -> upEpisodesView()
                }
            }
        }

    }

    override fun finish() {
        if (isFinishing) return
        val book = VideoPlay.book ?: return super.finish()
        if (VideoPlay.inBookshelf) {
            callBackBookEnd()
            return super.finish()
        }
        if (!shelfExitRequestGate.tryBegin()) return
        if (!AppConfig.showAddToShelfAlert) {
            callBackBookEnd()
            viewModel.removeFromBookshelf { super.finish() }
        } else {
            val dialog = alert(title = getString(R.string.add_to_bookshelf)) {
                setMessage(getString(R.string.check_add_bookshelf, book.name))
                okButton {
                    VideoPlay.book?.removeType(BookType.notShelf)
                    VideoPlay.book?.save()
                    VideoPlay.inBookshelf = true
                    setResult(RESULT_OK)
                    callBackBookEnd()
                    super.finish()
                }
                noButton {
                    callBackBookEnd()
                    viewModel.removeFromBookshelf { super.finish() }
                }
            }
            dialog.setOnCancelListener { shelfExitRequestGate.cancel() }
        }
    }

    private fun callBackBookEnd() {
        SourceCallBack.callBackBook(SourceCallBack.END_READ, VideoPlay.source as BookSource?, VideoPlay.book, VideoPlay.chapter)
    }

    override fun updateFavorite(title: String?, group: String?) {
        viewModel.updateFavorite(title, group)
    }

    override fun deleteFavorite() {
        viewModel.delFavorite()
    }

    override fun onStart() {
        super.onStart()
        if (initGetter) {
            glideImageGetter.start()
        }
    }

    override fun onStop() {
        super.onStop()
        if (initGetter) {
            glideImageGetter.stop()
        }
    }

    override fun onDestroy() {
        destroyWeb()
        super.onDestroy()
        if (initGetter) {
            glideImageGetter.clear()
        }
        VideoPlay.saveRead()
        VideoPlay.stopLoading()
        playerView.getCurrentPlayer().release()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun destroyWeb() {
        pooledWebView?.let { WebViewPool.release(it) }
        pooledWebView = null
    }
}
