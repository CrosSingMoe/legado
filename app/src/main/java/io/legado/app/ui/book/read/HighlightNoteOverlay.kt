package io.legado.app.ui.book.read

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.BookHighlight
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.dpToPx

/**
 * 批注浮层：照 ng 的 TextActionMenu 做法，贴着划线那一行弹一张小卡片。
 *
 * 不用 PopupWindow（它的 PopupDecorView 拿不到 ViewTreeLifecycleOwner，Compose 会直接抛
 * IllegalStateException），改成把 ComposeView 加进阅读页根布局的一层透明浮层：
 * 贴行定位、点空白处就关，不占整屏、不吃阅读手势。
 */
class HighlightNoteOverlay(private val activity: Activity) {

    private val composeView = ComposeView(activity)
    private val overlay = FrameLayout(activity).apply {
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        isClickable = true
        setOnClickListener { dismiss() }
    }
    private var card: View? = null
    private var host: ViewGroup? = null
    private var item by mutableStateOf<BookHighlight?>(null)
    private var ruleName by mutableStateOf<String?>(null)

    var onEditNote: ((BookHighlight) -> Unit)? = null
    var onChangeColor: ((BookHighlight) -> Unit)? = null
    var onChangeColorValue: ((BookHighlight, Int) -> Unit)? = null
    var onChangeStyle: ((BookHighlight, String) -> Unit)? = null
    var onDelete: ((BookHighlight) -> Unit)? = null
    var onDismissAction: (() -> Unit)? = null

    init {
        composeView.setContent {
            LegadoComposeTheme { Content() }
        }
    }

    /** 居中弹一次（没有行锚点时用，比如从目录/列表点进来） */
    fun showCentered(anchor: View, highlight: BookHighlight, ruleName: String? = null) {
        val metrics = activity.resources.displayMetrics
        val margin = 12.dpToPx()
        val width = minOf(300.dpToPx(), metrics.widthPixels - margin * 2)
        val anchorX = metrics.widthPixels / 2 - width / 4
        val anchorY = (metrics.heightPixels / 3).coerceAtLeast(margin)
        show(
            anchor = anchor,
            anchorX = anchorX,
            anchorTop = anchorY,
            anchorBottom = anchorY,
            windowHeight = metrics.heightPixels,
            highlight = highlight,
            ruleName = ruleName
        )
    }

    fun show(
        anchor: View,
        anchorX: Int,
        anchorTop: Int,
        anchorBottom: Int,
        windowHeight: Int,
        highlight: BookHighlight,
        ruleName: String? = null,
    ) {
        dismiss()
        item = highlight
        this.ruleName = ruleName
        val root = (anchor.rootView as? ViewGroup) ?: return
        val screenWidth = activity.resources.displayMetrics.widthPixels
        val margin = 12.dpToPx()
        val width = minOf(300.dpToPx(), screenWidth - margin * 2)
        val x = (anchorX - width / 4)
            .coerceIn(margin, (screenWidth - width - margin).coerceAtLeast(margin))
        card = composeView.apply {
            layoutParams = FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = x
                topMargin = (anchorBottom + 8.dpToPx())
                    .coerceAtMost(windowHeight - 8.dpToPx())
            }
            setOnClickListener { }
        }
        overlay.addView(card)
        root.addView(overlay)
        host = root
        // 量完高度再决定摆在行上方还是下方
        composeView.post {
            val measured = composeView.height
            if (measured <= 0) return@post
            val above = anchorTop - measured - 8.dpToPx()
            if (above >= margin) {
                (composeView.layoutParams as? FrameLayout.LayoutParams)?.let {
                    it.topMargin = above
                    composeView.layoutParams = it
                }
            }
        }
    }

    fun dismiss() {
        val wasShowing = overlay.parent != null
        if (wasShowing) {
            overlay.removeAllViews()
            (overlay.parent as? ViewGroup)?.removeView(overlay)
        }
        card = null
        host = null
        item = null
        ruleName = null
        if (wasShowing) onDismissAction?.invoke()
    }

    val isShowing: Boolean get() = overlay.parent != null

    /** 电子墨水/黑白模式下把划线色往灰里压，和目录批注页保持一致 */
    private fun displayColor(color: Int): Int {
        if (!io.legado.app.help.config.AppConfig.isEInkMode) return color
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val gray = 0.299f * r + 0.587f * g + 0.114f * b
        fun mix(value: Int): Int = (value * 0.45f + gray * 0.55f).toInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
    }

    @Composable
    private fun Content() {
        val style = rememberAppDialogStyle()
        val data = item ?: return
        val persisted = data.id > 0
        val accent = if (data.color != 0) ComposeColor(displayColor(data.color)) else style.accent
        Surface(
            shape = RoundedCornerShape(style.panelRadius),
            color = style.surface,
            contentColor = style.primaryText,
            shadowElevation = 8.dp,
            modifier = Modifier.width(300.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 140.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .heightIn(min = 20.dp)
                            .background(accent)
                    )
                    Text(
                        text = data.text.replace("\n", " "),
                        color = style.primaryText,
                        fontSize = 13.sp,
                        fontFamily = style.bodyFontFamily,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                val note = data.note.orEmpty()
                Text(
                    text = note.ifBlank { stringResource(R.string.highlight_note_card_empty) },
                    color = if (note.isBlank()) style.secondaryText else style.primaryText,
                    fontSize = 13.sp,
                    fontFamily = style.bodyFontFamily,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp)
                )
                ruleName?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = "规则：$it",
                        color = style.secondaryText,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (persisted) {
                    // 样式：底色 / 下划线 / 波浪线 / 删除线（对齐 ng 的三种划线样式）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        io.legado.app.help.book.highlight.HighlightColors.styles
                            .forEachIndexed { index, value ->
                                val selected = data.style == value
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) style.accent.copy(alpha = 0.18f)
                                    else style.fieldSurface,
                                    modifier = Modifier.clickable {
                                        val updated = data.copy(style = value)
                                        item = updated
                                        onChangeStyle?.invoke(updated, value)
                                    }
                                ) {
                                    Text(
                                        text = io.legado.app.help.book.highlight
                                            .HighlightColors.styleNames[index],
                                        color = if (selected) style.accent else style.secondaryText,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(
                                            horizontal = 8.dp,
                                            vertical = 5.dp
                                        )
                                    )
                                }
                            }
                    }
                    // 颜色点：点一下就换，不关浮层
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        io.legado.app.help.book.highlight.HighlightColors.bg.forEach { color ->
                            val selected = data.color == color
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 22.dp else 18.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(ComposeColor(displayColor(color)))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) style.primaryText
                                        else style.stroke,
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                                    .clickable {
                                        val updated = data.copy(color = color)
                                        item = updated
                                        onChangeColorValue?.invoke(updated, color)
                                    }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(style.accent.copy(alpha = 0.35f))
                                .border(
                                    1.dp, style.stroke,
                                    androidx.compose.foundation.shape.CircleShape
                                )
                                .clickable {
                                    val updated = data.copy(color = 0)
                                    item = updated
                                    onChangeColorValue?.invoke(updated, 0)
                                }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (persisted) {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.delete),
                            palette = style.toMiuixPalette(),
                            onClick = {
                                val target = data
                                dismiss()
                                onDelete?.invoke(target)
                            },
                            cornerRadius = style.actionRadius
                        )
                    }
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.highlight_note_card_edit),
                        palette = style.toMiuixPalette(),
                        primary = true,
                        onClick = {
                            val target = data
                            dismiss()
                            onEditNote?.invoke(target)
                        },
                        cornerRadius = style.actionRadius
                    )
                }
            }
        }
    }
}
