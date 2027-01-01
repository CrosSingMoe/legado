package io.legado.app.ui.book.read.config

import android.os.Bundle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.google.gson.reflect.TypeToken
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookParagraphRule
import io.legado.app.data.entities.ParagraphRule
import io.legado.app.data.entities.ParagraphRuleVar
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.importHttpClient as okHttpClient
import io.legado.app.model.ReadBook
import io.legado.app.ui.association.ParagraphRuleImportPolicy
import io.legado.app.ui.association.ParagraphRulePackageParser
import io.legado.app.ui.association.readLimitedImportText
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.readBytes
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 段落规则管理（Compose 版）：AppManagementScaffold + LazyColumn + 拖拽排序
 */
class ParagraphRuleManageActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private val rulesState = mutableStateListOf<ParagraphRule>()
    private var summaryText by mutableStateOf("")

    private var bookUrl: String? = null
    private var book: Book? = null
    private var enabledIds: Set<Long> = emptySet()
    private var refreshOnResume = false

    private val importDoc = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            lifecycleScope.launch {
                kotlin.runCatching {
                    val bytes = uri.readBytes(
                        this@ParagraphRuleManageActivity,
                        ParagraphRuleImportPolicy.MAX_PACKAGE_BYTES
                    )
                    parseImportedRules(bytes.toString(Charsets.UTF_8))
                }.onSuccess { rules ->
                    if (rules.isEmpty()) {
                        toastOnUi(R.string.wrong_format)
                    } else {
                        withContext(Dispatchers.IO) { insertImportedRules(rules) }
                        load()
                        toastOnUi(R.string.success)
                    }
                }.onFailure {
                    toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
                }
            }
        }
    }

    private val exportRuleResult = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            val url = uri.toString()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                showComposeConfirmDialog(
                    title = getString(R.string.upload_url),
                    message = url,
                    positiveText = getString(R.string.copy_text),
                    negativeText = getString(R.string.cancel),
                    onPositive = {
                        sendToClip(url)
                        toastOnUi(R.string.copy_complete)
                    }
                )
            } else {
                toastOnUi(R.string.export_success)
            }
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        bookUrl = intent.getStringExtra("bookUrl") ?: ReadBook.book?.bookUrl
        book = bookUrl?.let { appDb.bookDao.getBook(it) }
        initView()
        load()
    }

    override fun onResume() {
        super.onResume()
        if (refreshOnResume) {
            refreshOnResume = false
            refreshReadBookIfNeeded()
        }
        load()
    }

    private fun initView() {
        binding.setContent {
            AppManagementScaffold(
                title = getString(R.string.paragraph_rule_manage),
                selectedCount = 0,
                totalCount = rulesState.size,
                onBack = { finish() },
                topActions = listOf(
                    AppManagementAction(
                        text = getString(R.string.add),
                        iconRes = R.drawable.ic_add,
                        onClick = { showAddActions() }
                    ),
                    AppManagementAction(
                        text = getString(R.string.more_menu),
                        iconRes = R.drawable.ic_more_vert,
                        menuActions = {
                            listOf(
                                AppManagementMenuAction(getString(R.string.import_str)) {
                                    showImportActions()
                                },
                                AppManagementMenuAction(getString(R.string.help)) {
                                    showHelp("paragraphRuleHelp")
                                }
                            )
                        }
                    )
                )
            ) { palette ->
                ParagraphRuleList(
                    rules = rulesState,
                    summary = summaryText,
                    palette = palette,
                    enabledIds = enabledIds,
                    onToggle = ::toggle,
                    onClick = ::showActions,
                    menuActions = ::ruleMenuActions,
                    onReorder = ::persistOrder
                )
            }
        }
    }

    private fun showAddActions() {
        showComposeChoiceListDialog(
            title = getString(R.string.paragraph_rule_manage),
            labels = listOf(getString(R.string.add), getString(R.string.import_str), getString(R.string.import_on_line))
        ) { index ->
            when (index) {
                0 -> openEditRule()
                1 -> launchImportFile()
                2 -> showImportUrlDialog()
            }
        }
    }

    private fun showImportActions() {
        showComposeChoiceListDialog(
            title = getString(R.string.import_str),
            labels = listOf(getString(R.string.import_str), getString(R.string.import_on_line))
        ) { index ->
            when (index) {
                0 -> launchImportFile()
                1 -> showImportUrlDialog()
            }
        }
    }

    private fun launchImportFile() {
        importDoc.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.import_str)
            allowExtensions = arrayOf("json")
        }
    }

    private fun showImportUrlDialog() {
        showComposeTextInputDialog(
            title = getString(R.string.import_on_line),
            hint = "https://...",
            onPositive = { value ->
                val url = value.trim()
                if (url.isNotEmpty()) importRulesFromUrl(url)
            }
        )
    }

    private fun importRulesFromUrl(url: String) {
        lifecycleScope.launch {
            kotlin.runCatching {
                val text = withContext(Dispatchers.IO) {
                    okHttpClient.newCallResponseBody { url(url) }.use {
                        it.readLimitedImportText(ParagraphRuleImportPolicy.MAX_PACKAGE_BYTES)
                    }
                }
                parseImportedRules(text)
            }.onSuccess { rules ->
                if (rules.isEmpty()) {
                    toastOnUi(R.string.wrong_format)
                } else {
                    withContext(Dispatchers.IO) { insertImportedRules(rules) }
                    load()
                    toastOnUi(R.string.success)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun load() {
        lifecycleScope.launch {
            val rules = withContext(Dispatchers.IO) {
                bookUrl?.let { enabledIds = appDb.paragraphRuleDao.enabledRuleIdsForBook(it).toSet() }
                appDb.paragraphRuleDao.all()
            }
            rulesState.clear()
            rulesState.addAll(rules)
            summaryText = when {
                bookUrl == null -> getString(R.string.paragraph_rule_no_book_hint)
                rules.isEmpty() -> getString(R.string.paragraph_rule_empty)
                else -> getString(R.string.paragraph_rule_manage_summary)
            }
        }
    }

    private fun toggle(rule: ParagraphRule, enable: Boolean) {
        val url = bookUrl
        if (url == null) {
            toastOnUi(R.string.paragraph_rule_no_book_hint)
            return
        }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                if (enable) {
                    appDb.paragraphRuleDao.insertBookRule(
                        BookParagraphRule(url, rule.id, true, rulesState.indexOfFirst { it.id == rule.id })
                    )
                } else {
                    appDb.paragraphRuleDao.deleteBookRule(url, rule.id)
                }
            }
            refreshReadBookIfNeeded()
            load()
        }
    }

    private fun login(rule: ParagraphRule) {
        refreshOnResume = true
        startActivity<SourceLoginActivity> {
            putExtra("bookType", -1)
            putExtra("type", "paragraphRule")
            putExtra("key", rule.id.toString())
            bookUrl?.let { putExtra("bookUrl", it) }
            putExtra("chapterIndex", ReadBook.durChapterIndex)
        }
    }

    private fun openEditRule(ruleId: Long? = null) {
        refreshOnResume = true
        startActivity<ParagraphRuleEditActivity> {
            ruleId?.let { putExtra("id", it) }
        }
    }

    private fun showActions(rule: ParagraphRule) {
        val editable = ParagraphRuleImportPolicy.isEditable(rule)
        val actions = buildList {
            if (editable) add(Action.EDIT)
            add(Action.EXPORT)
            if (editable) {
                add(Action.COPY)
                add(Action.VARS)
            }
            add(Action.DELETE)
        }
        val title = if (editable) rule.displayName() else "${rule.displayName()} · ${getString(R.string.read_only)}"
        showComposeChoiceListDialog(title, actions.map { getString(it.titleRes) }) { index ->
            when (actions.getOrNull(index)) {
                Action.EDIT -> openEditRule(rule.id)
                Action.EXPORT -> exportRule(rule)
                Action.COPY -> sendToClip(serializeRule(rule))
                Action.VARS -> editVars(rule)
                Action.DELETE -> deleteRule(rule)
                null -> Unit
            }
        }
    }

    /** 行尾更多菜单（登录 + 编辑/导出/复制/变量/删除） */
    private fun ruleMenuActions(rule: ParagraphRule): List<AppManagementMenuAction> {
        val editable = ParagraphRuleImportPolicy.isEditable(rule)
        return buildList {
            add(AppManagementMenuAction(getString(R.string.login)) { login(rule) })
            if (editable) {
                add(AppManagementMenuAction(getString(R.string.edit)) { openEditRule(rule.id) })
            }
            add(AppManagementMenuAction(getString(R.string.export_str)) { exportRule(rule) })
            if (editable) {
                add(AppManagementMenuAction(getString(R.string.copy_rule)) { sendToClip(serializeRule(rule)) })
                add(AppManagementMenuAction(getString(R.string.paragraph_rule_vars)) { editVars(rule) })
            }
            add(AppManagementMenuAction(getString(R.string.delete), danger = true) { deleteRule(rule) })
        }
    }

    private fun editVars(rule: ParagraphRule) {
        lifecycleScope.launch {
            val raw = withContext(Dispatchers.IO) {
                GSON.toJson(appDb.paragraphRuleDao.vars(rule.id).associate { it.name to it.value })
            }
            showComposeTextInputDialog(
                title = getString(R.string.paragraph_rule_vars),
                hint = getString(R.string.paragraph_rule_vars_json),
                initialValue = raw,
                onPositive = { text -> saveVars(rule.id, text) }
            )
        }
    }

    private fun saveVars(ruleId: Long, raw: String) {
        lifecycleScope.launch {
            kotlin.runCatching {
                val type = object : TypeToken<Map<String, String>>() {}.type
                val values: Map<String, String> = if (raw.isBlank()) emptyMap() else GSON.fromJson(raw, type)
                withContext(Dispatchers.IO) {
                    appDb.paragraphRuleDao.deleteVars(ruleId)
                    values.forEach { (key, value) ->
                        appDb.paragraphRuleDao.putVar(ParagraphRuleVar(ruleId, key, value))
                    }
                }
            }.onSuccess {
                toastOnUi(R.string.success)
                refreshReadBookIfNeeded()
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun parseImportedRules(raw: String): List<ParagraphRule> {
        return ParagraphRulePackageParser.parse(raw).entries.map { it.rule }
    }

    private fun insertImportedRules(rules: List<ParagraphRule>) {
        var order = (appDb.paragraphRuleDao.maxOrder() ?: 0) + 1
        rules.forEach { imported ->
            val rule = imported.copy(id = 0L, order = order++, updateTime = System.currentTimeMillis())
            appDb.paragraphRuleDao.insert(rule)
        }
    }

    private fun exportRule(rule: ParagraphRule) {
        exportRuleResult.launch {
            mode = HandleFileContract.EXPORT
            fileData = HandleFileContract.FileData(
                "paragraphRule-${rule.displayName()}.json",
                serializeRule(rule).toByteArray(),
                "application/json"
            )
        }
    }

    private fun serializeRule(rule: ParagraphRule): String = GSON.toJson(rule)

    private fun deleteRule(rule: ParagraphRule) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + rule.displayName(),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { appDb.paragraphRuleDao.deleteWithRelations(rule) }
                    refreshReadBookIfNeeded()
                    load()
                }
            }
        )
    }

    /** 拖拽排序结束后落库（原来 ItemTouchHelper 的 onClearView 逻辑） */
    private fun persistOrder(ordered: List<ParagraphRule>) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                ordered.forEachIndexed { index, rule ->
                    if (rule.order != index) {
                        appDb.paragraphRuleDao.update(
                            rule.copy(order = index, updateTime = System.currentTimeMillis())
                        )
                    }
                    bookUrl?.let { url ->
                        if (enabledIds.contains(rule.id)) {
                            appDb.paragraphRuleDao.insertBookRule(
                                BookParagraphRule(url, rule.id, true, index)
                            )
                        }
                    }
                }
            }
            refreshReadBookIfNeeded()
            load()
        }
    }

    private fun refreshReadBookIfNeeded() {
        if (bookUrl != ReadBook.book?.bookUrl) return
        ReadBook.invalidateParagraphRuleLayout()
        ReadBook.callBack?.upContent(resetPageOffset = false)
        ReadBook.loadContent(resetPageOffset = false)
    }

    private enum class Action(val titleRes: Int) {
        EDIT(R.string.edit),
        EXPORT(R.string.export_str),
        COPY(R.string.copy_rule),
        VARS(R.string.paragraph_rule_vars),
        DELETE(R.string.delete)
    }
}

@Composable
private fun ParagraphRuleList(
    rules: List<ParagraphRule>,
    summary: String,
    palette: AppManagementPalette,
    enabledIds: Set<Long>,
    onToggle: (ParagraphRule, Boolean) -> Unit,
    onClick: (ParagraphRule) -> Unit,
    menuActions: (ParagraphRule) -> List<AppManagementMenuAction>,
    onReorder: (List<ParagraphRule>) -> Unit
) {
    val listState = rememberLazyListState()
    val snapshot = rules.toList()
    val signature = snapshot.joinToString("\u001F") {
        "${it.id}:${it.order}:${it.updateTime}:${it.name}"
    }
    var ordered by remember { mutableStateOf(snapshot, referentialEqualityPolicy()) }
    LaunchedEffect(signature) { ordered = snapshot }
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        // 说明文字不在 LazyColumn 里，from/to.index 就是规则列表下标；再做一次越界保护
        if (from.index in ordered.indices && to.index in ordered.indices) {
            ordered = ordered.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        if (summary.isNotBlank()) {
            Text(
                text = summary,
                color = palette.settings.secondaryText,
                fontSize = 13.sp,
                fontFamily = palette.settings.bodyFontFamily,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(ordered, key = { it.id }) { rule ->
                ReorderableItem(reorderState, key = rule.id) {
                    val enabled = enabledIds.contains(rule.id)
                    AppManagementListRow(
                        title = rule.displayName(),
                        subtitle = stringResource(
                            if (enabled) R.string.paragraph_rule_enabled_for_book
                            else R.string.paragraph_rule_disabled_for_book
                        ),
                        palette = palette,
                        switchChecked = enabled,
                        onSwitchChange = { onToggle(rule, it) },
                        onClick = { onClick(rule) },
                        moreActions = menuActions(rule),
                        leadingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_drag_handle),
                                contentDescription = stringResource(R.string.sort),
                                tint = palette.settings.secondaryText,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(22.dp)
                                    .draggableHandle(onDragStopped = { onReorder(ordered) })
                            )
                        }
                    )
                }
            }
        }
    }
}
