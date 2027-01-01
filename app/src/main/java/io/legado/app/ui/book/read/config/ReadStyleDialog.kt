package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.github.liuyueyi.quick.transfer.constants.TransType
import com.jaredrummler.android.colorpicker.ColorPickerDialog
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.help.DefaultData
import io.legado.app.help.config.AppConfig
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import splitties.init.appCtx
import io.legado.app.constant.AppLog
import io.legado.app.help.http.dns.DnsScope
import io.legado.app.help.http.addHeaders
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.imageHttpClient
import io.legado.app.help.http.importHttpClient as okHttpClient
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.utils.FileDoc
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.createFileIfNotExist
import io.legado.app.utils.createFileReplace
import io.legado.app.utils.createFolderReplace
import io.legado.app.utils.delete
import io.legado.app.utils.externalCache
import io.legado.app.utils.externalFiles
import io.legado.app.utils.find
import io.legado.app.utils.getFile
import io.legado.app.utils.inputStream
import io.legado.app.utils.longToast
import io.legado.app.utils.openInputStream
import io.legado.app.utils.openOutputStream
import io.legado.app.utils.outputStream
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.readBytes
import io.legado.app.utils.readUri
import io.legado.app.utils.stackTraceStr
import io.legado.app.ui.widget.compose.ComposeActionListDialog
import io.legado.app.ui.book.read.config.TipConfigDialog
import androidx.compose.runtime.mutableStateOf
import io.legado.app.help.book.highlight.HighlightMatcher
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.ui.file.HandleFileContract
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.help.book.isEpub
import io.legado.app.help.config.EpubReadEnginePolicy
import io.legado.app.help.config.EpubLoadingTemplate
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.LayoutProfile
import io.legado.app.help.config.LayoutProfileStore
import io.legado.app.ui.config.EpubLoadingTemplateManageActivity
import io.legado.app.help.config.AdvancedTipSlot
import io.legado.app.help.config.ReadTipConfig
import io.legado.app.help.config.AdvancedTipPackageManager
import io.legado.app.help.config.AdvancedTitlePackageManager
import io.legado.app.help.config.AdvancedTitleConfig
import androidx.compose.runtime.LaunchedEffect
import io.legado.app.help.config.TextReadEnginePolicy
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.config.AdvancedTipManageActivity
import io.legado.app.ui.config.AdvancedTitleManageActivity
import io.legado.app.ui.config.LayoutProfileManageActivity
import io.legado.app.ui.book.read.config.BgTextConfigDialog.Companion.BG_COLOR
import io.legado.app.ui.book.read.config.BgTextConfigDialog.Companion.TEXT_ACCENT_COLOR
import io.legado.app.ui.book.read.config.BgTextConfigDialog.Companion.TEXT_COLOR
import io.legado.app.ui.font.FontSelectDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.ChineseUtils
import io.legado.app.utils.observeEvent
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi

/**
 * 阅读界面设置。
 *
 * 一级结构为三栏：方案 / 外观 / 排版；高亮规则列表内嵌在「排版 → 高亮」里，
 * 启用/禁用后立刻刷新正文，不再跳转高亮规则管理页。
 * 每一栏只负责「把相关设置摆在一起」，不改变任何配置的落盘方式 ——
 * 所有改动仍然写 [ReadBookConfig]，通过 [postReadConfigChanged] 触发正文刷新。
 */
class ReadStyleDialog : ReaderBottomSheetComposeDialogFragment(),
    FontSelectDialog.CallBack {

    override val maxSheetHeightFraction: Float = 0.58f

    private val callBack get() = activity as? ReadBookActivity

    /** 分栏下标，与 [ReaderStyleTab] 的声明顺序一致。 */
    private var activeTab by mutableIntStateOf(0)

    /** 排版 → 高亮：规则列表直接读 store，操作后立刻刷新正文 */
    private var highlightRules by mutableStateOf<List<HighlightRule>>(emptyList())
    private var highlightSorting by mutableStateOf(false)
    private var advancedTitleEntries by mutableStateOf<List<ReaderAdvancedEntry>>(emptyList())
    private var headerTipEntries by mutableStateOf<List<ReaderAdvancedEntry>>(emptyList())
    private var footerTipEntries by mutableStateOf<List<ReaderAdvancedEntry>>(emptyList())
    private val highlightActions = ReaderHighlightActions(
        onToggle = ::toggleHighlightRule,
        onDelete = ::confirmDeleteHighlightRule,
        onLongPress = ::showHighlightRuleActions,
        onMove = ::moveHighlightRule,
        onDoneSorting = { highlightSorting = false }
    )

    private val exportFile = registerForActivityResult(HandleFileContract()) { result ->
        if (result.uri != null) toastOnUi(R.string.export_success)
    }

    /** 外观 → 背景图 / 预设管理（原来都在 BgTextConfigDialog 弹窗里） */
    private var bgPresetImages by mutableStateOf<List<String>>(emptyList())
    private val configFileName = "readConfig.zip"
    private val importFormNet = "网络导入"
    private val selectBgImage = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri -> setBgFromUri(uri) }
    }
    private val selectExportDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri -> exportConfig(uri) }
    }
    private val selectImportDoc = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            if (uri.path == "/$importFormNet") importNetConfigAlert() else importConfig(uri)
        }
    }

    /**
     * 外部配置变化时重建组合；自己发出的刷新会先扣掉一次，
     * 避免滑杆拖动过程中被自己的事件打断。
     */
    private var refreshTick by mutableIntStateOf(0)
    private var pendingSelfConfigEvents = 0
    private var lastSheetHeight = 0

    /** 标题样式 / 信息与颜色折叠区需要的外部动作（选择器、取色器、高级标题页） */
    private val tipActions = ReaderTipActions(
        showSelector = ::showTipSelector,
        onShowTipColorPicker = {
            ColorPickerDialog.newBuilder()
                .setShowAlphaSlider(false)
                .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
                .setDialogId(TipConfigDialog.TIP_COLOR)
                .show(requireActivity())
        },
        onShowTipDividerColorPicker = {
            ColorPickerDialog.newBuilder()
                .setShowAlphaSlider(false)
                .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
                .setDialogId(TipConfigDialog.TIP_DIVIDER_COLOR)
                .show(requireActivity())
        },
        onOpenAdvancedTitle = {
            startActivity(Intent(requireContext(), AdvancedTitleManageActivity::class.java))
        }
    )

    override fun onDismiss(dialog: DialogInterface) {
        (activity as? io.legado.app.ui.book.read.ReadBookActivity)?.setStyleSheetPreviewOffset(0)
        ReadBookConfig.save()
        super.onDismiss(dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        observeEvent<ArrayList<Int>>(EventBus.UP_CONFIG) {
            if (pendingSelfConfigEvents > 0) pendingSelfConfigEvents-- else refreshTick++
        }
        loadHighlightRules()
        loadAdvancedEntries()
        bgPresetImages = runCatching {
            requireContext().assets.list("bg")?.toList().orEmpty()
        }.getOrDefault(emptyList())
        val view = ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { ReadStyleContent() }
        }
        view.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val height = (bottom - top).coerceAtLeast(0)
            if (height != lastSheetHeight) {
                lastSheetHeight = height
                (activity as? io.legado.app.ui.book.read.ReadBookActivity)
                    ?.setStyleSheetPreviewOffset(height)
            }
        }
        return view
    }

    @Composable
    private fun ReadStyleContent() {
        refreshTick
        LaunchedEffect(refreshTick) { loadAdvancedEntries() }
        var collapsed by remember { mutableStateOf(false) }
        ReaderBottomSheetFrame(maxHeightFraction = maxSheetHeightFraction) { style ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (ReadBookConfig.usingEpubLayout) {
                                R.string.epub_layout_profile
                            } else {
                                R.string.native_layout_profile
                            }
                        ),
                        color = style.primaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (collapsed) "展开" else "收起",
                        color = style.accent,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clickable { collapsed = !collapsed }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (!collapsed) {
                    ReaderStyleTabDock(
                        selectedIndex = activeTab,
                        style = style,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) { activeTab = it }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (ReaderStyleTab.entries[activeTab]) {
                            ReaderStyleTab.PRESET -> ReaderSchemePanel(
                                style = style,
                                tick = refreshTick,
                                onSelectRenderMode = ::changeRenderMode,
                                onApplyNativeProfile = ::applyNativeLayoutProfile,
                                onApplyEpubTemplate = ::applyEpubLoadingTemplate,
                                onOpenLayoutProfile = {
                                    openExternal(LayoutProfileManageActivity::class.java)
                                },
                                onOpenEpubTemplates = {
                                    openExternal(EpubLoadingTemplateManageActivity::class.java)
                                },
                                onOpenReaderTemplates = {
                                    openExternal(io.legado.app.ui.config.EpubReaderTemplateManageActivity::class.java)
                                }
                            )

                            ReaderStyleTab.APPEARANCE -> ReaderAppearancePanel(
                                style = style,
                                tick = refreshTick,
                                onPickTextColor = ::showTextColorPicker,
                                onPickBgColor = ::showBgColorPicker,
                                onPickAccentColor = ::showTextAccentColorPicker,
                                bgPresetImages = bgPresetImages,
                                onPickBgImage = ::pickBgImage,
                                onConfigChanged = ::postReadConfigChanged
                            )

                            ReaderStyleTab.TYPOGRAPHY -> ReaderTypographyPanel(
                                style = style,
                                tick = refreshTick,
                                onOpenFont = { showDialogFragment<FontSelectDialog>() },
                                onOpenChineseConverter = ::cycleChineseConverter,
                                onPageAnimChanged = ::applyPageAnim,
                                onOpenAdvancedTitle = { openExternal(AdvancedTitleManageActivity::class.java) },
                                onOpenAdvancedHeader = { openAdvancedTip(AdvancedTipSlot.HEADER) },
                                onOpenAdvancedFooter = { openAdvancedTip(AdvancedTipSlot.FOOTER) },
                                advancedTitleEntries = advancedTitleEntries,
                                headerTipEntries = headerTipEntries,
                                footerTipEntries = footerTipEntries,
                                onApplyAdvancedTitle = ::applyAdvancedTitle,
                                onApplyAdvancedHeader = { applyAdvancedTip(AdvancedTipSlot.HEADER, it) },
                                onApplyAdvancedFooter = { applyAdvancedTip(AdvancedTipSlot.FOOTER, it) },
                                onOpenHighlightManage = { openExternal(HighlightRuleManageActivity::class.java) },
                                tipActions = tipActions,
                                highlightRules = highlightRules,
                                highlightSorting = highlightSorting,
                                highlightActions = highlightActions,
                                onConfigChanged = ::postReadConfigChanged
                            )

                        }
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 高亮规则：直接内嵌在排版页里，禁用/启用立刻看到效果
    // -----------------------------------------------------------------------

    private fun loadHighlightRules() {
        lifecycleScope.launch {
            highlightRules = runCatching {
                withContext(Dispatchers.IO) { HighlightRules.store.all() }
            }.getOrDefault(emptyList())
        }
    }

    private fun loadAdvancedEntries() {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val titleActive = AdvancedTitlePackageManager.activeId()
                    val titles = AdvancedTitlePackageManager.loadEntries().map {
                        ReaderAdvancedEntry(it.id, it.name, it.id == titleActive)
                    }
                    val headerActive = AdvancedTipPackageManager.header.activeId()
                    val headers = AdvancedTipPackageManager.header.loadEntries().map {
                        ReaderAdvancedEntry(it.id, it.name, it.id == headerActive)
                    }
                    val footerActive = AdvancedTipPackageManager.footer.activeId()
                    val footers = AdvancedTipPackageManager.footer.loadEntries().map {
                        ReaderAdvancedEntry(it.id, it.name, it.id == footerActive)
                    }
                    Triple(titles, headers, footers)
                }
            }.onSuccess { (titles, headers, footers) ->
                advancedTitleEntries = titles
                headerTipEntries = headers
                footerTipEntries = footers
            }
        }
    }

    private fun applyAdvancedTitle(id: String) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val entry = AdvancedTitlePackageManager.loadEntries()
                        .firstOrNull { it.id == id } ?: error("高级标题模板不存在")
                    AdvancedTitlePackageManager.apply(entry)
                    ReadBookConfig.titleMode = AdvancedTitleConfig.TITLE_MODE_ADVANCED
                }
            }.onFailure { toastOnUi(it.localizedMessage ?: getString(R.string.error)) }
            loadAdvancedEntries()
            postReadConfigChanged(1, 2, 5, 6, 8)
        }
    }

    private fun applyAdvancedTip(slot: AdvancedTipSlot, id: String) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val manager = AdvancedTipPackageManager.of(slot)
                    val entry = manager.loadEntries().firstOrNull { it.id == id }
                        ?: error("高级提示模板不存在")
                    manager.apply(entry)
                    when (slot) {
                        AdvancedTipSlot.HEADER -> ReadTipConfig.headerMode = ReadTipConfig.HEADER_MODE_ADVANCED
                        AdvancedTipSlot.FOOTER -> ReadTipConfig.footerMode = ReadTipConfig.FOOTER_MODE_ADVANCED
                    }
                }
            }.onFailure { toastOnUi(it.localizedMessage ?: getString(R.string.error)) }
            loadAdvancedEntries()
            postReadConfigChanged(1, 2, 5, 6, 8)
        }
    }

    private fun applyHighlightRuleChange(block: suspend () -> Unit) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { block() }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
            highlightRules = runCatching {
                withContext(Dispatchers.IO) { HighlightRules.store.all() }
            }.getOrDefault(highlightRules)
            callBack?.refreshHighlightRulesAfterEdit()
        }
    }

    private fun toggleHighlightRule(rule: HighlightRule) {
        val bindHint = getString(R.string.highlight_rule_bind_hint)
        applyHighlightRuleChange {
            HighlightRules.store.update(rule.id) { current ->
                if (!current.enabled) {
                    HighlightMatcher.validationError(current)?.let { error(it) }
                    require(current.global || current.bookUrl != null) { bindHint }
                }
                current.copy(enabled = !current.enabled)
            }
            LayoutProfileStore.setHighlightBaseline(rule.id, !rule.enabled)
        }
    }

    private fun confirmDeleteHighlightRule(rule: HighlightRule) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.sure_del) + "\n" + rule.displayName(),
            positiveText = getString(R.string.delete),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = { applyHighlightRuleChange { HighlightRules.store.delete(rule.id) } }
        )
    }

    private fun showHighlightRuleActions(rule: HighlightRule) {
        val labels = listOf(
            getString(R.string.export_str),
            getString(R.string.edit),
            getString(R.string.sort)
        )
        showComposeChoiceListDialog(rule.displayName(), labels) { index ->
            when (index) {
                0 -> exportHighlightRule(rule)
                1 -> editHighlightRule(rule)
                2 -> highlightSorting = true
            }
        }
    }

    private fun exportHighlightRule(rule: HighlightRule) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { HighlightRules.store.export(listOf(rule)) }
            }.onSuccess { bytes ->
                exportFile.launch {
                    mode = HandleFileContract.EXPORT
                    fileData = HandleFileContract.FileData(
                        "高亮规则.red", bytes, "application/octet-stream"
                    )
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun editHighlightRule(rule: HighlightRule) {
        // 不收起抽屉：从编辑页返回后还停在阅读界面设置里
        startActivity(Intent(requireContext(), HighlightRuleEditActivity::class.java).apply {
            putExtra("id", rule.id)
            ReadBook.book?.bookUrl?.let { putExtra("bookUrl", it) }
        })
    }

    private fun moveHighlightRule(rule: HighlightRule, delta: Int) {
        val current = highlightRules
        val index = current.indexOfFirst { it.id == rule.id }
        val target = index + delta
        if (index < 0 || target !in current.indices) return
        val ids = current.map { it.id }.toMutableList().apply {
            add(target, removeAt(index))
        }
        applyHighlightRuleChange { HighlightRules.store.reorder(ids) }
    }

    // -----------------------------------------------------------------------
    // 方案：渲染方式切换 + 方案/模板应用
    // -----------------------------------------------------------------------

    private fun changeRenderMode(epub: Boolean) {
        val isEpubBook = ReadBook.book?.isEpub == true
        val engineAlready = if (isEpubBook) {
            AppConfig.useEpubCore == epub
        } else {
            (AppConfig.textReadEngine == TextReadEnginePolicy.EPUB) == epub
        }
        if (ReadBookConfig.usingEpubLayout == epub && engineAlready) return
        ReadBook.book?.setPageAnim(-1)
        // 「渲染方式」实际对应阅读引擎：EPUB 文件切 epubReadEngine，普通文本切 textReadEngine
        if (isEpubBook) {
            AppConfig.epubReadEngine =
                if (epub) EpubReadEnginePolicy.CORE else EpubReadEnginePolicy.TEXT
        } else {
            AppConfig.textReadEngine =
                if (epub) TextReadEnginePolicy.EPUB else TextReadEnginePolicy.NATIVE
        }
        ReadBookConfig.selectLayout(epub)
        ReadBookConfig.save()
        refreshTick++
        // 13 = 切换引擎，ReadBookActivity 收到后会 reloadAfterEpubEngineChanged() 切视图并重新加载
        postReadConfigChanged(13)
        toastOnUi(
            if (epub) R.string.reader_render_mode_epub_on else R.string.reader_render_mode_native_on
        )
    }

    private fun applyNativeLayoutProfile(profile: LayoutProfile) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { LayoutProfileStore.apply(profile) }
            }.onSuccess {
                refreshTick++
                toastOnUi(R.string.reader_scheme_native_applied)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun applyEpubLoadingTemplate(template: EpubLoadingTemplate) {
        runCatching {
            EpubLoadingTemplateStore.apply(requireContext(), template)
        }.onSuccess {
            refreshTick++
            toastOnUi(R.string.reader_scheme_epub_applied)
        }.onFailure {
            toastOnUi(it.localizedMessage ?: getString(R.string.error))
        }
    }

    private fun changeBgTextConfig(index: Int) {
        val oldIndex = ReadBookConfig.styleSelect
        if (index !in ReadBookConfig.configList.indices || index == oldIndex) return
        ReadBook.book?.setPageAnim(-1)
        ReadBookConfig.styleSelect = index
        // 切换阅读样式（预设）时同步高亮规则绑定：绑定的开，其余恢复基线
        runCatching {
            LayoutProfileStore.applyHighlightBindingsForConfigName(ReadBookConfig.durConfig.name)
        }
        // 翻页动画属于选中的阅读样式，立即重新绑定而不是等界面重建。
        callBack?.upPageAnim()
        refreshTick++
        postReadConfigChanged(1, 2, 5)
        if (AppConfig.readBarStyleFollowPage) {
            postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
        }
    }

    /** 长按预设：切到该预设并进入它的详细编辑页。 */
    private fun editPresetAt(index: Int) {
        changeBgTextConfig(index)
        openPresetEditor()
    }

    /** 详细编辑（配色、背景图库、导入导出）仍在 [BgTextConfigDialog] 里。 */
    private fun openPresetEditor() {
        view?.post {
            dismissAllowingStateLoss()
            callBack?.showBgTextConfig()
        }
    }

    private fun createPreset() {
        ReadBookConfig.configList.add(ReadBookConfig.Config())
        ReadBookConfig.styleSelect = ReadBookConfig.configList.lastIndex
        ReadBookConfig.save()
        refreshTick++
        postReadConfigChanged(1, 2, 5)
        openPresetEditor()
    }

    private fun renameCurrentPreset() {
        showComposeTextInputDialog(
            title = getString(R.string.style_name),
            hint = "name",
            initialValue = ReadBookConfig.durConfig.name,
            onPositive = {
                ReadBookConfig.durConfig.name = it
                ReadBookConfig.save()
                refreshTick++
            }
        )
    }

    private fun restorePreset() {
        val defaultConfigs = DefaultData.readConfigs
        showComposeChoiceListDialog("选择预设布局", defaultConfigs.map { it.name }) { index ->
            if (index >= 0 && index < defaultConfigs.size) {
                ReadBookConfig.durConfig = defaultConfigs[index].copy()
                ReadBookConfig.save()
                refreshTick++
                postReadConfigChanged(1, 2, 5)
            }
        }
    }

    private fun deleteCurrentConfig() {
        if (ReadBookConfig.configList.size <= 1) {
            toastOnUi("数量已是最少, 不能删除.")
            return
        }
        val name = ReadBookConfig.durConfig.name.ifBlank { getString(R.string.text) }
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = "确认删除预设「$name」？",
            positiveText = getString(R.string.delete),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = {
                if (ReadBookConfig.deleteDur()) {
                    ReadBookConfig.save()
                    refreshTick++
                    postReadConfigChanged(1, 2, 5)
                    toastOnUi("已删除「$name」")
                } else {
                    toastOnUi("数量已是最少, 不能删除.")
                }
            }
        )
    }

    // -----------------------------------------------------------------------
    // 外观
    // -----------------------------------------------------------------------

    private fun showTextColorPicker() {
        ColorPickerDialog.newBuilder()
            .setColor(ReadBookConfig.durConfig.curTextColor())
            .setShowAlphaSlider(false)
            .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
            .setDialogId(TEXT_COLOR)
            .show(requireActivity())
    }

    private fun showTextAccentColorPicker() {
        ColorPickerDialog.newBuilder()
            .setColor(ReadBookConfig.durConfig.curTextAccentColor())
            .setShowAlphaSlider(false)
            .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
            .setDialogId(TEXT_ACCENT_COLOR)
            .show(requireActivity())
    }

    private fun showBgColorPicker() {
        val config = ReadBookConfig.durConfig
        val bgColor = if (config.curBgType() == 0) {
            runCatching { config.curBgStr().toColorInt() }.getOrDefault(0xFF015A86.toInt())
        } else {
            0xFF015A86.toInt()
        }
        ColorPickerDialog.newBuilder()
            .setColor(bgColor)
            .setShowAlphaSlider(false)
            .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
            .setDialogId(BG_COLOR)
            .show(requireActivity())
    }

    private fun pickBgImage() {
        selectBgImage.launch {
            mode = HandleFileContract.IMAGE
        }
    }

    private fun launchImport() {
        selectImportDoc.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.import_str)
            allowExtensions = arrayOf("zip")
            otherActions = arrayListOf(SelectItem(importFormNet, -1))
        }
    }

    private fun launchExport() {
        selectExportDir.launch {
            title = getString(R.string.export_str)
        }
    }

    private fun importNetConfigAlert() {
        showComposeTextInputDialog(
            title = "输入地址",
            onPositive = { url ->
                if (url.isNotBlank()) importNetConfig(url)
            }
        )
    }

    private fun importNetConfig(url: String) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    okHttpClient.newCallResponseBody { url(url) }.bytes()
                }
            }.onSuccess { bytes ->
                importConfig(bytes)
            }.onFailure {
                longToast(it.stackTraceStr)
            }
        }
    }

    private fun importConfig(uri: Uri) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { uri.readBytes(requireContext()) }
            }.onSuccess { bytes ->
                importConfig(bytes)
            }.onFailure {
                it.printOnDebug()
                longToast("导入失败:${it.localizedMessage}")
            }
        }
    }

    private fun importConfig(byteArray: ByteArray) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ReadBookConfig.import(byteArray) }
            }.onSuccess { config ->
                ReadBookConfig.durConfig = config
                refreshTick++
                postReadConfigChanged(1, 2, 5)
                toastOnUi("导入成功")
            }.onFailure {
                it.printOnDebug()
                longToast("导入失败:${it.localizedMessage}")
            }
        }
    }

    private fun exportConfig(uri: Uri) {
        val exportFileName = if (ReadBookConfig.config.name.isBlank()) {
            configFileName
        } else {
            "${ReadBookConfig.config.name}.zip"
        }
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val exportFiles = arrayListOf<File>()
                    val configDir = requireContext().externalCache.getFile("readConfig")
                    configDir.createFolderReplace()
                    val configFile = configDir.getFile("readConfig.json")
                    configFile.createFileReplace()
                    val config = ReadBookConfig.getExportConfig()
                    if (config.readerTemplateId.isNotEmpty()) {
                        val templateFile = configDir.getFile(EpubReaderTemplateStore.singleTemplateFileName)
                        templateFile.writeText(
                            EpubReaderTemplateStore.exportJson(config.readerTemplateId),
                            Charsets.UTF_8
                        )
                        exportFiles.add(templateFile)
                    }
                    val fontPath = ReadBookConfig.textFont
                    if (fontPath.isNotEmpty()) {
                        val fontDoc = FileDoc.fromFile(fontPath)
                        val fontName = fontDoc.name
                        val fontInputStream = fontDoc.openInputStream().getOrNull()
                        fontInputStream?.use {
                            val fontExportFile = FileUtils.createFileIfNotExist(configDir, fontName)
                            fontExportFile.outputStream().use { out ->
                                it.copyTo(out)
                            }
                            config.textFont = fontName
                            exportFiles.add(fontExportFile)
                        }
                    }
                    configFile.writeText(GSON.toJson(config))
                    exportFiles.add(configFile)
                    repeat(3) {
                        val path = ReadBookConfig.durConfig.getBgPath(it) ?: return@repeat
                        val bgExportFile = copyBgImage(path, configDir) ?: return@repeat
                        exportFiles.add(bgExportFile)
                    }
                    val configZipPath = FileUtils.getPath(requireContext().externalCache, configFileName)
                    if (ZipUtils.zipFiles(exportFiles, File(configZipPath))) {
                        val exportDir = FileDoc.fromDir(uri)
                        exportDir.find(exportFileName)?.delete()
                        val exportFileDoc = exportDir.createFileIfNotExist(exportFileName)
                        exportFileDoc.openOutputStream().getOrThrow().use { out ->
                            File(configZipPath).inputStream().use {
                                it.copyTo(out)
                            }
                        }
                    }
                }
            }.onSuccess {
                toastOnUi("导出成功, 文件名为 $exportFileName")
            }.onFailure {
                it.printOnDebug()
                AppLog.put("导出失败:${it.localizedMessage}", it)
                longToast("导出失败:${it.localizedMessage}")
            }
        }
    }

    private fun copyBgImage(path: String, configDir: File): File? {
        val bgName = FileUtils.getName(path)
        val bgFile = File(path)
        if (bgFile.exists()) {
            val bgExportFile = File(FileUtils.getPath(configDir, bgName))
            if (!bgExportFile.exists()) {
                bgFile.copyTo(bgExportFile)
                return bgExportFile
            }
        }
        return null
    }

    private fun setBgFromUri(uri: Uri) {
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            lifecycleScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        appCtx.toastOnUi("下载图片中...")
                        val analyzeUrl = AnalyzeUrl(uri.toString(), dnsScope = DnsScope.IMAGE)
                        val url = analyzeUrl.urlNoQuery
                        var file = requireContext().externalFiles
                        val res = imageHttpClient.newCallResponse(0) {
                            addHeaders(analyzeUrl.headerMap)
                            url(url)
                        }
                        val contentType = res.header("Content-Type") ?: "image/jpeg"
                        val imageType = when {
                            contentType.contains("png", ignoreCase = true) -> "png"
                            contentType.contains("gif", ignoreCase = true) -> "gif"
                            contentType.contains("webp", ignoreCase = true) -> "webp"
                            else -> "jpg"
                        }
                        val suffix = if (url.contains(".9.png", true)) {
                            ".9.png"
                        } else {
                            ".$imageType"
                        }
                        val fileName = MD5Utils.md5Encode(url) + suffix
                        file = FileUtils.createFileIfNotExist(file, "bg", fileName)
                        res.body.byteStream().use { inputStream ->
                            FileOutputStream(file).use { outputStream ->
                                inputStream.copyTo(outputStream)
                            }
                        }
                        ReadBookConfig.durConfig.setCurBg(2, fileName)
                        postReadConfigChanged(1)
                        refreshTick++
                    }
                }.onSuccess {
                    appCtx.toastOnUi("设定成功")
                }.onFailure {
                    appCtx.toastOnUi(it.localizedMessage)
                }
            }
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            runCatching {
                var file = requireContext().externalFiles
                val suffix = if (fileDoc.name.contains(".9.png", true)) {
                    ".9.png"
                } else {
                    "." + fileDoc.name.substringAfterLast(".")
                }
                val fileName = uri.inputStream(requireContext()).getOrThrow().use {
                    MD5Utils.md5Encode(it) + suffix
                }
                file = FileUtils.createFileIfNotExist(file, "bg", fileName)
                FileOutputStream(file).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                ReadBookConfig.durConfig.setCurBg(2, fileName)
                postReadConfigChanged(1)
                refreshTick++
            }.onFailure {
                appCtx.toastOnUi(it.localizedMessage)
            }
        }
    }

    // -----------------------------------------------------------------------
    // 排版
    // -----------------------------------------------------------------------

    private fun applyPageAnim(anim: Int) {
        val previousPageAnim = ReadBook.pageAnim()
        ReadBook.book?.setPageAnim(-1)
        ReadBookConfig.pageAnim = anim
        refreshTick++
        callBack?.applyPageAnimationChange(previousPageAnim)
    }

    /** 高级标题 / 排版方案这类编辑页体量大，跳独立 Activity；不收起抽屉，返回时还停在设置里。 */
    private fun openExternal(target: Class<*>) {
        startActivity(Intent(requireContext(), target))
    }

    private fun openAdvancedTip(slot: AdvancedTipSlot) {
        AdvancedTipManageActivity.start(requireContext(), slot)
    }

    /** 标题样式 / 页眉页脚里的选择器：留在抽屉上方弹出，关掉就回到设置 */
    private fun showTipSelector(title: String, labels: List<String>, onSelected: (Int) -> Unit) {
        ComposeActionListDialog.create(
            title = title,
            labels = labels,
            negativeText = getString(R.string.cancel),
            onSelected = onSelected
        ).show(parentFragmentManager, "tipConfigSelector")
    }

    private fun cycleChineseConverter() {
        val size = resources.getStringArray(R.array.chinese_mode).size
        if (size <= 0) return
        AppConfig.chineseConverterType = (AppConfig.chineseConverterType + 1) % size
        ChineseUtils.unLoad(*TransType.entries.toTypedArray())
        refreshTick++
        postReadConfigChanged(5)
    }

    // -----------------------------------------------------------------------

    private fun postReadConfigChanged(vararg configKeys: Int) {
        pendingSelfConfigEvents++
        postEvent(EventBus.UP_CONFIG, arrayListOf(*configKeys.toTypedArray()))
    }

    override val curFontPath: String
        get() = ReadBookConfig.textFont

    override fun selectFont(path: String) {
        if (ReadBook.usesPageTemplate()) return
        if (path != ReadBookConfig.textFont || path.isEmpty()) {
            ReadBookConfig.textFont = path
            refreshTick++
            postReadConfigChanged(8, 5)
        }
    }
}
