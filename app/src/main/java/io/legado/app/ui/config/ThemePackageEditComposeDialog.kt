package io.legado.app.ui.config

import android.os.Bundle
import android.content.DialogInterface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogSize
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton

/**
 * 主题编辑弹窗（Compose 版）。
 *
 * 内容仍是代码构建的 [ThemePackageEditView]（表单逻辑太多，先不动），
 * 但外壳换成 [AppDialogFrame]：跟其它弹窗共用圆角、描边、阴影、背景色、透明度、字号。
 */
class ThemePackageEditComposeDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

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
        val hostedView = takeHostedView()
        if (hostedView == null) {
            dismissAllowingStateLoss()
            return View(requireContext())
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ThemeEditDialogContent(hostedView)
            }
        }
    }

    @Composable
    private fun ThemeEditDialogContent(hostedView: ThemePackageEditView) {
        val context = LocalContext.current
        val style = rememberAppDialogStyle()
        // 表单自带底部操作栏（删除/取消/确认），这里不再重复放按钮
        AppDialogFrame(
            title = stringResource(R.string.theme_edit),
            scrollContent = false,
            content = {
                AndroidView(
                    factory = {
                        (hostedView.root.parent as? ViewGroup)?.removeView(hostedView.root)
                        hostedView.root
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                )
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

    companion object {
        private var pendingView: ThemePackageEditView? = null

        fun create(view: ThemePackageEditView): ThemePackageEditComposeDialog {
            pendingView = view
            return ThemePackageEditComposeDialog()
        }

        private fun takeHostedView(): ThemePackageEditView? {
            val view = pendingView
            pendingView = null
            return view
        }
    }
}
