package io.legado.app.ui.book.read.config

import android.content.Context
import android.content.DialogInterface
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.utils.ColorUtils
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppThemedStepperSlider
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

object ReaderSheetDefaults {
    val MaxHeightFraction = 0.72f
    val ContentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    val SectionPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
    val SectionGap = 8.dp
    val ActionHeight = 38.dp
}

@Composable
fun rememberReaderMenuDialogStyle(): AppDialogStyle = rememberAppDialogStyle()

@Composable
fun rememberReaderMenuDialogStyle(@Suppress("UNUSED_PARAMETER") bgColor: Int): AppDialogStyle =
    rememberAppDialogStyle()

abstract class ReaderBottomSheetComposeDialogFragment : ComposeDialogFragment() {

    override val dialogTheme: Int = R.style.Theme_Legado_ComposeDialog_Bottom
    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom
    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.WRAP_CONTENT
    protected open val maxSheetHeightFraction: Float = ReaderSheetDefaults.MaxHeightFraction

    private var bottomDialogRegistered = false

    override fun onStart() {
        super.onStart()
        registerBottomDialog()
        dialog?.window?.run {
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setBackgroundDrawableResource(android.R.color.transparent)
            decorView.setPadding(0, 0, 0, 0)
            val attr = attributes
            attr.dimAmount = 0f
            attr.gravity = Gravity.BOTTOM
            attr.windowAnimations = if (AppConfig.isEInkMode) 0 else R.style.AnimDialogBottom
            attributes = attr
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        unregisterBottomDialog()
        super.onDismiss(dialog)
    }

    private fun registerBottomDialog() {
        if (bottomDialogRegistered) return
        (activity as? ReadBookActivity)?.let {
            it.bottomDialog++
            bottomDialogRegistered = true
        }
    }

    private fun unregisterBottomDialog() {
        if (!bottomDialogRegistered) return
        (activity as? ReadBookActivity)?.let {
            it.bottomDialog--
        }
        bottomDialogRegistered = false
    }
}

@Composable
fun ReaderBottomSheetFrame(
    modifier: Modifier = Modifier,
    maxHeightFraction: Float = ReaderSheetDefaults.MaxHeightFraction,
    contentPadding: PaddingValues = ReaderSheetDefaults.ContentPadding,
    resizable: Boolean = false,
    content: @Composable (AppDialogStyle) -> Unit
) {
    val style = rememberReaderMenuDialogStyle()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxHeightDp = (screenHeightDp * maxHeightFraction)
        .toInt()
        .coerceAtLeast(280)
    val minHeightDp = 20 + WindowInsets.navigationBars.asPaddingValues()
        .calculateBottomPadding().value.toInt()
    val shape = RoundedCornerShape(topStart = style.panelRadius, topEnd = style.panelRadius)
    val baseDensity = LocalDensity.current
    val rootView = LocalView.current.rootView
    var dragHeightDp by remember { mutableStateOf<Int?>(null) }
    var panelOffsetDp by remember { mutableStateOf(0) }
    var currentHeightPx by remember { mutableStateOf(0) }
    val collapsed = resizable && dragHeightDp != null && dragHeightDp!! < 72
    val panelHeightDp: () -> Int = {
        dragHeightDp ?: (currentHeightPx / baseDensity.density).toInt()
    }
    fun maxOffsetDp(): Int = (screenHeightDp - panelHeightDp()).coerceAtLeast(0)
    fun applyWindowOffset(offsetDp: Int) {
        val lp = rootView.layoutParams as? WindowManager.LayoutParams ?: return
        lp.y = with(baseDensity) { offsetDp.dp.roundToPx() }
        (rootView.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.updateViewLayout(rootView, lp)
    }
    val frameModifier = if (resizable && dragHeightDp != null) {
        modifier.fillMaxWidth().height(dragHeightDp!!.dp).navigationBarsPadding()
    } else {
        modifier.fillMaxWidth().heightIn(max = maxHeightDp.dp).navigationBarsPadding()
    }
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = style.bodyFontFamily),
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * style.fontScale)
    ) {
        Surface(
            modifier = frameModifier.onSizeChanged { currentHeightPx = it.height },
            shape = shape,
            color = style.surface,
            contentColor = style.primaryText,
            tonalElevation = 0.dp,
            shadowElevation = io.legado.app.lib.theme.AppSurfaceTokens.DialogShadowDp.dp,
            border = androidx.compose.foundation.BorderStroke(
                io.legado.app.lib.theme.AppSurfaceTokens.BorderWidthDp.dp,
                style.stroke
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (collapsed) PaddingValues(0.dp) else contentPadding),
                verticalArrangement = Arrangement.spacedBy(if (collapsed) 0.dp else 10.dp)
            ) {
                if (resizable) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (collapsed) dragHeightDp!!.dp else 22.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 左边小灰条：拖上/拖下调整面板高度
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .pointerInput(maxHeightDp, baseDensity.density) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            val current = dragHeightDp
                                                ?: (currentHeightPx / baseDensity.density).toInt()
                                            dragHeightDp = current.coerceIn(minHeightDp, maxHeightDp)
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            val current = dragHeightDp
                                                ?: (currentHeightPx / baseDensity.density).toInt()
                                            val next = (current - dragAmount / baseDensity.density)
                                                .toInt()
                                                .coerceIn(minHeightDp, maxHeightDp)
                                            dragHeightDp = next
                                            val maxOffset = maxOffsetDp()
                                            if (panelOffsetDp > maxOffset) {
                                                panelOffsetDp = maxOffset
                                                applyWindowOffset(panelOffsetDp)
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(4.dp)
                                    .background(
                                        style.secondaryText.copy(alpha = 0.45f),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        // 右边小灰条：拖上/拖下移动整个面板在屏幕上的位置
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .pointerInput(screenHeightDp, baseDensity.density) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            panelOffsetDp = panelOffsetDp.coerceIn(0, maxOffsetDp())
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            panelOffsetDp = (panelOffsetDp - dragAmount / baseDensity.density)
                                                .toInt()
                                                .coerceIn(0, maxOffsetDp())
                                            applyWindowOffset(panelOffsetDp)
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(4.dp)
                                    .background(
                                        style.secondaryText.copy(alpha = 0.45f),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                }
                if (!collapsed) content(style)
            }
        }
    }
}

@Composable
fun ReaderSheetHeader(
    title: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = style.primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        trailing?.let {
            Spacer(modifier = Modifier.width(10.dp))
            it()
        }
    }
}

@Composable
fun ReaderSectionCard(
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = ReaderSheetDefaults.SectionPadding,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(style.actionRadius),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(ReaderSheetDefaults.SectionGap)
        ) {
            title?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
fun ReaderTextAction(
    text: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bgColor = if (selected) style.accent.copy(alpha = 0.18f) else style.fieldSurface
    val textColor = if (enabled) style.primaryText else style.secondaryText.copy(alpha = 0.55f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ReaderSheetDefaults.ActionHeight)
            .clip(RoundedCornerShape(style.actionRadius))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ReaderSwitchRow(
    title: String,
    checked: Boolean,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) style.primaryText else style.secondaryText.copy(alpha = 0.55f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            summary?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    color = style.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        LegadoMiuixSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            palette = style.toMiuixPalette(),
            enabled = enabled
        )
    }
}

@Composable
fun ReaderSegmentedOptions(
    options: List<ReaderOption>,
    selectedValue: String,
    style: AppDialogStyle,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    pillStyle: Boolean = false,
    onSelected: (String) -> Unit
) {
    val cornerRadius = style.actionRadius
    val hPad = if (pillStyle) 12.dp else if (scrollable) 12.dp else 8.dp
    val vPad = if (pillStyle) 6.dp else 8.dp
    if (scrollable) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            options.forEach { option ->
                val selected = option.value == selectedValue
                val bgColor = if (selected) style.accent else style.fieldSurface
                val textColor = if (selected) Color.White else style.primaryText
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(bgColor)
                        .clickable { onSelected(option.value) }
                        .padding(horizontal = hPad, vertical = vPad),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option.label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            options.forEach { option ->
                val selected = option.value == selectedValue
                val bgColor = if (selected) style.accent else style.fieldSurface
                val textColor = if (selected) Color.White else style.primaryText
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(bgColor)
                        .clickable { onSelected(option.value) }
                        .padding(horizontal = hPad, vertical = vPad),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option.label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

data class ReaderOption(
    val value: String,
    val label: String
)
