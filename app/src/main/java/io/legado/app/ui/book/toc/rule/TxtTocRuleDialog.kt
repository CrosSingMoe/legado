package io.legado.app.ui.book.toc.rule

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.model.localBook.TextFile
import io.legado.app.ui.association.ImportTxtTocRuleDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.qrcode.QrCodeResult
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeSuggestionTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.ACache
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.launch
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.splitNotBlank
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn

/**
 * TXT 目录规则列表弹窗（Compose 版）。
 *
 * 取代 dialog_toc_regex.xml：列表改用 LazyColumn，长按拖动排序，开关/编辑/删除 Compose 化。
 */
class TxtTocRuleDialog() : ComposeDialogFragment(), TxtTocRuleEditDialog.Callback {

    constructor(tocRegex: String?) : this() {
        arguments = Bundle().apply {
            putString("tocRegex", tocRegex)
        }
    }

    override val widthFraction: Float get() = 0.9f
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val importTocRuleKey = "tocRuleUrl"
    private val viewModel: TxtTocRuleViewModel by viewModels()
    private val rules = mutableStateListOf<TxtTocRule>()
    private var selectedName by mutableStateOf<String?>(null)
    private var durRegex: String? = null

    private val qrCodeResult = registerForActivityResult(QrCodeResult()) {
        it ?: return@registerForActivityResult
        showDialogFragment(ImportTxtTocRuleDialog(it))
    }
    private val importDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            showDialogFragment(ImportTxtTocRuleDialog(uri.toString()))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        durRegex = arguments?.getString("tocRegex")
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                LaunchedEffect(Unit) {
                    appDb.txtTocRuleDao.observeAll().catch {
                        AppLog.put("TXT目录规则对话框获取数据失败\n${it.localizedMessage}", it)
                    }.flowOn(IO).conflate().collect { tocRules ->
                        initSelectedName(tocRules)
                        rules.clear()
                        rules.addAll(tocRules)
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
                            text = stringResource(R.string.txt_toc_rule),
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.import_str),
                            palette = palette,
                            onClick = { showImportMenu() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.add),
                            palette = palette,
                            primary = true,
                            onClick = { showDialogFragment(TxtTocRuleEditDialog()) }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(rules, key = { _, rule -> rule.id }) { index, rule ->
                            TocRuleRow(
                                rule = rule,
                                selected = rule.name == selectedName,
                                style = style,
                                palette = palette,
                                onSelect = { selectedName = rule.name },
                                onToggle = { enabled ->
                                    rule.enable = enabled
                                    viewModel.update(rule)
                                },
                                onEdit = { showDialogFragment(TxtTocRuleEditDialog(rule.id)) },
                                onDelete = { confirmDelete(rule) },
                                onDrag = { dragY, rowHeightPx ->
                                    val currentIndex = rules.indexOfFirst { it.id == rule.id }
                                    if (currentIndex < 0) return@TocRuleRow
                                    if (dragY > 0 && currentIndex < rules.lastIndex) {
                                        val item = rules.removeAt(currentIndex)
                                        rules.add(currentIndex + 1, item)
                                        viewModel.upOrder(rules.toList())
                                    } else if (dragY < 0 && currentIndex > 0) {
                                        val item = rules.removeAt(currentIndex)
                                        rules.add(currentIndex - 1, item)
                                        viewModel.upOrder(rules.toList())
                                    }
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.cancel),
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.ok),
                            palette = palette,
                            primary = true,
                            onClick = {
                                rules.forEach { tocRule ->
                                    if (selectedName == tocRule.name) {
                                        (activity as? CallBack)?.onTocRegexDialogResult(
                                            tocRule.rule + TextFile.spaceChars + tocRule.replacement
                                        )
                                        dismissAllowingStateLoss()
                                        return@LegadoMiuixActionButton
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun initSelectedName(tocRules: List<TxtTocRule>) {
        if (selectedName == null && durRegex != null) {
            tocRules.forEach {
                if (durRegex == it.rule + TextFile.spaceChars + it.replacement) {
                    selectedName = it.name
                    return@forEach
                }
            }
            if (selectedName == null) {
                selectedName = ""
            }
        }
    }

    private fun showImportMenu() {
        showComposeActionListDialog(
            title = getString(R.string.import_str),
            labels = listOf(
                getString(R.string.import_local),
                getString(R.string.import_on_line),
                getString(R.string.import_by_qr_code),
                getString(R.string.import_default_rule),
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> importDoc.launch {
                    mode = HandleFileContract.FILE
                    allowExtensions = arrayOf("txt", "json")
                }
                1 -> showImportDialog()
                2 -> qrCodeResult.launch()
                3 -> viewModel.importDefault()
                4 -> showHelp("txtTocRuleHelp")
            }
        }
    }

    private fun confirmDelete(item: TxtTocRule) {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" + item.name,
            dangerPositive = true,
            onPositive = {
                viewModel.del(item)
            }
        )
    }

    override fun saveTxtTocRule(txtTocRule: TxtTocRule) {
        viewModel.save(txtTocRule)
    }

    @SuppressLint("InflateParams")
    private fun showImportDialog() {
        val aCache = ACache.get(cacheDir = false)
        val defaultUrl = "https://gitee.com/fisher52/YueDuJson/raw/master/myTxtChapterRule.json"
        val cacheUrls: MutableList<String> = aCache
            .getAsString(importTocRuleKey)
            ?.splitNotBlank(",")
            ?.toMutableList()
            ?: mutableListOf()
        if (!cacheUrls.contains(defaultUrl)) {
            cacheUrls.add(0, defaultUrl)
        }
        showComposeSuggestionTextInputDialog(
            title = getString(R.string.import_on_line),
            hint = "url",
            suggestions = cacheUrls,
            deletable = true,
            onSuggestionDeleted = { url ->
                cacheUrls.remove(url)
                aCache.put(importTocRuleKey, cacheUrls.joinToString(","))
            }
        ) { url ->
            if (url.isAbsUrl() && !cacheUrls.contains(url)) {
                cacheUrls.add(0, url)
                aCache.put(importTocRuleKey, cacheUrls.joinToString(","))
            }
            showDialogFragment(ImportTxtTocRuleDialog(url))
        }
    }

    interface CallBack {
        fun onTocRegexDialogResult(tocRegex: String) {}
    }
}

@Composable
private fun TocRuleRow(
    rule: TxtTocRule,
    selected: Boolean,
    style: io.legado.app.ui.widget.compose.AppDialogStyle,
    palette: io.legado.app.ui.widget.compose.LegadoMiuixPalette,
    onSelect: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDrag: (dragY: Float, rowHeightPx: Float) -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 72.dp.toPx() }
    var dragAccumulated by remember(rule.id) { mutableStateOf(0f) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(rule.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragAccumulated = 0f },
                    onDragEnd = { dragAccumulated = 0f },
                    onDragCancel = { dragAccumulated = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulated += dragAmount.y
                        if (dragAccumulated > rowHeightPx) {
                            onDrag(1f, rowHeightPx)
                            dragAccumulated -= rowHeightPx
                        } else if (dragAccumulated < -rowHeightPx) {
                            onDrag(-1f, rowHeightPx)
                            dragAccumulated += rowHeightPx
                        }
                    }
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                colors = RadioButtonDefaults.colors(
                    selectedColor = style.accent,
                    unselectedColor = style.secondaryText
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.name,
                    color = style.primaryText,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!rule.example.isNullOrBlank()) {
                    Text(
                        text = rule.example.orEmpty(),
                        color = style.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            LegadoMiuixSwitch(
                checked = rule.enable,
                onCheckedChange = onToggle,
                palette = palette
            )
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit),
                    tint = style.primaryText
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_clear_all),
                    contentDescription = stringResource(R.string.delete),
                    tint = style.primaryText
                )
            }
        }
    }
}
