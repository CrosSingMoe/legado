package io.legado.app.ui.book.audio

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dirror.lyricviewx.LyricViewX
import com.dirror.lyricviewx.OnPlayClickListener
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.constant.Status
import io.legado.app.constant.Theme
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.removeType
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.ThemeStore.Companion.accentColor
import io.legado.app.lib.theme.view.ThemeSeekBar
import io.legado.app.model.AudioPlay
import io.legado.app.model.BookCover
import io.legado.app.model.SourceCallBack
import io.legado.app.model.inheritNotShelfStateFrom
import io.legado.app.model.resolveStoredBookshelfState
import io.legado.app.service.AudioPlayService
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.ShelfExitRequestGate
import io.legado.app.ui.book.audio.SliderPopup.Companion.SPEED
import io.legado.app.ui.book.audio.SliderPopup.Companion.TIMER
import io.legado.app.ui.book.audio.config.AudioSkipCredits
import io.legado.app.ui.book.cache.CacheManageViewModel
import io.legado.app.ui.book.changesource.ChangeBookSourceDialog
import io.legado.app.ui.book.read.config.DownloadChoiceDialog
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.ui.widget.seekbar.SeekBarChangeListener
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.dpToPx
import io.legado.app.utils.observeEvent
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.toDurationTime
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 音频播放（Compose 版）：自定义视图（封面 / 歌词 / SeekBar / 计时倍速按钮）用 AndroidView 挂进来
 */
@SuppressLint("ObsoleteSdkInt")
class AudioPlayActivity :
    VMBaseActivity<ComposeRootBinding, AudioPlayViewModel>(toolBarTheme = Theme.Dark),
    ChangeBookSourceDialog.CallBack,
    AudioPlay.CallBack {

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<AudioPlayViewModel>()
    private val cacheViewModel by viewModels<CacheManageViewModel>()
    private val timerSliderPopup by lazy { SliderPopup(this, TIMER) }
    private val speedControlPopup by lazy { SliderPopup(this, SPEED) }
    private var adjustProgress = false
    private var playMode = AudioPlay.PlayMode.LIST_END_STOP
    private var lyricOn = false
    private var oldLyric: String? = null
    private val shelfExitRequestGate = ShelfExitRequestGate()

    // ---- 原生视图（交给 AndroidView 显示） ----
    private lateinit var ivBg: ImageView
    private lateinit var ivCover: CircleImageView
    private lateinit var lyricViewX: LyricViewX
    private lateinit var playerProgress: ThemeSeekBar

    // ---- Compose 状态 ----
    private var titleState by mutableStateOf("")
    private var subTitleState by mutableStateOf("")
    private var durTimeState by mutableStateOf("00:00")
    private var allTimeState by mutableStateOf("00:00")
    private var isPlaying by mutableStateOf(false)
    private var timerText by mutableStateOf("")
    private var timerVisible by mutableStateOf(false)
    private var speedText by mutableStateOf("")
    private var speedVisible by mutableStateOf(false)
    private var loadingVisible by mutableStateOf(false)
    private var customBtnVisible by mutableStateOf(false)
    private var skipPrevEnabled by mutableStateOf(false)
    private var skipNextEnabled by mutableStateOf(false)

    private val tocActivityResult = registerForActivityResult(TocActivityResult()) {
        it?.let {
            if (it[0] != AudioPlay.book?.durChapterIndex
                || it[1] == 0
            ) {
                AudioPlay.skipTo(it[0] as Int)
            }
        }
    }
    private val sourceEditResult =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                viewModel.upSource()
            }
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        createViews()
        AudioPlay.register(this)
        viewModel.titleData.observe(this) { name ->
            titleState = name
            val lyric = AudioPlay.durChapter?.getVariable("lyric")?.takeIf { it.isNotBlank() }
            upLyric(lyric ?: AudioPlay.durLyric)
        }
        viewModel.coverData.observe(this) {
            upCover(it)
        }
        viewModel.customBtnListData.observe(this) { customBtnVisible = it }
        viewModel.initData(intent) {
        }
        initView()
    }

    private fun createViews() {
        ivBg = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        ivCover = CircleImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = getString(R.string.img_cover)
            borderColor = ContextCompat.getColor(this@AudioPlayActivity, R.color.accent)
            borderWidth = 2.dpToPx()
        }
        lyricViewX = LyricViewX(this).apply {
            visibility = View.GONE
        }
        playerProgress = ThemeSeekBar(this).apply {
            setProgressBackgroundTintList(
                ColorStateList.valueOf(
                    ContextCompat.getColor(this@AudioPlayActivity, R.color.md_dark_secondary)
                )
            )
        }
    }

    private fun initView() {
        observeEventSticky<AudioPlay.PlayMode>(EventBus.PLAY_MODE_CHANGED) {
            playMode = it
        }
        playerProgress.setOnSeekBarChangeListener(object : SeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                durTimeState = progress.toDurationTime()
            }

            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {
                adjustProgress = true
            }

            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {
                adjustProgress = false
                AudioPlay.adjustProgress(seekBar.progress)
            }
        })
        binding.setContent {
            AudioPlayContent()
        }
    }

    private fun menuImageButton(src: Int, desc: Int) = ImageButton(this).apply {
        layoutParams = android.widget.LinearLayout.LayoutParams(46.dpToPx(), 46.dpToPx())
        setBackgroundResource(R.drawable.selector_circle_btn_bg)
        contentDescription = getString(desc)
        val padding = 5.dpToPx()
        setPadding(padding, padding, padding, padding)
        setImageResource(src)
        setColorFilter(android.graphics.Color.WHITE)
    }

    private fun onCustomBtnClick() {
        AudioPlay.bookSource?.let { source ->
            AudioPlay.book?.let { book ->
                SourceCallBack.callBackBtn(
                    this,
                    SourceCallBack.CLICK_CUSTOM_BUTTON,
                    source,
                    book,
                    AudioPlay.durChapter,
                    BookType.audio
                )
            }
        }
    }

    private fun onChangeSourceClick() {
        AudioPlay.book?.let {
            showDialogFragment(ChangeBookSourceDialog(it.name, it.author))
        }
    }

    private fun showOverflowMenu() {
        val labels = mutableListOf<CharSequence>()
        val actions = mutableListOf<() -> Unit>()
        if (!AudioPlay.bookSource?.loginUrl.isNullOrBlank()) {
            labels += getString(R.string.login)
            actions += {
                startActivity<SourceLoginActivity> {
                    putExtra("bookType", BookType.audio)
                }
            }
        }
        labels += getString(R.string.copy_play_url)
        actions += {
            AudioPlay.book?.let {
                val url = AudioPlayService.url
                SourceCallBack.callBackBtn(
                    this,
                    SourceCallBack.CLICK_COPY_PLAY_URL,
                    AudioPlay.bookSource,
                    it,
                    AudioPlay.durChapter,
                    BookType.audio,
                    url
                ) {
                    sendToClip(url)
                }
            }
        }
        labels += getPlayModeTitle(playMode)
        actions += { AudioPlay.changePlayMode() }
        labels += getString(R.string.edit_book_source)
        actions += {
            AudioPlay.bookSource?.let {
                sourceEditResult.launch {
                    putExtra("sourceUrl", it.bookSourceUrl)
                }
            }
        }
        labels += getString(R.string.audio_play_wake_lock) +
                if (AppConfig.audioPlayUseWakeLock) " ✓" else ""
        actions += { AppConfig.audioPlayUseWakeLock = !AppConfig.audioPlayUseWakeLock }
        labels += getString(R.string.skip_book_credits)
        actions += {
            AudioPlay.book?.let {
                showDialogFragment(AudioSkipCredits.newInstance(it))
            }
        }
        labels += getString(R.string.log)
        actions += { showDialogFragment<AppLogDialog>() }
        showComposeActionListDialog(title = titleState, labels = labels) { index ->
            actions.getOrNull(index)?.invoke()
        }
    }

    @Composable
    private fun AudioPlayContent() {
        val bgColor = Color(ContextCompat.getColor(this, R.color.background))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            AndroidView(
                factory = { ivBg },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x90000000.toInt()))
            )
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
                            tint = Color.White
                        )
                    }
                    Text(
                        text = titleState,
                        color = Color.White,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (customBtnVisible) {
                        IconButton(onClick = { onCustomBtnClick() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_custom),
                                contentDescription = getString(R.string.custom_button),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = { onChangeSourceClick() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_exchange),
                            contentDescription = getString(R.string.change_origin),
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { showOverflowMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = getString(R.string.more_menu),
                            tint = Color.White
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (timerVisible) {
                        Text(
                            text = timerText,
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (speedVisible) {
                        Text(
                            text = speedText,
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
                AndroidView(
                    factory = { ivCover },
                    modifier = Modifier
                        .size(260.dp)
                        .align(Alignment.CenterHorizontally)
                )
                AndroidView(
                    factory = { lyricViewX },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                Text(
                    text = subTitleState,
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = durTimeState,
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    AndroidView(
                        factory = { playerProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(25.dp)
                            .padding(horizontal = 6.dp)
                    )
                    Text(
                        text = allTimeState,
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AndroidView(
                        factory = {
                            menuImageButton(R.drawable.ic_timer_black_24dp, R.string.set_timer).also { btn ->
                                btn.setOnClickListener {
                                    timerSliderPopup.showAsDropDown(btn, 0, (-100).dpToPx(), Gravity.TOP)
                                }
                            }
                        },
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        AndroidView(
                            factory = {
                                menuImageButton(R.drawable.ic_speed_control, R.string.speed_control).also { btn ->
                                    btn.setOnClickListener {
                                        speedControlPopup.showAsDropDown(btn, 0, (-100).dpToPx(), Gravity.TOP)
                                    }
                                }
                            },
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { AudioPlay.prev() },
                        enabled = skipPrevEnabled,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = getString(R.string.skip_previous),
                            tint = if (skipPrevEnabled) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { playButton() },
                                    onLongPress = { AudioPlay.stop() }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (loadingVisible) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(56.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                painter = painterResource(
                                    if (isPlaying) R.drawable.ic_pause_24dp else R.drawable.ic_play_24dp
                                ),
                                contentDescription = getString(R.string.audio_play),
                                tint = Color.Black
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { AudioPlay.next() },
                        enabled = skipNextEnabled,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = getString(R.string.skip_next),
                            tint = if (skipNextEnabled) Color.White else Color.White.copy(alpha = 0.3f)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { AudioPlay.book?.let { showAudioCacheRangeDialog(it) } },
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download_line),
                            contentDescription = getString(R.string.offline_cache),
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { AudioPlay.book?.let { tocActivityResult.launch(it.bookUrl) } },
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chapter_list),
                            contentDescription = getString(R.string.chapter_list),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    private fun showAudioCacheRangeDialog(book: Book) {
        val total = book.totalChapterNum.takeIf { it > 0 } ?: AudioPlay.simulatedChapterSize
        DownloadChoiceDialog.show(
            activity = this,
            defaultStart = (book.durChapterIndex + 1).coerceAtLeast(1),
            defaultEnd = total.coerceAtLeast(1)
        ) { rawStart, rawEnd ->
            lifecycleScope.launch {
                val start = rawStart.coerceAtLeast(1)
                val end = rawEnd.coerceAtLeast(start)
                val chapters = withContext(IO) {
                    appDb.bookChapterDao.getChapterList(book.bookUrl, start - 1, end - 1)
                }
                if (chapters.isEmpty()) {
                    toastOnUi(R.string.chapter_list_empty)
                    return@launch
                }
                kotlin.runCatching {
                    cacheViewModel.cacheAudioChapters(book, chapters)
                }.onSuccess { count ->
                    if (count > 0) {
                        toastOnUi(getString(R.string.cache_manage_audio_cache_started, count))
                    } else {
                        toastOnUi(R.string.cache_manage_batch_empty)
                    }
                }.onFailure {
                    toastOnUi(getString(R.string.cache_manage_cache_failed, it.localizedMessage))
                }
            }
        }
    }

    private fun getPlayModeTitle(mode: AudioPlay.PlayMode): String {
        return when (mode) {
            AudioPlay.PlayMode.LIST_END_STOP -> getString(R.string.play_mode)
            AudioPlay.PlayMode.SINGLE_LOOP -> getString(R.string.play_mode) + "：单章循环"
            AudioPlay.PlayMode.RANDOM -> getString(R.string.play_mode) + "：随机播放"
            AudioPlay.PlayMode.LIST_LOOP -> getString(R.string.play_mode) + "：列表循环"
        }
    }

    private fun upCover(path: String?) {
        BookCover.load(this, path, sourceOrigin = AudioPlay.bookSource?.bookSourceUrl) {
            BookCover.loadBlur(this, path, sourceOrigin = AudioPlay.bookSource?.bookSourceUrl)
                .into(ivBg)
        }.into(ivCover)
    }

    override fun upLyric(lyric: String?) {
        if (oldLyric == lyric) return
        oldLyric = lyric
        if (lyric.isNullOrBlank()) {
            lyricViewX.visibility = View.GONE
            return
        }
        lyricViewX.loadLyric(lyric)
        lyricViewX.visibility = View.VISIBLE
        if (lyricOn) {
            upLyricP(AudioPlay.durChapterPos)
        } else {
            lyricOn = true
            lyricViewX.apply {
                setNormalTextSize(50F)
                setCurrentTextSize(60F)
                setTimelineTextColor(accentColor)
                setDraggable(true, object : OnPlayClickListener {
                    override fun onPlayClick(time: Long): Boolean {
                        AudioPlay.adjustProgress(time.toInt())
                        playButton(false)
                        return true
                    }
                })
            }
            lyricViewX.postDelayed({
                upLyricP(AudioPlay.durChapterPos)
            }, 100)
        }
    }

    override fun upLyricP(position: Int) {
        lyricViewX.updateTime(position.toLong(), false)
    }

    private fun playButton(noLyr: Boolean = true) {
        val status = AudioPlay.status
        when (status) {
            Status.PLAY if noLyr -> {
                AudioPlay.pause(this)
            }
            Status.PAUSE -> {
                AudioPlay.resume(this)
            }
            else -> {
                AudioPlay.loadOrUpPlayUrl()
            }
        }
    }

    override val oldBook: Book?
        get() = AudioPlay.book

    override fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>) {
        if (book.isAudio) {
            viewModel.changeTo(source, book, toc)
        } else {
            AudioPlay.stop()
            lifecycleScope.launch {
                withContext(IO) {
                    val oldBook = AudioPlay.book
                    oldBook?.migrateTo(book, toc)
                    book.inheritNotShelfStateFrom(oldBook)
                    book.removeType(BookType.updateError)
                    oldBook?.delete()
                    appDb.bookDao.insert(book)
                }
                startActivityForBook(book) {
                    putExtra("inBookshelf", resolveStoredBookshelfState(book))
                }
                super.finish()
            }
        }
    }

    override fun finish() {
        if (isFinishing) return
        val book = AudioPlay.book ?: return super.finish()
        if (AudioPlay.inBookshelf) {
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
                    AudioPlay.book?.removeType(BookType.notShelf)
                    AudioPlay.book?.save()
                    SourceCallBack.callBackBook(SourceCallBack.ADD_BOOK_SHELF, AudioPlay.bookSource, AudioPlay.book)
                    AudioPlay.inBookshelf = true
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
        SourceCallBack.callBackBook(SourceCallBack.END_READ, AudioPlay.bookSource, AudioPlay.book, AudioPlay.durChapter)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (AudioPlay.status != Status.PLAY) {
            AudioPlay.stop()
        }
        AudioPlay.unregister(this)
    }

    @SuppressLint("SetTextI18n")
    override fun observeLiveBus() {
        observeEvent<Boolean>(EventBus.MEDIA_BUTTON) {
            if (it) {
                playButton()
            }
        }
        observeEventSticky<Int>(EventBus.AUDIO_STATE) {
            AudioPlay.status = it
            isPlaying = it == Status.PLAY
        }
        observeEventSticky<String>(EventBus.AUDIO_SUB_TITLE) {
            subTitleState = it
            skipPrevEnabled = AudioPlay.durChapterIndex > 0
            skipNextEnabled =
                AudioPlay.durChapterIndex < AudioPlay.simulatedChapterSize - 1
        }
        observeEventSticky<Int>(EventBus.AUDIO_SIZE) {
            playerProgress.max = it
            allTimeState = it.toDurationTime()
        }
        observeEventSticky<Int>(EventBus.AUDIO_PROGRESS) {
            if (!adjustProgress) playerProgress.progress = it
            durTimeState = it.toDurationTime()
        }
        observeEventSticky<Int>(EventBus.AUDIO_BUFFER_PROGRESS) {
            playerProgress.secondaryProgress = it
        }
        observeEventSticky<Float>(EventBus.AUDIO_SPEED) {
            if (it == 1f) {
                speedVisible = false
            } else {
                speedText = String.format(Locale.ROOT, "%.1fX", it)
                speedVisible = true
            }
        }
        observeEventSticky<Int>(EventBus.AUDIO_DS) {
            timerText = "${it}m"
            timerVisible = it > 0
        }
    }

    override fun upLoading(loading: Boolean) {
        runOnUiThread {
            loadingVisible = loading
        }
    }
}
