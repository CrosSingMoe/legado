package io.legado.app.ui.code

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputEditText
import io.github.rosemoe.sora.event.PublishSearchResultEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.util.regex.RegexBackrefGrammar
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.EditorSearcher.SearchOptions
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.help.CacheManager
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.code.config.ChangeThemeDialog
import io.legado.app.ui.code.config.SettingsDialog
import io.legado.app.ui.widget.keyboard.KeyboardToolPop
import io.legado.app.utils.imeHeight
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.showComposeActionListDialog

class CodeEditActivity :
    VMBaseActivity<ComposeRootBinding, CodeEditViewModel>(),
    KeyboardToolPop.CallBack, ChangeThemeDialog.CallBack, SettingsDialog.CallBack {
    companion object {
        private var isInitialized = false
        private var findText = ""
        private var replaceText = ""
        private var isRegex = true
    }
    override val binding by lazy { ComposeRootBinding(this) }
    private val editor2 by lazy { CodeEditor(this) }
    private var searchVisible by mutableStateOf(false)
    private var replaceVisible by mutableStateOf(false)
    private var findTextState by mutableStateOf(findText)
    private var replaceTextState by mutableStateOf(replaceText)
    private var isRegexState by mutableStateOf(isRegex)
    private var searchResultText by mutableStateOf("")
    private var titleState by mutableStateOf("")
    override val viewModel by viewModels<CodeEditViewModel>()
    private val softKeyboardTool by lazy {
        KeyboardToolPop(this, lifecycleScope, binding.root, this)
    }
    private val editor: CodeEditor get() = editor2
    private val editorSearcher: EditorSearcher by lazy { editor.searcher }
    private var searchOptions: SearchOptions? = null
    private var menuSaveBtn: MenuItem? = null

    private val isDark
        get() = AppConfig.editTemeAuto && ThemeConfig.isDarkTheme()
    private var themeIndex = -1

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        softKeyboardTool.attachToWindow(window)
        editor.colorScheme = TextMateColorScheme2.create(ThemeRegistry.getInstance()) //先设置颜色,避免一开始的白屏
        viewModel.initData(intent) {
            editor.apply {
                viewModel.title?.let {
                    titleState = it
                }
                // IME 组合态和提交态同时触发配对时会出现 `())` 这类重复闭合
                getProps().autoCompletionOnComposing = false
                nonPrintablePaintingFlags = AppConfig.editNonPrintable
                setEditorLanguage(viewModel.language)
                upEdit(AppConfig.editFontScale, null, AppConfig.editAutoWrap)
                setText(viewModel.initialText)
                editable = viewModel.writable
                menuSaveBtn?.isVisible = viewModel.writable
                requestFocus()
                postDelayed({
                    val pos = cursor.indexer.getCharPosition(viewModel.cursorPosition)
                    setSelection(pos.line, pos.column, true)
                }, 360) // 进行延时,确保加载渲染完成,从而确保光标能显示跳转到长文本最后
            }
        }
        initComposeContent()
    }


    override fun onDestroy() {
        super.onDestroy()
        editorSearcher.stopSearch()
        editor.release()
    }

    /**
     * 使用super.finish(),防止循环回调
     * */
    private fun save(check: Boolean) {
        if (!viewModel.writable) return super.finish()
        val text = editor.text.toString()
        val cursorPos = editor.cursor?.left ?: 0
        when {
            text == viewModel.initialText -> {
                if (cursorPos > 0) {
                    val result = Intent().apply {
                        putExtra("cursorPosition", cursorPos)
                    }
                    setResult(RESULT_OK, result)
                }
                super.finish()
            }
            check -> {
                alert(R.string.exit) {
                    setMessage(R.string.exit_no_save)
                    positiveButton(R.string.yes)
                    negativeButton(R.string.no) {
                        if (cursorPos > 0) {
                            val result = Intent().apply {
                                putExtra("cursorPosition", cursorPos)
                            }
                            setResult(RESULT_OK, result)
                        }
                        super.finish()
                    }
                }
            }
            else -> {
                val result = Intent().apply {
                    // Keep large payloads out of Binder; some ROMs fail well under 1MB.
                    val bytes = text.toByteArray(Charsets.UTF_8).size
                    if (bytes > 100_000) {
                        val key = "code_edit_result_" + System.nanoTime()
                        CacheManager.putMemory(key, text)
                        putExtra("cacheKey", key)
                    } else {
                        putExtra("text", text)
                    }
                    putExtra("cursorPosition", cursorPos)
                }
                setResult(RESULT_OK, result)
                super.finish()
            }
        }
    }

    override fun upEdit(fontSize: Int?, autoComplete: Boolean?, autoWarp: Boolean?, editNonPrintable: Int?) {
        if (fontSize != null) {
            editor.setTextSize(fontSize.toFloat())
        }
        if (autoComplete != null) {
            viewModel.language?.isAutoCompleteEnabled = autoComplete
            editor.setEditorLanguage(viewModel.language)
        }
        if (autoWarp != null) {
            editor.isWordwrap = autoWarp
        }
        if (editNonPrintable != null) {
            editor.nonPrintablePaintingFlags = editNonPrintable
        }
    }

    override fun initTheme() {
        super.initTheme()
        if (!isInitialized) {
            viewModel.initSora()
            isInitialized = true
        }
        val index = if (isDark) {
            AppConfig.editThemeDark
        } else {
            AppConfig.editTheme
        }
        upTheme(index)
        themeIndex = index
    }

    override fun upTheme(index: Int) {
        if (themeIndex != index) {
            viewModel.loadTextMateThemes(index)
            editor.setEditorLanguage(viewModel.language) //每次更改颜色后需要再执行一次语言设置,防止切换主题后高亮颜色不正确
            themeIndex = index
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.code_edit_activity, menu)
        menuSaveBtn = menu.findItem(R.id.menu_save).apply {
            isVisible = viewModel.writable
        }
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.menu_auto_wrap)?.isChecked = AppConfig.editAutoWrap
        return super.onPrepareOptionsMenu(menu)
    }

    private fun setSearchOptions() {
        searchOptions =  SearchOptions(
            if (isRegex) SearchOptions.TYPE_REGULAR_EXPRESSION else SearchOptions.TYPE_NORMAL,
            !isRegex,
            RegexBackrefGrammar.DEFAULT
        )
    }

    private fun initComposeContent() {
        binding.setContent {
            CodeEditScreen()
        }
    }

    @androidx.compose.runtime.Composable
    private fun CodeEditScreen() {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize()
            .composeRootInsets()
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(onClick = { finish() }) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.back)
                    )
                }
                androidx.compose.material3.Text(
                    text = titleState,
                    modifier = androidx.compose.ui.Modifier.weight(1f),
                    fontSize = 18.sp,
                    maxLines = 1
                )
                if (viewModel.writable) {
                    androidx.compose.material3.IconButton(onClick = { save(false) }) {
                        androidx.compose.material3.Icon(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_save),
                            contentDescription = stringResource(R.string.action_save)
                        )
                    }
                }
                androidx.compose.material3.IconButton(onClick = { showCodeEditMenu() }) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(R.string.more_menu)
                    )
                }
            }
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { editor2 }
            )
            if (searchVisible) {
                CodeEditSearchPanel()
            }
        }
    }

    private fun showCodeEditMenu() {
        showComposeActionListDialog(
            title = getString(R.string.edit_code),
            labels = listOf(
                getString(R.string.search),
                getString(R.string.action_save),
                getString(R.string.change_theme),
                getString(R.string.format_code),
                getString(R.string.config_settings),
                getString(R.string.auto_wrap),
                getString(R.string.log)
            )
        ) { index ->
            when (index) {
                0 -> search()
                1 -> save(false)
                2 -> showDialogFragment(ChangeThemeDialog())
                3 -> viewModel.formatCode(editor)
                4 -> showDialogFragment(SettingsDialog(this, this))
                5 -> {
                    upEdit(autoWarp = !AppConfig.editAutoWrap)
                    putPrefBoolean(PreferKey.editAutoWrap, !AppConfig.editAutoWrap)
                }
                6 -> showDialogFragment<AppLogDialog>()
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun CodeEditSearchPanel() {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Color(themeCardColorOrDefault()))
                .padding(horizontal = 12.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Text(
                    text = stringResource(R.string.search_result),
                    fontSize = 14.sp
                )
                androidx.compose.material3.Text(
                    text = searchResultText,
                    modifier = androidx.compose.ui.Modifier.padding(start = 8.dp),
                    fontSize = 14.sp
                )
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.weight(1f))
                androidx.compose.material3.Switch(
                    checked = isRegexState,
                    onCheckedChange = {
                        isRegexState = it
                        isRegex = it
                        setSearchOptions()
                        searchTxt(findTextState)
                    }
                )
            }
            androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Text(text = stringResource(R.string.find), fontSize = 14.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = findTextState,
                    onValueChange = {
                        findTextState = it
                        findText = it
                        if (it.isNotEmpty()) searchTxt(it) else {
                            editorSearcher.stopSearch()
                            editor.invalidate()
                        }
                    },
                    modifier = androidx.compose.ui.Modifier.weight(1f),
                    singleLine = true
                )
                androidx.compose.material3.IconButton(onClick = { closeSearch() }) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_baseline_close),
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }
            if (replaceVisible) {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Text(text = stringResource(R.string.replace), fontSize = 14.sp)
                    androidx.compose.material3.OutlinedTextField(
                        value = replaceTextState,
                        onValueChange = {
                            replaceTextState = it
                            replaceText = it
                        },
                        modifier = androidx.compose.ui.Modifier.weight(1f),
                        singleLine = true
                    )
                    androidx.compose.material3.IconButton(onClick = { replaceVisible = false }) {
                        androidx.compose.material3.Icon(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_baseline_close),
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                }
            }
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.TextButton(onClick = {
                    if (editorSearcher.hasQuery()) editorSearcher.gotoPrevious()
                }) { androidx.compose.material3.Text(stringResource(R.string.btn_previous)) }
                androidx.compose.material3.TextButton(onClick = {
                    if (editorSearcher.hasQuery()) editorSearcher.gotoNext()
                }) { androidx.compose.material3.Text(stringResource(R.string.btn_next)) }
                androidx.compose.material3.TextButton(onClick = {
                    if (!replaceVisible) {
                        replaceVisible = true
                    } else if (editorSearcher.hasQuery()) {
                        editorSearcher.replaceCurrentMatch(replaceTextState)
                    }
                }) { androidx.compose.material3.Text(stringResource(R.string.replace)) }
                androidx.compose.material3.TextButton(onClick = {
                    if (editorSearcher.hasQuery()) editorSearcher.replaceAll(replaceTextState)
                }) { androidx.compose.material3.Text(stringResource(R.string.replace_all)) }
            }
        }
    }

    private fun closeSearch() {
        searchVisible = false
        replaceVisible = false
        editorSearcher.stopSearch()
        editor.requestFocus()
        editor.invalidate()
    }

    private fun search() {
        if (searchVisible) return
        setSearchOptions()
        editor.subscribeEvent(PublishSearchResultEvent::class.java) { event, _ ->
            if (event.editor == editor) {
                updateSearchResults()
            }
        }
        editor.subscribeEvent(SelectionChangeEvent::class.java) { event, _ ->
            if (event.cause == SelectionChangeEvent.CAUSE_SEARCH) {
                updateSearchResults()
            }
        }
        searchVisible = true
        findTextState = findText
        replaceTextState = replaceText
        searchTxt(findText)
    }

    private fun searchTxt(txt: String) {
        if (txt.isNotEmpty()) {
            try {
                searchOptions?.let {
                    editorSearcher.search(txt, it)
                }
            } catch (_: java.util.regex.PatternSyntaxException) {
                editorSearcher.stopSearch()
                editor.invalidate()
            }
        }
    }

    private fun updateSearchResults() {
        if (editorSearcher.hasQuery()) {
            val totalResults = editorSearcher.matchedPositionCount
            val currentPosition = editorSearcher.currentMatchedPositionIndex + 1
            searchResultText =
                "${if (currentPosition > 0) "$currentPosition/" else ""}$totalResults"
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_search -> search()
            R.id.menu_save -> save(false)
            R.id.menu_format_code -> viewModel.formatCode(editor)
            R.id.menu_change_theme -> showDialogFragment(ChangeThemeDialog())
            R.id.menu_config_settings -> showDialogFragment(SettingsDialog(this, this))
            R.id.menu_auto_wrap -> {
                item.isChecked = !AppConfig.editAutoWrap
                upEdit(autoWarp = !AppConfig.editAutoWrap)
                putPrefBoolean(PreferKey.editAutoWrap, !AppConfig.editAutoWrap)
            }
            R.id.menu_log -> showDialogFragment<AppLogDialog>()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    override fun finish() {
        save(true)
    }

    override fun helpActions(): List<SelectItem<String>> {
        return arrayListOf(
            SelectItem("书源教程", "ruleHelp"),
            SelectItem("订阅源教程", "rssRuleHelp"),
            SelectItem("js教程", "jsHelp"),
            SelectItem("正则教程", "regexHelp")
        )
    }

    override fun onHelpActionSelect(action: String) {
        when (action) {
            "ruleHelp" -> showHelp("ruleHelp")
            "rssRuleHelp" -> showHelp("rssRuleHelp")
            "jsHelp" -> showHelp("jsHelp")
            "regexHelp" -> showHelp("regexHelp")
        }
    }

    override fun sendText(text: String) {
        val view = window.decorView.findFocus()
        if (view is TextInputEditText) {
            var start = view.selectionStart
            var end = view.selectionEnd
            if (start > end) {
                val temp = start
                start = end
                end = temp
            }
            if (text.isNotEmpty()) {
                val edit = view.editableText//获取EditText的文字
                if (start < 0 || start >= edit.length) {
                    edit.append(text)
                } else {
                    edit.replace(start, end, text)//光标所在位置插入文字
                }
            }
        }
        else {
            editor.insertText(text, text.length)
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onUndoClicked() {
        editor.undo()
    }

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onRedoClicked() {
        editor.redo()
    }
}
