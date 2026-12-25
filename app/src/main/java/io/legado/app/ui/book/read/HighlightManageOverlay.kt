package io.legado.app.ui.book.read

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
 * 本章高亮与批注列表 —— 阅读页内的非模态浮层。
 *
 * 之前这里是 ComposeDialogFragment（模态窗口），阅读页里弹它会把阅读页卡死
 * （看不见的窗口吃光触摸，怎么划都不动）。和 HighlightNoteOverlay 一样，
 * 改成加在阅读页根布局上的一层透明 FrameLayout：点空白处就关，不会锁死阅读页。
 */
class HighlightManageOverlay(private val activity: Activity) {

    private val composeView = ComposeView(activity)
    private val overlay = FrameLayout(activity).apply {
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        isClickable = true
        setOnClickListener { dismiss() }
    }
    private var host: ViewGroup? = null
    private var highlights by mutableStateOf<List<BookHighlight>>(emptyList())

    var onPick: ((BookHighlight) -> Unit)? = null
    var onDismissAction: (() -> Unit)? = null

    init {
        composeView.setContent {
            LegadoComposeTheme { Content() }
        }
    }

    fun show(anchor: View, items: List<BookHighlight>) {
        dismiss()
        highlights = items
        val root = (anchor.rootView as? ViewGroup) ?: return
        val screenWidth = activity.resources.displayMetrics.widthPixels
        val margin = 12.dpToPx()
        val width = minOf(420.dpToPx(), screenWidth - margin * 2)
        composeView.layoutParams = FrameLayout.LayoutParams(
            width,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = (screenWidth - width) / 2
            topMargin = 0
        }
        composeView.setOnClickListener { }
        overlay.addView(composeView)
        root.addView(overlay)
        host = root
        // 垂直居中：量完高度再定位
        composeView.post {
            val measured = composeView.height
            if (measured <= 0) return@post
            val screenHeight = activity.resources.displayMetrics.heightPixels
            val top = ((screenHeight - measured) / 2).coerceAtLeast(margin)
            (composeView.layoutParams as? FrameLayout.LayoutParams)?.let {
                it.topMargin = top
                composeView.layoutParams = it
            }
        }
    }

    fun dismiss() {
        val wasShowing = overlay.parent != null
        if (wasShowing) {
            overlay.removeAllViews()
            (overlay.parent as? ViewGroup)?.removeView(overlay)
        }
        host = null
        highlights = emptyList()
        if (wasShowing) onDismissAction?.invoke()
    }

    val isShowing: Boolean get() = overlay.parent != null

    private fun styleLabel(style: String): String = when (style) {
        "underline" -> "下划线"
        "wavy" -> "波浪线"
        "strike" -> "删除线"
        else -> "底色"
    }

    @Composable
    private fun Content() {
        val style = rememberAppDialogStyle()
        Surface(
            shape = RoundedCornerShape(style.panelRadius),
            color = style.surface,
            contentColor = style.primaryText,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.highlight_manage_title),
                    color = style.primaryText,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (highlights.isEmpty()) {
                    Text(
                        text = stringResource(R.string.highlight_manage_empty),
                        color = style.secondaryText,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        items(highlights, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val target = item
                                        dismiss()
                                        onPick?.invoke(target)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (item.color != 0) ComposeColor(item.color)
                                                else style.accent
                                            )
                                    )
                                    Text(
                                        text = item.text.replace("\n", " "),
                                        color = style.primaryText,
                                        fontSize = 14.sp,
                                        fontFamily = style.bodyFontFamily,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = styleLabel(item.style),
                                        color = style.secondaryText,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = item.chapterTitle.orEmpty().take(12),
                                        color = style.secondaryText,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                val note = item.note.orEmpty()
                                if (note.isNotBlank()) {
                                    Text(
                                        text = note,
                                        color = style.accent,
                                        fontSize = 12.sp,
                                        fontFamily = style.bodyFontFamily,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = style.stroke)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    LegadoMiuixActionButton(
                        text = stringResource(android.R.string.cancel),
                        palette = style.toMiuixPalette(),
                        onClick = { dismiss() },
                        cornerRadius = style.actionRadius
                    )
                }
            }
        }
    }
}
