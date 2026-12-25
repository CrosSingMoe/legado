package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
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
import io.legado.app.help.config.AdvancedTipSlot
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
 * 一级结构固定为四栏：预设 / 外观 / 排版 / 高亮。
 * 每一栏只负责「把相关设置摆在一起」，不改变任何配置的落盘方式 ——
 * 所有改动仍然写 [ReadBookConfig]，通过 [postReadConfigChanged] 触发正文刷新。
 */
class ReadStyleDialog : ReaderBottomSheetComposeDialogFragment(),
    FontSelectDialog.CallBack {

    override val maxSheetHeightFraction: Float = 0.78f

    private val callBack get() = activity as? ReadBookActivity

    /** 分栏下标，与 [ReaderStyleTab] 的声明顺序一致。 */
    private var activeTab by mutableIntStateOf(0)

    /**
     * 外部配置变化时重建组合；自己发出的刷新会先扣掉一次，
     * 避免滑杆拖动过程中被自己的事件打断。
     */
    private var refreshTick by mutableIntStateOf(0)
    private var pendingSelfConfigEvents = 0

    /** 抽屉关闭后要接着打开的对话框；两个底部抽屉不能同时叠着 show。 */
    private var pendingOpen: (() -> Unit)? = null

    override fun onDismiss(dialog: DialogInterface) {
        ReadBookConfig.save()
        super.onDismiss(dialog)
        val action = pendingOpen ?: return
        pendingOpen = null
        runCatching { action() }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        observeEvent<ArrayList<Int>>(EventBus.UP_CONFIG) {
            if (pendingSelfConfigEvents > 0) pendingSelfConfigEvents-- else refreshTick++
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { ReadStyleContent() }
        }
    }

    @Composable
    private fun ReadStyleContent() {
        val templateOnly = ReadBook.usesPageTemplate()
        refreshTick
        ReaderBottomSheetFrame(maxHeightFraction = maxSheetHeightFraction) { style ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(
                        if (templateOnly) {
                            R.string.reader_template_title
                        } else if (ReadBookConfig.usingEpubLayout) {
                            R.string.epub_layout_profile
                        } else {
                            R.string.native_layout_profile
                        }
                    ),
                    color = style.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                if (templateOnly) {
                    ReaderTextAction(
                        text = stringResource(R.string.reader_template_title),
                        style = style,
                        onClick = { showDialogFragment<ReaderTemplateDialog>() }
                    )
                    return@Column
                }
                ReaderStyleTabDock(
                    selectedIndex = activeTab,
                    style = style,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) { activeTab = it }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (ReaderStyleTab.entries[activeTab]) {
                        ReaderStyleTab.PRESET -> ReaderPresetPanel(
                            style = style,
                            presets = ReadBookConfig.configList,
                            selectedIndex = ReadBookConfig.styleSelect,
                            onSelect = ::changeBgTextConfig,
                            onEdit = ::editPresetAt,
                            onCreate = ::createPreset,
                            onRename = ::renameCurrentPreset,
                            onRestore = ::restorePreset,
                            onDelete = ::deleteCurrentConfig
                        )

                        ReaderStyleTab.APPEARANCE -> ReaderAppearancePanel(
                            style = style,
                            tick = refreshTick,
                            onPickTextColor = ::showTextColorPicker,
                            onPickBgColor = ::showBgColorPicker,
                            onPickAccentColor = ::showTextAccentColorPicker,
                            onOpenBackgroundLibrary = ::openPresetEditor,
                            onConfigChanged = ::postReadConfigChanged
                        )

                        ReaderStyleTab.TYPOGRAPHY -> ReaderTypographyPanel(
                            style = style,
                            tick = refreshTick,
                            onOpenFont = { showDialogFragment<FontSelectDialog>() },
                            onOpenIndent = ::showTextIndentDialog,
                            onOpenPadding = { openPaddingConfig(PaddingConfigDialog.AREA_BODY) },
                            onOpenChineseConverter = ::cycleChineseConverter,
                            onPageAnimChanged = ::applyPageAnim,
                            onOpenAdvancedTitle = { openExternal(AdvancedTitleManageActivity::class.java) },
                            onOpenLayoutProfile = { openExternal(LayoutProfileManageActivity::class.java) },
                            onOpenAdvancedHeader = { openAdvancedTip(AdvancedTipSlot.HEADER) },
                            onOpenAdvancedFooter = { openAdvancedTip(AdvancedTipSlot.FOOTER) },
                            onOpenTipConfig = ::openTipConfig,
                            onOpenTitleStyle = ::openTitleStyle,
                            onOpenHeaderFooterPadding = { openPaddingConfig(PaddingConfigDialog.AREA_HEADER_FOOTER) },
                            onConfigChanged = ::postReadConfigChanged
                        )

                        ReaderStyleTab.HIGHLIGHT -> ReaderHighlightPanel(
                            style = style,
                            onOpenRules = {
                                dismissAllowingStateLoss()
                                callBack?.showHighlightRuleManage()
                            },
                            onOpenChapterHighlights = {
                                dismissAllowingStateLoss()
                                callBack?.showHighlightManageDialog()
                            }
                        )
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 预设
    // -----------------------------------------------------------------------

    private fun changeBgTextConfig(index: Int) {
        val oldIndex = ReadBookConfig.styleSelect
        if (index !in ReadBookConfig.configList.indices || index == oldIndex) return
        ReadBook.book?.setPageAnim(-1)
        ReadBookConfig.styleSelect = index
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

    private fun showTextIndentDialog() {
        showComposeChoiceListDialog(
            title = getString(R.string.text_indent),
            labels = resources.getStringArray(R.array.indent).toList()
        ) { index ->
            ReadBookConfig.paragraphIndent = "　".repeat(index)
            refreshTick++
            postReadConfigChanged(8, 5)
        }
    }

    /** 高级标题 / 排版方案这类编辑页体量大，跳独立 Activity，抽屉先收起。 */
    private fun openExternal(target: Class<*>) {
        dismissAllowingStateLoss()
        startActivity(Intent(requireContext(), target))
    }

    private fun openAdvancedTip(slot: AdvancedTipSlot) {
        val context = requireContext()
        dismissAllowingStateLoss()
        AdvancedTipManageActivity.start(context, slot)
    }

    /** 页眉页脚的信息与颜色（显示模式、左中右三区、文字/分隔线颜色）—— TipConfigDialog 的页眉页脚段。 */
    private fun openTipConfig() = openTipSection(TipConfigDialog.SECTION_HEADER_FOOTER)

    /** 标题样式（字号 / 上边距 / 下边距 / 对齐）—— TipConfigDialog 的标题段。 */
    private fun openTitleStyle() = openTipSection(TipConfigDialog.SECTION_TITLE_ONLY)

    private fun openTipSection(section: Int) {
        val manager = parentFragmentManager
        pendingOpen = {
            TipConfigDialog.ofSection(section).show(manager, "tipConfigDialog")
        }
        dismissAllowingStateLoss()
    }

    /**
     * 边距按段打开：PaddingConfigDialog 本身把页眉/正文/页脚三段叠在一起，
     * 从「正文」进只给正文段，从「页眉页脚」进只给页眉 + 页脚段。
     */
    private fun openPaddingConfig(area: Int) {
        val manager = parentFragmentManager
        pendingOpen = {
            if (ReadBook.usesPageTemplate()) {
                ReaderTemplateDialog().show(manager, "readerTemplateDialog")
            } else {
                PaddingConfigDialog.ofArea(area).show(manager, "paddingConfigDialog")
            }
        }
        dismissAllowingStateLoss()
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
