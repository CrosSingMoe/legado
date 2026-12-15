package io.legado.app.ui.dict

import android.os.Build
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.textclassifier.TextClassifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.data.entities.DictRule
import io.legado.app.help.GlideImageGetter
import io.legado.app.help.TextViewTagHandler
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.ui.widget.text.ScrollTextView
import io.legado.app.utils.dpToPx
import io.legado.app.utils.setHtml
import io.legado.app.utils.setMarkdown
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.glide.GlideImagesPlugin
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 词典弹窗（Compose 版）。
 *
 * 取代 dialog_dict.xml：Tab 栏 / 加载态 / 内容区改用 Compose，
 * HTML 与 Markdown 富文本仍交给 TextView（GlideImageGetter / Markwon）。
 */
class DictDialog private constructor() : ComposeDialogFragment() {

    constructor(word: String) : this() {
        arguments = Bundle().apply {
            putString("word", word)
        }
    }

    override val dialogSize: AppDialogSize = AppDialogSize.Wide

    private val viewModel by viewModels<DictViewModel>()
    private var word: String? = null

    private var dictRules by mutableStateOf<List<DictRule>>(emptyList())
    private var selectedIndex by mutableIntStateOf(-1)
    private var loading by mutableStateOf(false)
    private var content by mutableStateOf<DictContent>(DictContent.Plain(""))

    private var getterTextView: ScrollTextView? = null
    private var glideImageGetter: GlideImageGetter? = null

    private sealed interface DictContent {
        data class Plain(val text: String) : DictContent
        data class Html(val html: String, val rule: DictRule) : DictContent
        data class Markdown(val markdown: String, val rule: DictRule) : DictContent
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        word = arguments?.getString("word")
        if (word.isNullOrEmpty()) {
            toastOnUi(R.string.cannot_empty)
            dismissAllowingStateLoss()
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                LaunchedEffect(Unit) {
                    viewModel.initData { rules ->
                        dictRules = rules
                        if (rules.isNotEmpty()) {
                            selectedIndex = 0
                            loadDict(rules[0])
                        }
                    }
                }
                AppDialogFrame(
                    title = stringResource(R.string.dict),
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (dictRules.isNotEmpty()) {
                                DictTabRow(
                                    rules = dictRules,
                                    selectedIndex = selectedIndex,
                                    onSelect = { index ->
                                        if (index != selectedIndex) {
                                            selectedIndex = index
                                            loadDict(dictRules[index])
                                        }
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 420.dp)
                            ) {
                                DictContentView(
                                    content = content,
                                    style = style,
                                    onButtonClick = { rule, name, click ->
                                        viewModel.onButtonClick(rule, name, click)
                                    },
                                    onTextViewCreated = { textView ->
                                        getterTextView = textView
                                    },
                                    onImageLongClick = { source ->
                                        showDialogFragment(PhotoDialog(source))
                                    },
                                    onImageClick = { rule, click ->
                                        viewModel.onButtonClick(rule, "image", click)
                                    }
                                )
                                if (loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(42.dp),
                                        color = style.accent
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.close),
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() }
                        )
                    }
                )
            }
        }
    }

    private fun loadDict(rule: DictRule) {
        val currentWord = word ?: return
        loading = true
        content = DictContent.Plain("")
        viewModel.dict(rule, currentWord) { result ->
            loading = false
            content = parseDictContent(rule, result)
        }
    }

    private fun parseDictContent(rule: DictRule, result: String): DictContent {
        val contentTrimS = result.trimStart()
        if (contentTrimS.startsWith("<md>")) {
            val lastIndex = contentTrimS.lastIndexOf("<")
            if (lastIndex < 4) {
                return DictContent.Plain(contentTrimS)
            }
            return DictContent.Markdown(contentTrimS.substring(4, lastIndex), rule)
        }
        return DictContent.Html(result, rule)
    }

    @Composable
    private fun DictTabRow(
        rules: List<DictRule>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ) {
        val style = rememberAppDialogStyle()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            rules.forEachIndexed { index, rule ->
                val selected = index == selectedIndex
                Text(
                    text = rule.name,
                    color = if (selected) style.accent else style.secondaryText,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .clickable { onSelect(index) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }

    @Composable
    private fun DictContentView(
        content: DictContent,
        style: io.legado.app.ui.widget.compose.AppDialogStyle,
        onButtonClick: (DictRule, String, String) -> Unit,
        onTextViewCreated: (ScrollTextView) -> Unit,
        onImageLongClick: (String) -> Unit,
        onImageClick: (DictRule, String) -> Unit
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                ScrollTextView(ctx, null).apply {
                    setPadding(16.dpToPx(), 16.dpToPx(), 16.dpToPx(), 16.dpToPx())
                    movementMethod = LinkMovementMethod.getInstance()
                    setTextColor(requireContext().secondaryTextColor)
                    textSize = 15f
                    typeface = requireContext().uiTypeface()
                    onTextViewCreated(this)
                }
            },
            update = { textView ->
                if (textView.tag === content) {
                    return@AndroidView
                }
                textView.tag = content
                when (content) {
                    is DictContent.Plain -> {
                        textView.text = content.text
                    }
                    is DictContent.Markdown -> {
                        val markdownText = content.markdown
                        textView.text = ""
                        renderMarkdown(textView, markdownText, onImageLongClick)
                    }
                    is DictContent.Html -> {
                        val rule = content.rule
                        val html = content.html
                        val getter = obtainImageGetter(textView)
                        val tagHandler = TextViewTagHandler(object : TextViewTagHandler.OnButtonClickListener {
                            override fun onButtonClick(name: String, click: String) {
                                onButtonClick(rule, "button $name", click)
                            }
                        })
                        textView.setHtml(
                            html,
                            getter,
                            tagHandler,
                            imgOnLongClickListener = { source -> onImageLongClick(source) },
                            imgOnClickListener = { click -> onImageClick(rule, click) }
                        )
                    }
                }
            }
        )
    }

    private fun renderMarkdown(
        textView: ScrollTextView,
        markdownText: String,
        onImageLongClick: (String) -> Unit
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                textView.setTextClassifier(TextClassifier.NO_OP)
            }
            val pair = withContext(IO) {
                val markwon = Markwon.builder(requireContext())
                    .usePlugin(
                        GlideImagesPlugin.create(
                            Glide.with(requireContext())
                                .applyDefaultRequestOptions(
                                    RequestOptions()
                                        .override(availableWidth(textView))
                                        .encodeQuality(88)
                                )
                        )
                    )
                    .usePlugin(HtmlPlugin.create())
                    .usePlugin(TablePlugin.create(requireContext()))
                    .build()
                markwon to markwon.toMarkdown(markdownText)
            }
            textView.setMarkdown(
                pair.first,
                pair.second,
                imgOnLongClickListener = { source -> onImageLongClick(source) }
            )
        }
    }

    private fun availableWidth(textView: ScrollTextView): Int {
        val width = if (textView.width > 0) {
            textView.width
        } else {
            resources.displayMetrics.widthPixels
        }
        return (width - textView.paddingLeft - textView.paddingRight).coerceAtLeast(1)
    }

    private fun obtainImageGetter(textView: ScrollTextView): GlideImageGetter {
        val existing = glideImageGetter
        if (existing != null && getterTextView === textView) {
            return existing
        }
        existing?.clear()
        val getter = GlideImageGetter(
            requireContext(),
            textView,
            this@DictDialog.lifecycle,
            availableWidth(textView)
        )
        getterTextView = textView
        glideImageGetter = getter
        return getter
    }

    override fun onDestroyView() {
        super.onDestroyView()
        glideImageGetter?.clear()
        glideImageGetter = null
        getterTextView = null
    }
}
