package io.legado.app.ui.book.read

import android.app.Application
import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.viewModels
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isLocal
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.ReadBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 内容编辑弹窗（Compose 版）。
 *
 * 取代 dialog_content_edit.xml：顶部标题/保存/重置/复制 + 全屏文本编辑区。
 */
class ContentEditDialog : ComposeDialogFragment() {

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by viewModels<ContentEditViewModel>()

    private var chapterTitle by mutableStateOf("")
    private var contentText by mutableStateOf("")
    private var textFieldValue by mutableStateOf(TextFieldValue(""))
    private var loading by mutableStateOf(false)
    private var saved = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        chapterTitle = ReadBook.curTextChapter?.title.orEmpty()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                val focusRequester = remember { FocusRequester() }
                var pendingFocus by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    viewModel.loadStateLiveData.observe(viewLifecycleOwner) { loading = it }
                    viewModel.initContent { content ->
                        contentText = content
                        textFieldValue = TextFieldValue(
                            text = content,
                            selection = TextRange(
                                ReadBook.durChapterPos.coerceIn(0, content.length)
                            )
                        )
                        pendingFocus = true
                    }
                }
                LaunchedEffect(pendingFocus) {
                    if (pendingFocus) {
                        pendingFocus = false
                        runCatching { focusRequester.requestFocus() }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(style.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = chapterTitle.ifBlank { stringResource(R.string.edit) },
                            modifier = Modifier
                                .weight(1f)
                                .clickable { editTitle() }
                                .padding(vertical = 8.dp),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.reset),
                            palette = palette,
                            onClick = {
                                viewModel.initContent(true) { content ->
                                    contentText = content
                                    textFieldValue = TextFieldValue(content)
                                    refreshCurrentChapter()
                                }
                            },
                            minWidth = 64.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 10.dp,
                                vertical = 8.dp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.copy_all),
                            palette = palette,
                            onClick = {
                                requireContext().sendToClip("$chapterTitle\n$contentText")
                            },
                            minWidth = 64.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 10.dp,
                                vertical = 8.dp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.action_save),
                            palette = palette,
                            primary = true,
                            onClick = {
                                save()
                                dismissAllowingStateLoss()
                            },
                            minWidth = 64.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 10.dp,
                                vertical = 8.dp
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        OutlinedTextField(
                            value = textFieldValue,
                            onValueChange = {
                                textFieldValue = it
                                contentText = it.text
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .focusRequester(focusRequester),
                            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                                color = style.primaryText,
                                fontFamily = style.bodyFontFamily
                            ),
                            shape = RoundedCornerShape(style.actionRadius),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = style.primaryText,
                                unfocusedTextColor = style.primaryText,
                                focusedContainerColor = style.fieldSurface,
                                unfocusedContainerColor = style.fieldSurface,
                                cursorColor = style.accent,
                                focusedBorderColor = style.accent.copy(alpha = 0.55f),
                                unfocusedBorderColor = style.stroke
                            )
                        )
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(48.dp),
                                color = style.accent
                            )
                        }
                    }
                }
            }
        }
    }

    private fun editTitle() {
        lifecycleScope.launch {
            val book = ReadBook.book ?: return@launch
            val chapter = withContext(IO) {
                appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
            } ?: return@launch
            editTitle(chapter)
        }
    }

    private fun editTitle(chapter: BookChapter) {
        showComposeTextInputDialog(
            title = getString(R.string.edit),
            initialValue = chapter.title,
            minLines = 1,
            maxLines = 1
        ) { value ->
            chapter.title = value
            lifecycleScope.launch {
                withContext(IO) {
                    chapter.update()
                }
                chapterTitle = chapter.getDisplayTitle()
                refreshCurrentChapter()
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        save()
    }

    private fun save() {
        if (saved) return
        saved = true
        val content = contentText
        Coroutine.async {
            val book = ReadBook.book ?: return@async
            val chapter = appDb.bookChapterDao
                .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@async
            BookHelp.saveText(book, chapter, content)
            refreshCurrentChapter()
        }
    }

    private fun refreshCurrentChapter() {
        ReadBook.clearTextChapter()
        postEvent(EventBus.UP_CONFIG, arrayListOf(5))
    }

    class ContentEditViewModel(application: Application) : BaseViewModel(application) {
        val loadStateLiveData = MutableLiveData<Boolean>()
        var content: String? = null

        fun initContent(reset: Boolean = false, success: (String) -> Unit) {
            execute {
                val book = ReadBook.book ?: return@execute null
                val chapter = appDb.bookChapterDao
                    .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                    ?: return@execute null
                if (reset) {
                    content = null
                    BookHelp.delContent(book, chapter)
                    if (!book.isLocal) ReadBook.bookSource?.let { bookSource ->
                        WebBook.getContentAwait(bookSource, book, chapter)
                    }
                }
                return@execute content ?: let {
                    val contentProcessor = ContentProcessor.get(book.name, book.origin)
                    val content = BookHelp.getContent(book, chapter) ?: return@let null
                    contentProcessor.getContent(book, chapter, content, includeTitle = false)
                        .toString()
                }
            }.onStart {
                loadStateLiveData.postValue(true)
            }.onSuccess {
                content = it
                success.invoke(it ?: "")
            }.onFinally {
                loadStateLiveData.postValue(false)
            }
        }
    }
}
