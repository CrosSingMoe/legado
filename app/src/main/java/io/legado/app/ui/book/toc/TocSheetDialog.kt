package io.legado.app.ui.book.toc

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import io.legado.app.constant.EventBus
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.model.ReadBook
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.bookmark.BookmarkDialog
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.book.read.config.ReaderBottomSheetComposeDialogFragment
import io.legado.app.ui.book.read.config.ReaderBottomSheetFrame
import io.legado.app.ui.book.toc.rule.TxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.ProvideAppDialogPalette
import io.legado.app.utils.observeEvent
import io.legado.app.utils.showDialogFragment

/**
 * 阅读页底部抽屉版目录：目录 / 批注 / 书签三栏。
 *
 * 复用 [TocComposeScreen]，只把「点击后返回结果」从 Activity.setResult(Intent)
 * 换成 [TocSelection] 回调，交回宿主 [ReadBookActivity] 处理。
 */
class TocSheetDialog : ReaderBottomSheetComposeDialogFragment() {

    override val maxSheetHeightFraction: Float = 0.78f

    var bookUrl: String = ""

    private val viewModel: TocViewModel by viewModels()
    private var contentRefreshTick = mutableIntStateOf(0)
    private var cacheRefreshTick = mutableIntStateOf(0)

    private val exportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                1 -> viewModel.saveBookmark(uri)
                2 -> viewModel.saveBookmarkMd(uri)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        if (bookUrl.isNotBlank()) {
            viewModel.initBook(bookUrl)
        }
        observeEvent<Pair<Book, BookChapter>>(EventBus.SAVE_CONTENT) { (book, _) ->
            if (book.bookUrl == viewModel.bookUrl) {
                cacheRefreshTick.intValue++
            }
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ProvideAppDialogPalette {
                ReaderBottomSheetFrame(maxHeightFraction = maxSheetHeightFraction) { _ ->
                    TocComposeScreen(
                        bookUrl = bookUrl,
                        contentRefreshTick = contentRefreshTick.intValue,
                        cacheRefreshTick = cacheRefreshTick.intValue,
                        viewModel = viewModel,
                        onBack = { dismissAllowingStateLoss() },
                        onBookLoaded = { book -> viewModel.bookData.value = book },
                        onOpenChapter = { _, _, chapter ->
                            val host = activity as? ReadBookActivity
                            dismissAllowingStateLoss()
                            host?.openTocSelection(
                                TocSelection(
                                    chapterIndex = chapter.index,
                                    chapterUrl = chapter.url,
                                    chapterStartFragmentId = chapter.startFragmentId
                                )
                            )
                        },
                        onEditBookmark = { bookmark, position ->
                            showDialogFragment(BookmarkDialog(bookmark, position))
                        },
                        onShowTocRule = { book ->
                            showDialogFragment(
                                TxtTocRuleDialog(book?.tocUrl ?: viewModel.bookData.value?.tocUrl)
                            )
                        },
                        onUpdateToc = { book ->
                            viewModel.upBookTocRule(book) { error ->
                                contentRefreshTick.intValue++
                                if (ReadBook.book == book) {
                                    ReadBook.upMsg(
                                        error?.let { "LoadTocError:${it.localizedMessage}" }
                                    )
                                }
                            }
                        },
                        onExportBookmark = { exportDir.launch { requestCode = 1 } },
                        onExportBookmarkMd = { exportDir.launch { requestCode = 2 } },
                        onShowLog = { showDialogFragment<AppLogDialog>() },
                        onSelection = { selection ->
                            val host = activity as? ReadBookActivity
                            dismissAllowingStateLoss()
                            host?.openTocSelection(selection)
                        },
                        sheetMode = true
                    )
                }
                }
            }
        }
    }
}
