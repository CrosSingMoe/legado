package io.legado.app.ui.book.read

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.ai.AiImagePromptRewriter
import io.legado.app.help.ai.AiImageService
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.glide.ImageLoader
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.PhotoView
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 阅读选中文字 AI 生图弹窗（Compose 版）。
 *
 * 取代 dialog_read_selection_image.xml。
 */
class ReadSelectionImageDialog private constructor() : ComposeDialogFragment() {

    constructor(prompt: String, paragraphIndex: Int, paragraphText: String) : this() {
        arguments = Bundle().apply {
            putString(EXTRA_PROMPT, prompt)
            putInt(EXTRA_PARAGRAPH_INDEX, paragraphIndex)
            putString(EXTRA_PARAGRAPH_TEXT, paragraphText)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    private var currentImage by mutableStateOf<AiGeneratedImage?>(null)
    private var generateJob: Job? = null
    private var promptText by mutableStateOf("")
    private var loading by mutableStateOf(false)
    private var optimizing by mutableStateOf(false)
    private var inserting by mutableStateOf(false)
    private var errorMessage by mutableStateOf<String?>(null)

    private val prompt: String
        get() = arguments?.getString(EXTRA_PROMPT).orEmpty()
    private val paragraphIndex: Int
        get() = arguments?.getInt(EXTRA_PARAGRAPH_INDEX, -1) ?: -1
    private val paragraphText: String
        get() = arguments?.getString(EXTRA_PARAGRAPH_TEXT).orEmpty()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        promptText = prompt
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        Text(
                            text = stringResource(R.string.ai_image_generate),
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(340.dp)
                            .background(
                                style.fieldSurface,
                                RoundedCornerShape(style.actionRadius)
                            )
                    ) {
                        val target = currentImage
                        if (target != null && !loading) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    PhotoView(ctx).apply {
                                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                                    }
                                },
                                update = { photoView ->
                                    if (photoView.tag != target.localPath) {
                                        photoView.tag = target.localPath
                                        ImageLoader.load(requireContext(), target.localPath)
                                            .error(R.drawable.image_loading_error)
                                            .into(photoView)
                                    }
                                }
                            )
                        }
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(42.dp),
                                color = style.accent
                            )
                        }
                        val error = errorMessage
                        if (!loading && error != null) {
                            Text(
                                text = error,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(18.dp),
                                color = style.secondaryText,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ai_image_prompt_hint),
                                color = style.secondaryText
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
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
                            unfocusedBorderColor = style.stroke,
                            focusedPlaceholderColor = style.secondaryText,
                            unfocusedPlaceholderColor = style.secondaryText
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val idle = !loading
                        DialogActionButton(
                            text = stringResource(R.string.ai_image_optimize_prompt),
                            enabled = idle && !optimizing,
                            style = style,
                            palette = palette,
                            onClick = { optimizePrompt() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        DialogActionButton(
                            text = stringResource(R.string.ai_image_regenerate),
                            enabled = idle,
                            style = style,
                            palette = palette,
                            onClick = { generateImage() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        DialogActionButton(
                            text = stringResource(R.string.ai_image_insert),
                            enabled = idle && !inserting && currentImage != null,
                            style = style,
                            palette = palette,
                            primary = true,
                            onClick = { insertCurrentImage() }
                        )
                    }
                }
            }
        }
    }

    private fun generateImage() {
        val content = promptText.trim()
        if (content.isBlank()) {
            showError(getString(R.string.ai_image_no_selection))
            return
        }
        generateJob?.cancel()
        currentImage = null
        errorMessage = null
        loading = true
        generateJob = lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AiImageService.generateAndStore(
                        content,
                        metadata = readSelectionMetadata()
                    )
                }
            }.onSuccess { image ->
                currentImage = image
                loading = false
                errorMessage = null
            }.onFailure { error ->
                showError(error.localizedMessage ?: getString(R.string.ai_image_generate_failed))
            }
        }
    }

    private fun optimizePrompt() {
        val content = promptText.trim()
        if (content.isBlank()) {
            showError(getString(R.string.ai_image_no_selection))
            return
        }
        optimizing = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AiImagePromptRewriter.rewrite(content, paragraphText)
                }
            }.onSuccess { rewritten ->
                promptText = rewritten
            }.onFailure { error ->
                showError(error.localizedMessage ?: getString(R.string.ai_image_generate_failed))
            }
            optimizing = false
        }
    }

    private fun insertCurrentImage() {
        val image = currentImage ?: return
        inserting = true
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    insertImageToCurrentChapter(image)
                }
            }.onSuccess { inserted ->
                if (inserted) {
                    ReadBook.clearTextChapter()
                    postEvent(EventBus.UP_CONFIG, arrayListOf(5))
                    toastOnUi(R.string.ai_image_inserted)
                    dismissAllowingStateLoss()
                } else {
                    showError(getString(R.string.ai_image_insert_failed))
                }
            }.onFailure { error ->
                showError(error.localizedMessage ?: getString(R.string.ai_image_insert_failed))
            }
            inserting = false
        }
    }

    private fun insertImageToCurrentChapter(image: AiGeneratedImage): Boolean {
        val book = ReadBook.book ?: return false
        val chapter = ReadBook.curTextChapter?.chapter ?: return false
        val rawContent = BookHelp.getContent(book, chapter).orEmpty()
        if (rawContent.isBlank()) return false
        val contentProcessor = ContentProcessor.get(book.name, book.origin)
        val lines = contentProcessor.getContent(book, chapter, rawContent, includeTitle = false)
            .textList
            .toMutableList()
        if (lines.isEmpty()) return false
        val targetIndex = paragraphIndex.takeIf { it in lines.indices }
            ?: findParagraphIndex(lines, paragraphText)
            ?: return false
        val imageTag = """<img src="${AiImageGalleryManager.imageUri(image.id)}">"""
        if (!lines[targetIndex].contains(imageTag)) {
            lines[targetIndex] = lines[targetIndex].trimEnd() + imageTag
            BookHelp.saveText(book, chapter, lines.joinToString("\n"))
        }
        AiImageGalleryManager.setFavorite(image.id, true, null)
        return true
    }

    private fun readSelectionMetadata(): AiImageGalleryManager.ImageMetadata {
        val book = ReadBook.book
        val chapter = ReadBook.curTextChapter?.chapter
        return AiImageGalleryManager.ImageMetadata(
            bookName = book?.name.orEmpty(),
            bookAuthor = book?.author.orEmpty(),
            chapterIndex = chapter?.index ?: ReadBook.durChapterIndex,
            chapterTitle = chapter?.title.orEmpty(),
            sourceType = AiImageGalleryManager.SOURCE_TYPE_READ_INSERT,
            sourceText = paragraphText
        )
    }

    private fun findParagraphIndex(lines: List<String>, target: String): Int? {
        val normalizedTarget = normalizeParagraph(target)
        if (normalizedTarget.isBlank()) return null
        return lines.indexOfFirst { line ->
            val normalizedLine = normalizeParagraph(line)
            normalizedLine == normalizedTarget ||
                normalizedLine.contains(normalizedTarget) ||
                normalizedTarget.contains(normalizedLine)
        }.takeIf { it >= 0 }
    }

    private fun normalizeParagraph(text: String): String {
        return text.replace(Regex("""\s+"""), "")
            .replace("\u3000", "")
            .trim()
    }

    private fun showError(message: String) {
        loading = false
        currentImage = null
        errorMessage = message
    }

    override fun onDestroyView() {
        generateJob?.cancel()
        super.onDestroyView()
    }

    companion object {
        private const val EXTRA_PROMPT = "prompt"
        private const val EXTRA_PARAGRAPH_INDEX = "paragraphIndex"
        private const val EXTRA_PARAGRAPH_TEXT = "paragraphText"
    }
}

@Composable
private fun DialogActionButton(
    text: String,
    enabled: Boolean,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    LegadoMiuixActionButton(
        text = text,
        palette = palette,
        onClick = {
            if (enabled) onClick()
        },
        modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
        primary = primary,
        cornerRadius = style.actionRadius,
        minWidth = 0.dp,
        minHeight = 38.dp,
        insidePadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    )
}
