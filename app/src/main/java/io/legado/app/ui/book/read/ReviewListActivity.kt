package io.legado.app.ui.book.read

import android.os.Bundle
import androidx.activity.addCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.model.review.ReviewService
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 独立段评页：按书源 ruleReview 拉取当前章节的段评统计与详情。
 */
class ReviewListActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var book: Book? = null
    private var chapter: BookChapter? = null
    private var source: BookSource? = null

    private var loading by mutableStateOf(true)
    private var errorText by mutableStateOf<String?>(null)
    private var ruleMissing by mutableStateOf(false)
    private var summary by mutableStateOf<List<ReviewService.SummaryItem>>(emptyList())
    private var detailItem by mutableStateOf<ReviewService.SummaryItem?>(null)
    private var detailTitle by mutableStateOf<String?>(null)
    private var detailLoading by mutableStateOf(false)
    private var detail by mutableStateOf<List<ReviewService.ReviewItem>>(emptyList())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        onBackPressedDispatcher.addCallback(this) {
            if (detailItem != null) {
                detailItem = null
                detailTitle = null
                detail = emptyList()
            } else {
                finish()
            }
        }
        loadData()
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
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
                    IconButton(onClick = {
                        if (detailItem != null) {
                            detailItem = null
                            detailTitle = null
                            detail = emptyList()
                        } else {
                            finish()
                        }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = detailTitle ?: stringResource(R.string.review_page_title),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = {
                        val current = detailItem
                        if (current != null) {
                            openDetail(current)
                        } else {
                            loadData()
                        }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh_black_24dp),
                            contentDescription = stringResource(R.string.refresh),
                            tint = settings.primaryText
                        )
                    }
                }
                when {
                    ruleMissing -> CenterHint(
                        text = stringResource(R.string.review_rule_missing),
                        color = settings.secondaryText
                    )

                    loading || detailLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = settings.accent
                        )
                    }

                    else -> {
                        val error = errorText
                        if (error != null) {
                            CenterHint(text = error, color = settings.danger)
                        } else if (detailTitle != null) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(detail) { item ->
                                    ReviewItemCard(item, settings, depth = 0)
                                }
                            }
                        } else if (summary.isEmpty()) {
                            CenterHint(
                                text = stringResource(R.string.review_empty),
                                color = settings.secondaryText
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(summary) { item ->
                                    SummaryCard(item, settings) {
                                        openDetail(item)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadData() {
        loading = true
        errorText = null
        lifecycleScope.launch {
            val bookUrl = intent.getStringExtra("bookUrl")
            val chapterIndex = intent.getIntExtra("chapterIndex", -1)
            val loaded = withContext(Dispatchers.IO) {
                val b = bookUrl?.let { appDb.bookDao.getBook(it) } ?: return@withContext null
                val c = if (chapterIndex >= 0) {
                    appDb.bookChapterDao.getChapter(b.bookUrl, chapterIndex)
                } else {
                    b.durChapterIndex.let { appDb.bookChapterDao.getChapter(b.bookUrl, it) }
                }
                val s = appDb.bookSourceDao.getBookSource(b.origin)
                Triple(b, c, s)
            }
            if (loaded == null) {
                loading = false
                errorText = getString(R.string.review_fetch_failed)
                return@launch
            }
            book = loaded.first
            chapter = loaded.second
            source = loaded.third
            val rule = source?.ruleReview
            val jsReview = source?.isJsSource() == true
            if (!jsReview && (rule == null || !rule.enabled)) {
                ruleMissing = true
                loading = false
                return@launch
            }
            runCatching {
                ReviewService.fetchSummary(
                    source = source!!,
                    book = book!!,
                    chapter = chapter!!
                )
            }.onSuccess {
                summary = it
            }.onFailure {
                errorText = it.localizedMessage ?: getString(R.string.review_fetch_failed)
            }
            loading = false
        }
    }

    private fun openDetail(item: ReviewService.SummaryItem) {
        detailItem = item
        detailLoading = true
        detailTitle = getString(
            R.string.review_paragraph_item,
            item.paragraphIndex,
            item.count
        )
        detail = emptyList()
        lifecycleScope.launch {
            runCatching {
                ReviewService.fetchDetail(
                    source = source!!,
                    book = book!!,
                    chapter = chapter!!,
                    paragraphIndex = item.paragraphIndex,
                    paragraphData = item.paragraphData
                )
            }.onSuccess {
                detail = it
            }.onFailure {
                errorText = it.localizedMessage ?: getString(R.string.review_fetch_failed)
            }
            detailLoading = false
        }
    }

    @androidx.compose.runtime.Composable
    private fun CenterHint(text: String, color: androidx.compose.ui.graphics.Color) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = text, color = color, fontSize = 14.sp)
        }
    }

    @androidx.compose.runtime.Composable
    private fun SummaryCard(
        item: ReviewService.SummaryItem,
        settings: io.legado.app.ui.widget.compose.AppSettingPalette,
        onClick: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Color(settings.row),
                    RoundedCornerShape(settings.panelRadiusPx)
                )
                .clickable(onClick = onClick)
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.review_paragraph_item,
                    item.paragraphIndex,
                    item.count
                ),
                color = settings.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            item.paragraphData?.let { data ->
                Text(
                    text = data,
                    color = settings.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun ReviewItemCard(
        item: ReviewService.ReviewItem,
        settings: io.legado.app.ui.widget.compose.AppSettingPalette,
        depth: Int
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (depth * 12).dp)
                .background(
                    androidx.compose.ui.graphics.Color(settings.row),
                    RoundedCornerShape(settings.panelRadiusPx)
                )
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name ?: "",
                    color = settings.primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                item.badge?.let {
                    Text(
                        text = "  $it",
                        color = settings.accent,
                        fontSize = 11.sp
                    )
                }
            }
            Text(
                text = item.content.orEmpty(),
                color = settings.primaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item.replies.forEach { reply ->
            ReviewItemCard(reply, settings, depth + 1)
        }
    }
}
