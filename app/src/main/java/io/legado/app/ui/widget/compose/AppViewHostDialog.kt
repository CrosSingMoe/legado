package io.legado.app.ui.widget.compose

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 通用「自定义 View 宿主」弹窗。
 *
 * 用来把老式 `AndroidAlertBuilder().customView { ... }` 迁到 Compose 外壳：
 * 内容还是原来的 View（不动业务逻辑），外壳统一成 [AppDialogFrame]。
 */
class AppViewHostDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Management

    /** 要显示的 View（调用方创建，弹窗接管其父容器） */
    var hostedView: View? = null
    var dialogTitle: CharSequence = ""
    var positiveText: CharSequence? = null
    var negativeText: CharSequence? = null
    /** 返回 true 表示关闭弹窗；返回 false 保持打开（比如校验没通过） */
    var onNegative: (() -> Boolean)? = null
    var onPositive: (() -> Boolean)? = null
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
        val hosted = hostedView
        if (hosted == null) {
            dismissAllowingStateLoss()
            return View(requireContext())
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                HostContent(hosted)
            }
        }
    }

    @Composable
    private fun HostContent(hosted: View) {
        val style = rememberAppDialogStyle()
        AppDialogFrame(
            title = dialogTitle.toString(),
            scrollContent = false,
            content = {
                AndroidView(
                    factory = {
                        (hosted.parent as? ViewGroup)?.removeView(hosted)
                        hosted
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                )
            },
            actions = {
                negativeText?.let { text ->
                    LegadoMiuixActionButton(
                        text = text.toString(),
                        palette = style.toMiuixPalette(),
                        onClick = {
                            val handler = onNegative
                            if (handler == null || handler.invoke()) {
                                dismissAllowingStateLoss()
                            }
                        },
                        cornerRadius = style.actionRadius
                    )
                }
                positiveText?.let { text ->
                    LegadoMiuixActionButton(
                        text = text.toString(),
                        palette = style.toMiuixPalette(),
                        onClick = {
                            val handler = onPositive
                            if (handler == null || handler.invoke()) {
                                dismissAllowingStateLoss()
                            }
                        },
                        primary = true,
                        cornerRadius = style.actionRadius
                    )
                }
                if (negativeText == null && positiveText == null) {
                    LegadoMiuixActionButton(
                        text = stringResource(android.R.string.ok),
                        palette = style.toMiuixPalette(),
                        onClick = { dismissAllowingStateLoss() },
                        primary = true,
                        cornerRadius = style.actionRadius
                    )
                }
            }
        )
    }
}
