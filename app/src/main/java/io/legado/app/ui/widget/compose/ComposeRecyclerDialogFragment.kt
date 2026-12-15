package io.legado.app.ui.widget.compose

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R

/**
 * 列表型弹窗的 Compose 外壳基类。
 *
 * 取代 dialog_recycler_view.xml：标题栏 / 底部操作栏 / 空态由 Compose 负责，
 * 列表本体保留 RecyclerView（由 AndroidView 承载），方便复用已有 Adapter 与拖拽排序逻辑。
 */
abstract class ComposeRecyclerDialogFragment : ComposeDialogFragment() {

    protected open val recyclerTitle: String get() = ""
    protected open val recyclerSubtitle: String? get() = null
    protected open fun onTitleClick() {}
    protected open val fillDialogHeight: Boolean get() = false
    protected open val listMaxHeight: Dp get() = 480.dp

    protected open val showTopAction: Boolean get() = false
    protected open val topActionText: String get() = getString(R.string.add)

    protected open val showFooter: Boolean get() = false
    protected open val footerLeftText: String? get() = null
    protected open val showCancelButton: Boolean get() = false
    protected open val showOkButton: Boolean get() = false

    protected val recyclerView: RecyclerView by lazy {
        RecyclerView(requireContext()).apply {
            layoutManager = LinearLayoutManager(requireContext())
        }
    }

    protected open fun onTopActionClick() {}
    protected open fun onFooterLeftClick() {}
    protected open fun onCancelClick() {
        dismissAllowingStateLoss()
    }
    protected open fun onOkClick() {}

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                val columnModifier = if (fillDialogHeight) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxWidth()
                }
                Column(
                    modifier = columnModifier.background(style.surface)
                ) {
                    if (recyclerTitle.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onTitleClick() }
                            ) {
                                Text(
                                    text = recyclerTitle,
                                    color = style.primaryText,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                recyclerSubtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                                    Text(
                                        text = subtitle,
                                        color = style.secondaryText,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (showTopAction) {
                                LegadoMiuixActionButton(
                                    text = topActionText,
                                    palette = palette,
                                    primary = true,
                                    onClick = { onTopActionClick() }
                                )
                            }
                        }
                    }
                    val listModifier = if (fillDialogHeight) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight)
                    }
                    AndroidView(
                        modifier = listModifier,
                        factory = { recyclerView }
                    )
                    if (showFooter) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val left = footerLeftText
                            if (left != null) {
                                LegadoMiuixActionButton(
                                    text = left,
                                    palette = palette,
                                    onClick = { onFooterLeftClick() }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (showCancelButton) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.cancel),
                                    palette = palette,
                                    onClick = { onCancelClick() }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            if (showOkButton) {
                                LegadoMiuixActionButton(
                                    text = stringResource(R.string.ok),
                                    palette = palette,
                                    primary = true,
                                    onClick = { onOkClick() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
