package io.legado.app.ui.book.read.config

import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
    HIGHLIGHT(R.string.reader_style_tab_highlight),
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
// 预设
// ---------------------------------------------------------------------------

@Composable
internal fun ReaderPresetPanel(
    style: AppDialogStyle,
    presets: List<ReadBookConfig.Config>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onEdit: (Int) -> Unit,
    onCreate: () -> Unit,
    onRename: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionCard(style = style, title = stringResource(R.string.reader_style_preset_section)) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(presets) { index, config ->
                    ReaderPresetThumb(
                        config = config,
                        selected = index == selectedIndex,
                        style = style,
                        onClick = { onSelect(index) },
                        onLongClick = { onEdit(index) }
                    )
                }
                item(key = "add") {
                    ReaderPresetAddTile(style = style, onClick = onCreate)
                }
            }
            Text(
                text = stringResource(R.string.reader_style_preset_hint),
                color = style.secondaryText,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ReaderTextAction(
                    text = stringResource(R.string.style_name),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = onRename
                )
                ReaderTextAction(
                    text = stringResource(R.string.restore),
                    style = style,
                    modifier = Modifier.weight(1f),
                    onClick = onRestore
                )
                ReaderTextAction(
                    text = stringResource(R.string.delete),
                    style = style,
                    modifier = Modifier.weight(1f),
                    enabled = presets.size > 1,
                    onClick = onDelete
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderPresetThumb(
    config: ReadBookConfig.Config,
    selected: Boolean,
    style: AppDialogStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            AndroidView(
                factory = { viewContext ->
                    CircleImageView(viewContext).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        val padding = 6.dpToPx()
                        setPadding(padding, padding, padding, padding)
                    }
                },
                update = { imageView ->
                    imageView.setText(config.name.ifBlank { context.getString(R.string.text) })
                    imageView.setTypeface(context.uiTypeface())
                    imageView.setTextColor(config.curTextColor())
                    imageView.setImageDrawable(config.curBgDrawable(100, 150))
                    imageView.borderColor = if (selected) context.accentColor else config.curTextColor()
                    imageView.setTextBold(selected)
                },
                onRelease = { it.releaseComposeImage() },
                modifier = Modifier.size(48.dp)
            )
        }
        Text(
            text = config.name.ifBlank { stringResource(R.string.text) },
            color = if (selected) style.accent else style.secondaryText,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}

@Composable
private fun ReaderPresetAddTile(style: AppDialogStyle, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(62.dp).heightIn(min = 68.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(48.dp).clickable(onClick = onClick),
            shape = CircleShape,
            color = style.fieldSurface,
            contentColor = style.primaryText,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.add),
                    tint = style.primaryText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.add),
            color = style.secondaryText,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp)
        )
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
    onOpenBackgroundLibrary: () -> Unit,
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
            ReaderNavigationRow(
                title = stringResource(R.string.bg_image),
                summary = ReadBookConfig.durConfig.curBgStr().takeIf {
                    ReadBookConfig.durConfig.curBgType() != 0
                },
                style = style,
                onClick = onOpenBackgroundLibrary
            )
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
    onOpenIndent: () -> Unit,
    onOpenPadding: () -> Unit,
    onOpenChineseConverter: () -> Unit,
    onPageAnimChanged: (Int) -> Unit,
    onOpenAdvancedTitle: () -> Unit,
    onOpenLayoutProfile: () -> Unit,
    onOpenAdvancedHeader: () -> Unit,
    onOpenAdvancedFooter: () -> Unit,
    onOpenTipConfig: () -> Unit,
    onOpenTitleStyle: () -> Unit,
    onOpenHeaderFooterPadding: () -> Unit,
    onConfigChanged: (IntArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val chineseLabels = stringArrayResource(R.array.chinese_mode)
    var typographySubTab by rememberSaveable { mutableIntStateOf(0) }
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
            ReaderSectionCard(style = style, title = stringResource(R.string.read_style_section_text)) {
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
                    ReaderTextAction(
                        text = stringResource(R.string.text_indent),
                        style = style,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenIndent
                    )
                    ReaderTextAction(
                        text = stringResource(R.string.padding),
                        style = style,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPadding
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
        } else {
            ReaderTypographySubPage(
                subTab = typographySubTab,
                style = style,
                onOpenAdvancedTitle = onOpenAdvancedTitle,
                onOpenLayoutProfile = onOpenLayoutProfile,
                onOpenAdvancedHeader = onOpenAdvancedHeader,
                onOpenAdvancedFooter = onOpenAdvancedFooter,
                onOpenTipConfig = onOpenTipConfig,
                onOpenPadding = onOpenPadding,
                onOpenTitleStyle = onOpenTitleStyle,
                onOpenHeaderFooterPadding = onOpenHeaderFooterPadding
            )
        }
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
// 高亮
// ---------------------------------------------------------------------------

@Composable
internal fun ReaderHighlightPanel(
    style: AppDialogStyle,
    onOpenRules: () -> Unit,
    onOpenChapterHighlights: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
            ReaderNavigationRow(
                title = stringResource(R.string.highlight_rule_manage_title),
                summary = stringResource(R.string.highlight_rule_manage_summary),
                style = style,
                onClick = onOpenRules
            )
            ReaderNavigationRow(
                title = stringResource(R.string.highlight_manage_title),
                summary = null,
                style = style,
                onClick = onOpenChapterHighlights
            )
        }
        ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(10.dp)) {
            Text(
                text = stringResource(R.string.reader_style_highlight_hint),
                color = style.secondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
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
// 排版 · 二级分页（正文 / 标题 / EPUB / 页眉页脚）
// ---------------------------------------------------------------------------

internal fun typographySubPages(): List<ReaderOption> = listOf(
    ReaderOption("0", "正文"),
    ReaderOption("1", "标题"),
    ReaderOption("2", "EPUB"),
    ReaderOption("3", "页眉页脚"),
)

/**
 * 标题、EPUB、页眉页脚三页只是入口：真正的编辑界面体量都不小，
 * 塞进抽屉会让「界面」面板变成第二套设置页，所以统一跳独立页面。
 */
@Composable
private fun ReaderTypographySubPage(
    subTab: Int,
    style: AppDialogStyle,
    onOpenAdvancedTitle: () -> Unit,
    onOpenLayoutProfile: () -> Unit,
    onOpenAdvancedHeader: () -> Unit,
    onOpenAdvancedFooter: () -> Unit,
    onOpenTipConfig: () -> Unit,
    onOpenPadding: () -> Unit,
    onOpenTitleStyle: () -> Unit,
    onOpenHeaderFooterPadding: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (subTab) {
            1 -> {
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "标题样式",
                        summary = "字号 / 上边距 / 下边距 / 对齐",
                        style = style,
                        onClick = onOpenTitleStyle
                    )
                    ReaderNavigationRow(
                        title = "高级标题",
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

            2 -> {
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "排版方案",
                        summary = if (ReadBookConfig.usingEpubLayout) "EPUB 渲染" else "原生排版",
                        style = style,
                        onClick = onOpenLayoutProfile
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(10.dp)) {
                    Text(
                        text = "EPUB 渲染使用独立排版，跳过段落规则并限制部分阅读功能；出现显示问题时可以切回原生排版。",
                        color = style.secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            else -> {
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "信息与颜色",
                        summary = "显示模式 / 左中右内容 / 文字与分隔线颜色",
                        style = style,
                        onClick = onOpenTipConfig
                    )
                    ReaderNavigationRow(
                        title = "页眉页脚边距",
                        summary = "分割线开关 / 上下左右微调",
                        style = style,
                        onClick = onOpenHeaderFooterPadding
                    )
                }
                ReaderSectionCard(style = style, title = null, contentPadding = PaddingValues(6.dp)) {
                    ReaderNavigationRow(
                        title = "高级页眉",
                        summary = "模板 / 图片 / 自定义图形",
                        style = style,
                        onClick = onOpenAdvancedHeader
                    )
                    ReaderNavigationRow(
                        title = "高级页脚",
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