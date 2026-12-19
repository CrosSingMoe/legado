package io.legado.app.ui.book.read

import android.content.DialogInterface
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.BookHighlight
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

/**
 * 本章高亮 / 批注管理（参考阅读Ng 的高亮管理页，先做精简版）。
 *
 * 列出本章全部高亮：显示原文与批注，点条目进入编辑（改备注 / 换色 / 删除）。
 */
class HighlightManageDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    var highlights: List<BookHighlight> = emptyList()
    var onPick: ((BookHighlight) -> Unit)? = null
    var onDismissAction: (() -> Unit)? = null

    override fun onDismiss(dialog: DialogInterface) {
        onDismissAction?.invoke()
        super.onDismiss(dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { Content() }
        }
    }

    @Composable
    private fun Content() {
        val style = rememberAppDialogStyle()
        AppDialogFrame(
            title = stringResource(R.string.highlight_manage_title),
            scrollContent = false,
            content = {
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
                                        onPick?.invoke(item)
                                        dismissAllowingStateLoss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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
            },
            actions = {
                LegadoMiuixActionButton(
                    text = stringResource(android.R.string.cancel),
                    palette = style.toMiuixPalette(),
                    onClick = { dismissAllowingStateLoss() },
                    cornerRadius = style.actionRadius
                )
            }
        )
    }
}
