package io.legado.app.ui.book.read.config

import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.appcompat.widget.AppCompatImageView
import io.legado.app.help.glide.ImageLoader
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.constant.PageAnim
import io.legado.app.constant.PageAnimationSpeed
import io.legado.app.help.config.AppConfig
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import androidx.compose.runtime.remember
import io.legado.app.help.config.EpubLoadingTemplate
import io.legado.app.utils.postEvent
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplate
import io.legado.app.constant.EventBus
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.LayoutProfile
import io.legado.app.help.config.LayoutProfileStore
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ReaderFontWeight
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.releaseComposeImage
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.utils.dpToPx
import kotlin.math.roundToInt

/**
 * 阅读界面设置的一级分栏。
 *
 * 分栏只决定「显示哪一组设置」，不引入新的数据层：每一项仍直接读写 [ReadBookConfig]，
 * 改动后把 EventBus.UP_CONFIG 的刷新码交回宿主对话框，避免和正文刷新逻辑耦合。
 */
internal enum class ReaderStyleTab(val labelRes: Int) {
    PRESET(R.string.reader_style_tab_preset),
    APPEARANCE(R.string.reader_style_tab_appearance),
    TYPOGRAPHY(R.string.reader_style_tab_typography),
}

@Composable
internal fun ReaderStyleTabDock(
    selectedIndex: Int,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onSelected: (Int) -> Unit
) {
    val tabs = ReaderStyleTab.entries
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(style.actionRadius))
            .background(style.fieldSurface)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .height(32.dp)
                    .clip(RoundedCornerShape(style.actionRadius))
                    .then(if (selected) Modifier.background(style.accent) else Modifier)
                    .clickable(role = Role.Tab) { onSelected(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(tab.labelRes),
                    color = if (selected) Color.White else style.primaryText,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 方案：先选渲染方式，再列出这种方式下的方案
// ---------------------------------------------------------------------------

@Composable
internal fun ReaderSchemePanel(
    style: AppDialogStyle,
    tick: Int,
    onSelectRenderMode: (Boolean) -> Unit,
    onApplyNativeProfile: (LayoutProfile) -> Unit,
    onApplyEpubTemplate: (EpubLoadingTemplate) -> Unit,
    onOpenLayoutProfile: () -> Unit,
    onOpenEpubTemplates: () -> Unit,
    onOpenReaderTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val epubMode = ReadBookConfig.usingEpubLayout
    val pageTemplates = remember(tick, epubMode) {
        if (epubMode) runCatching { EpubReaderTemplateStore.list() }.getOrDefault(emptyList())
        else emptyList()
    }
    val selectedPageTemplateId = remember(tick, epubMode) {
        if (epubMode) {
            ReadBookConfig.config.readerTemplateId.ifEmpty { EpubReaderTemplateStore.defaultId }
        } else ""
    }
    var nativeExpanded by rememberSaveable { mutableStateOf(false) }
    var loadingExpanded by rememberSaveable { mutableStateOf(false) }
    var readerExpanded by rememberSaveable { mutableStateOf(false) }
    val nativeProfiles = remember(tick) {
        runCatching { LayoutProfileStore.list().filter { it.isNative } }.getOrDefault(emptyList())
    }
    val epubTemplates = remember(tick) {
        runCatching { EpubLoadingTemplateStore.all(context) }.getOrDefault(emptyList())
    }
    val selectedTemplateId = remember(tick) {
        runCatching { EpubLoadingTemplateStore.selected(context).id }.getOrNull().orEmpty()
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionCard(style = style, title = stringResource(R.string.reader_render_mode)) {
            ReaderSegmentedOptions(
                options = listOf(
                    ReaderOption("native", stringResource(R.string.reader_render_mode_native)),
                    ReaderOption("epub", stringResource(R.string.reader_render_mode_epub))
                ),
                selectedValue = if (epubMode) "epub" else "native",
                style = style,
                pillStyle = true
            ) { value ->
                onSelectRenderMode(value == "epub")
            }
            Text(
                text = stringResource(R.string.reader_render_mode_hint),
                color = style.secondaryText,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (epubMode) {
            ReaderSectionCard(
                style = style,
                title = stringResource(R.string.reader_scheme_epub_section),
                contentPadding = PaddingValues(6.dp)
            ) {
                ReaderCollapsibleHeader(
                    title = stringResource(R.string.reader_scheme_epub_loading_title),
                    expanded = loadingExpanded,
                    style = style,
                    onClick = { loadingExpanded = !loadingExpanded }
                )
                if (loadingExpanded) {
                    if (epubTemplates.isEmpty()) {
                        Text(
                            text = "暂无加载模板",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    } else {
                        epubTemplates.forEach { template ->
                            val active = template.id == selectedTemplateId
                            ReaderNavigationRow(
                                title = if (active) "\u2713 ${template.name}" else template.name,
                                summary = template.description,
                                style = style,
                                onClick = { onApplyEpubTemplate(template) }
                            )
                        }
                    }
                }
                ReaderNavigationRow(
                    title = stringResource(R.string.reader_scheme_manage_epub_loading),
                    summary = null,
                    style = style,
                    onClick = onOpenEpubTemplates
                )
                ReaderCollapsibleHeader(
                    title = stringResource(R.string.reader_scheme_epub_reader_title),
                    expanded = readerExpanded,
                    style = style,
                    onClick = { readerExpanded = !readerExpanded }
                )
                if (readerExpanded) {
                    if (pageTemplates.isEmpty()) {
                        Text(
                            text = "暂无渲染模板",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    } else {
                        pageTemplates.forEach { template ->
                            val active = template.id == selectedPageTemplateId
                            ReaderNavigationRow(
                                title = if (active) "\u2713 ${template.name}" else template.name,
                                summary = template.description.ifBlank { null },
                                style = style,
                                onClick = {
                                    runCatching {
                                        EpubReaderTemplateStore.saveSelection(template.id)
                                        postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                                    }
                                }
                            )
                        }
                    }
                }
                ReaderNavigationRow(
                    title = stringResource(R.string.reader_scheme_manage_epub_reader),
                    summary = null,
                    style = style,
                    onClick = onOpenReaderTemplates
                )
            }
        } else {
            ReaderSectionCard(
                style = style,
                title = stringResource(R.string.reader_scheme_native_title),
                contentPadding = PaddingValues(6.dp)
            ) {
                ReaderCollapsibleHeader(
                    title = "方案列表",
                    expanded = nativeExpanded,
                    style = style,
                    onClick = { nativeExpanded = !nativeExpanded }
                )
                if (nativeExpanded) {
                    if (nativeProfiles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.reader_scheme_native_empty),
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    } else {
                        val activeName = ReadBookConfig.durConfig.name
                        nativeProfiles.forEach { profile ->
                            ReaderNavigationRow(
                                title = profile.name.ifBlank { stringResource(R.string.text) },
                                summary = if (profile.name == activeName) {
                                    stringResource(R.string.reader_scheme_active)
                                } else {
                                    null
                                },
                                style = style,
                                onClick = { onApplyNativeProfile(profile) }
                            )
                        }
                    }
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                ReaderNavigationRow(
                    title = stringResource(R.string.reader_scheme_manage_native),
                    summary = null,
                    style = style,
                    onClick = onOpenLayoutProfile
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 外观
// ---------------------------------------------------------------------------

@Composable
internal fun ReaderAppearancePanel(
    style: AppDialogStyle,
    tick: Int,
    onPickTextColor: () -> Unit,
    onPickBgColor: () -> Unit,
    onPickAccentColor: () -> Unit,
    bgPresetImages: List<String>,
    onPickBgImage: () -> Unit,
    onConfigChanged: (IntArray) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionCard(style = style, title = stringResource(R.string.read_style_section_colors)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ReaderColorAction(
                    text = stringResource(R.string.text_color),
                    color = Color(ReadBookConfig.durConfig.curTextColor()),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = onPickTextColor
                )
                ReaderColorAction(
                    text = stringResource(R.string.bg_color),
                    color = currentBgSwatch(),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = onPickBgColor
                )
                ReaderColorAction(
                    text = stringResource(R.string.text_accent_color),
                    color = Color(ReadBookConfig.durConfig.curTextAccentColor()),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = onPickAccentColor
                )
            }
        }
        var bgImageExpanded by rememberSaveable { mutableStateOf(false) }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
            ReaderCollapsibleHeader(
                title = stringResource(R.string.bg_image),
                expanded = bgImageExpanded,
                style = style,
                onClick = { bgImageExpanded = !bgImageExpanded }
            )
            val currentBgName = ReadBookConfig.durConfig.curBgStr().takeIf {
                ReadBookConfig.durConfig.curBgType() != 0
            }
            if (!currentBgName.isNullOrBlank()) {
                Text(
                    text = currentBgName,
                    color = style.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
            if (!bgImageExpanded) return@ReaderSectionCard
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "select_image") {
                    ReaderSelectImageTile(style = style, onClick = onPickBgImage)
                }
                items(bgPresetImages, key = { it }) { imageName ->
                    ReaderPresetBackgroundTile(
                        imageName = imageName,
                        style = style,
                        onClick = {
                            ReadBookConfig.durConfig.setCurBg(1, imageName)
                            onConfigChanged(intArrayOf(1))
                        }
                    )
                }
            }
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
            var bgAlpha by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.bgAlpha) }
            var textShadow by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paperInkStrength) }
            ReaderPanelSliderRow(
                title = stringResource(R.string.bg_alpha),
                value = bgAlpha,
                range = 0..100,
                style = style
            ) {
                bgAlpha = it
                ReadBookConfig.bgAlpha = it
                onConfigChanged(intArrayOf(3))
            }
            ReaderPanelSliderRow(
                title = stringResource(R.string.text_shadow),
                value = textShadow,
                range = 0..100,
                style = style,
                valueText = if (textShadow == 0) stringResource(R.string.jf_convert_o) else "$textShadow%"
            ) {
                textShadow = it
                ReadBookConfig.paperInkStrength = it
                onConfigChanged(intArrayOf(2, 9, 6))
            }
        }
        if (!ReadBookConfig.isComic) {
            ReaderUnderlineCard(style = style, tick = tick, onConfigChanged = onConfigChanged)
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
            var darkStatusIcon by rememberSaveable(tick) {
                mutableStateOf(ReadBookConfig.durConfig.curStatusIconDark())
            }
            var scrollFollowBg by rememberSaveable(tick) {
                mutableStateOf(ReadBookConfig.durConfig.curReadScrollFollowBackground())
            }
            ReaderSwitchRow(
                title = stringResource(R.string.dark_status_icon),
                checked = darkStatusIcon,
                style = style
            ) {
                darkStatusIcon = it
                ReadBookConfig.durConfig.setCurStatusIconDark(it)
                onConfigChanged(intArrayOf(0))
            }
            ReaderSwitchRow(
                title = stringResource(R.string.read_scroll_follow_background),
                checked = scrollFollowBg,
                style = style,
                summary = stringResource(R.string.read_scroll_follow_background_summary)
            ) {
                scrollFollowBg = it
                ReadBookConfig.durConfig.setCurReadScrollFollowBackground(it)
                onConfigChanged(intArrayOf(1, 5))
            }
        }
    }
}

@Composable
private fun ReaderUnderlineCard(
    style: AppDialogStyle,
    tick: Int,
    onConfigChanged: (IntArray) -> Unit
) {
    ReaderSectionCard(
        style = style,
        title = stringResource(R.string.text_underline),
        contentPadding = PaddingValues(8.dp)
    ) {
        var underlineMode by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.underlineMode) }
        var strokeWidthStep by rememberSaveable(tick) {
            mutableIntStateOf((ReadBookConfig.underlineStrokeWidth * 2f).roundToInt())
        }
        var dashLength by rememberSaveable(tick) {
            mutableIntStateOf(ReadBookConfig.underlineDashLength.roundToInt())
        }
        ReaderSegmentedOptions(
            options = listOf(
                ReaderOption("0", "关闭"),
                ReaderOption("1", "实线"),
                ReaderOption("2", "虚线")
            ),
            selectedValue = underlineMode.toString(),
            style = style,
            pillStyle = true
        ) { value ->
            val next = value.toIntOrNull() ?: return@ReaderSegmentedOptions
            if (next == underlineMode) return@ReaderSegmentedOptions
            underlineMode = next
            ReadBookConfig.underlineMode = next
            onConfigChanged(intArrayOf(9, 11))
        }
        if (underlineMode != 0) {
            ReaderPanelSliderRow(
                title = stringResource(R.string.underline_stroke_width),
                value = strokeWidthStep,
                range = 1..8,
                style = style,
                valueText = "${strokeWidthStep / 2f} dp"
            ) {
                strokeWidthStep = it
                ReadBookConfig.underlineStrokeWidth = it / 2f
                onConfigChanged(intArrayOf(9, 11))
            }
        }
        if (underlineMode == 2) {
            ReaderPanelSliderRow(
                title = stringResource(R.string.underline_dash_length),
                value = dashLength,
                range = 2..30,
                style = style,
                valueText = "$dashLength dp"
            ) {
                dashLength = it
                ReadBookConfig.underlineDashLength = it.toFloat()
                onConfigChanged(intArrayOf(9, 11))
            }
        }
    }
}

@Composable
private fun ReaderColorAction(
    text: String,
    color: Color,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 42.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(color))
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = text,
                color = style.primaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun currentBgSwatch(): Color {
    val config = ReadBookConfig.durConfig
    return if (config.curBgType() == 0) {
        runCatching { Color(config.curBgStr().toColorInt()) }.getOrDefault(Color(0xFF015A86))
    } else {
        Color(0xFF015A86)
    }
}

// ---------------------------------------------------------------------------
// 排版
// ---------------------------------------------------------------------------

@Composable
internal fun ReaderTypographyPanel(
    style: AppDialogStyle,
    tick: Int,
    onOpenFont: () -> Unit,
    onOpenChineseConverter: () -> Unit,
    onPageAnimChanged: (Int) -> Unit,
    onOpenAdvancedTitle: () -> Unit,
    onOpenAdvancedHeader: () -> Unit,
    onOpenAdvancedFooter: () -> Unit,
    advancedTitleEntries: List<ReaderAdvancedEntry>,
    headerTipEntries: List<ReaderAdvancedEntry>,
    footerTipEntries: List<ReaderAdvancedEntry>,
    onApplyAdvancedTitle: (String) -> Unit,
    onApplyAdvancedHeader: (String) -> Unit,
    onApplyAdvancedFooter: (String) -> Unit,
    onOpenHighlightManage: () -> Unit,
    tipActions: ReaderTipActions,
    highlightRules: List<HighlightRule>,
    highlightSorting: Boolean,
    highlightActions: ReaderHighlightActions,
    onConfigChanged: (IntArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val chineseLabels = stringArrayResource(R.array.chinese_mode)
    var typographySubTab by rememberSaveable { mutableIntStateOf(0) }
    // 正文页的两个折叠项：文字与段落、边距，默认都折叠
    var textSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var paddingSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var indentSectionExpanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
            ReaderSegmentedOptions(
                options = typographySubPages(),
                selectedValue = typographySubTab.toString(),
                style = style,
                pillStyle = true
            ) { value ->
                typographySubTab = value.toIntOrNull()?.coerceIn(0, 3) ?: 0
            }
        }
        if (typographySubTab == 0) {
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                ReaderCollapsibleHeader(
                    title = stringResource(R.string.read_style_section_text),
                    expanded = textSectionExpanded,
                    style = style,
                    onClick = { textSectionExpanded = !textSectionExpanded }
                )
                if (!textSectionExpanded) return@ReaderSectionCard
                var textSize by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.textSize - 5) }
                var letterSpacing by rememberSaveable(tick) {
                    mutableIntStateOf((ReadBookConfig.letterSpacing * 100).toInt() + 50)
                }
                var lineSpacing by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.lineSpacingExtra) }
                var paragraphSpacing by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paragraphSpacing) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReaderMetricTile(
                        label = stringResource(R.string.text_size),
                        value = textSize,
                        valueText = (textSize + 5).toString(),
                        range = 0..45,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        textSize = it
                        ReadBookConfig.textSize = it + 5
                        onConfigChanged(intArrayOf(8, 5))
                    }
                    ReaderMetricTile(
                        label = stringResource(R.string.text_letter_spacing),
                        value = letterSpacing,
                        valueText = ((letterSpacing - 50) / 100f).toString(),
                        range = 0..100,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        letterSpacing = it
                        ReadBookConfig.letterSpacing = (it - 50) / 100f
                        onConfigChanged(intArrayOf(8, 5))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReaderMetricTile(
                        label = stringResource(R.string.line_size),
                        value = lineSpacing,
                        valueText = ((lineSpacing - 10) / 10f).toString(),
                        range = 0..20,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        lineSpacing = it
                        ReadBookConfig.lineSpacingExtra = it
                        onConfigChanged(intArrayOf(8, 5))
                    }
                    ReaderMetricTile(
                        label = stringResource(R.string.paragraph_size),
                        value = paragraphSpacing,
                        valueText = (paragraphSpacing / 10f).toString(),
                        range = 0..20,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        paragraphSpacing = it
                        ReadBookConfig.paragraphSpacing = it
                        onConfigChanged(intArrayOf(8, 5))
                    }
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                ReaderCollapsibleHeader(
                    title = stringResource(R.string.padding),
                    expanded = paddingSectionExpanded,
                    style = style,
                    onClick = { paddingSectionExpanded = !paddingSectionExpanded }
                )
                if (!paddingSectionExpanded) return@ReaderSectionCard
                var padTop by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paddingTop) }
                var padBottom by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paddingBottom) }
                var padLeft by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paddingLeft) }
                var padRight by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.paddingRight) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReaderMetricTile(
                        label = stringResource(R.string.top),
                        value = padTop,
                        valueText = padTop.toString(),
                        range = 0..200,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        padTop = it
                        ReadBookConfig.paddingTop = it
                        onConfigChanged(intArrayOf(10, 5))
                    }
                    ReaderMetricTile(
                        label = stringResource(R.string.bottom),
                        value = padBottom,
                        valueText = padBottom.toString(),
                        range = 0..100,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        padBottom = it
                        ReadBookConfig.paddingBottom = it
                        onConfigChanged(intArrayOf(10, 5))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReaderMetricTile(
                        label = stringResource(R.string.left),
                        value = padLeft,
                        valueText = padLeft.toString(),
                        range = 0..100,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        padLeft = it
                        ReadBookConfig.paddingLeft = it
                        onConfigChanged(intArrayOf(10, 5))
                    }
                    ReaderMetricTile(
                        label = stringResource(R.string.right),
                        value = padRight,
                        valueText = padRight.toString(),
                        range = 0..100,
                        style = style,
                        modifier = Modifier.weight(1f)
                    ) {
                        padRight = it
                        ReadBookConfig.paddingRight = it
                        onConfigChanged(intArrayOf(10, 5))
                    }
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                ReaderCollapsibleHeader(
                    title = stringResource(R.string.text_indent),
                    expanded = indentSectionExpanded,
                    style = style,
                    onClick = { indentSectionExpanded = !indentSectionExpanded }
                )
                if (!indentSectionExpanded) return@ReaderSectionCard
                val indentLabels = stringArrayResource(R.array.indent)
                var indentIndex by rememberSaveable(tick) {
                    mutableIntStateOf(ReadBookConfig.paragraphIndent.length)
                }
                ReaderSegmentedOptions(
                    options = indentLabels.mapIndexed { index, label ->
                        ReaderOption(index.toString(), label)
                    },
                    selectedValue = indentIndex.toString(),
                    style = style,
                    pillStyle = true
                ) { value ->
                    val index = value.toIntOrNull() ?: return@ReaderSegmentedOptions
                    indentIndex = index
                    ReadBookConfig.paragraphIndent = "\u3000".repeat(index)
                    onConfigChanged(intArrayOf(8, 5))
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
                var textWeight by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.textWeight) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.text_font_weight),
                        modifier = Modifier.weight(1f),
                        color = style.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight(textWeight.coerceIn(100, 900))
                    )
                    Text(
                        text = textWeight.toString(),
                        color = style.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                AppThemedStepperSlider(
                    value = textWeight.coerceIn(ReaderFontWeight.MIN, ReaderFontWeight.MAX),
                    range = ReaderFontWeight.MIN..ReaderFontWeight.MAX,
                    onValueChange = {
                        textWeight = it
                        ReadBookConfig.textWeight = it
                    },
                    onValueChangeFinished = { onConfigChanged(intArrayOf(8, 9, 6)) },
                    palette = style.toMiuixPalette(),
                    trackHeight = 34.dp,
                    thumbSize = 26.dp,
                    endpointWidth = 30.dp
                )
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ReaderTextAction(
                        text = stringResource(R.string.text_font),
                        style = style,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFont
                    )
                    if (!ReadBookConfig.usingEpubLayout) {
                        ReaderTextAction(
                            text = chineseLabels.getOrElse(AppConfig.chineseConverterType) { "" },
                            style = style,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenChineseConverter
                        )
                    }
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
                var selectedAnim by rememberSaveable(tick) { mutableIntStateOf(ReadBook.pageAnim()) }
                var selectedAnimationSpeed by rememberSaveable(tick) {
                    mutableIntStateOf(ReadBookConfig.pageAnimationSpeed.preferenceValue)
                }
                ReaderSegmentedOptions(
                    options = pageAnimOptions(),
                    selectedValue = selectedAnim.toString(),
                    style = style,
                    scrollable = true,
                    pillStyle = true
                ) { value ->
                    val anim = value.toIntOrNull() ?: return@ReaderSegmentedOptions
                    if (selectedAnim == anim) return@ReaderSegmentedOptions
                    selectedAnim = anim
                    onPageAnimChanged(anim)
                }
                Text(
                    text = stringResource(R.string.page_animation_speed),
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 2.dp)
                )
                ReaderSegmentedOptions(
                    options = pageAnimationSpeedOptions(),
                    selectedValue = selectedAnimationSpeed.toString(),
                    style = style,
                    pillStyle = true
                ) { value ->
                    val preferenceValue = value.toIntOrNull() ?: return@ReaderSegmentedOptions
                    val speed = PageAnimationSpeed.fromPreference(preferenceValue)
                    if (selectedAnimationSpeed == speed.preferenceValue) return@ReaderSegmentedOptions
                    ReadBookConfig.pageAnimationSpeed = speed
                    selectedAnimationSpeed = speed.preferenceValue
                }
            }
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                var shareLayout by rememberSaveable(tick) { mutableStateOf(ReadBookConfig.shareLayout) }
                ReaderSwitchRow(
                    title = stringResource(R.string.share_layout),
                    checked = shareLayout,
                    style = style
                ) {
                    shareLayout = it
                    ReadBookConfig.shareLayout = it
                    onConfigChanged(intArrayOf(1, 2, 5))
                }
            }
        } else if (typographySubTab == 3) {
            ReaderHighlightRulesPanel(
                style = style,
                rules = highlightRules,
                sorting = highlightSorting,
                actions = highlightActions,
                onOpenManage = onOpenHighlightManage
            )
        } else {
            ReaderTypographySubPage(
                subTab = typographySubTab,
                style = style,
                tick = tick,
                tipActions = tipActions,
                onConfigChanged = onConfigChanged,
                onOpenAdvancedTitle = onOpenAdvancedTitle,
                onOpenAdvancedHeader = onOpenAdvancedHeader,
                onOpenAdvancedFooter = onOpenAdvancedFooter,
                advancedTitleEntries = advancedTitleEntries,
                headerTipEntries = headerTipEntries,
                footerTipEntries = footerTipEntries,
                onApplyAdvancedTitle = onApplyAdvancedTitle,
                onApplyAdvancedHeader = onApplyAdvancedHeader,
                onApplyAdvancedFooter = onApplyAdvancedFooter
            )
        }
    }
}

@Composable
private fun ReaderCollapsibleHeader(
    title: String,
    expanded: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = style.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            painter = painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
            contentDescription = null,
            tint = style.secondaryText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ReaderMetricTile(
    label: String,
    value: Int,
    valueText: String,
    range: IntRange,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 58.dp),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    color = style.primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = valueText,
                    color = style.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            AppThemedStepperSlider(
                value = value.coerceIn(range),
                range = range,
                onValueChange = { onValueChange(it.coerceIn(range)) },
                palette = style.toMiuixPalette(),
                trackHeight = 34.dp,
                thumbSize = 26.dp,
                endpointWidth = 30.dp
            )
        }
    }
}

@Composable
private fun ReaderPanelSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    style: AppDialogStyle,
    valueText: String = "$value%",
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = style.primaryText,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                color = style.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        AppThemedStepperSlider(
            value = value.coerceIn(range),
            range = range,
            onValueChange = { onValueChange(it.coerceIn(range)) },
            palette = style.toMiuixPalette(),
            trackHeight = 32.dp,
            thumbSize = 24.dp,
            endpointWidth = 28.dp
        )
    }
}

internal fun pageAnimOptions(): List<ReaderOption> = listOf(
    ReaderOption(PageAnim.coverPageAnim.toString(), "覆盖"),
    ReaderOption(PageAnim.linkedCoverPageAnim.toString(), "上下"),
    ReaderOption(PageAnim.slidePageAnim.toString(), "平移"),
    ReaderOption(PageAnim.simulationPageAnim.toString(), "仿真"),
    ReaderOption(PageAnim.scrollPageAnim.toString(), "滚动"),
    ReaderOption(PageAnim.noAnim.toString(), "无")
)

internal fun pageAnimationSpeedOptions(): List<ReaderOption> = listOf(
    ReaderOption(PageAnimationSpeed.EXTREME.preferenceValue.toString(), "极快"),
    ReaderOption(PageAnimationSpeed.STANDARD.preferenceValue.toString(), "标准"),
    ReaderOption(PageAnimationSpeed.RELAXED.preferenceValue.toString(), "舒缓"),
    ReaderOption(PageAnimationSpeed.ELEGANT.preferenceValue.toString(), "优雅")
)

// ---------------------------------------------------------------------------
// 高亮：排版 → 高亮。规则列表直接内嵌，启用/禁用立刻生效，不用跳管理页
// ---------------------------------------------------------------------------

/** 标题样式 / 信息与颜色（原 TipConfigDialog）内嵌到「排版」页后需要的外部动作。 */
internal data class ReaderTipActions(
    val showSelector: (String, List<String>, (Int) -> Unit) -> Unit,
    val onShowTipColorPicker: () -> Unit,
    val onShowTipDividerColorPicker: () -> Unit,
    val onOpenAdvancedTitle: () -> Unit
)

internal data class ReaderAdvancedEntry(
    val id: String,
    val name: String,
    val active: Boolean
)

internal data class ReaderHighlightActions(
    val onToggle: (HighlightRule) -> Unit,
    val onDelete: (HighlightRule) -> Unit,
    val onLongPress: (HighlightRule) -> Unit,
    val onMove: (HighlightRule, Int) -> Unit,
    val onDoneSorting: () -> Unit
)

@Composable
internal fun ReaderHighlightRulesPanel(
    style: AppDialogStyle,
    rules: List<HighlightRule>,
    sorting: Boolean,
    actions: ReaderHighlightActions,
    onOpenManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rulesExpanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sorting) {
            ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.highlight_rule_sorting_hint),
                        color = style.secondaryText,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    ReaderTextAction(
                        text = stringResource(R.string.complete),
                        style = style,
                        onClick = actions.onDoneSorting
                    )
                }
            }
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
            ReaderCollapsibleHeader(
                title = "高亮规则",
                expanded = rulesExpanded,
                style = style,
                onClick = { rulesExpanded = !rulesExpanded }
            )
            if (!rulesExpanded) return@ReaderSectionCard
            if (rules.isEmpty()) {
                Text(
                    text = stringResource(R.string.highlight_rule_empty),
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                )
            } else {
                rules.forEachIndexed { index, rule ->
                    ReaderHighlightRuleRow(
                        style = style,
                        rule = rule,
                        sorting = sorting,
                        canMoveUp = index > 0,
                        canMoveDown = index < rules.lastIndex,
                        actions = actions
                    )
                    if (index != rules.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .height(1.dp)
                                .background(style.stroke)
                        )
                    }
                }
            }
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
            ReaderNavigationRow(
                title = "管理高亮规则",
                summary = stringResource(R.string.highlight_rule_manage_summary),
                style = style,
                onClick = onOpenManage
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderHighlightRuleRow(
    style: AppDialogStyle,
    rule: HighlightRule,
    sorting: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    actions: ReaderHighlightActions
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (!sorting) actions.onToggle(rule) },
                onLongClick = { actions.onLongPress(rule) }
            )
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.displayName(),
                color = style.primaryText,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val scope = when {
                rule.global -> stringResource(R.string.highlight_rule_global)
                rule.bookUrl != null -> stringResource(R.string.highlight_rule_this_book)
                else -> stringResource(R.string.highlight_rule_unbound)
            }
            val info = listOf(rule.groupName, scope)
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (info.isNotBlank()) {
                Text(
                    text = info,
                    color = style.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (sorting) {
            ReaderSortArrowButton(
                up = true,
                enabled = canMoveUp,
                style = style,
                onClick = { actions.onMove(rule, -1) }
            )
            ReaderSortArrowButton(
                up = false,
                enabled = canMoveDown,
                style = style,
                onClick = { actions.onMove(rule, 1) }
            )
        } else {
            LegadoMiuixSwitch(
                checked = rule.enabled,
                onCheckedChange = { actions.onToggle(rule) },
                palette = style.toMiuixPalette()
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(style.actionRadius))
                    .clickable(role = Role.Button) { actions.onDelete(rule) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_outline_delete),
                    contentDescription = stringResource(R.string.delete),
                    tint = style.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ReaderSortArrowButton(
    up: Boolean,
    enabled: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (up) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
            contentDescription = null,
            tint = if (enabled) style.primaryText else style.secondaryText.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ReaderNavigationRow(
    title: String,
    summary: String?,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(style.actionRadius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = style.primaryText,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        summary?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = style.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            painter = painterResource(R.drawable.ic_arrow_right),
            contentDescription = null,
            tint = style.secondaryText,
            modifier = Modifier.size(16.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// 排版 · 二级分页（正文 / 标题 / 页眉页脚）
// ---------------------------------------------------------------------------

internal fun typographySubPages(): List<ReaderOption> = listOf(
    ReaderOption("0", "正文"),
    ReaderOption("1", "标题"),
    ReaderOption("2", "页眉页脚"),
    ReaderOption("3", "高亮"),
)

/**
 * 标题、页眉页脚两页只是入口：真正的编辑界面体量都不小，
 * 塞进抽屉会让「界面」面板变成第二套设置页，所以统一跳独立页面。
 */
@Composable
private fun ReaderTypographySubPage(
    subTab: Int,
    style: AppDialogStyle,
    tick: Int,
    tipActions: ReaderTipActions,
    onConfigChanged: (IntArray) -> Unit,
    onOpenAdvancedTitle: () -> Unit,
    onOpenAdvancedHeader: () -> Unit,
    onOpenAdvancedFooter: () -> Unit,
    advancedTitleEntries: List<ReaderAdvancedEntry>,
    headerTipEntries: List<ReaderAdvancedEntry>,
    footerTipEntries: List<ReaderAdvancedEntry>,
    onApplyAdvancedTitle: (String) -> Unit,
    onApplyAdvancedHeader: (String) -> Unit,
    onApplyAdvancedFooter: (String) -> Unit,
) {
    // 标题样式 / 信息与颜色 / 页眉页脚边距：以前都是弹窗，现在默认折叠内嵌在这里
    var titleStyleExpanded by rememberSaveable { mutableStateOf(false) }
    var tipInfoExpanded by rememberSaveable { mutableStateOf(false) }
    var tipPaddingExpanded by rememberSaveable { mutableStateOf(false) }
    var advancedTitleExpanded by rememberSaveable { mutableStateOf(false) }
    var advancedHeaderExpanded by rememberSaveable { mutableStateOf(false) }
    var advancedFooterExpanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (subTab) {
            1 -> {
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "标题样式",
                        expanded = titleStyleExpanded,
                        style = style,
                        onClick = { titleStyleExpanded = !titleStyleExpanded }
                    )
                }
                if (titleStyleExpanded) {
                    TipConfigSections(
                        style = style,
                        colorRefreshTick = tick,
                        section = TipConfigDialog.SECTION_TITLE_ONLY,
                        onShowAdvancedTitleConfig = tipActions.onOpenAdvancedTitle,
                        onShowSelector = tipActions.showSelector,
                        onShowTipColorPicker = tipActions.onShowTipColorPicker,
                        onShowTipDividerColorPicker = tipActions.onShowTipDividerColorPicker,
                        onColorChanged = {}
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "高级标题",
                        expanded = advancedTitleExpanded,
                        style = style,
                        onClick = { advancedTitleExpanded = !advancedTitleExpanded }
                    )
                    if (!advancedTitleExpanded) return@ReaderSectionCard
                    if (advancedTitleEntries.isEmpty()) {
                        Text(
                            text = "暂无高级标题模板",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    } else {
                        advancedTitleEntries.forEach { entry ->
                            ReaderNavigationRow(
                                title = if (entry.active) "\u2713 ${entry.name}" else entry.name,
                                summary = if (entry.active) "当前使用" else null,
                                style = style,
                                onClick = { onApplyAdvancedTitle(entry.id) }
                            )
                        }
                    }
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "管理高级标题",
                        summary = "多级标题 / 图片 / 分段",
                        style = style,
                        onClick = onOpenAdvancedTitle
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(10.dp)) {
                    Text(
                        text = "「标题样式」管字号、上下边距和对齐；「高级标题」是按模板配置的多级标题 / 图片 / 分段。",
                        color = style.secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            else -> {
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "信息与颜色",
                        expanded = tipInfoExpanded,
                        style = style,
                        onClick = { tipInfoExpanded = !tipInfoExpanded }
                    )
                }
                if (tipInfoExpanded) {
                    TipConfigSections(
                        style = style,
                        colorRefreshTick = tick,
                        section = TipConfigDialog.SECTION_HEADER_FOOTER,
                        onShowAdvancedTitleConfig = tipActions.onOpenAdvancedTitle,
                        onShowSelector = tipActions.showSelector,
                        onShowTipColorPicker = tipActions.onShowTipColorPicker,
                        onShowTipDividerColorPicker = tipActions.onShowTipDividerColorPicker,
                        onColorChanged = {}
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "页眉页脚边距",
                        expanded = tipPaddingExpanded,
                        style = style,
                        onClick = { tipPaddingExpanded = !tipPaddingExpanded }
                    )
                }
                if (tipPaddingExpanded) {
                    ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
                        ReaderTipPaddingInline(
                            style = style,
                            tick = tick,
                            onConfigChanged = onConfigChanged
                        )
                    }
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "高级页眉",
                        expanded = advancedHeaderExpanded,
                        style = style,
                        onClick = { advancedHeaderExpanded = !advancedHeaderExpanded }
                    )
                    if (!advancedHeaderExpanded) return@ReaderSectionCard
                    if (headerTipEntries.isEmpty()) {
                        Text(
                            text = "暂无高级页眉模板",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    } else {
                        headerTipEntries.forEach { entry ->
                            ReaderNavigationRow(
                                title = if (entry.active) "\u2713 ${entry.name}" else entry.name,
                                summary = if (entry.active) "当前使用" else null,
                                style = style,
                                onClick = { onApplyAdvancedHeader(entry.id) }
                            )
                        }
                    }
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "管理高级页眉",
                        summary = "模板 / 图片 / 自定义图形",
                        style = style,
                        onClick = onOpenAdvancedHeader
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderCollapsibleHeader(
                        title = "高级页脚",
                        expanded = advancedFooterExpanded,
                        style = style,
                        onClick = { advancedFooterExpanded = !advancedFooterExpanded }
                    )
                    if (!advancedFooterExpanded) return@ReaderSectionCard
                    if (footerTipEntries.isEmpty()) {
                        Text(
                            text = "暂无高级页脚模板",
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    } else {
                        footerTipEntries.forEach { entry ->
                            ReaderNavigationRow(
                                title = if (entry.active) "\u2713 ${entry.name}" else entry.name,
                                summary = if (entry.active) "当前使用" else null,
                                style = style,
                                onClick = { onApplyAdvancedFooter(entry.id) }
                            )
                        }
                    }
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "管理高级页脚",
                        summary = "模板 / 图片 / 自定义图形",
                        style = style,
                        onClick = onOpenAdvancedFooter
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(10.dp)) {
                    Text(
                        text = "信息与颜色里可以把书名、章节名、时间、电量、页数、进度分别放到左中右三区；" +
                            "显示模式选「高级」时，页眉页脚改由高级模板接管。",
                        color = style.secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTipPaddingInline(
    style: AppDialogStyle,
    tick: Int,
    onConfigChanged: (IntArray) -> Unit
) {
    var headerLine by rememberSaveable(tick) { mutableStateOf(ReadBookConfig.showHeaderLine) }
    var headerTop by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.headerPaddingTop) }
    var headerBottom by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.headerPaddingBottom) }
    var headerLeft by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.headerPaddingLeft) }
    var headerRight by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.headerPaddingRight) }
    var footerLine by rememberSaveable(tick) { mutableStateOf(ReadBookConfig.showFooterLine) }
    var footerTop by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.footerPaddingTop) }
    var footerBottom by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.footerPaddingBottom) }
    var footerLeft by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.footerPaddingLeft) }
    var footerRight by rememberSaveable(tick) { mutableIntStateOf(ReadBookConfig.footerPaddingRight) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.header),
            color = style.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        ReaderSwitchRow(
            title = stringResource(R.string.showLine),
            checked = headerLine,
            style = style
        ) {
            headerLine = it
            ReadBookConfig.showHeaderLine = it
            onConfigChanged(intArrayOf(2))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ReaderMetricTile(
                label = stringResource(R.string.top),
                value = headerTop,
                valueText = headerTop.toString(),
                range = 0..150,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                headerTop = it
                ReadBookConfig.headerPaddingTop = it
                onConfigChanged(intArrayOf(2))
            }
            ReaderMetricTile(
                label = stringResource(R.string.bottom),
                value = headerBottom,
                valueText = headerBottom.toString(),
                range = 0..150,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                headerBottom = it
                ReadBookConfig.headerPaddingBottom = it
                onConfigChanged(intArrayOf(2))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ReaderMetricTile(
                label = stringResource(R.string.left),
                value = headerLeft,
                valueText = headerLeft.toString(),
                range = 0..100,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                headerLeft = it
                ReadBookConfig.headerPaddingLeft = it
                onConfigChanged(intArrayOf(2))
            }
            ReaderMetricTile(
                label = stringResource(R.string.right),
                value = headerRight,
                valueText = headerRight.toString(),
                range = 0..100,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                headerRight = it
                ReadBookConfig.headerPaddingRight = it
                onConfigChanged(intArrayOf(2))
            }
        }
        Text(
            text = stringResource(R.string.footer),
            color = style.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        ReaderSwitchRow(
            title = stringResource(R.string.showLine),
            checked = footerLine,
            style = style
        ) {
            footerLine = it
            ReadBookConfig.showFooterLine = it
            onConfigChanged(intArrayOf(2))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ReaderMetricTile(
                label = stringResource(R.string.top),
                value = footerTop,
                valueText = footerTop.toString(),
                range = 0..150,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                footerTop = it
                ReadBookConfig.footerPaddingTop = it
                onConfigChanged(intArrayOf(2))
            }
            ReaderMetricTile(
                label = stringResource(R.string.bottom),
                value = footerBottom,
                valueText = footerBottom.toString(),
                range = 0..150,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                footerBottom = it
                ReadBookConfig.footerPaddingBottom = it
                onConfigChanged(intArrayOf(2))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ReaderMetricTile(
                label = stringResource(R.string.left),
                value = footerLeft,
                valueText = footerLeft.toString(),
                range = 0..100,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                footerLeft = it
                ReadBookConfig.footerPaddingLeft = it
                onConfigChanged(intArrayOf(2))
            }
            ReaderMetricTile(
                label = stringResource(R.string.right),
                value = footerRight,
                valueText = footerRight.toString(),
                range = 0..100,
                style = style,
                modifier = Modifier.weight(1f)
            ) {
                footerRight = it
                ReadBookConfig.footerPaddingRight = it
                onConfigChanged(intArrayOf(2))
            }
        }
    }
}

@Composable
private fun ReaderSelectImageTile(style: AppDialogStyle, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(82.dp)
            .height(82.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_image),
                contentDescription = stringResource(R.string.select_image),
                tint = style.primaryText,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = stringResource(R.string.select_image),
                color = style.secondaryText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun ReaderPresetBackgroundTile(
    imageName: String,
    style: AppDialogStyle,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(82.dp)
            .height(82.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(style.surface)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        AppCompatImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                        }
                    },
                    update = { imageView ->
                        ImageLoader.load(imageView.context, "file:///android_asset/bg/$imageName")
                            .centerCrop()
                            .into(imageView)
                    },
                    onRelease = { it.releaseComposeImage() }
                )
            }
            Text(
                text = imageName.substringBeforeLast("."),
                color = style.secondaryText,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}
