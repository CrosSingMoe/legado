package io.legado.app.ui.book.read.config

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.ParagraphRule
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ParagraphRuleProcessor
import io.legado.app.model.ReadBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.ui.association.ParagraphRuleImportPolicy
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getClipText
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.stackTraceStr
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 段落规则编辑（Compose 版），取代 activity_paragraph_rule_edit.xml。
 */
class ParagraphRuleEditActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var rule by mutableStateOf(ParagraphRule())
    private var loaded by mutableStateOf(false)
    private var editingField by mutableStateOf(-1)

    private val textEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val text = result.data?.getStringExtra("text")
                    ?: return@registerForActivityResult
                rule = when (editingField) {
                    0 -> rule.copy(script = text)
                    1 -> rule.copy(jsLib = text)
                    else -> rule
                }
            }
            editingField = -1
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        val id = intent.getLongExtra("id", 0L)
        lifecycleScope.launch {
            rule = withContext(Dispatchers.IO) { appDb.paragraphRuleDao.get(id) } ?: ParagraphRule()
            if (id > 0L && !ParagraphRuleImportPolicy.isEditable(rule)) {
                toastOnUi(R.string.large_config_read_only)
                finish()
                return@launch
            }
            loaded = true
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val colors = OutlinedTextFieldDefaults.colors(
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
                        text = stringResource(R.string.paragraph_rule),
                        modifier = Modifier.weight(1f),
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
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.action_save),
                        palette = palette.miuix,
                        primary = true,
                        onClick = { save() }
                    )
                }
                if (!loaded) {
                    Text(
                        text = stringResource(R.string.loading),
                        modifier = Modifier.padding(24.dp),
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
                        item {
                            Field(
                                label = stringResource(R.string.name),
                                value = rule.name,
                                colors = colors,
                                onChange = { rule = rule.copy(name = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.login_url),
                                value = rule.loginUrl,
                                colors = colors,
                                onChange = { rule = rule.copy(loginUrl = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.login_ui),
                                value = rule.loginUi,
                                colors = colors,
                                onChange = { rule = rule.copy(loginUi = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.auto_save_cookie),
                                checked = rule.enabledCookieJar,
                                onCheckedChange = {
                                    rule = rule.copy(enabledCookieJar = it)
                                }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.timeout_millisecond),
                                value = rule.validTimeout().toString(),
                                colors = colors,
                                onChange = {
                                    rule = rule.copy(
                                        timeoutMillisecond = it.toLongOrNull() ?: 3000L
                                    )
                                }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.paragraph_rule_script),
                                value = rule.script,
                                colors = colors,
                                minLines = 6,
                                onFullEdit = {
                                    editingField = 0
                                    openFullEdit(
                                        rule.script,
                                        getString(R.string.paragraph_rule_script)
                                    )
                                },
                                onChange = { rule = rule.copy(script = it) }
                            )
                        }
                        item {
                            Field(
                                label = "jsLib",
                                value = rule.jsLib,
                                colors = colors,
                                minLines = 4,
                                onFullEdit = {
                                    editingField = 1
                                    openFullEdit(rule.jsLib, "jsLib")
                                },
                                onChange = { rule = rule.copy(jsLib = it) }
                            )
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Field(
        label: String,
        value: String?,
        colors: androidx.compose.material3.TextFieldColors,
        minLines: Int = 1,
        onFullEdit: (() -> Unit)? = null,
        onChange: (String) -> Unit
    ) {
        val palette = rememberAppManagementPalette()
        Column {
            OutlinedTextField(
                value = value.orEmpty(),
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                minLines = minLines,
                maxLines = if (minLines > 1) 12 else 1,
                shape = RoundedCornerShape(10.dp),
                colors = colors
            )
            if (onFullEdit != null) {
                Text(
                    text = "全屏编辑",
                    modifier = Modifier
                        .padding(top = 2.dp, start = 4.dp),
                    color = palette.settings.accent,
                    fontSize = 12.sp
                )
            }
        }
    }

    private fun openFullEdit(text: String?, title: String) {
        textEditLauncher.launch(
            Intent(this, CodeEditActivity::class.java).apply {
                putExtra("text", text.orEmpty())
                putExtra("title", title)
            }
        )
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.paragraph_rule),
            labels = listOf(
                getString(R.string.debug),
                getString(R.string.copy_source),
                getString(R.string.paste_source),
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> debugRule()
                1 -> sendToClip(GSON.toJson(buildRule()))
                2 -> pasteRule()
                3 -> showHelp("paragraphRuleHelp")
            }
        }
    }

    private fun debugRule() {
        val debugRule = buildRule()
        lifecycleScope.launch {
            val pair = withContext(Dispatchers.IO) {
                val book = ReadBook.book ?: return@withContext null
                val chapters = appDb.bookChapterDao.getChapterList(book.bookUrl)
                book to chapters
            }
            val book = pair?.first
            val chapters = pair?.second.orEmpty()
            if (book == null) {
                toastOnUi(R.string.paragraph_rule_no_book_hint)
                return@launch
            }
            if (chapters.isEmpty()) {
                toastOnUi("No chapters")
                return@launch
            }
            val current = ReadBook.durChapterIndex
            val start = (current - 20).coerceAtLeast(0)
            val candidates = chapters.drop(start).take(80)
            val labels = candidates.map { chapter ->
                "${chapter.index + 1}. ${chapter.title}"
            }
            showComposeChoiceListDialog(getString(R.string.debug), labels) { index ->
                candidates.getOrNull(index)?.let { chapter ->
                    runDebugRule(debugRule, book, chapter)
                }
            }
        }
    }

    private fun runDebugRule(debugRule: ParagraphRule, book: Book, chapter: BookChapter) {
        lifecycleScope.launch {
            val message = kotlin.runCatching {
                withContext(Dispatchers.IO) {
                    val content = BookHelp.getContent(book, chapter) ?: run {
                        val source = ReadBook.bookSource
                            ?: throw IllegalStateException("No book source and no local cache")
                        WebBook.getContentAwait(source, book, chapter, needSave = false)
                    }
                    val debug = ParagraphRuleProcessor.debug(debugRule, book, chapter, content)
                    val result = debug.content
                    buildString {
                        appendLine("book: ${book.name}")
                        appendLine("chapter: ${chapter.title}")
                        appendLine("rawUrl: ${chapter.url}")
                        appendLine(
                            "absoluteUrl: ${
                                kotlin.runCatching { chapter.getAbsoluteURL() }.getOrNull().orEmpty()
                            }"
                        )
                        appendLine("paragraphs: ${result.split('\n').count { it.isNotBlank() }}")
                        appendLine("length: ${result.length}")
                        appendLine(
                            "imageTags: ${
                                Regex("<img\\b", RegexOption.IGNORE_CASE).findAll(result).count()
                            }"
                        )
                        appendLine()
                        appendLine("logs:")
                        if (debug.logs.isEmpty()) {
                            appendLine("(empty)")
                        } else {
                            debug.logs.forEach { appendLine(it) }
                        }
                        appendLine()
                        appendLine("result:")
                        append(result.take(4000))
                    }
                }
            }.getOrElse {
                "Paragraph rule debug failed:\n${it.localizedMessage ?: it}\n\n${it.stackTraceStr}"
            }
            showComposeConfirmDialog(
                title = getString(R.string.debug),
                message = message,
                showNegative = false,
                messageInContent = true,
                onPositive = {}
            )
        }
    }

    private fun pasteRule() {
        val raw = getClipText()
        val imported = GSON.fromJsonObject<ParagraphRule>(raw).getOrNull()
        if (imported == null) {
            toastOnUi(R.string.wrong_format)
            return
        }
        rule = imported.copy(
            id = rule.id,
            order = rule.order,
            updateTime = System.currentTimeMillis()
        )
        loaded = true
    }

    private fun buildRule(): ParagraphRule = rule.copy(
        name = rule.name.trim(),
        updateTime = System.currentTimeMillis()
    )

    private fun save() {
        val edited = buildRule()
        if (edited.name.isBlank() || edited.script.isBlank()) {
            toastOnUi(R.string.paragraph_rule_save_invalid)
            return
        }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                if (edited.id == 0L) {
                    val order = (appDb.paragraphRuleDao.maxOrder() ?: 0) + 1
                    appDb.paragraphRuleDao.insert(edited.copy(order = order))
                } else {
                    appDb.paragraphRuleDao.update(edited)
                }
            }
            setResult(Activity.RESULT_OK)
            finish()
        }
    }
}
